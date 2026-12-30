use reqwest::{Url, blocking::Client, header, redirect::Policy};
use serde::{Deserialize, Serialize};
use serde_json::Value;
use std::collections::{HashMap, VecDeque};
use std::sync::OnceLock;
use std::sync::atomic::{AtomicU64, Ordering};
use std::sync::{Arc, LazyLock, Mutex};
use std::time::Duration;
use tiny_http::{Header, Method, Request, Response, StatusCode};

mod gemini;
pub(crate) use gemini::explain;

const BASE_URL: &str = "https://ummahapi.com/api";
const MP3_API: &str = "https://api.mp3quran.net/v4";

// tiny_http already dispatches requests on worker threads. Initialize on first use
// so a TLS configuration error cannot prevent local playback.
static CLIENT: LazyLock<reqwest::Result<Client>> = LazyLock::new(|| {
    Client::builder()
        .connect_timeout(Duration::from_secs(10))
        .timeout(Duration::from_secs(30))
        .redirect(Policy::none())
        .user_agent("MoMoMedia/1.0")
        .build()
});

#[derive(Deserialize, Serialize)]
struct Verse {
    ayah: u16,
    arabic: String,
}

#[derive(Deserialize)]
struct Chapter {
    verses: Vec<Verse>,
}

// Share chapter metadata between reading, playing and seeking. Never cache MP3 bytes.
static CHAPTERS: [Mutex<Option<Arc<Chapter>>>; 114] = [const { Mutex::new(None) }; 114];

fn client() -> Result<&'static Client, u16> {
    CLIENT.as_ref().map_err(|_| 503u16)
}

fn fetch_data(endpoint: &str) -> Result<Value, u16> {
    let mut req = client()?.get(format!("{BASE_URL}/{endpoint}"));
    if let Some(key) = super::keys::ummah() {
        req = req.header("X-API-Key", key);
    }
    let response = req.send().map_err(|_| 502u16)?;
    match response.status().as_u16() {
        200 => (),
        status @ (401 | 403 | 429) => return Err(status),
        _ => return Err(502),
    }
    let mut json: Value = response.json().map_err(|_| 502u16)?;
    if json["success"] != true || !json["data"].is_object() {
        return Err(502);
    }
    Ok(json["data"].take())
}

fn chapter(number: u16) -> Result<Arc<Chapter>, u16> {
    if !(1..=114).contains(&number) {
        return Err(400);
    }
    let mut slot = CHAPTERS[usize::from(number - 1)]
        .lock()
        .map_err(|_| 500u16)?;
    if let Some(cached) = slot.as_ref() {
        return Ok(Arc::clone(cached));
    }
    let data = fetch_data(&format!("quran/surah/{number}?script=uthmani"))?;
    let result = Arc::new(parse_chapter(number, data)?);
    *slot = Some(Arc::clone(&result));
    Ok(result)
}

fn parse_chapter(number: u16, data: Value) -> Result<Chapter, u16> {
    let count = data["surah"]["verses_count"].as_u64();
    if data["surah"]["number"].as_u64() != Some(u64::from(number)) {
        return Err(502);
    }
    let result: Chapter = serde_json::from_value(data).map_err(|_| 502u16)?;
    if result.verses.is_empty()
        || count != Some(result.verses.len() as u64)
        || result.verses.iter().enumerate().any(|(index, verse)| {
            usize::from(verse.ayah) != index + 1 || verse.arabic.trim().is_empty()
        })
    {
        return Err(502);
    }
    Ok(result)
}

#[derive(Serialize)]
struct Passage {
    id: u64,
    reference: String,
    verse: String,
    source: String,
    author: String,
    text: String,
}

static PASSAGES: Mutex<VecDeque<Arc<Passage>>> = Mutex::new(VecDeque::new());

fn tafsir(query: &str) -> Result<Arc<Passage>, u16> {
    let surah = parameter(query, "surah")?;
    let ayah = parameter(query, "ayah")?;
    let source = super::query_param(query, "source").ok_or(400u16)?;
    if !matches!(
        source.as_str(),
        "muyassar" | "ibn_kathir_ar" | "ibn_kathir" | "maarif"
    ) {
        return Err(400);
    }
    let reference = format!("{surah}:{ayah}");
    if let Some(passage) = PASSAGES
        .lock()
        .map_err(|_| 500u16)?
        .iter()
        .find(|p| p.reference == reference && p.source == source)
    {
        return Ok(Arc::clone(passage));
    }
    let chapter = chapter(surah)?;
    let verse = chapter.verses.get(usize::from(ayah - 1)).ok_or(400u16)?;
    let data = fetch_data(&format!("tafsir/{source}/surah/{surah}/ayah/{ayah}"))?;
    let entry = &data["tafsir"];
    if data["verse_key"] != reference || entry["key"] != source {
        return Err(502);
    }
    let text = entry["text"]
        .as_str()
        .filter(|s| !s.trim().is_empty())
        .ok_or(502u16)?;
    static NEXT_ID: AtomicU64 = AtomicU64::new(1);
    let passage = Arc::new(Passage {
        id: NEXT_ID.fetch_add(1, Ordering::Relaxed),
        reference,
        verse: verse.arabic.clone(),
        source,
        author: entry["author"].as_str().unwrap_or_default().to_owned(),
        text: text.to_owned(),
    });
    let mut cache = PASSAGES.lock().map_err(|_| 500u16)?;
    cache.push_front(Arc::clone(&passage));
    cache.truncate(16);
    Ok(passage)
}

// MP3Quran IDs identify a specific performance, not just a reciter.
#[derive(Serialize)]
struct Recitation {
    id: u32,
    name: String,
    style: String,
    code: String,
}

fn mp3_data(endpoint: &str) -> Result<Value, u16> {
    let response = client()?
        .get(format!("{MP3_API}/{endpoint}"))
        .send()
        .map_err(|_| 502u16)?;
    match response.status().as_u16() {
        200 => (),
        status @ (404 | 429) => return Err(status),
        _ => return Err(502),
    }
    let mut json: Value = response.json().map_err(|_| 502u16)?;
    Ok(json["data"].take())
}

fn catalogue() -> Result<&'static [Recitation], u16> {
    static LIST: OnceLock<Vec<Recitation>> = OnceLock::new();
    if let Some(list) = LIST.get() {
        return Ok(list);
    }
    let data = mp3_data("recitations?locale=ar&all=true")?;
    let mut list: Vec<_> = data
        .as_array()
        .ok_or(502u16)?
        .iter()
        .filter_map(|r| {
            if r["coverage"]["complete"] != true
                || r["has_ayah_timings"] != true
                || !r["riwayahs"]
                    .as_array()?
                    .iter()
                    .any(|v| v["code"] == "hafs_an_asim")
            {
                return None;
            }
            Some(Recitation {
                id: u32::try_from(r["id"].as_u64()?).ok()?,
                name: r["reciter"]["name"].as_str()?.to_owned(),
                style: r["style"].as_str().unwrap_or_default().to_owned(),
                code: r["code"].as_str()?.to_owned(),
            })
        })
        .collect();
    if list.is_empty() {
        return Err(502);
    }
    list.sort_by_key(|r| r.code != "mishary-alafasy/r1");
    Ok(LIST.get_or_init(|| list))
}

fn performance(query: &str) -> Result<(&'static Recitation, u16), u16> {
    let id = super::query_param(query, "reciter")
        .and_then(|v| v.parse::<u32>().ok())
        .ok_or(400u16)?;
    let surah = parameter(query, "surah")?;
    if surah > 114 {
        return Err(400);
    }
    let recitation = catalogue()?.iter().find(|r| r.id == id).ok_or(400u16)?;
    // The numeric recording endpoint returns 301. Use the catalogue's canonical
    // reciter/variant path without enabling redirects on the shared client.
    let (reciter, variant) = recitation.code.split_once('/').ok_or(502u16)?;
    for part in [reciter, variant] {
        if part.is_empty()
            || !part
                .bytes()
                .all(|b| b.is_ascii_alphanumeric() || matches!(b, b'-' | b'_'))
        {
            return Err(502);
        }
    }
    Ok((recitation, surah))
}

fn audio_host_allowed(url: &Url) -> bool {
    let host = url.host_str().unwrap_or_default();
    let server = host
        .strip_prefix("server")
        .and_then(|s| s.strip_suffix(".mp3quran.net"));
    url.scheme() == "https"
        && url.username().is_empty()
        && url.password().is_none()
        && url.port().is_none()
        && (host == "cdn.mp3quran.net"
            || server.is_some_and(|n| !n.is_empty() && n.bytes().all(|b| b.is_ascii_digit())))
}

type Recordings = HashMap<(u32, u16), Url>;
fn recording_url(query: &str) -> Result<Url, u16> {
    static URLS: LazyLock<Mutex<Recordings>> = LazyLock::new(|| Mutex::new(HashMap::new()));
    let (recitation, surah) = performance(query)?;
    let key = (recitation.id, surah);
    if let Some(url) = URLS.lock().map_err(|_| 500u16)?.get(&key).cloned() {
        return Ok(url);
    }
    let file = mp3_data(&format!("recitations/{}/surahs/{surah}", recitation.code))?;
    if file["surah"] != surah {
        return Err(502);
    }
    let src = file["files"]["original"]["url"].as_str().ok_or(502u16)?;
    let url = Url::parse(src).map_err(|_| 502u16)?;
    if !audio_host_allowed(&url) {
        return Err(502);
    }
    URLS.lock().map_err(|_| 500u16)?.insert(key, url.clone());
    Ok(url)
}

fn timings(query: &str, words: bool) -> Result<Vec<u8>, u16> {
    let (recitation, surah) = performance(query)?;
    let kind = if words { "word" } else { "ayah" };
    let data = mp3_data(&format!(
        "recitations/{}/surahs/{surah}/{kind}-timings",
        recitation.code
    ))?;
    if data["surah"] != surah {
        return Err(502);
    }
    let values = &data[if words { "words" } else { "ayahs" }];
    if !values.is_array() {
        return Err(502);
    }
    serde_json::to_vec(values).map_err(|_| 500)
}

fn audio_response(
    request: &Request,
    mut url: Url,
) -> Result<Response<reqwest::blocking::Response>, u16> {
    let range = request.headers().iter().find(|h| h.field.equiv("Range"));

    // Some recordings redirect to a CDN. Validate every hop and never send
    // the UmmahAPI key to an audio host.
    for _ in 0..4 {
        if !audio_host_allowed(&url) {
            return Err(502);
        }
        let mut req = if request.method() == &Method::Head {
            client()?.head(url.clone())
        } else {
            client()?.get(url.clone())
        };
        if let Some(h) = range {
            req = req.header(header::RANGE, h.value.as_str());
        }
        let audio = req
            .timeout(Duration::from_secs(4 * 3600))
            .send()
            .map_err(|_| 502u16)?;
        if audio.status().is_redirection() {
            let next = audio
                .headers()
                .get(header::LOCATION)
                .and_then(|value| value.to_str().ok())
                .ok_or(502u16)?;
            url = url.join(next).map_err(|_| 502u16)?;
            continue;
        }
        let status = audio.status().as_u16();
        if !matches!(status, 200 | 206 | 416) {
            return Err(502);
        }
        let mut headers = vec![Header::from_bytes("Content-Type", "audio/mpeg").unwrap()];
        for name in ["Content-Range", "Accept-Ranges"] {
            if let Some(value) = audio.headers().get(name) {
                if let Ok(h) = Header::from_bytes(name.as_bytes(), value.as_bytes()) {
                    headers.push(h);
                }
            }
        }
        let length = audio
            .headers()
            .get(header::CONTENT_LENGTH)
            .and_then(|v| v.to_str().ok())
            .and_then(|v| v.parse::<usize>().ok());
        return Ok(
            Response::new(StatusCode(status), headers, audio, length, None)
                .with_chunked_threshold(usize::MAX),
        );
    }
    Err(502)
}

fn parameter(query: &str, name: &str) -> Result<u16, u16> {
    super::query_param(query, name)
        .and_then(|s| s.parse().ok())
        .filter(|&n| n > 0)
        .ok_or(400)
}

fn metadata(path: &str, query: &str) -> Result<Vec<u8>, u16> {
    if path == "/api/quran/surah" {
        let data = chapter(parameter(query, "surah")?)?;
        return serde_json::to_vec(&data.verses).map_err(|_| 500);
    }
    match path {
        "/api/quran/tafsir" => return serde_json::to_vec(tafsir(query)?.as_ref()).map_err(|_| 500),
        "/api/quran/reciters" => return serde_json::to_vec(catalogue()?).map_err(|_| 500),
        "/api/quran/timings" => return timings(query, false),
        "/api/quran/words" => return timings(query, true),
        "/api/quran/surahs" => (),
        _ => return Err(404),
    }
    let data = fetch_data("quran/surahs")?;
    let entries = data["surahs"]
        .as_array()
        .filter(|v| !v.is_empty())
        .ok_or(502u16)?;
    serde_json::to_vec(entries).map_err(|_| 500)
}

pub fn handle(request: Request, path: &str, query: &str) {
    let error = if path == "/api/quran/stream" {
        let result = recording_url(query).and_then(|url| audio_response(&request, url));
        match result {
            Ok(response) => {
                let _ = request.respond(response);
                return;
            }
            Err(code) => code,
        }
    } else {
        match metadata(path, query) {
            Ok(bytes) => {
                super::respond_bytes(request, &bytes, "application/json; charset=utf-8");
                return;
            }
            Err(code) => code,
        }
    };
    let _ = request.respond(Response::empty(StatusCode(error)));
}

#[cfg(test)]
mod tests {
    use super::*;
    use serde_json::json;

    #[test]
    fn chapter_uses_ummahapi_verses() {
        let data = json!({
            "surah": {"number": 1, "verses_count": 1},
            "verses": [{"ayah": 1, "arabic": "نص تجريبي"}]
        });
        let chapter = parse_chapter(1, data.clone()).unwrap();
        assert_eq!(chapter.verses[0].ayah, 1);
        assert!(parse_chapter(2, data.clone()).is_err());
        let mut incomplete = data;
        incomplete["surah"]["verses_count"] = json!(2);
        assert!(parse_chapter(1, incomplete).is_err());
    }

    #[test]
    fn recitation_redirects_require_an_approved_https_host() {
        for host in [
            "server13.mp3quran.net",
            "server8.mp3quran.net",
            "cdn.mp3quran.net",
        ] {
            assert!(audio_host_allowed(
                &Url::parse(&format!("https://{host}/001.mp3")).unwrap()
            ));
        }
        for url in [
            "http://server8.mp3quran.net/",
            "https://cdn.mp3quran.net.example.org/",
            "https://serverbad.mp3quran.net/",
        ] {
            assert!(!audio_host_allowed(&Url::parse(url).unwrap()));
        }
    }
}

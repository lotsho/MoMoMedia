use reqwest::{Url, blocking::Client, header, redirect::Policy};
use serde::{Deserialize, Serialize};
use serde_json::Value;
use std::collections::HashMap;
use std::sync::{Arc, LazyLock, Mutex};
use std::time::Duration;
use tiny_http::{Header, Method, Request, Response, StatusCode};

const BASE_URL: &str = "https://ummahapi.com/api/quran";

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
struct Recording {
    reciter_id: u16,
    surah_audio: Option<String>,
}

#[derive(Deserialize)]
struct Chapter {
    verses: Vec<Verse>,
    #[serde(default)]
    audio: Vec<Recording>,
    #[serde(skip)]
    ayah_audio: Mutex<HashMap<u16, Vec<Url>>>,
}

// Share chapter metadata between reading, playing and seeking. Never cache MP3 bytes.
static CHAPTERS: [Mutex<Option<Arc<Chapter>>>; 114] = [const { Mutex::new(None) }; 114];

fn client() -> Result<&'static Client, u16> {
    CLIENT.as_ref().map_err(|_| 503u16)
}

fn fetch_data(endpoint: &str) -> Result<Value, u16> {
    let mut req = client()?.get(format!("{BASE_URL}/{endpoint}"));
    if let Ok(key) = std::env::var("UMMAH_API_KEY") {
        if !key.trim().is_empty() {
            req = req.header("X-API-Key", key.trim());
        }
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
    let data = fetch_data(&format!("surah/{number}?script=uthmani"))?;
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

fn audio_host_allowed(url: &Url) -> bool {
    url.scheme() == "https"
        && url.username().is_empty()
        && url.password().is_none()
        && url.port().is_none()
        && matches!(
            url.host_str(),
            Some(
                "download.quranicaudio.com"
                    | "server8.mp3quran.net"
                    | "cdn.mp3quran.net"
                    | "everyayah.com"
                    | "www.everyayah.com"
            )
        )
}

// An incomplete or mismatched list must never put the wrong recitation under a verse.
fn verse_urls(data: &Value, surah: u16, reciter: u16, count: usize) -> Result<Vec<Url>, u16> {
    if data["surah"]["number"] != surah || data["reciter"]["id"] != reciter {
        return Err(502);
    }
    let entries = &data["ayah_by_ayah"];
    if entries.is_null() {
        return Ok(Vec::new());
    }
    let entries = entries.as_array().ok_or(502u16)?;
    if entries.len() != count {
        return Ok(Vec::new());
    }
    let mut urls = Vec::with_capacity(count);
    for (index, entry) in entries.iter().enumerate() {
        let ayah = index + 1;
        if entry["ayah"] != ayah || entry["verse_key"] != format!("{surah}:{ayah}") {
            return Err(502);
        }
        let Some(src) = entry["audio_url"].as_str() else {
            return Ok(Vec::new());
        };
        let url = Url::parse(src).map_err(|_| 502u16)?;
        if !audio_host_allowed(&url) {
            return Err(502);
        }
        urls.push(url);
    }
    Ok(urls)
}

fn recording_url(
    chapter: &Chapter,
    surah: u16,
    reciter: u16,
    ayah: Option<u16>,
) -> Result<Url, u16> {
    let recording = chapter
        .audio
        .iter()
        .find(|entry| entry.reciter_id == reciter)
        .ok_or(404u16)?;
    let Some(ayah) = ayah else {
        let src = recording.surah_audio.as_deref().ok_or(404u16)?;
        return Url::parse(src).map_err(|_| 502u16);
    };
    let index = usize::from(ayah.checked_sub(1).ok_or(400u16)?);
    if index >= chapter.verses.len() {
        return Err(400);
    }
    // Fetch one list per Surah/reciter, including a cached empty list for
    // reciters who only provide a single full-Surah recording.
    let mut cache = chapter.ayah_audio.lock().map_err(|_| 500u16)?;
    if let std::collections::hash_map::Entry::Vacant(entry) = cache.entry(reciter) {
        let data = fetch_data(&format!("audio/{surah}?reciter={reciter}"))?;
        entry.insert(verse_urls(&data, surah, reciter, chapter.verses.len())?);
    }
    cache[&reciter].get(index).cloned().ok_or(404)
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
    let key = match path {
        "/api/quran/surahs" => "surahs",
        "/api/quran/reciters" => "reciters",
        _ => return Err(404),
    };
    let data = fetch_data(key)?;
    let entries = data[key]
        .as_array()
        .filter(|v| !v.is_empty())
        .ok_or(502u16)?;
    serde_json::to_vec(entries).map_err(|_| 500)
}

pub fn handle(request: Request, path: &str, query: &str) {
    let error = if path == "/api/quran/stream" {
        let result = parameter(query, "reciter").and_then(|reciter| {
            let surah = parameter(query, "surah")?;
            let ayah = super::query_param(query, "ayah")
                .map(|value| value.parse::<u16>().map_err(|_| 400u16))
                .transpose()?;
            let data = chapter(surah)?;
            let url = recording_url(&data, surah, reciter, ayah)?;
            audio_response(&request, url)
        });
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
    fn chapter_uses_ummahapi_verses_and_recordings() {
        let data = json!({
            "surah": {"number": 1, "verses_count": 1},
            "verses": [{"ayah": 1, "arabic": "نص تجريبي"}],
            "audio": [{"reciter_id": 13, "surah_audio": "https://server8.mp3quran.net/sample.mp3"}]
        });
        let chapter = parse_chapter(1, data.clone()).unwrap();
        assert_eq!(chapter.verses[0].ayah, 1);
        assert_eq!(chapter.audio[0].reciter_id, 13);
        assert!(parse_chapter(2, data.clone()).is_err());
        let mut incomplete = data;
        incomplete["surah"]["verses_count"] = json!(2);
        assert!(parse_chapter(1, incomplete).is_err());
    }

    #[test]
    fn verse_audio_is_bound_to_the_exact_surah_reciter_and_ayah() {
        let mut data = json!({
            "surah": {"number": 2}, "reciter": {"id": 1},
            "ayah_by_ayah": [
                {"ayah": 1, "verse_key": "2:1", "audio_url": "https://everyayah.com/data/sample.mp3"}
            ]
        });
        assert_eq!(verse_urls(&data, 2, 1, 1).unwrap().len(), 1);
        assert!(verse_urls(&data, 2, 1, 2).unwrap().is_empty());
        assert!(verse_urls(&data, 2, 3, 1).is_err());
        data["ayah_by_ayah"][0]["verse_key"] = json!("2:2");
        assert!(verse_urls(&data, 2, 1, 1).is_err());
        data["ayah_by_ayah"] = Value::Null;
        assert!(verse_urls(&data, 2, 1, 1).unwrap().is_empty());
    }

    #[test]
    fn recitation_redirects_require_an_approved_https_host() {
        for host in [
            "download.quranicaudio.com",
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
        ] {
            assert!(!audio_host_allowed(&Url::parse(url).unwrap()));
        }
    }
}

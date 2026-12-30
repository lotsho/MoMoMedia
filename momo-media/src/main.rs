#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

use lofty::file::AudioFile;
use lofty::prelude::{Accessor, TaggedFileExt};
use serde::Serialize;
use std::collections::HashSet;
use std::fs::{self, File};
use std::io::{Read, Seek, SeekFrom};
use std::path::{Path, PathBuf};
use std::process::Command;
use std::sync::{Arc, Mutex};
use std::thread;
use tao::event::{Event, WindowEvent};
use tao::event_loop::{ControlFlow, EventLoop};
use tao::window::{Icon, WindowBuilder};
use tiny_http::{Header, Method, Response, Server, StatusCode};
use walkdir::WalkDir;
use wry::WebViewBuilder;

#[cfg(test)]
mod tests;
mod keys;
mod quran;

const INDEX_HTML: &[u8] = include_bytes!("../ui/index.html");
const STYLES_CSS: &[u8] = include_bytes!("../ui/styles.css");
const APP_JS: &[u8] = include_bytes!("../ui/app.js");
const MO_ICO: &[u8] = include_bytes!("../../assets/mo-icon.ico");

#[derive(Serialize, Clone)]
#[serde(rename_all = "camelCase")]
struct MediaItem {
    id: String,
    title: String,
    artist: String,
    kind: String,
    stream_type: String,
    src: String,
    duration: String,
    badge: String,
    source_label: String,
    #[serde(skip_serializing_if = "Option::is_none")]
    cover: Option<String>,
}

fn main() {
    dotenvy::dotenv().ok();
    let picked_paths: Arc<Mutex<HashSet<PathBuf>>> = Arc::new(Mutex::new(HashSet::new()));
    let server = Server::http("127.0.0.1:0").expect("Failed to start local HTTP server");
    let port = server
        .server_addr()
        .to_ip()
        .map(|a| a.port())
        .unwrap_or(18080);
    let app_url = format!("http://127.0.0.1:{port}/");

    let server_picked = Arc::clone(&picked_paths);
    thread::spawn(move || {
        for request in server.incoming_requests() {
            let picked_ref = Arc::clone(&server_picked);
            thread::spawn(move || handle_request(request, &picked_ref, port));
        }
    });

    let event_loop = EventLoop::new();
    let mut win_builder = WindowBuilder::new()
        .with_title("MoMoMedia — Audio & Multi-Quality Video Player")
        .with_inner_size(tao::dpi::LogicalSize::new(1280.0, 820.0))
        .with_min_inner_size(tao::dpi::LogicalSize::new(900.0, 600.0));

    if let Some(icon) = load_window_icon() {
        win_builder = win_builder.with_window_icon(Some(icon));
    }

    let window = win_builder.build(&event_loop).expect("Failed to create window");
    enable_dark_titlebar(&window);

    let _webview = WebViewBuilder::new()
        .with_url(&app_url)
        .build(&window)
        .expect("Failed to create WebView");

    event_loop.run(move |event, _, control_flow| {
        *control_flow = ControlFlow::Wait;
        if let Event::WindowEvent {
            event: WindowEvent::CloseRequested,
            ..
        } = event
        {
            *control_flow = ControlFlow::Exit;
        }
    });
}

fn load_window_icon() -> Option<Icon> {
    let img = image::load_from_memory(MO_ICO).ok()?.into_rgba8();
    let (w, h) = img.dimensions();
    Icon::from_rgba(img.into_raw(), w, h).ok()
}

#[cfg(windows)]
fn enable_dark_titlebar(window: &tao::window::Window) {
    use tao::platform::windows::WindowExtWindows;
    use windows_sys::Win32::Graphics::Dwm::{DwmSetWindowAttribute, DWMWA_USE_IMMERSIVE_DARK_MODE};
    let hwnd = window.hwnd();
    let dark: i32 = 1;
    unsafe {
        let _ = DwmSetWindowAttribute(
            hwnd as _,
            DWMWA_USE_IMMERSIVE_DARK_MODE as u32,
            &dark as *const i32 as *const _,
            std::mem::size_of::<i32>() as u32,
        );
    }
}

fn search_url(query: &str) -> Option<String> {
    let base = match query_param(query, "provider")?.as_str() {
        "youtube" => "https://www.youtube.com/results?search_query=",
        "google" => "https://www.google.com/search?q=",
        _ => return None,
    };
    let term = percent_decode(&query_param(query, "q")?);
    let term = term.trim();
    if term.is_empty() || term.chars().any(char::is_control) {
        return None;
    }
    Some(format!("{base}{}", percent_encode(term)))
}

#[cfg(windows)]
fn open_search(url: &str) -> bool {
    use std::ptr::{null, null_mut};
    use windows_sys::Win32::System::Com::{
        COINIT_APARTMENTTHREADED, COINIT_DISABLE_OLE1DDE, CoInitializeEx, CoUninitialize,
    };
    use windows_sys::Win32::UI::{Shell::ShellExecuteW, WindowsAndMessaging::SW_SHOWNORMAL};

    let target: Vec<u16> = url.encode_utf16().chain(std::iter::once(0)).collect();
    // This request runs on its own thread. Balance each successful COM initialization.
    // The URL is a NUL-terminated document name, with no command-line arguments.
    unsafe {
        let flags = (COINIT_APARTMENTTHREADED | COINIT_DISABLE_OLE1DDE) as u32;
        if CoInitializeEx(null(), flags) < 0 {
            return false;
        }
        let result = ShellExecuteW(
            null_mut(),
            windows_sys::w!("open"),
            target.as_ptr(),
            null(),
            null(),
            SW_SHOWNORMAL,
        );
        CoUninitialize();
        result as isize > 32
    }
}

fn favorites_path(app: &str) -> std::io::Result<PathBuf> {
    let root = dirs::data_local_dir()
        .ok_or_else(|| std::io::Error::other("Local application data unavailable"))?;
    Ok(root.join(app).join("favorites.json"))
}

fn load_favorites() -> std::io::Result<Vec<String>> {
    // Read the previous application's list until MoMoMedia saves its own copy.
    let current = favorites_path("MoMoMedia")?;
    let bytes = match fs::read(current) {
        Err(err) if err.kind() == std::io::ErrorKind::NotFound => {
            fs::read(favorites_path("PulseMedia")?)
        }
        result => result,
    };
    match bytes {
        Ok(bytes) => Ok(serde_json::from_slice(&bytes)?),
        Err(err) if err.kind() == std::io::ErrorKind::NotFound => Ok(Vec::new()),
        Err(err) => Err(err),
    }
}

fn save_favorites(ids: &[String]) -> std::io::Result<()> {
    let path = favorites_path("MoMoMedia")?;
    fs::create_dir_all(path.parent().unwrap())?;
    let temp = path.with_extension(format!("{}.tmp", std::process::id()));
    fs::write(&temp, serde_json::to_vec(ids)?)?;
    fs::rename(temp, path)
}

fn handle_request(
    mut request: tiny_http::Request,
    picked_paths: &Arc<Mutex<HashSet<PathBuf>>>,
    port: u16,
) {
    let raw_url = request.url().to_string();
    let (path_only, query) = raw_url.split_once('?').unwrap_or((&raw_url, ""));

    if matches!(path_only, "/api/search" | "/api/favorites" | "/api/quran/explain") {
        let origin = format!("http://127.0.0.1:{port}");
        let same_origin = request
            .headers()
            .iter()
            .any(|header| header.field.equiv("Origin") && header.value.as_str() == origin);
        let status = if request.method() != &Method::Post {
            405
        } else if !same_origin {
            403
        } else if path_only == "/api/quran/explain" {
            let explicit = request.headers().iter().any(|header| {
                header.field.equiv("X-MoMoMedia-Action") && header.value.as_str() == "explain"
            });
            if !explicit {
                403
            } else {
                match quran::explain(query) {
                    Ok(data) => {
                        respond_bytes(request, &data, "application/json; charset=utf-8");
                        return;
                    }
                    Err(status) => status,
                }
            }
        } else if path_only == "/api/favorites" {
            // A null body requests the current list. Only accept arrays of string IDs for writes.
            let input = request.as_reader().take(4 * 1024 * 1024 + 1);
            match serde_json::from_reader::<_, Option<Vec<String>>>(input) {
                Ok(None) => match load_favorites() {
                    Ok(ids) => {
                        let data = serde_json::to_vec(&ids).unwrap();
                        respond_bytes(request, &data, "application/json");
                        return;
                    }
                    Err(_) => 500,
                },
                Ok(Some(ids)) if save_favorites(&ids).is_ok() => 204,
                Ok(Some(_)) => 500,
                Err(_) => 400,
            }
        } else if let Some(url) = search_url(query) {
            if open_search(&url) {
                204
            } else {
                500
            }
        } else {
            400
        };
        let _ = request.respond(Response::empty(StatusCode(status)));
        return;
    }

    if request.method() != &Method::Get && request.method() != &Method::Head {
        let _ = request.respond(Response::empty(StatusCode(405)));
        return;
    }

    match path_only {
        "/api/quran/surahs" | "/api/quran/reciters" | "/api/quran/surah" | "/api/quran/stream"
        | "/api/quran/timings" | "/api/quran/words" | "/api/quran/tafsir" => {
            quran::handle(request, path_only, query);
        }
        "/" | "/index.html" => {
            respond_bytes(request, INDEX_HTML, "text/html; charset=utf-8");
        }
        "/styles.css" => {
            respond_bytes(request, STYLES_CSS, "text/css; charset=utf-8");
        }
        "/app.js" => {
            respond_bytes(request, APP_JS, "application/javascript; charset=utf-8");
        }
        "/favicon.ico" => {
            respond_bytes(request, MO_ICO, "image/x-icon");
        }
        "/api/media" => {
            let stream = LibraryStream {
                items: scan_pc_media(pc_media_roots()),
                line: std::io::Cursor::new(Vec::new()),
            };
            let mut response = Response::new(StatusCode(200), vec![], stream, None, None);
            response.add_header(Header::from_bytes("Content-Type", "application/x-ndjson").unwrap());
            response.add_header(Header::from_bytes("Cache-Control", "no-store").unwrap());
            let _ = request.respond(response);
        }
        "/api/pick-files" => {
            let files = rfd::FileDialog::new()
                .set_title("Import Songs or Videos")
                .add_filter(
                    "Media Files",
                    &[
                        "mp3", "wav", "flac", "ogg", "m4a", "aac", "wma", "mp4", "webm", "mkv",
                        "mov", "m3u8",
                    ],
                )
                .pick_files()
                .unwrap_or_default();

            let mut items = Vec::new();
            if let Ok(mut guard) = picked_paths.lock() {
                for f in files {
                    if let Ok(canon) = fs::canonicalize(&f) {
                        guard.insert(canon.clone());
                        if let Some(item) = build_media_item(&canon, "PC Import") {
                            items.push(item);
                        }
                    }
                }
            }
            let json = serde_json::to_string(&items).unwrap_or_else(|_| "[]".to_string());
            respond_bytes(request, json.as_bytes(), "application/json; charset=utf-8");
        }
        "/api/youtube-info" => {
            let yt_url = query_param(query, "url")
                .map(|s| percent_decode(&s))
                .unwrap_or_default();
            let json = fetch_youtube_oembed(&yt_url);
            respond_bytes(request, json.as_bytes(), "application/json; charset=utf-8");
        }
        "/api/local" | "/api/cover" => {
            let Some(encoded) = query_param(query, "path") else {
                let _ = request.respond(Response::empty(StatusCode(400)));
                return;
            };
            let decoded = percent_decode(&encoded);
            let Some(safe_file) = validate_media_path(&decoded, picked_paths) else {
                let _ = request.respond(Response::empty(StatusCode(403)));
                return;
            };
            if path_only == "/api/cover" {
                serve_cover(request, &safe_file);
            } else {
                serve_file_with_ranges(request, &safe_file);
            }
        }
        _ => {
            let _ = request.respond(Response::empty(StatusCode(404)));
        }
    }
}

fn respond_bytes(request: tiny_http::Request, data: &[u8], content_type: &str) {
    let mut resp = Response::from_data(data.to_vec());
    if let Ok(h) = Header::from_bytes(&b"Content-Type"[..], content_type.as_bytes()) {
        resp.add_header(h);
    }
    if let Ok(h) = Header::from_bytes(&b"Cache-Control"[..], &b"no-cache"[..]) {
        resp.add_header(h);
    }
    let _ = request.respond(resp);
}

fn serve_file_with_ranges(request: tiny_http::Request, path: &Path) {
    let Ok(mut file) = File::open(path) else {
        let _ = request.respond(Response::empty(StatusCode(404)));
        return;
    };
    let size = file.metadata().map(|m| m.len()).unwrap_or(0);
    let mime = guess_mime(path);

    let range = request.headers().iter().find(|h| h.field.equiv("Range"));
    let (status, len, content_range) = if let Some(header) = range {
        let Some((start, end)) = parse_byte_range(header.value.as_str(), size) else {
            let mut resp = Response::empty(StatusCode(416));
            let value = format!("bytes */{size}");
            if let Ok(h) = Header::from_bytes(&b"Content-Range"[..], value.as_bytes()) {
                resp.add_header(h);
            }
            let _ = request.respond(resp);
            return;
        };
        if file.seek(SeekFrom::Start(start)).is_err() {
            let _ = request.respond(Response::empty(StatusCode(500)));
            return;
        }
        (206, end - start + 1, Some(format!("bytes {start}-{end}/{size}")))
    } else {
        (200, size, None)
    };

    // Stream only the selected bytes without allocating a range-sized buffer.
    let mut resp = Response::new(
        StatusCode(status),
        Vec::new(),
        file.take(len),
        usize::try_from(len).ok(),
        None,
    )
    .with_chunked_threshold(usize::MAX);
    if let Some(value) = content_range {
        if let Ok(h) = Header::from_bytes(&b"Content-Range"[..], value.as_bytes()) {
            resp.add_header(h);
        }
    }
    if let Ok(h) = Header::from_bytes(&b"Content-Type"[..], mime.as_bytes()) {
        resp.add_header(h);
    }
    if let Ok(h) = Header::from_bytes(&b"Accept-Ranges"[..], &b"bytes"[..]) {
        resp.add_header(h);
    }
    let _ = request.respond(resp);
}

fn parse_byte_range(header: &str, size: u64) -> Option<(u64, u64)> {
    if size == 0 {
        return None;
    }
    let spec = header.strip_prefix("bytes=")?.split(',').next()?.trim();
    let (start_s, end_s) = spec.split_once('-')?;
    if start_s.is_empty() {
        let suffix: u64 = end_s.parse().ok()?;
        return (suffix > 0).then_some((size.saturating_sub(suffix), size - 1));
    }
    let start: u64 = start_s.parse().ok()?;
    let end: u64 = if end_s.is_empty() {
        size - 1
    } else {
        end_s.parse::<u64>().ok()?.min(size - 1)
    };
    if start >= size || start > end {
        None
    } else {
        Some((start, end))
    }
}

fn pc_media_roots() -> Vec<(&'static str, PathBuf)> {
    let mut roots = Vec::new();
    if let Some(p) = dirs::desktop_dir() {
        if p.is_dir() {
            roots.push(("Desktop", p));
        }
    }
    if let Some(p) = dirs::audio_dir() {
        if p.is_dir() {
            roots.push(("Music", p));
        }
    }
    if let Some(p) = dirs::video_dir() {
        if p.is_dir() {
            roots.push(("Videos", p));
        }
    }
    if let Some(p) = dirs::download_dir() {
        if p.is_dir() {
            roots.push(("Downloads", p));
        }
    }
    roots
}

fn validate_media_path(raw: &str, picked: &Arc<Mutex<HashSet<PathBuf>>>) -> Option<PathBuf> {
    let canon = fs::canonicalize(Path::new(raw)).ok()?;
    if !canon.is_file() || !is_supported_media(&canon) {
        return None;
    }
    if let Ok(guard) = picked.lock() {
        if guard.contains(&canon) {
            return Some(canon);
        }
    }
    for (_, root) in pc_media_roots() {
        if let Ok(c_root) = fs::canonicalize(root) {
            if canon.starts_with(c_root) {
                return Some(canon);
            }
        }
    }
    None
}

fn serve_cover(request: tiny_http::Request, path: &Path) {
    if let Ok(file) = lofty::read_from_path(path) {
        if let Some(pic) = file.primary_tag().or_else(|| file.first_tag())
            .and_then(|tag| tag.pictures().first())
        {
            let mime = match pic.mime_type().map(|m| m.as_str()) {
                Some("image/png") => "image/png",
                Some("image/webp") => "image/webp",
                Some("image/gif") => "image/gif",
                _ => "image/jpeg",
            };
            let mut response = Response::from_data(pic.data().to_vec());
            response.add_header(Header::from_bytes("Content-Type", mime).unwrap());
            let _ = request.respond(response);
            return;
        }
    }
    let _ = request.respond(Response::empty(StatusCode(404)));
}

// Emit one JSON record at a time. Dropping the response also stops the scan.
struct LibraryStream<I> {
    items: I,
    line: std::io::Cursor<Vec<u8>>,
}

impl<I: Iterator<Item = MediaItem>> Read for LibraryStream<I> {
    fn read(&mut self, buf: &mut [u8]) -> std::io::Result<usize> {
        if self.line.position() == self.line.get_ref().len() as u64 {
            let Some(item) = self.items.next() else { return Ok(0) };
            let mut line = serde_json::to_vec(&item)?;
            line.push(b'\n');
            self.line = std::io::Cursor::new(line);
        }
        self.line.read(buf)
    }
}

fn scan_pc_media(roots: Vec<(&'static str, PathBuf)>) -> impl Iterator<Item = MediaItem> {
    let mut seen = HashSet::new();
    roots.into_iter()
        .flat_map(|(label, root)| {
            WalkDir::new(root)
                .follow_links(false)
                .into_iter()
                .filter_entry(|e| {
                    let name = e.file_name().to_string_lossy();
                    !name.starts_with('.') && !matches!(name.as_ref(), "node_modules" | "target" | "AppData")
                })
                .flatten()
                .map(move |entry| (label, entry))
        })
        .filter_map(move |(label, entry)| {
            if !entry.file_type().is_file() || !is_supported_media(entry.path()) {
                return None;
            }
            let canon = fs::canonicalize(entry.path()).ok()?;
            if !seen.insert(canon.clone()) {
                return None;
            }
            build_media_item(&canon, label)
        })
}

fn build_media_item(path: &Path, source_label: &str) -> Option<MediaItem> {
    let ext = path
        .extension()
        .and_then(|e| e.to_str())?
        .to_ascii_lowercase();
    let is_audio = matches!(
        ext.as_str(),
        "wav" | "mp3" | "ogg" | "flac" | "m4a" | "aac" | "wma"
    );
    let kind = if is_audio { "audio" } else { "video" };
    let stream_type = if ext == "m3u8" { "hls" } else { "single" };

    let mut title = path
        .file_stem()
        .and_then(|s| s.to_str())
        .unwrap_or("Untitled")
        .replace(['-', '_'], " ");
    let mut artist = format!("{source_label} • {}", ext.to_ascii_uppercase());
    let mut duration = String::new();
    let mut cover = None;

    if is_audio {
        if let Ok(tagged) = lofty::read_from_path(path) {
            let secs = tagged.properties().duration().as_secs();
            if secs > 0 {
                duration = format!("{}:{:02}", secs / 60, secs % 60);
            }
            if let Some(tag) = tagged.primary_tag().or_else(|| tagged.first_tag()) {
                if let Some(t) = tag.title() {
                    if !t.trim().is_empty() {
                        title = t.to_string();
                    }
                }
                if let Some(a) = tag.artist() {
                    if !a.trim().is_empty() {
                        artist = format!("{} • {source_label}", a.trim());
                    }
                }
                if !tag.pictures().is_empty() {
                    cover = Some(format!("/api/cover?path={}", percent_encode(&path.to_string_lossy())));
                }
            }
        }
    }

    let url = format!("/api/local?path={}", percent_encode(&path.to_string_lossy()));
    Some(MediaItem {
        id: format!("pc-{url}"),
        title,
        artist,
        kind: kind.to_string(),
        stream_type: stream_type.to_string(),
        src: url,
        duration,
        badge: format!("{} {}", ext.to_ascii_uppercase(), if is_audio { "Audio" } else { "Video" }),
        source_label: source_label.to_string(),
        cover,
    })
}

fn fetch_youtube_oembed(yt_url: &str) -> String {
    if yt_url.is_empty() {
        return "{}".to_string();
    }
    let oembed = format!(
        "https://www.youtube.com/oembed?url={}&format=json",
        percent_encode(yt_url)
    );
    if let Ok(out) = Command::new("curl.exe")
        .args(["-sL", "--max-time", "5", &oembed])
        .output()
    {
        if out.status.success() && !out.stdout.is_empty() {
            if let Ok(s) = String::from_utf8(out.stdout) {
                if s.trim_start().starts_with('{') {
                    return s;
                }
            }
        }
    }
    "{}".to_string()
}

fn is_supported_media(path: &Path) -> bool {
    matches!(
        path.extension()
            .and_then(|e| e.to_str())
            .map(|s| s.to_ascii_lowercase())
            .as_deref(),
        Some(
            "wav"
                | "mp3"
                | "ogg"
                | "flac"
                | "m4a"
                | "aac"
                | "wma"
                | "mp4"
                | "webm"
                | "mkv"
                | "mov"
                | "m3u8"
        )
    )
}

fn guess_mime(path: &Path) -> &'static str {
    match path
        .extension()
        .and_then(|e| e.to_str())
        .map(|s| s.to_ascii_lowercase())
        .as_deref()
    {
        Some("mp4") => "video/mp4",
        Some("webm") => "video/webm",
        Some("mkv") => "video/x-matroska",
        Some("mov") => "video/quicktime",
        Some("m3u8") => "application/vnd.apple.mpegurl",
        Some("wav") => "audio/wav",
        Some("mp3") => "audio/mpeg",
        Some("ogg") => "audio/ogg",
        Some("flac") => "audio/flac",
        Some("m4a") => "audio/mp4",
        Some("aac") => "audio/aac",
        Some("wma") => "audio/x-ms-wma",
        _ => "application/octet-stream",
    }
}

fn query_param(query: &str, key: &str) -> Option<String> {
    for pair in query.split('&') {
        if let Some((k, v)) = pair.split_once('=') {
            if k == key {
                return Some(v.to_string());
            }
        }
    }
    None
}

fn percent_encode(input: &str) -> String {
    let mut out = String::with_capacity(input.len());
    for b in input.bytes() {
        if b.is_ascii_alphanumeric() || matches!(b, b'-' | b'_' | b'.' | b'~') {
            out.push(b as char);
        } else {
            out.push_str(&format!("%{b:02X}"));
        }
    }
    out
}

fn percent_decode(input: &str) -> String {
    let bytes = input.as_bytes();
    let mut out = Vec::with_capacity(bytes.len());
    let mut i = 0;
    while i < bytes.len() {
        if bytes[i] == b'%' && i + 2 < bytes.len() {
            if let Ok(hex) = std::str::from_utf8(&bytes[i + 1..i + 3]) {
                if let Ok(v) = u8::from_str_radix(hex, 16) {
                    out.push(v);
                    i += 3;
                    continue;
                }
            }
        } else if bytes[i] == b'+' {
            out.push(b' ');
            i += 1;
            continue;
        }
        out.push(bytes[i]);
        i += 1;
    }
    String::from_utf8_lossy(&out).into_owned()
}

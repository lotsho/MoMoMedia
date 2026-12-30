use reqwest::header::HeaderValue;
use windows_sys::Win32::Security::Credentials::{CRED_TYPE_GENERIC, CredFree, CredReadW};

fn credential(target: &str) -> Option<String> {
    let name: Vec<u16> = target.encode_utf16().chain([0]).collect();
    let mut ptr = std::ptr::null_mut();
    // name is NUL-terminated. Windows owns the returned allocation until CredFree.
    if unsafe { CredReadW(name.as_ptr(), CRED_TYPE_GENERIC, 0, &mut ptr) } == 0 || ptr.is_null() {
        return None;
    }
    let cred = unsafe { &*ptr };
    let len = cred.CredentialBlobSize as usize;
    let value = if cred.CredentialBlob.is_null() || len == 0 || len % 2 != 0 {
        None
    } else {
        // cmdkey and Windows Credential Manager store passwords as UTF-16LE.
        // Read bytes rather than relying on alignment or a trailing NUL.
        let bytes = unsafe { std::slice::from_raw_parts(cred.CredentialBlob, len) };
        let units = bytes
            .chunks_exact(2)
            .map(|p| u16::from_le_bytes([p[0], p[1]]));
        char::decode_utf16(units)
            .collect::<Result<String, _>>()
            .ok()
    };
    unsafe { CredFree(ptr.cast()) };
    value
}

fn sensitive(value: String) -> Option<HeaderValue> {
    let key = value.trim_end_matches('\0').trim();
    if key.is_empty() || !key.is_ascii() {
        return None;
    }
    let mut header = HeaderValue::from_bytes(key.as_bytes()).ok()?;
    header.set_sensitive(true);
    Some(header)
}

pub fn ummah() -> Option<HeaderValue> {
    credential("MoMoMedia.Ummah")
        .or_else(|| std::env::var("UMMAH_API_KEY").ok())
        .and_then(sensitive)
}

pub fn gemini() -> Option<HeaderValue> {
    #[cfg(feature = "private-gemini")]
    {
        let key = include_str!(env!(
            "MOMO_GEMINI_FILE",
            "Use build.cmd -Private to supply the key"
        ));
        sensitive(key.to_owned())
    }
    #[cfg(not(feature = "private-gemini"))]
    {
        None
    }
}

use super::*;

#[test]
fn ranges_cover_large_files_without_truncating_offsets() {
    let size = 8_u64 << 30;
    assert_eq!(parse_byte_range("bytes=0-", size), Some((0, size - 1)));
    assert_eq!(parse_byte_range("bytes=10-19", size), Some((10, 19)));
    assert_eq!(parse_byte_range("bytes=-32", size), Some((size - 32, size - 1)));
    assert_eq!(parse_byte_range("bytes=4-99", 5), Some((4, 4)));
    assert_eq!(parse_byte_range("bytes=-99", 5), Some((0, 4)));
}

#[test]
fn unsatisfiable_ranges_do_not_overflow() {
    for range in ["bytes=-0", "bytes=4-3", "bytes=5-", "bytes=18446744073709551615-"] {
        assert_eq!(parse_byte_range(range, 5), None);
    }
    assert_eq!(parse_byte_range("bytes=0-", 0), None);
}

#[test]
fn searches_use_fixed_destinations_and_encode_the_term() {
    assert_eq!(
        search_url("provider=google&q=rock+%26+roll").as_deref(),
        Some("https://www.google.com/search?q=rock%20%26%20roll")
    );
    assert_eq!(
        search_url("provider=youtube&q=C%2B%2B").as_deref(),
        Some("https://www.youtube.com/results?search_query=C%2B%2B")
    );
    assert!(search_url("provider=other&q=music").is_none());
    assert!(search_url("provider=google&q=+").is_none());
}

#[test]
fn local_favorite_ids_match_across_imports_and_scans() {
    let path = Path::new("موسيقى & video.mp4");
    let imported = build_media_item(path, "PC Import").unwrap();
    let scanned = build_media_item(path, "Videos").unwrap();
    assert_eq!(imported.id, scanned.id);
    assert_eq!(percent_decode(scanned.src.split_once("path=").unwrap().1), path.to_str().unwrap());
}

#[test]
fn scan_streams_deep_libraries_once_even_with_overlapping_roots() -> std::io::Result<()> {
    let root = std::env::temp_dir().join(format!("PulseMedia-scan-{}", std::process::id()));
    fs::create_dir(&root)?;
    let nested = root.join("one/two/three/four");
    fs::create_dir_all(&nested)?;
    for i in 0..301 {
        fs::write(nested.join(format!("{i}.mp4")), [])?;
    }
    let items = scan_pc_media(vec![("Videos", root.clone()), ("Desktop", nested.clone())]);
    let mut stream = LibraryStream { items, line: std::io::Cursor::new(Vec::new()) };
    let mut output = String::new();
    stream.read_to_string(&mut output)?;
    drop(stream);
    for i in 0..301 {
        fs::remove_file(nested.join(format!("{i}.mp4")))?;
    }
    for dir in nested.ancestors().take_while(|dir| dir.starts_with(&root)) {
        fs::remove_dir(dir)?;
    }
    let records: Vec<serde_json::Value> = output.lines()
        .map(serde_json::from_str)
        .collect::<Result<_, _>>()?;
    assert_eq!(records.len(), 301);
    assert!(records.iter().all(|item| item["kind"] == "video"));
    Ok(())
}

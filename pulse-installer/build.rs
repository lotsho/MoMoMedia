use std::env;
use std::fs::{self, File};
use std::io::Write;
use std::path::PathBuf;

fn main() {
    println!("cargo:rerun-if-changed=../assets/mo-icon.ico");
    println!("cargo:rerun-if-env-changed=PULSE_MEDIA_EXE");
    let exe_src = env::var_os("PULSE_MEDIA_EXE")
        .map(PathBuf::from)
        .unwrap_or_else(|| PathBuf::from("../target/release/PulseMedia.exe"));
    println!("cargo:rerun-if-changed={}", exe_src.display());

    const BUILD_HINT: &str = "Run `cargo build --release -p pulse-media` first \
        or set PULSE_MEDIA_EXE to the player executable.";
    let data = fs::read(&exe_src)
        .unwrap_or_else(|err| panic!("Cannot read {}: {err}. {BUILD_HINT}", exe_src.display()));
    assert!(
        !data.is_empty(),
        "{} is empty. {BUILD_HINT}",
        exe_src.display()
    );

    if env::var_os("CARGO_CFG_WINDOWS").is_some() {
        let mut res = winresource::WindowsResource::new();
        res.set_icon("../assets/mo-icon.ico");
        res.set("ProductName", "PulseMedia Setup");
        res.set("FileDescription", "PulseMedia Windows Installer");
        res.compile().expect("Failed to compile installer icon resource");
    }

    let out_dir = PathBuf::from(env::var("OUT_DIR").expect("OUT_DIR not set"));
    let gz_path = out_dir.join("PulseMedia.exe.gz");
    let out_file = File::create(&gz_path).expect("Failed to create PulseMedia.exe.gz");
    let mut encoder = flate2::write::GzEncoder::new(out_file, flate2::Compression::best());
    encoder.write_all(&data).expect("Failed to compress PulseMedia.exe");
    encoder.finish().expect("Failed to finish gzip stream");
}

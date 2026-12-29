use std::env;
use std::fs::{self, File};
use std::io::{Read, Write};
use std::path::PathBuf;

fn main() {
    println!("cargo:rerun-if-changed=../assets/mo-icon.ico");
    println!("cargo:rerun-if-changed=../target/release/PulseMedia.exe");

    if env::var_os("CARGO_CFG_WINDOWS").is_some() {
        let mut res = winresource::WindowsResource::new();
        res.set_icon("../assets/mo-icon.ico");
        res.set("ProductName", "PulseMedia Setup");
        res.set("FileDescription", "PulseMedia Windows Installer");
        res.compile().expect("Failed to compile installer icon resource");
    }

    let out_dir = PathBuf::from(env::var("OUT_DIR").expect("OUT_DIR not set"));
    let gz_path = out_dir.join("PulseMedia.exe.gz");
    let exe_src = PathBuf::from("../target/release/PulseMedia.exe");

    if exe_src.is_file() {
        let mut data = Vec::new();
        File::open(&exe_src)
            .expect("Failed to open PulseMedia.exe")
            .read_to_end(&mut data)
            .expect("Failed to read PulseMedia.exe");

        let out_file = File::create(&gz_path).expect("Failed to create PulseMedia.exe.gz");
        let mut encoder = flate2::write::GzEncoder::new(out_file, flate2::Compression::best());
        encoder.write_all(&data).expect("Failed to compress PulseMedia.exe");
        encoder.finish().expect("Failed to finish gzip stream");
    } else {
        fs::write(&gz_path, []).expect("Failed to write placeholder");
    }
}

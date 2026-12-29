fn main() {
    println!("cargo:rerun-if-changed=../assets/mo-icon.ico");

    if std::env::var_os("CARGO_CFG_WINDOWS").is_some() {
        let mut res = winresource::WindowsResource::new();
        res.set_icon("../assets/mo-icon.ico");
        res.set("ProductName", "PulseMedia");
        res.set("FileDescription", "PulseMedia — Audio & Multi-Quality Video Player");
        res.compile().expect("Failed to compile Windows icon resource");
    }
}

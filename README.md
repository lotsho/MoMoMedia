# PulseMedia

PulseMedia is a Windows desktop audio and video player. It uses Rust and a
WebView2 interface for local files, web streams, and YouTube embeds.

## Running the player

Use the Rust MSVC toolchain with Rust 2024 support, Visual Studio C++ Build
Tools, the Windows SDK, and the WebView2 Runtime. From the repository root,
run `cargo run --locked -p pulse-media`.

The player scans Desktop, Music, Videos, and Downloads recursively. It skips
hidden dot directories, AppData, node_modules, and target. Favorites are saved
in `%LOCALAPPDATA%\PulseMedia\favorites.json`. Manually imported files and
links need to be added again after restarting for their stars to appear.

## Building the Windows installer

Run these commands from the repository root in order. Wait for the player build
to succeed before starting the installer build.

```powershell
cargo build --locked --release -p pulse-media
cargo build --locked --release -p pulse-installer
```

By default, setup embeds `target/release/PulseMedia.exe` and writes
`target/release/PulseMedia-Setup.exe`. If the player was built elsewhere,
set `PULSE_MEDIA_EXE` to its absolute path before building the installer.

A plain `cargo build` builds only the player. Avoid using `--workspace` for
packaging because Cargo may build the two packages concurrently.

## Regression tests

Run the following from the repository root on Windows.

```powershell
cargo test --locked -p pulse-media
powershell.exe -NoProfile -NonInteractive -ExecutionPolicy RemoteSigned -File .\pulse-installer\tests\uninstall.ps1
```

The Rust tests cover byte ranges, search URLs, stable local IDs, and recursive
scanning. The PowerShell tests use temporary files and shortcuts to exercise
uninstall cleanup without uninstalling PulseMedia.

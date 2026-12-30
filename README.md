# MoMoMedia

MoMoMedia is a Windows desktop audio and video player. It uses Rust and a
WebView2 interface for local files, web streams, and YouTube embeds.

## Running the player

Use the Rust MSVC toolchain with Rust 2024 support, Visual Studio C++ Build
Tools, the Windows SDK, and the WebView2 Runtime. From the repository root,
run `cargo run --locked -p momo-media`.

The player scans Desktop, Music, Videos, and Downloads recursively. It skips
hidden dot directories, AppData, node_modules, and target. Favorites are saved
in `%LOCALAPPDATA%\MoMoMedia\favorites.json`. Manually imported files and
links need to be added again after restarting for their stars to appear.

MoMoMedia installs separately from PulseMedia. If MoMoMedia has no favorites
file yet, it reads your PulseMedia favorites. Changes are saved only to
MoMoMedia's own file.

## Quran reader and recitations

Open **Quran** to load the 114 Surahs from [UmmahAPI](https://ummahapi.com/api/docs).
Search by Arabic or English name or number. Click a Surah in the sidebar to
play it with the selected reciter. The reader arrows let you browse without
starting audio. In the Quran view, **استمع**, the main Play button, and Space
play or pause the displayed Surah with the selected reciter. Recitations use a separate
queue, so automatic playback stays in the Quran.

[MP3Quran](https://docs.mp3quran.net/) provides continuous recordings and
timestamps from the same performance. The menu lists complete Hafs recitations
with Ayah timings. Click an Ayah to seek within the full recording.
**مزامنة الآيات والكلمات** follows the audio and highlights individual words
where timing positions match the text. Switching highlighting off keeps the
recording playing. Older UmmahAPI recitation favorites use a different ID
scheme and must be starred again.

Internet access is required. An API key is optional. To use a personal key,
set the Windows environment variable `UMMAH_API_KEY` before starting the
player, or add `UMMAH_API_KEY=your_key` to an untracked `.env` in the project
root when running from source. Restart the app after changing the key.
The Rust client sends the key only to UmmahAPI.

## Building the Windows installer

Run these commands from the repository root in order. Wait for the player build
to succeed before starting the installer build.

```powershell
cargo build --locked --release -p momo-media
cargo build --locked --release -p momo-installer
```

By default, setup embeds `target/release/MoMoMedia.exe` and writes
`target/release/MoMoMedia-Setup.exe`. If the player was built elsewhere,
set `MOMO_MEDIA_EXE` to its absolute path before building the installer.

A plain `cargo build` builds only the player. Avoid using `--workspace` for
packaging because Cargo may build the two packages concurrently.

## Regression tests

Run the following from the repository root on Windows.

```powershell
cargo test --locked -p momo-media
powershell.exe -NoProfile -NonInteractive -ExecutionPolicy RemoteSigned -File .\momo-installer\tests\uninstall.ps1
```

The Rust tests cover byte ranges, search URLs, stable local IDs, and recursive
scanning. The PowerShell tests use temporary files and shortcuts to exercise
uninstall cleanup without uninstalling MoMoMedia.

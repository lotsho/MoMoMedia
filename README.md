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

Click an Ayah number or **تفسير الآية · شرح Gemini** next to **استمع**. Select the Ayah and
source in the dialog. UmmahAPI supplies Al-Muyassar and Ibn Kathir in Arabic,
and Ibn Kathir and Ma'arif al-Quran in English. Reading tafsir does not
interrupt playback. Internet access is required. Reading and playback work
without personal keys.

Click **بسّط التفسير باستخدام Gemini** below the source selector to request
a short Arabic explanation. Only clicking this button sends the verse, reference,
source and commentary to Google. Review the original text below it for accuracy.
Google [routes Gemini 3.5 Flash to 3.6 Flash](https://aistudio.google.com/docs/models/gemini-3.5-flash).
The [free tier](https://aistudio.google.com/docs/pricing#gemini-3.6-flash)
has quotas and Google may use requests to improve its products. A paid
project can incur charges. MoMoMedia does not switch projects or retry
automatically when the quota runs out.

## API keys and release builds

**Double-click `build.cmd`** in the repository root. It asks about Gemini for
AI explanations, builds the player and installer, and keeps the window open.
Press `N` to build without entering any keys. Quran text and tafsir use
[UmmahAPI's public URLs](https://ummahapi.com/api/docs). Audio and timings
use [MP3Quran V4](https://docs.mp3quran.net/conventions). Neither service requires a key.

To also configure the optional UmmahAPI key for higher request limits,
run this from Command Prompt or PowerShell.

```powershell
.\build.cmd -ConfigureKeys
```

1. Press `Y` for each key to add or replace. Press `N` to skip or keep a saved key.
2. Enter the key only at the Windows password prompt. [cmdkey](https://learn.microsoft.com/en-us/windows-server/administration/windows-commands/cmdkey)
   stores it as a generic credential. Keep the key out of command arguments,
   source files, build logs and chat.
3. On subsequent builds, run `.\build.cmd -BuildOnly`. Use `.\build.cmd -KeysOnly` to
   change keys without rebuilding. Keys survive rebuilds and installs.

| Service | Windows credential address | Username | When needed |
| --- | --- | --- | --- |
| Gemini | `MoMoMedia.Gemini` | `Gemini` | Optional AI explanations only |
| UmmahAPI | `MoMoMedia.Ummah` | `Ummah` | Optional for Quran text and tafsir |
| MP3Quran | None | — | No key for recitations or timings |

**Installed copies** can use Control Panel → Credential Manager → Windows
Credentials → Add a generic credential. Use the address and username above
and put the key in the password field. Edit or remove entries here, including
after uninstall. If a key was exposed, revoke it with the provider first,
then save a fresh one. For Gemini use [Google AI Studio](https://aistudio.google.com/apikey).
Use a project on the free tier without billing to avoid charges.

Rust reads each credential at request time and sends it only to its provider.
For compatibility, UmmahAPI falls back to `UMMAH_API_KEY` from the environment
or a local `.env` when its credential is absent. Remove old copies when
migrating and restart the app. Gemini uses Credential Manager exclusively.

**GitHub and public releases** use `.\build.cmd -BuildOnly` without API
secrets. The prompts configure the builder's Windows account. Neither Cargo
nor the installer needs the keys. Each user supplies their own credentials.
Programs running under the same Windows account may access its credentials.
To share one developer key across installations, keep it on an authenticated,
rate-limited backend. Injecting a GitHub Actions secret into a desktop binary
would expose it to anyone with the binary.

## Building the Windows installer

Run `.\build.cmd -BuildOnly` to produce both executables in `target\release`.
For a manual build, run these commands in order. Wait for the player build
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

# MoMoMedia

MoMoMedia is an audio and video player for Windows and Android. The Windows
app uses Rust and WebView2. The Android app uses native Java and MediaPlayer.

## Android APK

On Windows, double-click `build-android.cmd` or use the commands below.
The build uses JDK 17 or 21, Android SDK Platform 35 and Build Tools 34.0.0.
Set `JAVA_HOME` and `ANDROID_HOME` if the tools are outside their usual
locations. The Gradle wrapper downloads dependencies on the first build.
Add `-Offline` if the Gradle distribution and dependencies are already cached.

| Command | Debug-signed APK | Gemini |
| --- | --- | --- |
| `.\build-android.cmd` | `dist\MoMoMedia.apk` | No key |
| `.\build-android.cmd -Private` | `target\android-private\MoMoMedia-private.apk` | Prompts for a key and embeds it |

Transfer the APK to an Android 8.0 or newer device and open it to install.
These are sideload builds. A Play Store release needs a dedicated signing key.
The personal edition uses a separate application ID. Keep its APK and build
intermediates private because the Gemini key is extractable.

- **القرآن الكريم** opens the reader. Choose a Surah to play, tap a verse to
  seek, or tap its number for tafsir. **مزامنة** toggles timed highlights.
- **Media** opens the system file picker through **+ Files**. Add direct
  HTTPS audio and video with **+ URL**. Star tracks to find them in **Saved**.
  Removing a track from the list leaves the original file alone.
- Playback pauses when the app leaves the foreground. The Android version
  uses the device's media codecs and does not include desktop YouTube embeds,
  manual quality switching or automatic folder scanning.

To build without the Windows helper, run `./gradlew assembleStandardDebug`
inside `android/`. Find the APK under `android/build/outputs/apk/standard/debug/`.

## Running the Windows player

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

Double-click `build.cmd` and choose **Y** for a private build with Gemini
or **N** for a public build. You can also run these commands in the project folder.

| Command | Output folder | Gemini |
| --- | --- | --- |
| `.\build.cmd -Private` | `target\private\release` | Embeds the key in the player and installer |
| `.\build.cmd -BuildOnly` | `target\release` | No Gemini key, suitable for public distribution |

### Private build with Gemini

1. Obtain a fresh key in [Google AI Studio](https://aistudio.google.com/apikey).
   Revoke any key previously shared in chat or source control. Choose a free-tier
   project without billing to avoid charges.
2. Run `.\build.cmd -Private`. Paste only the raw key at the masked prompt and
   press Enter. Keep the key out of command arguments, source files and logs.
3. Open `target\private\release\MoMoMedia.exe` or install
   `target\private\release\MoMoMedia-Setup.exe`. A previously opened or
   installed player needs to be replaced with the private build.
4. In **القرآن الكريم**, choose **تفسير الآية · شرح Gemini**, select the Ayah
   and source, then click **بسّط التفسير باستخدام Gemini**.

**Anyone with a copy can extract the key.** Keep the entire `target\private`
folder, installer, installed player and uninstaller private. Setup copies itself
as the uninstaller. Never attach these files to a GitHub release or upload them
as CI artifacts. For public releases, publish only the two executables from
`target\release` produced by `-BuildOnly`.

The build helper writes the key to a temporary file during compilation and
deletes it on exit through a cleanup block. Rust includes the key only in the
private build. No Windows Credential Manager entry is used for Gemini.
To rotate the key, revoke it and run `-Private` again. The old `-KeysOnly`
option cannot update an embedded key. `-ConfigureKeys` opens the build choice.

### Quran services

Quran text and tafsir use [UmmahAPI's public URLs](https://ummahapi.com/api/docs).
Audio and timings use [MP3Quran V4](https://docs.mp3quran.net/conventions).
Neither service requires a key. Existing optional `MoMoMedia.Ummah` credentials,
`UMMAH_API_KEY` and local `.env` settings still work for UmmahAPI.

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

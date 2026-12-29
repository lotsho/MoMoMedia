#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

use flate2::read::GzDecoder;
use serde::Deserialize;
use std::env;
use std::fs;
use std::io::Read;
use std::path::{Path, PathBuf};
use std::process::Command;
use tao::event::{Event, WindowEvent};
use tao::event_loop::{ControlFlow, EventLoopBuilder};
use tao::window::WindowBuilder;
use wry::WebViewBuilder;

const UNINSTALL_SCRIPT: &str = include_str!("uninstall.ps1");
const APP_EXE_GZ: &[u8] = include_bytes!(concat!(env!("OUT_DIR"), "/PulseMedia.exe.gz"));
const MO_ICO: &[u8] = include_bytes!("../../assets/mo-icon.ico");

#[derive(Debug)]
enum UserEvent {
    Ipc(String),
}

#[derive(Deserialize)]
#[serde(tag = "action")]
enum WizardMsg {
    #[serde(rename = "browse")]
    Browse,
    #[serde(rename = "install")]
    Install {
        dir: String,
        desktop: bool,
        start_menu: bool,
        launch: bool,
    },
    #[serde(rename = "close")]
    Close,
}

fn main() {
    if env::args().any(|a| a.eq_ignore_ascii_case("--uninstall")) {
        run_uninstaller();
        return;
    }

    let default_dir = default_install_dir();
    let default_dir_json = serde_json::to_string(&default_dir.to_string_lossy().to_string())
        .unwrap_or_else(|_| "\"\"".to_string());

    let event_loop = EventLoopBuilder::<UserEvent>::with_user_event().build();
    let proxy = event_loop.create_proxy();

    let window = WindowBuilder::new()
        .with_title("PulseMedia Setup")
        .with_inner_size(tao::dpi::LogicalSize::new(560.0, 460.0))
        .with_resizable(false)
        .build(&event_loop)
        .expect("Failed to create installer window");

    enable_dark_titlebar(&window);

    let html = installer_html(&default_dir_json);
    let webview = WebViewBuilder::new()
        .with_html(html)
        .with_ipc_handler(move |req| {
            let _ = proxy.send_event(UserEvent::Ipc(req.body().to_string()));
        })
        .build(&window)
        .expect("Failed to create installer webview");

    event_loop.run(move |event, _, control_flow| {
        *control_flow = ControlFlow::Wait;
        match event {
            Event::WindowEvent {
                event: WindowEvent::CloseRequested,
                ..
            } => *control_flow = ControlFlow::Exit,
            Event::UserEvent(UserEvent::Ipc(raw)) => {
                if let Ok(msg) = serde_json::from_str::<WizardMsg>(&raw) {
                    match msg {
                        WizardMsg::Browse => {
                            if let Some(folder) = rfd::FileDialog::new()
                                .set_title("Choose PulseMedia Install Folder")
                                .pick_folder()
                            {
                                let chosen = folder.join("PulseMedia");
                                let js = format!(
                                    "document.getElementById('dirInput').value = {};",
                                    serde_json::to_string(&chosen.to_string_lossy().to_string())
                                        .unwrap_or_default()
                                );
                                let _ = webview.evaluate_script(&js);
                            }
                        }
                        WizardMsg::Install {
                            dir,
                            desktop,
                            start_menu,
                            launch,
                        } => {
                            match perform_install(Path::new(&dir), desktop, start_menu, launch) {
                                Ok(_) => {
                                    let _ = webview.evaluate_script("window.onInstallDone(true, '');");
                                }
                                Err(err) => {
                                    let js = format!(
                                        "window.onInstallDone(false, {});",
                                        serde_json::to_string(&err).unwrap_or_default()
                                    );
                                    let _ = webview.evaluate_script(&js);
                                }
                            }
                        }
                        WizardMsg::Close => *control_flow = ControlFlow::Exit,
                    }
                }
            }
            _ => {}
        }
    });
}

fn default_install_dir() -> PathBuf {
    dirs::data_local_dir()
        .unwrap_or_else(|| PathBuf::from("."))
        .join("Programs")
        .join("PulseMedia")
}

fn perform_install(
    install_dir: &Path,
    desktop: bool,
    start_menu: bool,
    launch: bool,
) -> Result<(), String> {
    // Verify the payload before stopping the player or changing an existing installation.
    let mut exe_bytes = Vec::new();
    GzDecoder::new(APP_EXE_GZ)
        .read_to_end(&mut exe_bytes)
        .map_err(|e| format!("Cannot unpack PulseMedia.exe: {e}"))?;
    if exe_bytes.is_empty() {
        return Err("The installer contains an empty PulseMedia.exe.".to_string());
    }

    // Register the same absolute location that the uninstaller will run from.
    let location = std::path::absolute(install_dir)
        .map_err(|e| format!("Invalid installation folder: {e}"))?;
    let install_dir = location.as_path();

    let _ = Command::new("taskkill.exe")
        .args(["/F", "/IM", "PulseMedia.exe"])
        .status();

    fs::create_dir_all(install_dir).map_err(|e| format!("Failed to create folder: {e}"))?;

    let exe_path = install_dir.join("PulseMedia.exe");
    fs::write(&exe_path, &exe_bytes).map_err(|e| format!("Failed to write PulseMedia.exe: {e}"))?;

    let icon_path = install_dir.join("mo-icon.ico");
    let _ = fs::write(&icon_path, MO_ICO);

    // Copy self as uninstaller
    let uninst_path = install_dir.join("PulseMedia-Uninstall.exe");
    let self_exe = env::current_exe().map_err(|e| format!("Cannot locate setup: {e}"))?;
    fs::copy(self_exe, &uninst_path)
        .map_err(|e| format!("Failed to install the uninstaller: {e}"))?;

    create_shortcuts(install_dir, &exe_path, &icon_path, &uninst_path, desktop, start_menu);
    register_uninstaller(install_dir, &exe_path, &uninst_path);

    if launch {
        let _ = Command::new(&exe_path).current_dir(install_dir).spawn();
    }
    Ok(())
}

fn create_shortcuts(
    install_dir: &Path,
    exe_path: &Path,
    icon_path: &Path,
    uninst_path: &Path,
    desktop: bool,
    start_menu: bool,
) {
    let install_s = install_dir.to_string_lossy().replace('\'', "''");
    let exe_s = exe_path.to_string_lossy().replace('\'', "''");
    let ico_s = icon_path.to_string_lossy().replace('\'', "''");
    let uninst_s = uninst_path.to_string_lossy().replace('\'', "''");

    let mut ps = String::from("$w = New-Object -ComObject WScript.Shell; ");
    if desktop {
        ps.push_str(&format!(
            "$d = [Environment]::GetFolderPath('Desktop'); \
             $s1 = $w.CreateShortcut((Join-Path $d 'PulseMedia.lnk')); \
             $s1.TargetPath = '{exe_s}'; $s1.WorkingDirectory = '{install_s}'; \
             $s1.IconLocation = '{ico_s},0'; \
             $s1.Description = 'PulseMedia Audio & Multi-Quality Video Player'; $s1.Save(); "
        ));
    }
    if start_menu {
        ps.push_str(&format!(
            "$sm = Join-Path ([Environment]::GetFolderPath('Programs')) 'PulseMedia'; \
             New-Item -ItemType Directory -Path $sm -Force | Out-Null; \
             $s2 = $w.CreateShortcut((Join-Path $sm 'PulseMedia.lnk')); \
             $s2.TargetPath = '{exe_s}'; $s2.WorkingDirectory = '{install_s}'; \
             $s2.IconLocation = '{ico_s},0'; $s2.Save(); \
             $s3 = $w.CreateShortcut((Join-Path $sm 'Uninstall PulseMedia.lnk')); \
             $s3.TargetPath = '{uninst_s}'; $s3.Arguments = '--uninstall'; \
             $s3.WorkingDirectory = '{install_s}'; $s3.IconLocation = '{ico_s},0'; $s3.Save(); "
        ));
    }

    let _ = Command::new("powershell.exe")
        .args(["-NoProfile", "-ExecutionPolicy", "Bypass", "-WindowStyle", "Hidden", "-Command", &ps])
        .status();
}

fn register_uninstaller(install_dir: &Path, exe_path: &Path, uninst_path: &Path) {
    let key = r"HKCU\Software\Microsoft\Windows\CurrentVersion\Uninstall\PulseMedia";
    let uninst_cmd = format!("\"{}\" --uninstall", uninst_path.display());
    let icon_val = format!("{},0", exe_path.display());
    let loc_val = install_dir.display().to_string();

    for (name, kind, val) in [
        ("DisplayName", "REG_SZ", "PulseMedia"),
        ("DisplayVersion", "REG_SZ", "1.0.0"),
        ("Publisher", "REG_SZ", "PulseMedia"),
        ("InstallLocation", "REG_SZ", &loc_val),
        ("DisplayIcon", "REG_SZ", &icon_val),
        ("UninstallString", "REG_SZ", &uninst_cmd),
        ("NoModify", "REG_DWORD", "1"),
        ("NoRepair", "REG_DWORD", "1"),
    ] {
        let _ = Command::new("reg.exe")
            .args(["add", key, "/v", name, "/t", kind, "/d", val, "/f"])
            .status();
    }
}

fn run_uninstaller() {
    let Ok(exe) = env::current_exe() else {
        info_box("Cannot locate the uninstaller.", "PulseMedia Uninstall");
        return;
    };
    if !confirm_box(
        "Close PulseMedia before continuing. Uninstall PulseMedia?",
        "PulseMedia Uninstall",
    ) {
        return;
    }
    let Some(windows) = env::var_os("SystemRoot") else {
        info_box("Cannot locate Windows PowerShell.", "PulseMedia Uninstall");
        return;
    };

    // Windows locks the running uninstaller. Let the helper wait for us to exit.
    // Keep paths out of the command text, even for custom installation folders.
    let powershell = PathBuf::from(windows).join(r"System32\WindowsPowerShell\v1.0\powershell.exe");
    let helper = Command::new(powershell)
        .current_dir(env::temp_dir())
        .env("PULSE_UNINSTALL_EXE", exe)
        .env("PULSE_UNINSTALL_PID", std::process::id().to_string())
        .args([
            "-NoProfile",
            "-NonInteractive",
            "-WindowStyle",
            "Hidden",
            "-Command",
        ])
        .arg(format!("{UNINSTALL_SCRIPT}\nInvoke-PulseUninstall"))
        .spawn();
    if helper.is_err() {
        info_box("Could not start uninstall cleanup.", "PulseMedia Uninstall");
    }
}

#[cfg(windows)]
fn confirm_box(text: &str, caption: &str) -> bool {
    use windows_sys::Win32::UI::WindowsAndMessaging::{MessageBoxW, IDYES, MB_ICONQUESTION, MB_YESNO};
    let t: Vec<u16> = text.encode_utf16().chain(std::iter::once(0)).collect();
    let c: Vec<u16> = caption.encode_utf16().chain(std::iter::once(0)).collect();
    unsafe { MessageBoxW(0 as _, t.as_ptr(), c.as_ptr(), MB_YESNO | MB_ICONQUESTION) == IDYES }
}

#[cfg(windows)]
fn info_box(text: &str, caption: &str) {
    use windows_sys::Win32::UI::WindowsAndMessaging::{MessageBoxW, MB_ICONINFORMATION, MB_OK};
    let t: Vec<u16> = text.encode_utf16().chain(std::iter::once(0)).collect();
    let c: Vec<u16> = caption.encode_utf16().chain(std::iter::once(0)).collect();
    unsafe { MessageBoxW(0 as _, t.as_ptr(), c.as_ptr(), MB_OK | MB_ICONINFORMATION); }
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

fn installer_html(default_dir_json: &str) -> String {
    format!(
        r##"<!DOCTYPE html>
<html>
<head>
<meta charset="UTF-8" />
<style>
  * {{ box-sizing: border-box; margin: 0; padding: 0; }}
  body {{
    font-family: "Segoe UI", sans-serif;
    background: linear-gradient(180deg, #161d31 0%, #0b0e17 100%);
    color: #f8fafc;
    height: 100vh;
    padding: 22px;
    display: flex;
    flex-direction: column;
    gap: 16px;
    user-select: none;
  }}
  .head {{ display: flex; align-items: center; gap: 14px; }}
  .head h1 {{ font-size: 1.3rem; }}
  .head p {{ font-size: 0.82rem; color: #94a3b8; margin-top: 2px; }}
  .box {{
    background: rgba(255,255,255,0.04);
    border: 1px solid rgba(255,255,255,0.09);
    border-radius: 12px;
    padding: 14px;
    display: flex;
    flex-direction: column;
    gap: 10px;
  }}
  label {{ font-size: 0.82rem; color: #cbd5e1; }}
  .row {{ display: flex; gap: 8px; }}
  input[type=text] {{
    flex: 1; background: #090c14; border: 1px solid rgba(255,255,255,0.12);
    border-radius: 8px; padding: 8px 10px; color: #fff; font-size: 0.84rem;
  }}
  button {{
    border: 1px solid rgba(255,255,255,0.14); background: rgba(255,255,255,0.08);
    color: #fff; border-radius: 8px; padding: 8px 14px; font-weight: 600; cursor: pointer;
  }}
  button.primary {{
    background: linear-gradient(135deg, #06b6d4, #6366f1); border: none;
  }}
  .chk {{ display: flex; align-items: center; gap: 8px; font-size: 0.85rem; }}
  .progress {{ height: 8px; background: rgba(255,255,255,0.1); border-radius: 999px; overflow: hidden; }}
  .bar {{ height: 100%; width: 0%; background: linear-gradient(90deg, #22d3ee, #818cf8); transition: width 0.25s; }}
  .status {{ font-size: 0.8rem; color: #94a3b8; }}
  .foot {{ margin-top: auto; display: flex; justify-content: flex-end; gap: 8px; }}
</style>
</head>
<body>
  <div class="head">
    <svg viewBox="0 0 64 64" width="44" height="44">
      <defs>
        <linearGradient id="g" x1="0%" y1="0%" x2="100%" y2="100%">
          <stop offset="0%" stop-color="#22d3ee"/><stop offset="100%" stop-color="#818cf8"/>
        </linearGradient>
      </defs>
      <circle cx="32" cy="32" r="26" fill="#0f172a" stroke="url(#g)" stroke-width="5.5"/>
      <path d="M20 44V20l12 14 12-14v24" fill="none" stroke="#f8fafc" stroke-width="5" stroke-linecap="round" stroke-linejoin="round"/>
    </svg>
    <div>
      <h1>PulseMedia Setup</h1>
      <p>Audio &amp; Multi-Quality Video Player • Windows Installer</p>
    </div>
  </div>

  <div class="box">
    <label>Install Location</label>
    <div class="row">
      <input id="dirInput" type="text" />
      <button type="button" onclick="window.ipc.postMessage(JSON.stringify({{action:'browse'}}))">Browse...</button>
    </div>
    <label class="chk"><input id="chkDesktop" type="checkbox" checked /> Create Desktop shortcut (M-in-O icon)</label>
    <label class="chk"><input id="chkStart" type="checkbox" checked /> Create Start Menu shortcuts &amp; Uninstaller</label>
    <label class="chk"><input id="chkLaunch" type="checkbox" checked /> Launch PulseMedia after installation</label>
  </div>

  <div class="progress"><div class="bar" id="bar"></div></div>
  <div class="status" id="status">Ready to install PulseMedia.</div>

  <div class="foot">
    <button type="button" onclick="window.ipc.postMessage(JSON.stringify({{action:'close'}}))">Cancel</button>
    <button type="button" class="primary" id="installBtn" onclick="startInstall()">Install</button>
  </div>

  <script>
    document.getElementById('dirInput').value = {default_dir_json};
    let done = false;
    function startInstall() {{
      if (done) {{
        window.ipc.postMessage(JSON.stringify({{action:'close'}}));
        return;
      }}
      document.getElementById('installBtn').disabled = true;
      document.getElementById('bar').style.width = '55%';
      document.getElementById('status').textContent = 'Installing PulseMedia...';
      window.ipc.postMessage(JSON.stringify({{
        action: 'install',
        dir: document.getElementById('dirInput').value,
        desktop: document.getElementById('chkDesktop').checked,
        start_menu: document.getElementById('chkStart').checked,
        launch: document.getElementById('chkLaunch').checked
      }}));
    }}
    window.onInstallDone = function(ok, err) {{
      const btn = document.getElementById('installBtn');
      if (ok) {{
        done = true;
        document.getElementById('bar').style.width = '100%';
        document.getElementById('status').textContent = 'Installation complete!';
        btn.textContent = 'Finish';
      }} else {{
        document.getElementById('status').textContent = 'Error: ' + err;
      }}
      btn.disabled = false;
    }};
  </script>
</body>
</html>"##
    )
}

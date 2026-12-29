# PulseMedia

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

# HERMES-RUNNER roadmap

## Completed host foundation

- [x] Native Android app scaffold and diagnostics.
- [x] App-private runtime, home, workspace and temporary directories.
- [x] Bounded HTTPS ZIP installer with SHA-256 verification.
- [x] ARM64 artifact contract and upstream commit pin.
- [x] Python runtime probe.
- [x] Hermes CLI launch controller and process supervisor.
- [x] Encrypted provider secret vault.
- [x] Task journal and capability registry.
- [x] Detached signature verification for runtime metadata.
- [x] First-launch install coordinator with fail-closed behavior.

## Runtime distribution work still required

- [ ] Build Android/Bionic-compatible ARM64 CPython and native dependencies.
- [ ] Build or adapt Node.js and uv for app-private runtime layout.
- [ ] Package original Hermes Agent at a pinned upstream commit.
- [ ] Validate ELF linkage and child-process execution on Pixel 6.
- [ ] Generate and securely store production manifest signing key.
- [ ] Publish signed manifest and runtime archive.
- [ ] Configure release metadata in the app.
- [ ] Add install progress, retry and resume UI.
- [ ] Run Hermes CLI smoke test on physical hardware.

## Release policy

A debug APK is not called a working Hermes Agent release until all runtime
distribution gates above have passed. Never substitute a cloud chatbot,
external Termux launch, or unverified package for the original local Hermes
Agent runtime.

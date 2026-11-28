# HERMES-RUNNER roadmap

## Milestone 1 — Android foundation
- [x] Native Android Gradle project and Compose host.
- [x] Upstream runtime audit.
- [ ] Physical ARM64 device build/install validation.

## Milestone 2 — Runtime host primitives
- [x] HTTPS download with SHA-256 pin and bounded ZIP extraction.
- [x] Process supervisor and Python compatibility probe.
- [x] App-private runtime/home/workspace/temp layout.
- [x] Runtime diagnostics and Hermes launch-plan builder.
- [x] Android Keystore-backed provider-secret vault.
- [ ] Device validation of these primitives.

## Milestone 3 — Actual CPython and Hermes
- [ ] Select redistributable Android/Bionic CPython artifact and pin provenance.
- [ ] Validate ELF interpreter, shared-library closure and linker namespace.
- [ ] Install Python runtime into app-private storage.
- [ ] Verify Python 3.11–3.14 and required stdlib/native modules on-device.
- [ ] Pin upstream Hermes commit and inspect Android dependency closure.
- [ ] Install upstream Hermes and launch actual CLI.

## Milestone 4 — Agent operations
- [ ] Session model, streaming transport, task queue and cancellation.
- [ ] Provider configuration UI backed by SecretVault.
- [ ] Capability registry for tools, skills, MCP, memory and Node-dependent features.
- [ ] Foreground service, notifications, crash recovery and process persistence.

## Milestone 5 — Android adapters
- [ ] Permission-gated storage, share sheet, notifications and intents.
- [ ] Voice input/output and optional wake-word pipeline.
- [ ] Gateway and scheduler after lifecycle/security review.
- [ ] Backup/restore and runtime update/rollback.

## Milestone 6 — Release
- [ ] Unit and instrumentation tests on ARM64 hardware.
- [ ] CI builds APK/AAB and publishes test reports.
- [ ] Release signing through GitHub Actions secrets.
- [ ] Privacy, compatibility, licensing and donation documentation.

## Release gate

A feature is complete only when its implementation, tests and device evidence exist.

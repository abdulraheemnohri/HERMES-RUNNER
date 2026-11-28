# HERMES-RUNNER roadmap

## Milestone 1 — Android foundation
- [x] Native Android Gradle project and Compose host.
- [x] Upstream runtime audit.
- [ ] Physical ARM64 device build/install validation.

## Milestone 2 — Runtime host primitives
- [x] HTTPS download with SHA-256 pin and bounded ZIP extraction.
- [x] Process supervisor and Python compatibility probe.
- [x] App-private runtime/home/workspace/temp layout.
- [x] Runtime diagnostics and Hermes CLI launch-plan builder.
- [x] Android Keystore-backed provider-secret vault.
- [ ] Device validation of these primitives.

## Milestone 3 — Agent orchestration foundations
- [x] Bounded atomic task journal.
- [x] Conservative capability registry.
- [x] CLI controller using ProcessBuilder argument arrays.
- [x] Provider credential adapter using SecretVault.
- [x] Capability status surfaced in native dashboard.
- [ ] Verify upstream CLI argument contract against pinned source.
- [ ] Persist task transitions and wire queue UI to live process events.

## Milestone 4 — Actual CPython and Hermes
- [ ] Select redistributable Android/Bionic CPython artifact and pin provenance.
- [ ] Validate ELF interpreter, shared-library closure and linker namespace.
- [ ] Install Python runtime into app-private storage.
- [ ] Verify Python 3.11–3.14 and required stdlib/native modules on-device.
- [ ] Pin upstream Hermes commit and inspect Android dependency closure.
- [ ] Install upstream Hermes and launch actual CLI on ARM64 hardware.

## Milestone 5 — Agent features
- [ ] Session persistence and streaming chat UI.
- [ ] Provider configuration UI and upstream config integration.
- [ ] Skills, MCP, memory and Node-dependent capability adapters.
- [ ] Foreground service, notifications, crash recovery and task cancellation.

## Milestone 6 — Android adapters and release
- [ ] Permission-gated storage, share sheet, notifications and intents.
- [ ] Voice input/output and optional wake-word pipeline.
- [ ] Gateway and scheduler after lifecycle/security review.
- [ ] Backup/restore and runtime update/rollback.
- [ ] ARM64 instrumentation tests, APK/AAB build and release signing.
- [ ] Privacy, compatibility, licensing and donation documentation.

## Release gate

A feature is complete only when implementation, tests and device evidence exist.

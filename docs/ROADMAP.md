# HERMES-RUNNER roadmap

## Milestone 1 — Android foundation and runtime audit

- [x] Create native Android Gradle project.
- [x] Add a minimal Compose runtime-status screen.
- [x] Inspect upstream Python version constraints and Termux packaging strategy.
- [x] Record why the upstream desktop installer is not suitable for Android.
- [ ] Build and install the scaffold on a physical ARM64 Android device.

## Milestone 2 — Runtime host primitives

- [x] Implement HTTPS-only ZIP payload downloader.
- [x] Require a pinned SHA-256 before extraction.
- [x] Bound download size, expanded size, and archive entry count.
- [x] Reject archive path traversal and stage installation before activation.
- [x] Add a single-process supervisor with output capture and stop support.
- [x] Add Python runtime probe for version, stdlib imports, child process, and ABI.
- [x] Document runtime payload contract and device acceptance procedure.
- [ ] Run Gradle tests and Android instrumentation on a real device.
- [ ] Select and verify an actual Android/Bionic CPython payload.

## Milestone 3 — Embedded Python and Hermes source

- [ ] Select a redistributable Android/Bionic CPython runtime and document provenance.
- [ ] Install runtime files into app-private storage with integrity verification.
- [ ] Verify Python imports, subprocesses, signals, and process cleanup on-device.
- [ ] Pin an upstream Hermes release/commit.
- [ ] Inspect the complete dependency and native-extension closure for Android.
- [ ] Install Hermes into the embedded environment and launch the real CLI.

## Milestone 4 — Runtime supervisor and lifecycle

- [ ] Add process state persistence, crash recovery, and cancellation.
- [ ] Handle app upgrades and storage exhaustion.
- [ ] Keep runtime data and user configuration separate from app binaries.
- [ ] Add structured diagnostics with secrets redacted.

## Milestone 5 — Agent experience

- [ ] Chat sessions and streaming responses.
- [ ] Task queue, cancellation, and session history.
- [ ] Provider/model configuration with credentials in Android Keystore.
- [ ] Tools, skills, MCP, and memory capability registry.
- [ ] Gateway and scheduled automation only after lifecycle/security design.

## Milestone 6 — Android integration and release

- [ ] Permission-gated Android adapters.
- [ ] Notifications and foreground-service policy.
- [ ] Backup/restore, diagnostics, and secure updates.
- [ ] Unit, instrumentation, runtime, and device compatibility tests.
- [ ] CI builds debug APK and release AAB; release signing uses repository secrets.
- [ ] Publish setup, limitations, privacy, and donation documentation.

## Release rule

A feature is not marked complete because a screen exists. It must have a working implementation, tests, and a documented device/runtime compatibility result.

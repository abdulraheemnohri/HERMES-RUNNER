# HERMES-RUNNER roadmap

## Milestone 1 — Android foundation and runtime audit

- [x] Create native Android Gradle project.
- [x] Add a minimal Compose runtime-status screen.
- [x] Inspect upstream Python version constraints and Termux packaging strategy.
- [x] Record why the upstream desktop installer is not suitable for Android.
- [ ] Build and install the scaffold on a physical ARM64 Android device.
- [ ] Record device ABI, Android version, memory, and storage baseline.

## Milestone 2 — Embedded runtime proof of concept

- [ ] Select a redistributable Android/Bionic CPython runtime and document provenance.
- [ ] Install runtime files into app-private storage with integrity verification.
- [ ] Launch Python from the app process and capture stdout/stderr/exit code.
- [ ] Verify imports, file access, subprocesses, signals, and process cleanup.
- [ ] Verify no Termux app, root, Docker, or server is required.

**Exit gate:** a repeatable on-device test proves the app can provision and execute Python in its private sandbox.

## Milestone 3 — Hermes source integration

- [ ] Pin an upstream Hermes release/commit.
- [ ] Inspect the complete dependency and native-extension closure for Android.
- [ ] Install Hermes into the embedded environment.
- [ ] Launch the real Hermes CLI and preserve upstream license notices.
- [ ] Maintain a documented Android patch set; avoid maintaining a fork of core logic.

## Milestone 4 — Runtime supervisor

- [ ] Install / verify / update / start / stop / restart runtime.
- [ ] Stream logs and expose process exit codes.
- [ ] Handle crashes, cancellation, app upgrades, and storage exhaustion.
- [ ] Keep runtime data and user configuration separate from app binaries.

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

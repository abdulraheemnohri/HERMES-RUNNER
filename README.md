# HERMES-RUNNER

Native Android host for the original [NousResearch Hermes Agent](https://github.com/NousResearch/hermes-agent).

## Product goal

Install one Android APK. The APK will prepare an app-private Android-compatible
userspace, install a pinned upstream Hermes Agent build, and launch the original
CLI without root, Docker, a remote Linux server, or a separately installed
Termux application.

## Implemented

- Kotlin + Jetpack Compose Android application (min SDK 26).
- App-private runtime, home, workspace and temporary directories.
- Device ABI and storage diagnostics.
- HTTPS runtime ZIP downloader with SHA-256 verification and bounded,
  traversal-safe extraction.
- Runtime artifact contract for pinned ARM64 releases.
- Detached RSA/SHA-256 signature verification for release manifests.
- First-launch install coordinator that fails closed if no trusted release exists.
- Process supervisor and Python compatibility probe.
- Hermes CLI launch-plan builder and controller using upstream
  `chat --query ... --oneshot` arguments.
- Android Keystore-backed encrypted provider-secret storage.
- Bounded task journal and capability registry.
- GitHub Actions unit-test and debug-APK build.

## Runtime availability: not ready yet

The current debug APK is a native host/diagnostics build, **not a working
Hermes Agent distribution**. This repository does not yet publish the
Android/Bionic-compatible CPython, native wheels/libraries, and original Hermes
Agent payload needed for first-launch installation.

The upstream Android guide currently warns that its Termux package is broken
while a fix is in progress. That package targets Termux's fixed prefix and
cannot safely be copied unchanged into a normal APK sandbox. The desktop
Linux/glibc installer is also not an Android installer.

See [Runtime distribution gate](docs/RUNTIME_DISTRIBUTION.md) and
[Signed runtime release protocol](docs/SIGNED_RUNTIME_RELEASE.md). We will only
enable installation after a real ARM64 payload, production signing key and
physical-device execution test are available.

## Build

With JDK 17 and Android SDK 35:

```bash
gradle --no-daemon :app:testDebugUnitTest :app:assembleDebug
```

GitHub Actions publishes `hermes-runner-debug-apk` for each successful build.

## Security and project sustainability

- No provider credentials in source control, task journals, process arguments
  or logs.
- Provider secrets are encrypted using Android Keystore.
- Runtime archives require reviewed SHA-256 pins and signed release metadata.
- Agent tools and Android adapters require explicit permission boundaries.
- Core project is intended to remain free; voluntary donations can support
  development after a stable public release.

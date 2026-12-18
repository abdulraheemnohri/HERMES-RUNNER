# HERMES-RUNNER

Native Android host for the original [NousResearch Hermes Agent](https://github.com/NousResearch/hermes-agent).

## Product goal

Install one Android APK. The APK will prepare an app-private Android-compatible
userspace, install a pinned upstream Hermes Agent build, and launch the original
CLI without root, Docker, a remote Linux server, or a separately installed
Termux application.

## Implemented

- Kotlin + Jetpack Compose Android application (min SDK 26).
- Futuristic dark control-center UI with Home, Agent, Files, System and Settings navigation.
- Adaptive phone/tablet navigation (bottom bar on compact screens, navigation rail on wide screens) with a centered large-screen content column.
- Chat UX includes keyboard-aware composition, IME Send handling, bounded auto-following conversation history and live process output.
- Workspace selection restores the active file list and clears stale editor state when switching projects; terminal output can be copied as plain text.
- Workspace browser supports nested directory navigation, parent-folder navigation, and editing files by workspace-relative path.
- Device/runtime status cards, signed-runtime provisioning state, task history and diagnostics views.
- Native Hermes chat and app-private workspace file editor remain connected to the existing controllers.
- App-private runtime, home, workspace and temporary directories.
- Device ABI and storage diagnostics.
- HTTPS runtime ZIP downloader with SHA-256 verification and bounded,
  traversal-safe extraction.
- Signed Debian 13 (trixie) ARM64 environment manifest and provisioning pipeline.
- Debian TAR.XZ rootfs installer with archive/hash/expanded-size limits, staged activation, rollback, safe guest-absolute symlink conversion, hard-link validation and path-traversal rejection.
- PRoot process supervisor with interactive stdin, bounded output capture and cancellation.
- System-screen Debian diagnostics, signed-environment install gate and interactive terminal UI.
- Runtime artifact contract for pinned ARM64 releases.
- Detached RSA/SHA-256 signature verification for release manifests.
- First-launch Compose installer UI with automatic signed-runtime provisioning when a production release is configured; fails closed otherwise.
- Native Hermes chat panel wired to the upstream CLI controller, with send/stop and process output.
- Process supervisor and Python compatibility probe.
- Hermes CLI launch-plan builder and controller using upstream
  `chat --query ... --oneshot` arguments.
- Android Keystore-backed encrypted provider-secret storage.
- Bounded task journal and capability registry.
- GitHub Actions unit-test and debug-APK build.

## Debian + PRoot status

The Debian/PRoot code path and UI are now implemented, including signed-manifest verification, PRoot ZIP provisioning, Debian TAR.XZ provisioning, rootfs checks and interactive terminal I/O. However, this repository does **not yet publish the signed PRoot ARM64 archive or Debian rootfs release manifest**, and no physical-device PRoot smoke test has been completed. The install button therefore remains disabled unless the build is configured with a signed manifest URL, detached signature URL and trusted RSA public key. The terminal remains locked until the installed artifacts pass readiness checks. This is implementation groundwork, not a claim that Debian currently launches on a device.

## Runtime availability: not ready yet

The current debug APK is a native host/diagnostics build, **not a working
Hermes Agent distribution**. This repository does not yet publish the
Android/Bionic-compatible CPython, native wheels/libraries, and original Hermes
Agent payload needed for first-launch installation. Debian/PRoot provisioning is
also locked until its separately signed release manifest and artifacts exist.

The upstream Android guide currently warns that its Termux package is broken
while a fix is in progress. That package targets Termux's fixed prefix and
cannot safely be copied unchanged into a normal APK sandbox. The desktop
Linux/glibc installer is also not an Android installer.

See [Runtime distribution gate](docs/RUNTIME_DISTRIBUTION.md),
[Android/Bionic port findings](docs/ANDROID_BIONIC_PORT.md),
[First-launch installer configuration](docs/FIRST_LAUNCH_INSTALLER.md), and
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

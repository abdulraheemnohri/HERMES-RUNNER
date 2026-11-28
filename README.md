# HERMES-RUNNER

Native Android host for the actual [NousResearch Hermes Agent](https://github.com/NousResearch/hermes-agent).

## Goal

Run upstream Hermes inside an app-managed Android environment without a
separately installed Termux app, root, Docker or a remote Linux server for the
default local runtime.

## Implemented host foundations

- Kotlin + Jetpack Compose Android host (min SDK 26).
- App-private runtime, home, workspace and temporary directories.
- HTTPS + pinned SHA-256 runtime payload installer with bounded extraction.
- Process supervisor and Python compatibility probe.
- Runtime diagnostics and Hermes CLI launch-plan builder.
- Android Keystore-backed encrypted provider-secret storage.
- Bounded atomic task journal and conservative capability registry.
- CLI process controller using argument arrays (runtime required).
- Native dashboard showing device diagnostics and capability readiness.
- GitHub Actions Android build workflow.

## Important: not yet a working Hermes distribution

This repository does not yet contain a compatible embedded CPython payload,
Node.js runtime, Hermes Python package, or verified Android wheel/native-library
set. The CLI controller refuses to launch when runtime/CLI files are missing.
Runtime infrastructure is not proof that Hermes is already running.

Upstream Hermes documents Android support through its Termux aarch64 package.
That package is assembled for Termux's prefix and environment. This project is
validating a distinct app-private APK runtime and will not blindly unpack
Termux .deb files into an application sandbox.

## Build

Open in Android Studio with JDK 17 and Android SDK 35, or run:

```bash
gradle :app:testDebugUnitTest :app:assembleDebug
```

## Security and distribution

- No API credentials in source control, task journals, process arguments or logs.
- Provider secrets are encrypted using Android Keystore.
- Runtime payloads require a reviewed SHA-256 pin and redistribution review.
- Agent tools and Android adapters require explicit permission boundaries.
- Core project is intended to remain free; voluntary donations can support
  development after a stable public release.

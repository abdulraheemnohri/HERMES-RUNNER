# HERMES-RUNNER

Native Android host for the actual [NousResearch Hermes Agent](https://github.com/NousResearch/hermes-agent).

## Goal

Run upstream Hermes inside an app-managed Android environment without a
separately installed Termux app, root, Docker or a remote Linux server for the
default local runtime.

## Current implementation

- Kotlin + Jetpack Compose Android host (min SDK 26).
- App-private runtime, home, workspace and temporary directories.
- HTTPS + pinned SHA-256 runtime payload installer with bounded extraction.
- Process supervisor and Python compatibility probe.
- Runtime diagnostics and Hermes CLI launch-plan builder.
- Android Keystore-backed encrypted provider-secret storage.
- GitHub Actions Android build workflow.

## Important: not yet a working Hermes distribution

This repository does not yet contain a compatible embedded CPython payload,
Node.js runtime, Hermes Python package, or verified Android wheel/native-library
set. The launch-plan builder refuses to launch when the runtime or Hermes CLI
is missing. Runtime infrastructure is not proof that Hermes is already running.

Upstream Hermes documents Android support through its Termux aarch64 package.
That package is assembled for Termux's prefix and environment. This project is
validating a distinct app-private APK runtime and will not blindly unpack
Termux .deb files into an application sandbox.

## Build

Open in Android Studio with JDK 17 and Android SDK 35, or run:

```bash
gradle :app:testDebugUnitTest :app:assembleDebug
```

## Target device

Designed to prioritize arm64-v8a Android devices and modest RAM. Runtime size
and supported features will be published only after physical device tests.
Background execution is subject to Android OS restrictions.

## Security

- No API credentials in source control or process command-line arguments.
- Provider secrets are encrypted using Android Keystore.
- Runtime payloads require a reviewed SHA-256 pin.
- Agent tools and Android adapters will require explicit permission boundaries.

## Donations

Core project is intended to remain free. Voluntary donation links can be added
after a stable public release; no paid subscription is required for core local use.

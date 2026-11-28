# HERMES-RUNNER

**A native Android host for the upstream NousResearch Hermes Agent.**

HERMES-RUNNER is intended to package and supervise Hermes inside an Android application. The goal is a self-contained app-managed runtime: no separately installed Termux app, no root, no Docker, and no remote server required for the local runtime.

> **Development status: Milestone 1 — Android project foundation and runtime feasibility audit.** The current app is a development scaffold. It does not yet bundle or execute Hermes.

## Project principles

- Integrate the real upstream [NousResearch/hermes-agent](https://github.com/NousResearch/hermes-agent); do not replace it with a mock chatbot.
- Keep runtime files in app-private storage and supervise child processes from the Android host.
- Treat upstream desktop/Termux support as evidence, not proof of compatibility with an ordinary Android APK.
- Verify every native dependency and feature on ARM64 Android before declaring it supported.
- Use explicit permissions, Android Keystore for secrets, and clear user approval for powerful tools.
- Keep the core free; donations are optional and never gate functionality.

## Repository layout

- `app/` — native Kotlin + Jetpack Compose application.
- `docs/ANDROID_RUNTIME_AUDIT.md` — upstream compatibility findings and architecture decision.
- `docs/ROADMAP.md` — milestones and acceptance criteria.

## Build

Requirements: Android Studio (current stable), JDK 17, Android SDK Platform 35, and Android SDK Build Tools 35.x.

Open this repository in Android Studio and sync the Gradle project, or build from a machine with Gradle 8.11.1 installed:

```bash
gradle :app:assembleDebug
gradle :app:testDebugUnitTest
```

Install the debug APK:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Upstream

Hermes Agent is maintained by Nous Research and is licensed under MIT. HERMES-RUNNER is an independent Android host/integration project, not an official Nous Research product. See [NOTICE.md](NOTICE.md) and preserve upstream notices for any source or binary redistribution.

## Current limitations

The scaffold displays runtime status only. Python/Node payload installation, Hermes checkout, process launch, chat streaming, tools, gateway, and model/provider setup are not implemented yet. Do not treat the scaffold as a working Hermes runtime.

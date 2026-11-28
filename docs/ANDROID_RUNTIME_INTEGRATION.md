# Android runtime integration contract

## Current state

The Android host now has an app-private filesystem layout, runtime diagnostics,
a launch-plan builder, and an Android Keystore-backed secret vault. These are
integration primitives, not proof that upstream Hermes runs inside an APK.

## Why Termux packages are not copied into the APK

Upstream Hermes publishes an aarch64 Termux package and maintains a Termux
build pipeline for CPython, Node.js, uv, wheels, and Bionic shared libraries.
That package is assembled for Termux's prefix and environment. A normal Android
application has a different UID, private data root, process environment, linker
namespace, and lifecycle. Copying the .deb payload into this app and changing
PATH is not a compatibility strategy. The upstream desktop/server installer
also explicitly refuses Termux hosts.

Upstream references:
- https://github.com/NousResearch/hermes-agent/tree/main/scripts/termux
- https://github.com/NousResearch/hermes-agent/blob/main/pm/termux_libs.py
- https://github.com/NousResearch/hermes-agent/blob/main/tests/scripts/install/test_install_sh_termux_refusal.py
- https://github.com/NousResearch/hermes-agent/blob/main/pyproject.toml

## Runtime acceptance gate

A candidate runtime must be reviewed and pinned by immutable version and
SHA-256, with redistribution terms recorded. On a physical ARM64 Android device
it must pass:

1. CPython 3.11–3.14 starts from app-private storage.
2. SSL, SQLite, ctypes, encodings and required standard-library modules import.
3. Child processes, signals, working directory, environment and termination work.
4. Native extension modules load against Android Bionic libraries.
5. Package resolution selects Android-compatible wheels only.
6. The upstream Hermes import graph and actual CLI start successfully.
7. Node, FFmpeg, browser, PTY and native-library dependent tools are tested
   individually and exposed through a capability registry.

## App-private layout

- noBackupFilesDir/hermes-runtime: verified runtime payload.
- filesDir/hermes-home: Hermes config, memory, sessions and user state.
- filesDir/workspaces: user workspaces.
- cacheDir/hermes-tmp: disposable temporary files.

The launcher uses argument arrays, not shell interpolation. Provider credentials
must be accessed through SecretVault and must never appear in command arguments,
source control, logs, or diagnostics.

## Security boundaries

No root, Docker, or external Termux installation is required by the host.
No remote runtime is silently substituted for local execution. Tool execution
and Android integrations must be permission-gated. A future local gateway must
bind to loopback by default and require authentication for non-loopback access.
Android background execution limits apply; long-running tasks need a user-visible
foreground-service design and notification handling.

Use honest capability labels: Not installed, Experimental, Supported, Unsupported.
A screen or launch-plan class is not evidence of feature completion.

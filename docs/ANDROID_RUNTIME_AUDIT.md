# Android runtime feasibility audit

**Audit date:** 2026-11-28  
**Upstream:** https://github.com/NousResearch/hermes-agent  
**Upstream branch inspected:** `main`  
**Inspected upstream tree:** `29bbd2d97b8e5bcda44d7e02ee2239a93afd5e58`

## Findings confirmed from upstream source

1. Hermes is a Python project. Its `pyproject.toml` declares `requires-python = ">=3.11,<3.15"`.
2. The upstream README documents Android/Termux support through a signed APT repository for **aarch64** and directs Android users to the Termux guide, rather than the desktop/server installer.
3. The upstream repository contains a dedicated Termux packaging/build system under `scripts/termux/`, including CPython, Node.js, uv, wheel-building, runtime-library staging, and package validation scripts.
4. Upstream `pm/termux_libs.py` manages Termux/Bionic runtime library pins from the Termux package pool.
5. The upstream source installer explicitly refuses Termux hosts and its test `tests/scripts/install/test_install_sh_termux_refusal.py` verifies that it exits with an APT-package hint. Therefore, invoking the ordinary Linux installer from an Android app is not a valid integration strategy.

## What this does and does not prove

These findings establish that upstream invests in an Android-adjacent **Termux aarch64 package target**. They do **not** establish that the Termux package can be unpacked and executed directly inside an ordinary APK process. Termux packages are built for the Termux filesystem/runtime conventions and Android's Bionic environment; an APK has different packaging, linker, executable, filesystem, and process-lifecycle constraints.

The exact Termux guide, package metadata, payload layout, shared-library closure, and license/redistribution requirements must be inspected and tested before selecting a packaging approach. No runtime compatibility claim is made in this audit.

## Architecture decision for the next proof of concept

Build the Android host first, then run a device-level compatibility spike before integrating Hermes:

1. Confirm device ABI with `Build.SUPPORTED_ABIS`; initial target is `arm64-v8a`.
2. Create an app-private runtime directory under `Context.noBackupFilesDir` (or a dedicated app-private files directory).
3. Test a minimal Android-compatible CPython executable/library in that directory. Verify startup, imports, pip/uv behavior, subprocess creation, signals, and file permissions.
4. Test Node.js only after the Python proof; do not assume its upstream Termux binary can run unchanged.
5. Capture `logcat`, process exit status, stdout/stderr, and native linker errors.
6. Only then choose between a purpose-built Android/Bionic runtime package and a carefully isolated compatibility environment. Do not ship a full Linux distribution merely to make a demo work.

## Non-negotiable constraints

- No dependency on a separately installed Termux app.
- No root, Docker, or remote Linux server for the default local mode.
- No execution of downloaded runtime artifacts until hashes/signatures are verified.
- No secrets in logs or exported diagnostics.
- Android background execution limits must be respected; long-running work requires a user-visible foreground service where legally and technically appropriate.
- Hermes capabilities must be tracked as supported, adapter-backed, experimental, external-service-dependent, or unsupported.

## Upstream references

- `pyproject.toml`
- `README.md` (Android / Termux installation note)
- `scripts/install.sh`
- `tests/scripts/install/test_install_sh_termux_refusal.py`
- `pm/termux_libs.py`
- `scripts/termux/`

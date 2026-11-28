# Embedded Python runtime proof

This document defines the acceptance test for the first real runtime payload.

## Runtime payload contract

A runtime archive must be independently reviewed and pinned by SHA-256 before installation. The archive must contain:

- `.hermes-runner-runtime-version` is written by the installer after extraction.
- An executable at `bin/python3`, `bin/python`, `usr/bin/python3`, or `usr/bin/python`.
- A Python version in the upstream Hermes supported range: Python 3.11 through 3.14.
- ARM64 userspace binaries and all required Android/Bionic shared libraries.
- A complete standard library and SSL certificate strategy appropriate for the Android app.

No archive URL or digest is embedded in the app until its provenance, license, ABI, native dependency closure, and redistribution rights have been reviewed.

## On-device probe

`PythonRuntimeProbe` checks:

1. The runtime installation marker exists.
2. Python starts and reports its version.
3. Imports: `sys`, `json`, `ssl`, `sqlite3`, `ctypes`, `subprocess`, `tempfile`, and `pathlib`.
4. A child Python process can be started successfully.
5. Python version is within 3.11–3.14.
6. Runtime architecture reports `aarch64` or `arm64`.

The probe is a gate, not a claim of Hermes compatibility. It does not validate every native wheel, Node.js, uv, networking, filesystem semantics, signal handling, or Hermes tool integration.

## Device test procedure

1. Build and install the debug APK on a physical ARM64 Android device.
2. Obtain a runtime archive from a reviewed source and verify its SHA-256 out-of-band.
3. Install the archive into the app-private runtime directory using `RuntimePayloadInstaller`.
4. Run `PythonRuntimeProbe.run()` on a worker thread.
5. Save the structured report and relevant `logcat` linker diagnostics, redacting secrets.
6. Do not mark Python ready unless all checks pass on-device.

## Current status

No CPython payload is bundled or selected in this repository. No device-level Python execution has been demonstrated yet.

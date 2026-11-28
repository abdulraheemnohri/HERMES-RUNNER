# Android runtime bundle format (v1)

The APK accepts a ZIP only after its signed release manifest and archive SHA-256
have been verified. Before activation, the installer also validates the ZIP's
root-level `hermes-runner-runtime.json` descriptor.

Example descriptor schema (values below are illustrative, not a published build):

```json
{
  "formatVersion": 1,
  "distribution": "hermes-runner-android",
  "abi": "arm64-v8a",
  "pythonVersion": "3.12.8",
  "pythonExecutable": "bin/python3",
  "hermesExecutable": "bin/hermes",
  "upstreamCommit": "0123456789abcdef0123456789abcdef01234567",
  "nodeExecutable": "bin/node",
  "uvExecutable": "bin/uv"
}
```

The example commit is deliberately not a real release pin. A production
descriptor must match the full upstream commit in the signed release manifest.

## Validation

- Format version and distribution ID must match.
- ABI must be arm64-v8a and match the device.
- Python must be 3.11.x, 3.12.x, 3.13.x or 3.14.x.
- Hermes commit must match signed metadata.
- Python and Hermes paths must be relative, remain inside the archive root,
  exist as files and be executable.
- Optional Node.js and uv paths receive the same path and executable checks.
- The runtime version marker is written only after this validation succeeds.

This metadata validation is an installation gate, not a substitute for
executing the binaries on physical Android hardware. The ELF interpreter,
DT_NEEDED libraries, Bionic linker namespace, Python imports and Hermes
one-shot CLI still require on-device smoke tests.

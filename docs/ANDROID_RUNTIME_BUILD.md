# Runtime build and release procedure

## Status

The runtime archive is **not currently built or released**. This guide defines the staging contract and checks to use once a compatible ARM64 Android/Bionic runtime is available. Do not substitute a Termux-prefix package and call it relocatable.

## Target bundle

A staging root must contain a descriptor at its root and relocatable, app-owned paths. The descriptor contract is documented in the runtime descriptor tests. The executable entry points should be relative paths such as `runtime/bin/python` and `runtime/bin/hermes`; all required native libraries and Python modules must be staged beneath the archive root.

## Build requirements

- A reproducible ARM64 Android/Bionic toolchain and documented source revisions.
- Python 3.11–3.14 compiled for Android with a tested relocation strategy.
- Dependencies built for the same ABI/API level and libc.
- Hermes Agent source at a full immutable commit SHA, with dependency locks and wheel hashes.
- A dependency inventory, licenses and provenance record.
- Device testing on a non-rooted Android device.

## Audit before packaging

1. Put the candidate files into a clean staging directory.
2. Run `python tools/audit_runtime_elf.py STAGING_ROOT` using host binutils.
3. Review each ELF dependency; only explicitly reviewed platform dependencies may be allow-listed. This script is an audit aid, not a linker/runtime proof.
4. Check interpreter and dynamic library paths, executable permissions, Python imports, TLS, SQLite, subprocess, filesystem, and package-manager behaviour on-device.
5. Generate descriptor paths from the actual staging layout, then archive the staging directory.
6. Run `python tools/validate_runtime_bundle.py bundle.zip --expected-commit FULL_SHA`.
7. Test installation, rollback, CLI launch, chat and cancellation on physical devices.
8. Release artifacts only with a production signing key. Never store the private key in the repository.

## Safety and scope

ZIP validation does not establish that ELF files are safe or that binaries will execute on Android. ELF inspection does not prove runtime compatibility. Android device tests remain mandatory. Runtime downloads are gated until a signed release manifest and production trust configuration are available.

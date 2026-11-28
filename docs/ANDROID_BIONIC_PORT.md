# Android/Bionic runtime port: upstream findings and implementation gate

## Verified upstream packaging facts

The upstream Hermes repository has a maintained Termux packaging pipeline under
`scripts/termux/`. It stages Bionic CPython, Node.js and uv, runtime shared
libraries, Android-tagged Python wheels, and builds a self-contained Termux
APT package. Its wheel target is PEP 738 `android_24_arm64_v8a`; its current
Termux runtime baseline is CPython 3.14.

Relevant upstream sources:

- [Android / Termux installation guide](https://github.com/NousResearch/hermes-agent/blob/main/website/docs/getting-started/termux.md)
- [Termux package build action](https://github.com/NousResearch/hermes-agent/blob/main/.github/actions/build-termux-deb/action.yml)
- [Termux package build scripts](https://github.com/NousResearch/hermes-agent/tree/main/scripts/termux)
- [Termux runtime library pins](https://github.com/NousResearch/hermes-agent/blob/main/pm/termux_runtime_libs.json)

The upstream guide currently carries a warning that its Termux package is
broken while a fix is in progress. Its package contract requires the Termux
prefix `/data/data/com.termux/files/usr`. The package is therefore not a
portable app-private runtime archive and must not be copied unchanged into
HERMES-RUNNER's private directory.

## HERMES-RUNNER port requirements

1. Pin a specific upstream Hermes commit and record its exact build provenance.
2. Reuse the upstream Bionic build recipes and dependency/wheel selection as
   reviewed inputs, not as an installable binary without adaptation.
3. Produce a relocation-aware runtime rooted at HERMES-RUNNER's private
   `noBackupFilesDir`; remove Termux-prefix assumptions from launchers,
   shebangs, venv metadata, Python config and native library lookup.
4. Confirm all ELF interpreters and `DT_NEEDED` dependencies resolve through
   Android's Bionic linker namespace from this APK's app UID.
5. Run Python 3.14 stdlib imports, SSL, SQLite, ctypes and subprocess tests
   from the final app-private location.
6. Run original Hermes CLI `chat --query "..." --oneshot` and verify output
   and exit code on a physical ARM64 Android device.
7. Only then generate the descriptor, archive SHA-256, signed manifest and
   production release.

The upstream pipeline uses a digest-pinned container during build/assembly.
That is a build-time tool only; HERMES-RUNNER does not ship or require a
Docker daemon on the Android device.

## Current state

The Android app now has a first-launch installer path and native chat surface.
The installer auto-runs only when a production manifest URL, detached
signature URL and trusted public key have been supplied at build time. Normal
development builds contain no such configuration, so the installer remains
locked. No runtime payload is published yet.

This gate is intentional: Android Bionic executables, Termux-prefix packages
and desktop glibc archives are not interchangeable.

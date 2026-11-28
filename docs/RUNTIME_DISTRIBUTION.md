# Android runtime distribution gate

## What the APK can do today

The Android application can create its private runtime/home/workspace directories,
inspect device ABI and storage, verify a downloaded ZIP against a pinned SHA-256,
extract it with traversal and size limits, and supervise a child process.

Those pieces are **not** an installable Hermes distribution by themselves.
The repository does not currently publish a compatible Android/Bionic runtime
archive. No fake download URL or checksum is embedded in the app.

## Upstream status and integration boundary

The upstream Hermes Android guide documents a signed APT package for
aarch64/arm64-v8a devices, but its current page carries a warning that the
Termux package is broken while a fix is in progress. The package is built for
the Termux application prefix at
`/data/data/com.termux/files/usr`; it is not an APK-private portable bundle.
The upstream desktop `scripts/install.sh` explicitly refuses Termux because
its Linux/glibc build is not the Android target.

Consequently HERMES-RUNNER must not unpack the Termux .deb into
`noBackupFilesDir` and claim success. An APK-private distribution must be
assembled and validated for Android's Bionic linker namespace, app UID,
filesystem layout, executable permissions and native-library dependencies.

## Required release artifact contract

A production runtime release must publish:

- ABI: `arm64-v8a`
- Android/Bionic-compatible CPython in the upstream-supported Python range
- Compatible native wheels and shared libraries for the selected Hermes extras
- The original Hermes Agent source/package pinned to a full upstream commit
- A versioned archive with a SHA-256 digest
- A signed release manifest (signature verification must be implemented before
  remote manifests are trusted)

The app's `RuntimeArtifact` validates version, ABI, HTTPS URL, SHA-256 shape,
and full upstream commit before the existing bounded installer is called.
This is a contract layer, not a substitute for signature verification or a
published payload.

## Supported build

```bash
gradle --no-daemon :app:testDebugUnitTest :app:assembleDebug
```

The debug APK is a native Android host/diagnostics build. It does not yet run
the original Hermes Agent until a compatible runtime distribution is released
and validated on physical ARM64 Android hardware.

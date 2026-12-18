# Debian 13 ARM64 signed release protocol

## Manifest format

Publish a UTF-8 JSON document with exactly these fields (unknown JSON fields
are ignored by Gson, so keep the signed schema stable):

```json
{
  "schemaVersion": 1,
  "version": "debian13-trixie-arm64-1",
  "distribution": "debian",
  "suite": "trixie",
  "architecture": "arm64",
  "androidAbi": "arm64-v8a",
  "prootArchiveUrl": "https://downloads.example.org/hermes/proot-android-arm64.zip",
  "prootArchiveSha256": "REPLACE_WITH_64_HEX_SHA256",
  "rootfsArchiveUrl": "https://downloads.example.org/hermes/debian-trixie-arm64.tar.xz",
  "rootfsArchiveSha256": "REPLACE_WITH_64_HEX_SHA256",
  "prootExecutablePaths": ["bin/proot", "libexec/proot/loader"]
}
```

The PRoot ZIP must contain an executable at `bin/proot`. The signed optional
`prootExecutablePaths` list declares other executable support files such as
`libexec/proot/loader`; if omitted, only `bin/proot` is declared. Keep required
shared libraries in the same ZIP and validate their ELF interpreter and
dependencies on Android. A statically linked Android/Bionic PRoot build is preferred where
technically feasible. Do not package a generic Linux/glibc PRoot executable.

The rootfs archive must expand directly into the Debian root directory and
include `etc/os-release` identifying Debian, plus `usr/` and `bin/`.
Guest absolute symlinks are rewritten to safe rootfs-relative links during
extraction. Device nodes and FIFOs are not created; the guest receives Android
kernel interfaces through PRoot bind mounts.

## Signing

Generate an RSA key pair offline. Keep the private key in a controlled release
environment, never in Git, the APK, Gradle properties committed to source, or
CI logs. Put only the PEM public key into the protected build configuration.

Sign the exact manifest bytes with OpenSSL:

```bash
openssl dgst -sha256 -sign debian-release-private.pem \
  -out debian-environment.json.sig debian-environment.json
```

Publish the manifest and raw binary signature as separate HTTPS resources.
The Android app verifies RSA/SHA-256 over the exact downloaded manifest bytes
before parsing the JSON. Any whitespace or byte change after signing invalidates
the signature.

## Android build configuration

Set these Gradle properties or environment variables in the release build:

- `HERMES_DEBIAN_MANIFEST_URL`
- `HERMES_DEBIAN_SIGNATURE_URL`
- `HERMES_DEBIAN_PUBLIC_KEY_PEM`

Use a dedicated Debian release key, separate from the Android Hermes runtime
release key. Never reuse a private key across independent release channels.

## Release gates

Before signing a release:

1. Build PRoot from a reviewed source commit for Android `arm64-v8a`.
2. Record source commit, compiler, NDK, API level and build flags.
3. Audit the ELF header, interpreter, DT_NEEDED and exported symbols.
4. Run PRoot smoke tests on physical non-rooted Android devices.
5. Generate Debian 13 trixie arm64 rootfs using a reproducible documented process.
6. Record Debian snapshot/repository configuration and package inventory.
7. Test symlinks, hard links, package manager, DNS, TLS, and app lifecycle.
8. Compute SHA-256 only after artifacts are finalized.
9. Sign the manifest and publish immutable artifacts.
10. Build the APK with the trusted public key and manifest URLs; verify the
    installer on a clean device.

Do not publish placeholder hashes, example URLs, or an unsigned manifest.

# Debian + PRoot integration

## Implemented application path

The Android branch now includes:

- A signed Debian 13 (trixie) ARM64 environment manifest.
- Detached RSA/SHA-256 signature verification over the exact manifest bytes.
- HTTPS-only, redirect-disabled manifest and artifact downloads.
- SHA-256 verification for the PRoot ZIP and Debian TAR.XZ archives.
- Bounded TAR.XZ extraction with entry/expanded-size limits.
- Safe conversion of guest-absolute symlinks to rootfs-relative host symlinks.
- Hard-link validation, path traversal rejection and staged rootfs activation with rollback.
- PRoot launch arguments using a ProcessBuilder argument vector.
- Private `/root` and `/tmp` bind mounts plus Android `/dev`, `/proc` and `/sys`.
- Interactive terminal stdin, bounded output capture, stop and process cleanup.
- A System-screen installer gate and terminal readiness diagnostics.

The implementation is **not yet a runnable Debian distribution**. No signed PRoot ARM64 archive or signed Debian rootfs manifest is published in this repository, and no physical Android smoke test has been performed. The install action remains disabled unless a build is configured with a signed manifest URL, detached signature URL and trusted RSA public key.

## App-private filesystem layout

```text
noBackupFilesDir/debian/
  proot-bundle/
    bin/proot                 # signed Android ARM64 PRoot archive
  rootfs/                     # Debian 13 arm64 TAR.XZ extraction
    etc/os-release
    usr/
  debian-home/                # guest /root
  debian-tmp/                 # guest /tmp
  .hermes-debian-environment  # written only after both artifacts install
```

The Debian rootfs is mutable after installation because apt/dpkg need to write
inside it. The archive is verified before extraction and the previous rootfs is
preserved until the staged replacement is activated.

## Signed release manifest

Configure these Gradle properties or environment variables:

- `HERMES_DEBIAN_MANIFEST_URL`
- `HERMES_DEBIAN_SIGNATURE_URL`
- `HERMES_RUNTIME_PUBLIC_KEY_PEM`

The signature is a raw RSA/SHA-256 signature over the exact UTF-8 bytes of the
manifest. The public key is compiled into the app. Never put the private key
in this repository or in CI logs.

See [DEBIAN_RELEASE_PROTOCOL.md](DEBIAN_RELEASE_PROTOCOL.md) for the manifest
schema and signing instructions.

## PRoot launch contract

The command is an executable plus an argument vector. Guest commands are sent
to the interactive shell's stdin, not interpolated into the PRoot launch string.
PRoot's `-0` emulates UID 0 in the guest; it does not grant Android root or
bypass SELinux.

The terminal stays locked unless all of the following are true:

1. Signed environment completion marker exists.
2. PRoot executable exists and is executable.
3. Rootfs marker and Debian release metadata exist.
4. App-private home directory is writable.

## Required physical-device validation

Before publishing a release, test on non-rooted ARM64 devices across supported
Android versions:

- PRoot ELF interpreter, linked libraries and Android linker compatibility.
- PRoot ptrace behaviour under the target Android SELinux policy.
- `/bin/sh`, `/usr/bin/env`, `dpkg --print-architecture`.
- DNS, TLS certificates, apt repository access and `apt-get update`.
- Debian symlinks, hard links, package post-install scripts and filesystem permissions.
- Long-running process cancellation, app background/foreground transitions and low storage.
- Python, Node.js and Hermes agent subprocess execution only after their own Android compatibility work.

## Android limitations

- PRoot is user-space syscall translation; it is slower than native execution.
- There is no separate Linux kernel, systemd, kernel modules or true root privilege.
- Android background execution limits still apply.
- Only app-private paths are mounted by default. Do not expose broad shared storage.
- Device nodes and FIFOs are not recreated; Android kernel interfaces are bind-mounted.

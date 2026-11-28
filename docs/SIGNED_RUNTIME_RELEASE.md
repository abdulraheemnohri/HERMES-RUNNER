# Signed Android runtime release protocol

## Purpose

The APK is a small native Android host. On first launch it must download one
versioned ARM64 runtime bundle containing the Android/Bionic-compatible
userspace, Python runtime, native dependencies and the pinned original Hermes
Agent package.

The app accepts only a detached RSA/SHA-256 signature over the exact UTF-8
bytes of the release manifest. JSON is parsed only after signature validation.
The archive is then checked against the manifest SHA-256 by the bounded
RuntimePayloadInstaller before extraction.

## Manifest format

The manifest is JSON with these required fields:

- schemaVersion: integer, currently 1
- version: safe version label
- abi: arm64-v8a
- archiveUrl: HTTPS URL to a ZIP archive
- archiveSha256: 64 hexadecimal SHA-256 characters
- upstreamCommit: full 40-character NousResearch/hermes-agent commit SHA

Publish the manifest and its detached signature as two separate files. The
signature file contains raw RSA signature bytes, not Base64 text. Sign the
exact manifest file bytes using SHA256withRSA.

## Signing key handling

Generate an RSA-3072 or RSA-4096 release key in a secure offline environment.
Keep the private key outside this repository and store it only in the release
automation's protected secret store. Commit only the PEM-encoded public key
after review. Never put the private key in the APK, repository, CI logs, or
artifact bundle.

The verifier accepts the public key through dependency injection. This project
does not yet embed a production public key or point to a release URL.

## Runtime archive requirements

The ZIP must be built specifically for Android/Bionic and app-private storage.
It must not be a raw Termux .deb, a glibc Linux environment, or a generic
desktop virtual environment. Validate on physical arm64 Android hardware:

1. ELF interpreter and all DT_NEEDED libraries resolve in the APK process.
2. Python is in the upstream supported range (3.11 through 3.14).
3. Python stdlib imports, SSL certificates, sqlite, ctypes and subprocess work.
4. Child processes can execute from the app-private runtime directory.
5. Node.js and uv run if required by the pinned Hermes dependency set.
6. Hermes CLI starts and its one-shot chat smoke test completes with a provider.
7. No root, chroot, Docker daemon or separate Termux installation is required.

## Current release gate

No compatible payload, production public key, detached signature or tested
download URL is currently published. First-launch installation therefore
returns a clear blocked state rather than installing an unverified archive.

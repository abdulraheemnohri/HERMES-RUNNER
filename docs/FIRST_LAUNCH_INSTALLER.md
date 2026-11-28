# First-launch runtime installer configuration

The Compose app exposes a runtime installation panel. Installation is enabled
only when all three settings are present at build time:

- `HERMES_RUNTIME_MANIFEST_URL`: HTTPS URL of the signed JSON manifest.
- `HERMES_RUNTIME_SIGNATURE_URL`: HTTPS URL of the detached RSA signature.
- `HERMES_RUNTIME_PUBLIC_KEY_PEM`: production RSA public key PEM.

Supply them as Gradle properties or CI environment variables. Keep local
settings in the user's `~/.gradle/gradle.properties`; do not commit them.
The private signing key must never be included in the repository or APK.

No production release is currently configured. The installer is therefore
disabled in ordinary builds rather than downloading a placeholder artifact.
When configured, manifest verification, download, SHA-256 validation, ZIP
extraction and runtime descriptor checks execute on Dispatchers.IO. The UI
reports installation success or the concrete blocked reason.

A signed archive is not proof that its binaries can execute on Android. The
release must pass ELF interpreter/DT_NEEDED checks, Python stdlib and subprocess
tests, and the original Hermes CLI one-shot test on physical ARM64 devices
before these build settings are enabled in a public release.

# HERMES-RUNNER roadmap

## Completed host-side milestones
- Native Compose host and diagnostics.
- Runtime descriptor and archive integrity contract.
- Signed manifest verification and fail-closed installer gate.
- CLI launch-plan contract and chat UI.
- CI unit tests and debug APK artifacts.
- Runtime ZIP validator expanded for symlink, duplicate-entry, traversal and expanded-size checks.
- Host-side ELF architecture/path audit helper and runtime build procedure.

## Runtime release blockers
1. Produce relocatable ARM64 Android/Bionic CPython and dependency set.
2. Package Hermes Agent at a pinned upstream commit with dependency locks.
3. Audit native ELF dependency/interpreter paths and Python compatibility.
4. Build and validate a real runtime archive.
5. Sign the manifest with a production release key (never commit private keys).
6. Test installation, Hermes execution, tools and cancellation on physical Android hardware.
7. Publish archive, signed manifest, detached signature and checksum.

## Feature backlog after the core runtime
- Workspace picker restricted to app-owned folders and Storage Access Framework.
- Task history with export and retention settings.
- Provider configuration UI with encrypted secret storage.
- Permission prompts for tool integrations and dangerous actions.
- Runtime update/rollback UI after signed releases exist.
- Donation links and sustainability page.

See [Android runtime build procedure](ANDROID_RUNTIME_BUILD.md) for the staging contract and release gates.

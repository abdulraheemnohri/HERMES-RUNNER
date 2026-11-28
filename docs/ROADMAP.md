# HERMES-RUNNER roadmap

## Completed host-side milestones
- Native Compose host and diagnostics
- Runtime descriptor and archive integrity contract
- Signed manifest verification and fail-closed installer gate
- CLI launch-plan contract and chat UI
- CI unit tests and debug APK artifacts

## Runtime release blockers
1. Produce relocatable ARM64 Android/Bionic CPython and dependency set.
2. Package original Hermes Agent at a pinned upstream commit.
3. Audit native ELF dependency/interpreter paths and Python module compatibility.
4. Build a real runtime archive and validate its descriptor.
5. Sign the manifest with a production release key (never commit private keys).
6. Test installation, Hermes execution and cancellation on physical Android hardware.
7. Publish archive, signed manifest, detached signature and checksum.

## Next feature candidates
- Workspace picker restricted to app-owned folders and Storage Access Framework.
- Task history with export and retention settings.
- Provider configuration UI with encrypted secret storage.
- Permission prompts for tool integrations and dangerous actions.
- Runtime update/rollback UI after signed releases exist.
- Donation links and sustainability page after the core runtime is stable.

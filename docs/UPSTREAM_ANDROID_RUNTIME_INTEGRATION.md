# Upstream Android runtime integration assessment

Reviewed upstream repository: `NousResearch/hermes-agent`
Reviewed upstream main revision: `3ef8bf4f68c91dce2870eba5625426b32ac6ba58`

The upstream repository now contains a substantial Termux/Bionic build system
under `scripts/termux/`, including:

- `build_cpython.sh` and `termux_pkg_build.sh` for staging the pinned Bionic
  CPython package.
- `build_wheels.py` for building native wheels against the Bionic interpreter,
  retagging Android wheels, and performing offline completeness/import gates.
- `build_node.sh` and `build_uv.sh` for Node.js and uv payload components.
- `stage_payload.sh`, `stage_runtime_libs.py`, and `build_deb.sh` for
  assembling the Termux package payload.
- `validate_installed.py` for an installed-package smoke test, including
  Python stdlib imports, Hermes CLI, Node/npm, native wheel imports, and TUI.

The upstream project declares Python `>=3.11,<3.15`; its Termux wheel build
currently targets CPython 3.14.6 on Android/aarch64. Some dependencies have
Android-specific markers or documented build exclusions. The upstream
Termux build uses a digest-pinned `termux/termux-docker` container for
build-time native wheel compilation. This is a CI/build dependency, not a
runtime dependency that must be installed on the user's phone.

## Why the upstream .deb is not the app runtime

The Termux package is assembled for the Termux prefix
`/data/data/com.termux/files/usr` and its package manager lifecycle. Its
installed validation script expects the package under that prefix and
constructs PATH, LD_LIBRARY_PATH, PYTHONPATH and HERMES_RUNTIME_DIR around it.

HERMES-RUNNER has a different app UID and private directory. It cannot assume
that a Termux .deb can be extracted into `noBackupFilesDir` and run unchanged:
absolute prefix references, shared-library lookup paths, shebangs, package
scripts, symlinks, Android linker namespaces and executable-file policy all
need explicit validation or relocation. The project therefore must not
publish the upstream .deb as if it were a portable APK runtime.

## Required adaptation before release

1. Pin the upstream source to an immutable 40-character commit in the runtime
   release manifest; never build from a moving `main` branch.
2. Reuse upstream's dependency-resolution and Android wheel-build logic where
   licensing and build interfaces permit, but produce a dedicated
   app-private directory layout.
3. Rewrite or eliminate Termux-prefix assumptions in launchers and runtime
   configuration. Do not blindly rewrite binary strings.
4. Audit every ELF executable/shared object: ABI, interpreter, DT_NEEDED,
   RPATH/RUNPATH, Android API level and symbols.
5. Verify Python stdlib modules including `ssl`, `sqlite3`, `ctypes`,
   `bz2`, `lzma`, `readline`, and `subprocess`.
6. Verify all required native extension imports from the final app-private
   location, not merely from the upstream build container.
7. Verify Node.js and uv only if the pinned Hermes dependency/tool set requires
   them; keep optional tools out of the base payload when possible.
8. Run the upstream CLI help and non-interactive
   `hermes chat --query ... --oneshot` against the final app-private runtime
   on physical ARM64 Android devices.
9. Sign the final archive manifest only after the above gates pass.

## Current implementation boundary

The app already has signed-manifest verification, SHA-256 archive validation,
safe ZIP extraction, runtime descriptor checks, first-launch installer UI,
and a native chat surface. Those are host-side integration features. They do
not prove that a Bionic runtime archive has been built or that Hermes executes
on a Pixel 6. Production runtime download remains disabled until a genuine
app-private artifact and trusted public signing key exist.

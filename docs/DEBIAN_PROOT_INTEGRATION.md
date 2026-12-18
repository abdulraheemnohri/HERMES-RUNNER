# Debian + PRoot integration — engineering status

## Current milestone

The Android app now contains a PRoot launch-plan builder and unit tests for its
fail-closed behaviour and argument-vector construction.

This is **not yet an installable Debian environment**. The app does not ship a
PRoot executable or Debian rootfs, and the new launch planner is not connected
to the chat controller or terminal UI. It refuses to launch until both runtime
components and Debian release metadata exist.

## Filesystem layout

All mutable files stay in app-private storage:

```text
noBackupFilesDir/
  hermes-runtime/
    tools/proot/bin/proot       # future signed ARM64 artifact
filesDir/
  debian/
    rootfs/                     # future verified Debian rootfs
  debian-home/
  debian-tmp/
```

The Debian guest home and temporary directory are bind-mounted into the guest
at `/root` and `/tmp`. The rootfs itself is treated as immutable after
successful installation; package-manager changes happen inside that rootfs.

## Launch contract

`ProotDebianRuntime.createShellPlan()` returns an executable plus an argument
vector. It does not concatenate a shell command. User commands must remain
individual arguments; never interpolate a prompt into `sh -c`.

The command uses PRoot's fake-root mode (`-0`). This only emulates root
identity in the guest. It does not grant Android root, bypass SELinux, create a
new kernel, or make systemd/kernel modules available.

## Required before enabling installation

1. Build PRoot for Android arm64-v8a with a documented immutable source commit.
2. Audit ELF interpreter, DT_NEEDED libraries, Android API level and linker
   behaviour; smoke-test on physical non-rooted Android devices.
3. Publish PRoot in a signed, hash-pinned runtime artifact.
4. Obtain a Debian 13 arm64 rootfs from a documented trusted build process.
5. Verify archive signature/hash, ABI/architecture, release metadata and
   extraction limits before activation.
6. Extract tar metadata safely, including symlinks and hard links, while
   rejecting path traversal, device nodes, FIFOs and unsafe ownership/modes.
7. Keep installation staged and atomic; preserve the previous rootfs on failure.
8. Run guest smoke tests: `/bin/sh`, `/usr/bin/env`, `dpkg --print-architecture`,
   `apt-get update`, TLS, DNS, Python, Node.js and subprocess.
9. Only then enable Debian terminal and route Hermes into the Debian environment.

## Android constraints

- PRoot is a user-space ptrace-based translation layer; performance is lower
  than native execution and depends on kernel ptrace support and Android policy.
- No real root privileges or separate Linux kernel are provided.
- Android background execution limits still apply.
- Do not mount broad Android paths into Debian by default. Add explicit,
  user-approved workspace sharing only.
- Do not run package installation or arbitrary guest commands with elevated
  Android privileges; no such privileges are available to this app.

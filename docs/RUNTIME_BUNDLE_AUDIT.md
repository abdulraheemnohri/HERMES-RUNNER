# Runtime bundle pre-release audit

This audit is a packaging gate, not proof that binaries run on Android.

## Offline ZIP audit

On Windows 10 or Linux with Python 3:

```bash
python tools/validate_runtime_bundle.py runtime.zip --expected-commit <40-char-upstream-commit>
```

Checks:
- ZIP entry names, duplicate entries and traversal hazards
- root descriptor presence and size
- format/distribution/ABI and supported Python version
- pinned upstream commit
- declared executable paths exist in the archive

It intentionally does not extract or execute binaries. The Android installer remains disabled until the release archive is signed, native dependencies audited, and a physical ARM64 device test completes.

## Required device test checklist

- Install fresh APK and confirm runtime download is gated unless signed release configuration is supplied.
- Verify payload hash and signature failure paths; corrupted ZIP and interrupted download should not activate.
- Confirm executable permissions and interpreter launch from app-private storage.
- Probe Python modules: ssl, sqlite3, ctypes, subprocess, multiprocessing and pip.
- Audit ELF interpreter, DT_NEEDED and RPATH for every native executable/library.
- Run Hermes CLI one-shot using a configured provider and test cancellation.
- Confirm reinstall/rollback and app upgrade behavior.
- Test low-storage and offline-after-install cases.
- Capture device model, Android version, runtime commit, archive digest and test results.

Never mark the runtime as supported solely because ZIP validation or CI succeeded.

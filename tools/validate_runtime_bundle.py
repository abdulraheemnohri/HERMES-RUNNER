#!/usr/bin/env python3
"""Offline audit for HERMES-RUNNER runtime ZIPs; never executes payload binaries."""
import argparse
import hashlib
import json
import re
import sys
import zipfile
from pathlib import PurePosixPath

DESCRIPTOR = "hermes-runner-runtime.json"
COMMIT = re.compile(r"^[0-9a-fA-F]{40}$")
PYTHON = re.compile(r"^3\.(11|12|13|14)\.[0-9]+$")

def fail(message):
    print("FAIL:", message, file=sys.stderr)
    raise SystemExit(1)

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("archive")
    parser.add_argument("--expected-commit", required=True)
    args = parser.parse_args()
    if not COMMIT.fullmatch(args.expected_commit):
        fail("expected commit must be a full 40-character SHA")
    try:
        z = zipfile.ZipFile(args.archive)
    except Exception as exc:
        fail("cannot open ZIP: " + str(exc))
    names = z.namelist()
    if len(names) != len(set(names)):
        fail("duplicate archive entries")
    for name in names:
        p = PurePosixPath(name)
        if p.is_absolute() or any(x in ("", ".", "..") for x in p.parts) or "\\" in name:
            fail("unsafe ZIP path: " + name)
    if DESCRIPTOR not in names:
        fail("descriptor missing at archive root")
    if z.getinfo(DESCRIPTOR).file_size > 32768:
        fail("descriptor exceeds 32 KiB")
    try:
        d = json.loads(z.read(DESCRIPTOR))
    except Exception as exc:
        fail("descriptor JSON invalid: " + str(exc))
    required = ("formatVersion", "distribution", "abi", "pythonVersion",
                "pythonExecutable", "hermesExecutable", "upstreamCommit")
    if any(k not in d for k in required):
        fail("descriptor missing required fields")
    if d["formatVersion"] != 1 or d["distribution"] != "hermes-runner-android":
        fail("unsupported runtime format/distribution")
    if d["abi"] != "arm64-v8a":
        fail("only arm64-v8a is supported")
    if not PYTHON.fullmatch(d["pythonVersion"]):
        fail("Python version outside 3.11-3.14")
    if d["upstreamCommit"].lower() != args.expected_commit.lower():
        fail("upstream commit mismatch")
    executables = [d["pythonExecutable"], d["hermesExecutable"]]
    executables += [d.get(k) for k in ("nodeExecutable", "uvExecutable")]
    for path in filter(None, executables):
        if not isinstance(path, str) or path.startswith("/") or "\\" in path:
            fail("invalid executable path")
        parts = PurePosixPath(path).parts
        if not parts or any(p in ("", ".", "..") for p in parts):
            fail("unsafe executable path")
        if path not in names:
            fail("descriptor executable not present in archive: " + path)
    print("PASS: ZIP structure and descriptor contract")
    print("NOTE: this tool does not validate ELF dependencies or execute Android binaries.")

if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""Offline audit for HERMES-RUNNER runtime ZIPs; never executes payload binaries."""
import argparse, json, re, stat, sys, zipfile
from pathlib import PurePosixPath

DESCRIPTOR = "hermes-runner-runtime.json"
COMMIT = re.compile(r"^[0-9a-fA-F]{40}$")
PYTHON = re.compile(r"^3\.(11|12|13|14)\.[0-9]+$")
MAX_ARCHIVE = 1024 * 1024 * 1024
MAX_DESCRIPTOR = 32768

def fail(message):
    print("FAIL:", message, file=sys.stderr)
    raise SystemExit(1)

def safe_path(name):
    if not isinstance(name, str) or not name or "\\" in name:
        return False
    p = PurePosixPath(name)
    return not (p.is_absolute() or any(x in ("", ".", "..") for x in p.parts))

def audit(archive, expected_commit):
    if not COMMIT.fullmatch(expected_commit):
        fail("expected commit must be a full 40-character SHA")
    try: z = zipfile.ZipFile(archive)
    except Exception as exc: fail("cannot open ZIP: " + str(exc))
    with z:
        infos = z.infolist()
        names = [i.filename for i in infos]
        if len(names) != len(set(names)): fail("duplicate archive entries")
        total = 0
        for i in infos:
            if not safe_path(i.filename): fail("unsafe ZIP path: " + i.filename)
            total += i.file_size
            if i.file_size < 0 or i.file_size > MAX_ARCHIVE or total > MAX_ARCHIVE:
                fail("archive expanded size exceeds 1 GiB limit")
            if stat.S_ISLNK(i.external_attr >> 16):
                fail("symlink entries are not permitted: " + i.filename)
        if DESCRIPTOR not in names: fail("descriptor missing at archive root")
        if z.getinfo(DESCRIPTOR).file_size > MAX_DESCRIPTOR: fail("descriptor exceeds 32 KiB")
        try: d = json.loads(z.read(DESCRIPTOR))
        except Exception as exc: fail("descriptor JSON invalid: " + str(exc))
        if not isinstance(d, dict): fail("descriptor must be a JSON object")
        required = ("formatVersion", "distribution", "abi", "pythonVersion",
                    "pythonExecutable", "hermesExecutable", "upstreamCommit")
        if any(k not in d for k in required): fail("descriptor missing required fields")
        if type(d["formatVersion"]) is not int or d["formatVersion"] != 1:
            fail("unsupported runtime formatVersion")
        if d["distribution"] != "hermes-runner-android": fail("unsupported runtime distribution")
        if d["abi"] != "arm64-v8a": fail("only arm64-v8a is supported")
        if not isinstance(d["pythonVersion"], str) or not PYTHON.fullmatch(d["pythonVersion"]):
            fail("Python version outside 3.11-3.14")
        if not isinstance(d["upstreamCommit"], str) or d["upstreamCommit"].lower() != expected_commit.lower():
            fail("upstream commit mismatch")
        paths = [d["pythonExecutable"], d["hermesExecutable"]]
        paths.extend(d.get(k) for k in ("nodeExecutable", "uvExecutable"))
        for path in filter(None, paths):
            if not safe_path(path): fail("invalid executable path")
            if path not in names: fail("descriptor executable not present in archive: " + path)
            if z.getinfo(path).is_dir(): fail("declared executable is a directory: " + path)
    print("PASS: ZIP structure and descriptor contract")
    print("NOTE: this tool does not validate ELF dependencies or execute Android binaries.")

def main():
    p=argparse.ArgumentParser()
    p.add_argument("archive")
    p.add_argument("--expected-commit", required=True)
    a=p.parse_args()
    audit(a.archive,a.expected_commit)

if __name__ == "__main__": main()

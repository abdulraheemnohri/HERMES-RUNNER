import json
import stat
import os
import stat
import tempfile
import unittest
import zipfile
from tools.validate_runtime_bundle import audit

PIN = "3ef8bf4f68c91dce2870eba5625426b32ac6ba58"

def make_zip(entries=None, descriptor=None):
    if entries is None:
        entries = ["bin/python", "bin/hermes"]
    if descriptor is None:
        descriptor = {
            "formatVersion": 1, "distribution": "hermes-runner-android",
            "abi": "arm64-v8a", "pythonVersion": "3.12.2",
            "pythonExecutable": "bin/python", "hermesExecutable": "bin/hermes",
            "upstreamCommit": PIN,
        }
    tmp = tempfile.NamedTemporaryFile(delete=False, suffix=".zip")
    tmp.close()
    with zipfile.ZipFile(tmp.name, "w") as z:
        z.writestr("hermes-runner-runtime.json", json.dumps(descriptor))
        for name in entries:
            if name != "hermes-runner-runtime.json":
                z.writestr(name, b"placeholder")
    return tmp.name

class ValidatorTests(unittest.TestCase):
    def test_valid_bundle(self):
        p = make_zip()
        try: audit(p, PIN)
        finally: os.unlink(p)

    def test_rejects_wrong_commit(self):
        p = make_zip()
        try:
            with self.assertRaises(SystemExit): audit(p, "0" * 40)
        finally: os.unlink(p)

    def test_rejects_traversal(self):
        p = make_zip(["../escape", "bin/python", "bin/hermes"])
        try:
            with self.assertRaises(SystemExit): audit(p, PIN)
        finally: os.unlink(p)

    def test_rejects_missing_declared_executable(self):
        p = make_zip(["bin/python"])
        try:
            with self.assertRaises(SystemExit): audit(p, PIN)
        finally: os.unlink(p)

    def test_rejects_symlink_entry(self):
        p = tempfile.NamedTemporaryFile(delete=False, suffix=".zip")
        p.close()
        with zipfile.ZipFile(p.name, "w") as z:
            z.writestr("hermes-runner-runtime.json", json.dumps({
                "formatVersion": 1, "distribution": "hermes-runner-android",
                "abi": "arm64-v8a", "pythonVersion": "3.12.2",
                "pythonExecutable": "bin/python", "hermesExecutable": "bin/hermes",
                "upstreamCommit": PIN}))
            info = zipfile.ZipInfo("bin/link")
            info.external_attr = (stat.S_IFLNK | 0o777) << 16
            z.writestr(info, "target")
            z.writestr("bin/python", b"stub")
            z.writestr("bin/hermes", b"stub")
        try:
            with self.assertRaises(SystemExit): audit(p.name, PIN)
        finally: os.unlink(p.name)

    def test_rejects_absolute_path(self):
        p = make_zip(["/absolute", "bin/python", "bin/hermes"])
        try:
            with self.assertRaises(SystemExit): audit(p, PIN)
        finally: os.unlink(p)

    def test_rejects_invalid_python_version(self):
        d = {"formatVersion":1,"distribution":"hermes-runner-android",
             "abi":"arm64-v8a","pythonVersion":"3.10.8",
             "pythonExecutable":"bin/python","hermesExecutable":"bin/hermes",
             "upstreamCommit":PIN}
        p = make_zip(descriptor=d)
        try:
            with self.assertRaises(SystemExit): audit(p, PIN)
        finally: os.unlink(p)

if __name__ == "__main__":
    unittest.main()

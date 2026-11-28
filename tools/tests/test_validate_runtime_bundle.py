import json
import os
import stat
import tempfile
import unittest
import zipfile
from tools.validate_runtime_bundle import audit

PIN = "29bb2d d97b8e5bcda44d7e02ee2239a93afd5e58".replace(" ", "")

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

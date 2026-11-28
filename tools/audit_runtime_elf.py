#!/usr/bin/env python3
"""Audit staged Android runtime ELF files using host readelf; never executes payloads."""
import argparse, pathlib, re, subprocess, sys

EXPECTED_MACHINE = "AArch64"

def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("root", type=pathlib.Path)
    p.add_argument("--readelf", default="readelf")
    p.add_argument("--allow-system-needed", action="append", default=[])
    a = p.parse_args()
    root=a.root.resolve()
    if not root.is_dir():
        print("ERROR: runtime root is not a directory", file=sys.stderr); return 2
    files=list(root.rglob("*"))
    if any(x.is_symlink() for x in files):
        print("ERROR: symlinks in staged runtime are not permitted",file=sys.stderr); return 2
    elf_count=0; errors=[]
    for f in files:
        if not f.is_file(): continue
        try:
            result=subprocess.run([a.readelf,"-h",str(f)],capture_output=True,text=True,check=False)
        except FileNotFoundError:
            print("ERROR: readelf missing; install binutils",file=sys.stderr); return 2
        if result.returncode or "ELF" not in result.stdout: continue
        elf_count+=1
        if EXPECTED_MACHINE not in result.stdout:
            errors.append(f"{f.relative_to(root)}: not AArch64")
        dyn=subprocess.run([a.readelf,"-d",str(f)],capture_output=True,text=True,check=False)
        if dyn.returncode: errors.append(f"{f.relative_to(root)}: dynamic section audit failed"); continue
        for line in dyn.stdout.splitlines():
            m=re.search(r"\(NEEDED\).*\[(.*?)\]",line)
            if m and m.group(1) not in a.allow_system_needed:
                errors.append(f"{f.relative_to(root)}: unresolved policy dependency review required: {m.group(1)}")
            if "(RPATH)" in line or "(RUNPATH)" in line:
                value=re.search(r"\[(.*?)\]",line)
                if value and ("/data/data/com.termux" in value.group(1) or value.group(1).startswith("/")):
                    errors.append(f"{f.relative_to(root)}: non-relocatable absolute RPATH/RUNPATH")
    print(f"ELF files inspected: {elf_count}")
    if errors:
        for e in errors: print("FAIL:",e,file=sys.stderr)
        return 1
    print("PASS: ELF architecture and path policy (dependency names require manual allow-list review)")
    return 0

if __name__=="__main__":
    raise SystemExit(main())

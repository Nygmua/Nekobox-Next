#!/usr/bin/env python3
"""Verify OSS distribution APKs before publishing a GitHub release."""

import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess

ABIS = {"arm64-v8a", "armeabi-v7a", "x86_64", "x86"}
LEGACY_SIGNER = "1ceb5edeb82dd3e7517bf2b1da696f96110f23e66ade410200c76b5389ef82c2"


def command(tool, *args):
    return subprocess.check_output(
        [str(tool), *(str(arg) for arg in args)], encoding="utf-8", errors="replace"
    )


def inspect_apk(apk, tools):
    aapt = tools / ("aapt2.exe" if os.name == "nt" else "aapt2")
    signer = tools / ("apksigner.bat" if os.name == "nt" else "apksigner")
    badging = command(aapt, "dump", "badging", apk)
    package = re.search(
        r"^package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'",
        badging, re.MULTILINE,
    )
    abi = re.search(r"^native-code: '([^']+)'\s*$", badging, re.MULTILINE)
    certificates = re.findall(
        r"^Signer #\d+ certificate SHA-256 digest: ([a-fA-F0-9]{64})\s*$",
        command(signer, "verify", "--print-certs", apk), re.MULTILINE,
    )
    if package is None or abi is None or len(certificates) != 1:
        raise ValueError(f"Could not establish APK identity: {apk.name}")
    return {
        "package": package[1],
        "version_code": int(package[2]),
        "version_name": package[3],
        "abi": abi[1],
        "signer_sha256": certificates[0].lower(),
        "debuggable": "application-debuggable" in badging.splitlines(),
    }


def file_sha256(path):
    digest = hashlib.sha256()
    with path.open("rb") as apk:
        for block in iter(lambda: apk.read(1024 * 1024), b""):
            digest.update(block)
    return digest.hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk_dir", type=Path)
    parser.add_argument("--build-tools", type=Path, required=True)
    parser.add_argument("--previous-apk", type=Path, action="append", default=[])
    parser.add_argument("--commit")
    args = parser.parse_args()
    if args.commit is not None and re.fullmatch(r"[a-f0-9]{40}", args.commit) is None:
        parser.error("Expected a full Git commit SHA")

    project = Path(__file__).resolve().parents[1]
    metadata = dict(
        line.split("=", 1) for line in
        (project / "nb4a.properties").read_text(encoding="utf-8").splitlines()
        if "=" in line and not line.startswith("#")
    )
    expected_package = metadata["PACKAGE_NAME"]
    expected_signer = metadata["GITHUB_SIGNING_SHA256"]
    expected_code = int(metadata["VERSION_CODE"]) * 5
    expected_name = metadata["VERSION_NAME"]
    floor = int(metadata["GITHUB_VERSION_FLOOR"])
    previous_identities = {(expected_package, expected_signer)}
    # Only the first independent release may use the old signed app as its version floor.
    if (expected_package, expected_name, expected_code) == ("shixiaoheia.nekobox.next", "1.6.0", 300):
        previous_identities.add(("moe.nb4a.debug", LEGACY_SIGNER))
    for apk in args.previous_apk:
        previous = inspect_apk(apk.resolve(), args.build_tools)
        if (previous["package"], previous["signer_sha256"]) not in previous_identities:
            raise ValueError(f"Previous APK has a different package or signing identity: {apk.name}")
        floor = max(floor, previous["version_code"])
    if expected_code <= floor:
        raise ValueError(f"New versionCode {expected_code} must be higher than {floor}")

    files = {}
    for apk in sorted(args.apk_dir.resolve().glob("*.apk")):
        actual = inspect_apk(apk, args.build_tools)
        abi = actual["abi"]
        if (actual["package"] != expected_package or actual["signer_sha256"] != expected_signer
                or actual["version_code"] != expected_code or actual["version_name"] != expected_name
                or actual["debuggable"]):
            raise ValueError(f"Unexpected package, signing, version or debug mode: {apk.name}")
        if abi not in ABIS or abi in files:
            raise ValueError(f"Unexpected or repeated ABI: {abi}")
        files[abi] = {"name": apk.name, "size": apk.stat().st_size, "sha256": file_sha256(apk)}
        print(f"{abi}: {apk.name}, versionCode={expected_code}, signer and signature verified")

    if files.keys() != ABIS:
        raise ValueError(f"Missing ABI APKs: {', '.join(sorted(ABIS - files.keys()))}")
    manifest = {
        "package": expected_package, "version_code": expected_code, "version_name": expected_name,
        "signer_sha256": expected_signer, "commit": args.commit, "apks": files,
    }
    (args.apk_dir / "release-manifest.json").write_text(
        json.dumps(manifest, indent=2, sort_keys=True) + "\n", encoding="utf-8"
    )


if __name__ == "__main__":
    main()

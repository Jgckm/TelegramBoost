#!/usr/bin/env python3
"""Verify that the hook targets match supported Telegram 13.4.6 builds.

Supported builds:
  * Play build   : org.telegram.messenger      (74211) -> class j74
  * Website build: org.telegram.messenger.web  (74219) -> class l74

Checks the DEX layout that TelegramHook.kt depends on (fields and q()/r()
methods), the ConnectionsManager.init descriptor, and the built module APK's
Xposed entry and hook constants.
"""

from __future__ import annotations

import argparse
import glob
import hashlib
import os
import re
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TARGET_APK = ROOT / "Telegram - v13.4.6.apk"
MODULE_APK = ROOT / "app/build/outputs/apk/release/app-release.apk"
MODULE_PACKAGE = "dev.jgckm.telegramboost"

PROFILES = {
    "play": {
        "package": "org.telegram.messenger",
        "version_code": 74211,
        "sha256": "7c2e315dd71ca44bd17e32badb36fd21ae3d14d8e531c6c9e716b74e257dcdca",
        "descriptor": "Lj74;",
    },
    "website": {
        "package": "org.telegram.messenger.web",
        "version_code": 74219,
        "sha256": "aea96bd8cbd9149009215cace1f98665e52b7d46967ca2e1a29e57967a241520",
        "descriptor": "Ll74;",
    },
}

CLASS_FIELDS = {
    "f": "Z",
    "g": "B",
    "k0": "I",
    "j0": "I",
    "j": "Z",
    "r0": "Z",
    "e": "Z",
    "y": "Z",
    "n": "I",
    "o": "B",
    "p": "B",
    "q": "I",
    "J": "I",
}
CLASS_METHODS = {"q": "()V", "r": "()V"}
INIT_SIGNATURE = (
    "(IIILjava/lang/String;Ljava/lang/String;Ljava/lang/String;"
    "Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;"
    "Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;IJZZ)V"
)


def find_tool(name: str) -> str:
    candidates = []
    for home in (
        os.environ.get("ANDROID_HOME"),
        os.environ.get("ANDROID_SDK_ROOT"),
        str(Path.home() / "Android/Sdk"),
        str(Path.home() / ".local/opt/android-sdk"),
    ):
        if home:
            candidates += glob.glob(f"{home}/build-tools/*/{name}")
    if not candidates:
        sys.exit(f"error: {name} not found; set ANDROID_HOME to an installed Android SDK")
    return sorted(candidates)[-1]


def class_section(text: str, descriptor: str) -> str:
    marker = f"Class descriptor  : '{descriptor}'"
    lines = text.splitlines()
    start = next((i for i, line in enumerate(lines) if marker in line), None)
    if start is None:
        raise AssertionError(f"class {descriptor} not found")
    end = next(
        (i for i in range(start + 1, len(lines)) if lines[i].strip().startswith("Class #")),
        len(lines),
    )
    return "\n".join(lines[start:end])


def parse_fields(section: str) -> dict[str, str]:
    fields: dict[str, str] = {}
    part = section.split("Direct methods", 1)[0].split("Virtual methods", 1)[0]
    for match in re.finditer(
        r"name\s+: '([^']+)'\s*\n\s*type\s+: '([^']+)'\s*\n\s*access", part
    ):
        fields[match.group(1)] = match.group(2)
    return fields


def parse_methods(section: str) -> dict[str, list[str]]:
    methods: dict[str, list[str]] = {}
    for match in re.finditer(r"name\s+: '([^']+)'\s*\n\s*type\s+: '([^']+)'", section):
        methods.setdefault(match.group(1), []).append(match.group(2))
    return methods


def main() -> int:
    ok = True
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "target",
        nargs="?",
        default=str(TARGET_APK),
        help="Telegram APK to verify (default: ./Telegram - v13.4.6.apk)",
    )
    parser.add_argument(
        "--module",
        default=str(MODULE_APK),
        help="built module APK (default: app/build/outputs/apk/release/app-release.apk)",
    )
    args = parser.parse_args()
    target_apk = Path(args.target)
    module_apk = Path(args.module)

    if not target_apk.is_file():
        print(
            f"error: target APK not found: {target_apk}\n"
            "Pass the Telegram APK path: python3 tools/verify_targets.py /path/to/Telegram.apk",
            file=sys.stderr,
        )
        return 2

    actual_sha = hashlib.sha256(target_apk.read_bytes()).hexdigest()
    profile = next((p for p in PROFILES.values() if p["sha256"] == actual_sha), None)
    if profile is None:
        print(f"FAIL target SHA-256 is not a known Telegram 13.4.6 build: {actual_sha}")
        for name, p in PROFILES.items():
            print(f"     {name}: {p['sha256']} ({p['package']} / {p['version_code']})")
        return 1
    profile_name = next(name for name, p in PROFILES.items() if p is profile)
    print(
        f"ok   target SHA-256 {actual_sha[:16]}… "
        f"({profile_name}: {profile['package']} / {profile['version_code']})"
    )

    dexdump = find_tool("dexdump")
    target_descriptor = profile["descriptor"]
    with tempfile.TemporaryDirectory() as tmp:
        with zipfile.ZipFile(target_apk) as apk:
            dex_names = sorted(n for n in apk.namelist() if re.fullmatch(r"classes\d*\.dex", n))
            apk.extractall(tmp, members=dex_names)

        sections = {}
        for dex_name in dex_names:
            text = subprocess.run(
                [dexdump, str(Path(tmp) / dex_name)],
                check=True,
                capture_output=True,
            ).stdout.decode("utf-8", errors="ignore")
            for descriptor in (target_descriptor, "Lorg/telegram/tgnet/ConnectionsManager;"):
                if descriptor not in sections and f"'{descriptor}'" in text:
                    sections[descriptor] = class_section(text, descriptor)

    target_section = sections.get(target_descriptor)
    if target_section is None:
        print(f"FAIL class {target_descriptor} not found")
        return 1
    fields = parse_fields(target_section)
    for name, expected in CLASS_FIELDS.items():
        actual = fields.get(name)
        if actual != expected:
            print(f"FAIL {profile_name} field {name}: expected {expected}, got {actual}")
            ok = False
    methods = parse_methods(target_section)
    for name, expected in CLASS_METHODS.items():
        if expected not in methods.get(name, []):
            print(f"FAIL {profile_name} method {name}{expected}: got {methods.get(name)}")
            ok = False
    if ok:
        print(f"ok   {target_descriptor} fields and q()/r() layouts")

    cm = sections.get("Lorg/telegram/tgnet/ConnectionsManager;")
    if cm is None:
        print("FAIL class Lorg/telegram/tgnet/ConnectionsManager; not found")
        return 1
    cm_methods = parse_methods(cm)
    if INIT_SIGNATURE not in cm_methods.get("init", []):
        print(f"FAIL ConnectionsManager.init: got {cm_methods.get('init')}")
        ok = False
    else:
        print("ok   ConnectionsManager.init descriptor")

    if module_apk.exists():
        with zipfile.ZipFile(module_apk) as apk:
            entry = apk.read("assets/xposed_init").decode().strip()
            if entry != f"{MODULE_PACKAGE}.SpeedBoostModule":
                print(f"FAIL xposed_init: {entry}")
                ok = False
            blob = b"".join(
                apk.read(n) for n in apk.namelist() if re.fullmatch(r"classes\d*\.dex", n)
            )
            for needle in (
                # Exact DEX string-table encodings of the candidate class names.
                b"\x03j74\x00",
                b"\x03l74\x00",
                b"org.telegram.tgnet.ConnectionsManager",
                b"XSharedPreferences",
                b"update.json",
            ):
                if needle not in blob:
                    print(f"FAIL module DEX missing {needle!r}")
                    ok = False
        print("ok   module APK Xposed entry and constants")
    else:
        print(f"note module APK not built: {module_apk}")

    print("PASS" if ok else "FAILED")
    return 0 if ok else 1


if __name__ == "__main__":
    raise SystemExit(main())

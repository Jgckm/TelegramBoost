#!/usr/bin/env python3
"""Verify that the hook targets still match Telegram 13.4.6 (74211).

Checks the DEX layout that TelegramHook.kt depends on:
  * j74 fields and its q()/r() methods
  * ConnectionsManager.init descriptor
It also sanity-checks the built module APK's Xposed entry and constants.
"""

from __future__ import annotations

import glob
import hashlib
import os
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile
import argparse
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TARGET_APK = ROOT / "Telegram - v13.4.6.apk"
MODULE_APK = ROOT / "app/build/outputs/apk/release/app-release.apk"
TARGET_SHA256 = "7c2e315dd71ca44bd17e32badb36fd21ae3d14d8e531c6c9e716b74e257dcdca"
MODULE_PACKAGE = "dev.jgckm.telegramboost"

J74_FIELDS = {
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
J74_METHODS = {"q": "()V", "r": "()V"}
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
    if actual_sha != TARGET_SHA256:
        print(f"FAIL target SHA-256: {actual_sha}")
        ok = False
    else:
        print(f"ok   target SHA-256 {actual_sha[:16]}…")

    dexdump = find_tool("dexdump")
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
            for descriptor in ("Lj74;", "Lorg/telegram/tgnet/ConnectionsManager;"):
                key = descriptor
                if key not in sections and f"'{descriptor}'" in text:
                    sections[key] = class_section(text, descriptor)

    j74 = sections.get("Lj74;")
    if j74 is None:
        print("FAIL class Lj74; not found")
        return 1
    fields = parse_fields(j74)
    for name, expected in J74_FIELDS.items():
        actual = fields.get(name)
        if actual != expected:
            print(f"FAIL j74 field {name}: expected {expected}, got {actual}")
            ok = False
    methods = parse_methods(j74)
    for name, expected in J74_METHODS.items():
        if expected not in methods.get(name, []):
            print(f"FAIL j74 method {name}{expected}: got {methods.get(name)}")
            ok = False
    if ok:
        print("ok   j74 fields and q()/r() layouts")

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
                # DEX string-table encoding of the exact class name "j74"
                # (ULEB128 length + bytes + NUL). A raw "j74" substring also
                # matches unrelated Compose symbols such as "...RE3cj74".
                b"\x03j74\x00",
                b"org.telegram.tgnet.ConnectionsManager",
                b"XSharedPreferences",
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

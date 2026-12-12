#!/usr/bin/env python3
"""Bounded public-APK login smoke; no real accounts, registration or AI calls."""
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import time
import uuid
import zipfile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = "vn.foodmanagement.app.debug"
SDK = Path(os.environ.get("ANDROID_HOME", str(Path.home() / "Library/Android/sdk")))
SERIAL = os.environ.get("ANDROID_SERIAL") or json.loads(
    (ROOT / ".emulator/device.json").read_text()
)["serial"]
if not SERIAL.startswith("emulator-"):
    raise SystemExit("This helper only operates on a disposable emulator")
ADB = [str(SDK / "platform-tools/adb"), "-s", SERIAL]


def adb(*args):
    return subprocess.run(ADB + list(args), check=True, capture_output=True, timeout=30).stdout


def tree():
    adb("shell", "uiautomator", "dump", "/sdcard/food-public-smoke.xml")
    return ET.fromstring(adb("shell", "cat", "/sdcard/food-public-smoke.xml"))


def node(root, name):
    return next((n for n in root.iter("node") if n.get("resource-id") == PACKAGE + ":id/" + name), None)


def tap(element):
    if element is None:
        raise AssertionError("Expected login control not visible; no data cleared")
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", element.get("bounds")))
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))


def fill(name, value):
    element = node(tree(), name)
    tap(element)
    adb("shell", "input", "keyevent", "KEYCODE_MOVE_END")
    for _ in range(len(element.get("text", "")) + 2):
        adb("shell", "input", "keyevent", "KEYCODE_DEL")
    adb("shell", "input", "text", value)
    adb("shell", "input", "keyevent", "KEYCODE_BACK")


apk = ROOT / "app/build/outputs/apk/debug/app-debug.apk"
with zipfile.ZipFile(apk) as archive:
    dex = b"".join(archive.read(name) for name in archive.namelist() if name.endswith(".dex"))
for url in ("https://api.hminhtri.cloud/", "https://admin-api.hminhtri.cloud/"):
    if url.encode() not in dex:
        raise SystemExit("Build the public APK first; APK does not contain public endpoints")
output = ROOT / ".emulator/public-smoke"
output.mkdir(parents=True, exist_ok=True)
adb("install", "-r", "-t", str(apk))
adb("shell", "am", "force-stop", PACKAGE)
adb("shell", "am", "start", "-W", "-n", PACKAGE + "/vn.foodmanagement.app.LoginActivity")
identifier = "apk-smoke-" + uuid.uuid4().hex + "@example.invalid"
results = {}
for portal, control in (("user", "auth_user"), ("admin", "auth_admin")):
    tap(node(tree(), control))
    fill("auth_identifier", identifier)
    fill("auth_password", "Nonexistent-account-smoke-42")
    error = node(tree(), "auth_error")
    if error is not None and error.get("text"):
        raise AssertionError("Stale error visible before submit; cannot verify a fresh response")
    tap(node(tree(), "auth_submit"))
    deadline = time.monotonic() + 25
    while time.monotonic() < deadline:
        current = tree()
        error = node(current, "auth_error")
        message = "" if error is None else error.get("text", "")
        if message:
            if "Thông tin đăng nhập không đúng" not in message:
                raise AssertionError(f"{portal} did not return the expected auth rejection: {message}")
            results[portal] = "Public HTTPS login reached backend; nonexistent account rejected"
            (output / (portal + ".png")).write_bytes(adb("exec-out", "screencap", "-p"))
            break
        time.sleep(0.3)
    else:
        raise AssertionError(f"{portal}: timed out waiting for backend response")
results["apkSha256"] = hashlib.sha256(apk.read_bytes()).hexdigest()
(output / "result.json").write_text(json.dumps(results, indent=2) + "\n")
adb("shell", "rm", "/sdcard/food-public-smoke.xml")
print(json.dumps(results, ensure_ascii=False))

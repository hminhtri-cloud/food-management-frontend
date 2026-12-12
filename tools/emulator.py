#!/usr/bin/env python3
"""Isolated, headless Android test device. Never modifies a user's existing AVDs.

Downloads Google's AOSP ARM64 test image after verifying the repository checksum.
All generated files live in frontend/.emulator (gitignored).
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import socket
import shutil
import subprocess
import time
import urllib.request
import xml.etree.ElementTree as ET
import zipfile

ROOT = Path(__file__).resolve().parents[1]
WORK = ROOT / ".emulator"


def child(element, name):
    return next((x for x in element.iter() if x.tag.split("}")[-1] == name), None)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--sdk", default=os.environ.get("ANDROID_HOME", str(Path.home() / "Library/Android/sdk")))
    parser.add_argument("--stop", action="store_true")
    parser.add_argument("--partition-mb", type=int, default=2048)
    args = parser.parse_args()
    if args.partition_mb < 512 or args.partition_mb > 16384:
        parser.error("--partition-mb must be between 512 and 16384")
    sdk = Path(args.sdk)
    adb = str(sdk / "platform-tools/adb")
    state = WORK / "device.json"
    if args.stop:
        if state.exists():
            serial = json.loads(state.read_text())["serial"]
            subprocess.run([adb, "-s", serial, "emu", "kill"], check=False)
        return
    WORK.mkdir(parents=True, exist_ok=True)
    if state.exists():
        data = json.loads(state.read_text())
        result = subprocess.run([adb, "-s", data["serial"], "shell", "getprop", "sys.boot_completed"], capture_output=True, text=True)
        if result.returncode == 0 and result.stdout.strip() == "1":
            print(json.dumps(data))
            return
    free = shutil.disk_usage(WORK).free
    if free < 8 * 1024**3:
        raise RuntimeError(
            f"Android emulator needs at least 8 GiB free for userdata; available {free / 1024**3:.2f} GiB. "
            "No user files were removed. Free disk space or use ANDROID_SERIAL for an existing device."
        )
    system = next(WORK.glob("image/**/system.img"), None)
    api = 35
    if system is None:
        repository = "https://dl.google.com/android/repository/sys-img/android/"
        with urllib.request.urlopen(repository + "sys-img2-3.xml", timeout=60) as response:
            root = ET.fromstring(response.read())
        package = None
        for api in (35, 34):
            package = next((x for x in root.iter() if x.tag.split("}")[-1] == "remotePackage" and x.attrib.get("path") == f"system-images;android-{api};default;arm64-v8a"), None)
            if package is not None:
                break
        if package is None:
            raise RuntimeError("No supported ARM64 image in Google's SDK repository")
        complete = child(package, "complete")
        url = child(complete, "url").text
        checksum = child(complete, "checksum")
        expected = checksum.text.strip()
        algorithm = checksum.attrib.get("type", "sha1")
        archive = WORK / "image.zip"
        print("Downloading official Android test image:", url, flush=True)
        digest = hashlib.new(algorithm)
        with urllib.request.urlopen(repository + url, timeout=120) as response, archive.open("wb") as output:
            while True:
                block = response.read(1024 * 1024)
                if not block:
                    break
                digest.update(block)
                output.write(block)
        if digest.hexdigest().lower() != expected.lower():
            raise RuntimeError("Android image checksum mismatch")
        image_root = (WORK / "image").resolve()
        image_root.mkdir(exist_ok=True)
        with zipfile.ZipFile(archive) as image:
            for item in image.infolist():
                if not (image_root / item.filename).resolve().is_relative_to(image_root):
                    raise RuntimeError("Unexpected path in SDK archive")
            image.extractall(image_root)
        archive.unlink()
        system = next(image_root.rglob("system.img"))
    image_dir = system.parent
    avds = WORK / "avd"
    avd = avds / "BepNha.avd"
    avd.mkdir(parents=True, exist_ok=True)
    (avds / "BepNha.ini").write_text(f"avd.ini.encoding=UTF-8\npath={avd}\ntarget=android-{api}\n")
    config = {"AvdId": "BepNha", "avd.ini.displayname": "Bep Nha isolated tests", "abi.type": "arm64-v8a", "hw.cpu.arch": "arm64", "hw.cpu.ncore": "2", "hw.ramSize": "2048", "hw.keyboard": "yes", "hw.lcd.width": "1080", "hw.lcd.height": "1920", "hw.lcd.density": "420", "hw.gpu.enabled": "yes", "hw.gpu.mode": "swiftshader_indirect", "disk.dataPartition.size": "2G", "image.sysdir.1": str(image_dir) + "/", "tag.id": "default", "tag.display": "Default", "PlayStore.enabled": "false", "showDeviceFrame": "no"}
    (avd / "config.ini").write_text("\n".join(f"{key}={value}" for key, value in config.items()) + "\n")
    for port in range(5580, 5600, 2):
        with socket.socket() as test:
            try:
                test.bind(("127.0.0.1", port))
                break
            except OSError:
                continue
    env = {**os.environ, "ANDROID_AVD_HOME": str(avds), "ANDROID_HOME": str(sdk)}
    log = (WORK / "emulator.log").open("w")
    process = subprocess.Popen([str(sdk / "emulator/emulator"), "-avd", "BepNha", "-sysdir", str(image_dir), "-partition-size", str(args.partition_mb), "-no-window", "-no-audio", "-no-snapshot", "-no-boot-anim", "-gpu", "swiftshader_indirect", "-port", str(port)], env=env, stdout=log, stderr=subprocess.STDOUT, start_new_session=True)
    data = {"serial": f"emulator-{port}", "pid": process.pid}
    state.write_text(json.dumps(data))
    subprocess.run([adb, "-s", data["serial"], "wait-for-device"], timeout=180, check=True)
    for _ in range(90):
        result = subprocess.run([adb, "-s", data["serial"], "shell", "getprop", "sys.boot_completed"], capture_output=True, text=True)
        if result.stdout.strip() == "1":
            for key in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"):
                subprocess.run([adb, "-s", data["serial"], "shell", "settings", "put", "global", key, "0"], check=False)
            print(json.dumps(data))
            return
        if process.poll() is not None:
            raise RuntimeError("Emulator stopped; inspect .emulator/emulator.log")
        time.sleep(2)
    raise RuntimeError("Emulator boot timed out; inspect .emulator/emulator.log")


if __name__ == "__main__":
    main()

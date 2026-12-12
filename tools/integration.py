#!/usr/bin/env python3
"""Run real Android API/UI tests against isolated accounts in the local backend."""
import json
import os
from pathlib import Path
import subprocess
import re
import shlex

root = Path(__file__).resolve().parents[1]


def run(args):
    code = subprocess.run(args, cwd=root).returncode
    if code:
        raise RuntimeError("Integration step failed; see test reports and .emulator/backend.log")


try:
    # Deterministic AI transport exists only in the disposable Node fixture process.
    # Never spend real provider quota or require a production Gemini key in UI tests.
    os.environ["FOOD_E2E_AI_STUB"] = "1"
    device = os.environ.get("ANDROID_SERIAL")
    if not device:
        device = json.loads((root / ".emulator/device.json").read_text())["serial"]
    sdk = Path(os.environ.get("ANDROID_HOME", str(Path.home() / "Library/Android/sdk")))
    adb = [str(sdk / "platform-tools/adb"), "-s", device]
    run(["node", "tools/backend-fixture.cjs"])
    data = json.loads((root / ".emulator/backend.json").read_text())
    args = ["./gradlew", "--no-daemon", ":app:assembleDebug", ":app:assembleDebugAndroidTest", f"-PUSER_API_URL={data['userUrl']}", f"-PADMIN_API_URL={data['adminUrl']}"]
    run(args)
    run(adb + ["install", "--user", "0", "-r", "-t", "app/build/outputs/apk/debug/app-debug.apk"])
    run(adb + ["install", "--user", "0", "-r", "-t", "app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"])
    instrument = ["am", "instrument", "--user", "0", "-w", "-r"]
    target = os.environ.get("ANDROID_TEST_CLASS")
    if target:
        instrument += ["-e", "class", target]
    expected = int(os.environ.get("ANDROID_TEST_COUNT", "1" if target else "21"))
    for key, value in {"e2e": "1", "namespace": data["namespace"], "identifier": data["identifier"], "adminIdentifier": data["adminIdentifier"], "password": data["password"], "ingredientId": str(data["ingredientId"]), "ingredientName": data["ingredientName"], "recipeId": str(data["recipeId"])}.items():
        instrument += ["-e", key, value]
    instrument += ["-e", "plannerRecipeNames", json.dumps(data["plannerRecipeNames"])]
    for key in ["internationalRecipe", "internationalRecipeName", "sourceRecipe", "sourceRecipeName"]:
        instrument += ["-e", key, str(data[key])]
    instrument += ["vn.foodmanagement.app.debug.test/androidx.test.runner.AndroidJUnitRunner"]
    # Explicit user 0 avoids UTP's USER_CURRENT=-2 issue on some AOSP test images.
    result = subprocess.run(adb + ["shell", shlex.join(instrument)], cwd=root, text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=360)
    (root / ".emulator/instrumentation.txt").write_text(result.stdout)
    print(result.stdout)
    count = re.search(r"OK \((\d+) tests?\)", result.stdout)
    passed = len(re.findall(r"INSTRUMENTATION_STATUS_CODE: 0", result.stdout))
    if result.returncode or not count or int(count.group(1)) != expected or passed != expected or "FAILURES!!!" in result.stdout:
        raise RuntimeError(f"Android integration did not pass all {expected} tests; inspect .emulator/instrumentation.txt")
    images = root / ".emulator/screenshots"
    images.mkdir(exist_ok=True)
    subprocess.run(adb + ["pull", "/sdcard/Android/data/vn.foodmanagement.app.debug/files/screenshots/.", str(images)], cwd=root, check=False)
finally:
    subprocess.run(["node", "tools/backend-fixture.cjs", "--stop"], cwd=root, check=False)

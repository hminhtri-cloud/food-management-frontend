"""Read-only structural checks, usable without Java/Android Studio."""
from pathlib import Path
import re
import json
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "app/src/main"
JAVA = MAIN / "java/vn/foodmanagement/app"
ANDROID = "{http://schemas.android.com/apk/res/android}"
errors = []
for source in (ROOT / "app/src").rglob("*.java"):
    text = source.read_text()
    if "package vn.foodmanagement.app;" not in text:
        errors.append(f"Unexpected package: {source.relative_to(ROOT)}")
    if source.parent.name != "app":
        errors.append(f"Non-flat source path: {source.relative_to(ROOT)}")
    if re.search(r"vn\.foodmanagement\.app\.(core|features|Models)\b", text):
        errors.append(f"Old reference: {source.relative_to(ROOT)}")
    for layout in re.findall(r"(?<![\w.])R\.layout\.(\w+)", text):
        if not (MAIN / f"res/layout/{layout}.xml").is_file():
            errors.append(f"Missing layout {layout} in {source.name}")

manifest = ET.parse(MAIN / "AndroidManifest.xml").getroot()
application = manifest.find("application")
activities = set()
for element in application:
    if element.tag not in {"activity", "service", "receiver"}:
        continue
    name = element.get(ANDROID + "name")
    simple = name.rsplit(".", 1)[-1]
    if not (JAVA / f"{simple}.java").is_file():
        errors.append(f"Missing manifest class: {name}")
    if element.tag == "activity":
        activities.add(simple)
for source in JAVA.glob("*Activity.java"):
    if "abstract class" not in source.read_text() and source.stem not in activities:
        errors.append(f"Unregistered Activity: {source.stem}")
for layout in (MAIN / "res/layout").glob("*.xml"):
    ET.parse(layout)
for obsolete in ["BaseAuthActivity", "BaseCollectionFragment", "BaseFormActivity", "FeatureActivity"]:
    if (JAVA / f"{obsolete}.java").exists():
        errors.append(f"Generic screen host must not return: {obsolete}")
screen_map = json.loads((ROOT / "docs/activity-screen-map.json").read_text())
for kind in ["collections", "forms"]:
    for _, name, layout, *_ in screen_map[kind]:
        text = (JAVA / f"{name}.java").read_text()
        if "extends SessionActivity" not in text or "findViewById" not in text:
            errors.append(f"Screen must own its view bindings: {name}")
        if f"R.layout.activity_{layout}" not in text:
            errors.append(f"Screen must use its own XML: {name}")
        xml = (MAIN / f"res/layout/activity_{layout}.xml").read_text()
        if "toolbar" not in xml:
            errors.append(f"Empty screen shell: {layout}")
if errors:
    raise SystemExit("\n".join(errors))
print(f"OK: flat package, {len(activities)} registered Activities, valid XML and Java layout references.")

"""Verify offline inputs and app identity. --write refreshes the compact JSON only."""
import argparse
import json
from pathlib import Path
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
common = root / "composeApp/src/commonMain"
data = common / "composeResources/files"
inputs = root / "third_party/uad-data"
app = root / "androidApp"
app_id = "io.github.unicantalite.app"


def require(condition, message):
    if not condition:
        raise SystemExit(message)


def unique(pairs):
    result = dict(pairs)
    require(len(result) == len(pairs), "Duplicate JSON key")
    return result


def read(path):
    return json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=unique)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--write", action="store_true")
    args = parser.parse_args()
    require(f'applicationId = "{app_id}"' in (app / "build.gradle.kts").read_text(),
            "Unexpected application ID")
    constants = common / "kotlin/io/github/samolego/canta/Constants.kt"
    require(f'CANTA_PACKAGE_NAME = "{app_id}"' in constants.read_text(),
            "Self-protection ID mismatch")
    manifest = ET.parse(app / "src/main/AndroidManifest.xml")
    for permission in ("INTERNET", "ACCESS_NETWORK_STATE"):
        nodes = [p for p in manifest.findall("uses-permission")
                 if p.get("{http://schemas.android.com/apk/res/android}name")
                 == "android.permission." + permission]
        require(len(nodes) == 1 and nodes[0].get("{http://schemas.android.com/tools}node")
                == "remove", f"Expected removal of {permission}")
    rules = read(data / "safety_rules.json")["rules"]
    for rule in rules:
        require(rule["pkg"] and rule["scope"] and rule["status"] in
                {"SAFE", "RISKY", "CRITICAL"}, "Invalid safety rule")
    critical = {r["pkg"] for r in rules if r["status"] == "CRITICAL" and r["scope"] == "ALL"}
    require({"com.android.systemui", "com.miui.home"} <= critical, "Critical guard missing")
    packages = read(inputs / "bloat_list.json")
    descriptions = read(inputs / "bloat_descriptions.json")["descriptions"]
    require(len(packages) >= 100, "Missing package data")
    compact = {}
    translated = 0
    for name, item in packages.items():
        require(item["removal"] in {"Recommended", "Advanced", "Expert", "Unsafe"},
                f"Unknown risk level for {name}")
        text = descriptions.get(name)
        if isinstance(text, str) and text.strip():
            item["description"] = text
            translated += 1
        compact[name] = {k: v for k, v in item.items()
                         if k in ("description", "removal") and v is not None}
    require(translated > 0, "No translated descriptions")
    target = data / "lite_bloat.json"
    if args.write:
        target.write_text(json.dumps(compact, ensure_ascii=False, separators=(",", ":")),
                          encoding="utf-8")
    require(read(target) == compact, "Stale offline data. Review inputs, then run with --write")
    print(f"OK: {len(packages)} packages, {translated} localized, {len(rules)} rules")


if __name__ == "__main__":
    main()

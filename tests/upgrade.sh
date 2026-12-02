#!/usr/bin/env bash
# CI uses two builds with the same debug signing key on a disposable emulator.
set -euo pipefail
app=com.tenderintelligence.ai
prefs=shared_prefs/GemBrowserActivity.xml
adb install -r "$1"
adb shell am start -W -n "$app/.GemBrowserActivity"
adb shell am force-stop "$app"
adb shell run-as "$app" mkdir -p shared_prefs
adb shell "run-as $app sh -c 'cat > $prefs'" <<'XML'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map><string name="shortlisted_tenders">[{"bidId":"GEM/2026/B/300","title":"HP heater","trackingStage":"Quoted"}]</string><string name="gem_collected">[{"bidId":"GEM/2026/B/301","title":"SWAS cooler"}]</string></map>
XML
adb install -r "$2"
for launch in 1 2; do
  adb shell am start -W -n "$app/.GemBrowserActivity"
  adb shell am force-stop "$app"
  adb exec-out run-as "$app" cat "$prefs" | python3 -c '
import json, sys, xml.etree.ElementTree as ET
values = {node.attrib["name"]: node.text for node in ET.parse(sys.stdin).getroot()}
active = json.loads(values["shortlisted_tenders"])
assert [(bid["bidId"], bid["trackingStage"]) for bid in active] == [("GEM/2026/B/300","Quoted")]
assert any(row["bid"]["bidId"] == "GEM/2026/B/300" for row in json.loads(values["shortlist_history_v1"]))
'
done

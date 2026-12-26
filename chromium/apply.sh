#!/usr/bin/env bash
# Shriradhakrishnasharnam Informatics — Shri Software Ecosystem
# Copyright (C) 2026 B. R. Shriradhakrishnasharnam / Shriradhakrishnasharnam Informatics
# SPDX-License-Identifier: AGPL-3.0-or-later

set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SRC_DIR="${1:-${CHROMIUM_SRC:-src}}"
PATCH_DIR="${REPO_ROOT}/chromium/patches"
ICON_DIR="${REPO_ROOT}/assets/icons"

if [[ ! -d "${SRC_DIR}" ]]; then
  echo "ERROR: Chromium source directory not found: ${SRC_DIR}" >&2
  exit 1
fi

echo "==> Applying Shri Anveshaka patch series to ${SRC_DIR}"
shopt -s nullglob
PATCHES=("${PATCH_DIR}"/*.patch)
if [[ ${#PATCHES[@]} -eq 0 ]]; then
  echo "ERROR: No patches found in ${PATCH_DIR}" >&2
  exit 1
fi

for patch_file in "${PATCHES[@]}"; do
  name="$(basename "${patch_file}")"
  echo "  -> Checking ${name}"
  if patch -d "${SRC_DIR}" -p1 --reverse --dry-run --silent < "${patch_file}" >/dev/null 2>&1; then
    echo "     [skip] Already applied: ${name}"
    continue
  fi
  echo "  -> Applying ${name}"
  patch -d "${SRC_DIR}" -p1 --forward --batch < "${patch_file}"
done

RES_BASE_DIR="${SRC_DIR}/chrome/android/java/res_base"
RES_CHROMIUM_BASE_DIR="${SRC_DIR}/chrome/android/java/res_chromium_base"
BUILD_GN="${SRC_DIR}/chrome/android/BUILD.gn"

echo "==> Installing Shri Anveshaka saffron-vermilion Devanagari launcher icons"
for required_icon in \
  ic_launcher.xml \
  ic_launcher_round.xml \
  ic_launcher_background.xml \
  ic_launcher_foreground.xml; do
  if [[ ! -f "${ICON_DIR}/${required_icon}" ]]; then
    echo "ERROR: Required icon file missing: ${ICON_DIR}/${required_icon}" >&2
    exit 1
  fi
done

mkdir -p "${RES_BASE_DIR}/drawable" "${RES_CHROMIUM_BASE_DIR}/drawable"
cp -f "${ICON_DIR}/ic_launcher.xml" "${RES_BASE_DIR}/drawable/ic_launcher.xml"
cp -f "${ICON_DIR}/ic_launcher_round.xml" "${RES_BASE_DIR}/drawable/ic_launcher_round.xml"
cp -f "${ICON_DIR}/ic_launcher_background.xml" "${RES_CHROMIUM_BASE_DIR}/drawable/ic_launcher_background.xml"
cp -f "${ICON_DIR}/ic_launcher_foreground.xml" "${RES_CHROMIUM_BASE_DIR}/drawable/ic_launcher_foreground.xml"
echo "     [ok] Installed adaptive launcher icons into res_base and res_chromium_base"

echo "==> Configuring trilingual app_name (en, hi, sa) in res_chromium_base"
CHANNEL_XML="${RES_CHROMIUM_BASE_DIR}/values/channel_constants.xml"
if [[ -f "${CHANNEL_XML}" ]]; then
  sed -i 's|>Chromium<|>Shri Anveshaka<|g' "${CHANNEL_XML}"
  echo "     [ok] Updated ${CHANNEL_XML}"
else
  echo "ERROR: ${CHANNEL_XML} not found" >&2
  exit 1
fi

mkdir -p "${RES_CHROMIUM_BASE_DIR}/values-hi" "${RES_CHROMIUM_BASE_DIR}/values-sa"
cat > "${RES_CHROMIUM_BASE_DIR}/values-hi/shri_anveshaka_app_name.xml" <<'EOF'
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="app_name">श्री अन्वेषक</string>
</resources>
EOF

cat > "${RES_CHROMIUM_BASE_DIR}/values-sa/shri_anveshaka_app_name.xml" <<'EOF'
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="app_name">श्री अन्वेषकः</string>
</resources>
EOF

echo "==> Validating icon XMLs and registering new resources in chrome/android/BUILD.gn"
python3 - "${BUILD_GN}" "${RES_BASE_DIR}" "${RES_CHROMIUM_BASE_DIR}" <<'PYEOF'
import pathlib
import re
import sys
import xml.etree.ElementTree as ET

build_gn = pathlib.Path(sys.argv[1])
res_base = pathlib.Path(sys.argv[2])
res_chromium_base = pathlib.Path(sys.argv[3])

icon_files = [
    res_base / "drawable/ic_launcher.xml",
    res_base / "drawable/ic_launcher_round.xml",
    res_chromium_base / "drawable/ic_launcher_background.xml",
    res_chromium_base / "drawable/ic_launcher_foreground.xml",
]

for f in icon_files:
    ET.parse(f)

available_drawables = {
    p.stem
    for d in (res_base / "drawable", res_chromium_base / "drawable")
    if d.is_dir()
    for p in d.iterdir()
    if p.is_file()
}

for launcher in icon_files[:2]:
    xml_text = launcher.read_text(encoding="utf-8")
    for ref in re.findall(r"@drawable/([A-Za-z0-9_]+)", xml_text):
        if ref not in available_drawables:
            sys.exit(
                f"ERROR: {launcher.name} references @drawable/{ref}, which was not found "
                f"in res_base/drawable or res_chromium_base/drawable"
            )
    for color_ref in re.findall(r"@color/([A-Za-z0-9_]+)", xml_text):
        print(
            f"::warning::{launcher.name} references @color/{color_ref}; "
            f"ensure it is defined in chrome_base_module_resources or use an inline hex color."
        )

if not build_gn.is_file():
    sys.exit(f"ERROR: {build_gn} not found")

text = build_gn.read_text(encoding="utf-8")
target_hdr = 'android_resources("chrome_base_module_resources")'
anchor = '"java/res_base/drawable/ic_launcher_round.xml",'

hdr_idx = text.find(target_hdr)
if hdr_idx == -1:
    sys.exit("ERROR: android_resources(\"chrome_base_module_resources\") not found in chrome/android/BUILD.gn")

anchor_idx = text.find(anchor, hdr_idx)
if anchor_idx == -1:
    sys.exit(f"ERROR: {anchor} not found under chrome_base_module_resources in chrome/android/BUILD.gn")

entries = [
    '"java/res_chromium_base/drawable/ic_launcher_background.xml",',
    '"java/res_chromium_base/drawable/ic_launcher_foreground.xml",',
    '"java/res_chromium_base/values-hi/shri_anveshaka_app_name.xml",',
    '"java/res_chromium_base/values-sa/shri_anveshaka_app_name.xml",',
]

line_start = text.rfind("\n", 0, anchor_idx) + 1
indent = text[line_start:anchor_idx]
insert_pos = anchor_idx + len(anchor)

to_add = [entry for entry in entries if entry not in text]
if to_add:
    insertion = "".join(f"\n{indent}{entry}" for entry in to_add)
    text = text[:insert_pos] + insertion + text[insert_pos:]
    build_gn.write_text(text, encoding="utf-8")
    print(f"     [ok] Registered {len(to_add)} Shri Anveshaka resource(s) in {build_gn}")
else:
    print(f"     [skip] Shri Anveshaka resources already registered in {build_gn}")
PYEOF

echo "==> Shri Anveshaka patch application complete."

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

echo "==> Installing Shri Anveshaka saffron-vermilion Devanagari launcher icons"
CHROME_RES_DIR="${SRC_DIR}/chrome/android/java/res_chromium"
if [[ -d "${CHROME_RES_DIR}" ]]; then
  mkdir -p "${CHROME_RES_DIR}/drawable" "${CHROME_RES_DIR}/mipmap-anydpi-v26"
  cp -f "${ICON_DIR}/ic_launcher_background.xml" "${CHROME_RES_DIR}/drawable/ic_launcher_background.xml"
  cp -f "${ICON_DIR}/ic_launcher_foreground.xml" "${CHROME_RES_DIR}/drawable/ic_launcher_foreground.xml"
  cp -f "${ICON_DIR}/ic_launcher.xml" "${CHROME_RES_DIR}/mipmap-anydpi-v26/app_icon.xml"
  cp -f "${ICON_DIR}/ic_launcher_round.xml" "${CHROME_RES_DIR}/mipmap-anydpi-v26/app_round_icon.xml"
  echo "     [ok] Copied adaptive vector icons into ${CHROME_RES_DIR}"
fi

# Inject trilingual (en, hi, sa) Android app_name overrides cleanly
ensure_app_name_override() {
  local locale_dir="$1"
  local display_name="$2"
  local target_dir="${CHROME_RES_DIR}/${locale_dir}"
  mkdir -p "${target_dir}"
  cat > "${target_dir}/shri_anveshaka_strings.xml" <<EOF
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="app_name">${display_name}</string>
    <string name="shri_attribution">A Shriradhakrishnasharnam Informatics Initiative</string>
</resources>
EOF
}

if [[ -d "${CHROME_RES_DIR}" ]]; then
  ensure_app_name_override "values" "Shri Anveshaka"
  ensure_app_name_override "values-hi" "श्री अन्वेषक"
  ensure_app_name_override "values-sa" "श्री अन्वेषकः"
  # Localize attribution line for Hindi and Classical Sanskrit
  sed -i 's|A Shriradhakrishnasharnam Informatics Initiative|श्रीराधाकृष्णशरणम् इन्फॉर्मेटिक्स का एक उपक्रम|' \
    "${CHROME_RES_DIR}/values-hi/shri_anveshaka_strings.xml"
  sed -i 's|A Shriradhakrishnasharnam Informatics Initiative|श्रीराधाकृष्णशरणम् इन्फॉर्मेटिक्स इत्यस्य उपक्रमः|' \
    "${CHROME_RES_DIR}/values-sa/shri_anveshaka_strings.xml"
  echo "     [ok] Wrote trilingual app_name & attribution overrides (en, hi, sa)"
fi

echo "==> Shri Anveshaka patch application complete."

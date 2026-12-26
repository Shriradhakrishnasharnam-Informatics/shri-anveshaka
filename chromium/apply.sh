#!/usr/bin/env bash
# Shriradhakrishnasharnam Informatics — Shri Software Ecosystem
# Copyright (C) 2026 B. R. Shriradhakrishnasharnam / Shriradhakrishnasharnam Informatics
# SPDX-License-Identifier: AGPL-3.0-or-later

set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SRC_DIR="${1:-${CHROMIUM_SRC:-src}}"
PATCH_DIR="${REPO_ROOT}/chromium/patches"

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

# Override app_name directly inside Chromium's existing tracked channel_constants.xml
# so GN/aapt2 picks it up without duplicate-resource or unregistered-file failures.
echo "==> Updating Chromium Android channel_constants.xml display name to Shri Anveshaka"
UPDATED_CHANNEL_FILES=0
for res_root in \
  "${SRC_DIR}/chrome/android/java/res_chromium" \
  "${SRC_DIR}/chrome/android/java/res_chromium_base"; do
  channel_xml="${res_root}/values/channel_constants.xml"
  if [[ -f "${channel_xml}" ]]; then
    sed -i 's|>Chromium<|>Shri Anveshaka<|g' "${channel_xml}"
    echo "     [ok] Updated ${channel_xml}"
    UPDATED_CHANNEL_FILES=$((UPDATED_CHANNEL_FILES + 1))
  fi
done
if [[ ${UPDATED_CHANNEL_FILES} -eq 0 ]]; then
  echo "::warning::No channel_constants.xml found to override app_name."
fi

echo "==> Shri Anveshaka patch application complete."

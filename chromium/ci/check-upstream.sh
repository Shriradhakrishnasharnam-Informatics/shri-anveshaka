#!/usr/bin/env bash
# Shriradhakrishnasharnam Informatics — Shri Software Ecosystem
# Copyright (C) 2026 B. R. Shriradhakrishnasharnam / Shriradhakrishnasharnam Informatics
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Queries ChromiumDash for latest Android Stable release, compares against
# chromium/chromium.pin, and runs a fast (<30s) patch --dry-run health check
# against Chromium Gitiles raw files at the candidate version.

set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
PIN_FILE="${REPO_ROOT}/chromium/chromium.pin"
PATCH_DIR="${REPO_ROOT}/chromium/patches"
OUT_ENV="${GITHUB_OUTPUT:-}"
API_URL="https://chromiumdash.appspot.com/fetch_releases?channel=Stable&platform=Android&num=1"
GITILES_BASE="https://chromium.googlesource.com/chromium/src/+/refs/tags"

# shellcheck disable=SC1090
source "${PIN_FILE}"
OLD_VERSION="${CHROMIUM_VERSION}"
OLD_MILESTONE="${CHROMIUM_MILESTONE}"

echo "==> Current pin: ${OLD_VERSION} (M${OLD_MILESTONE})"
RESPONSE="$(curl -fsSL --max-time 20 "${API_URL}")"
NEW_VERSION="$(echo "${RESPONSE}" | jq -r '.[0].version // empty')"
NEW_MILESTONE="$(echo "${RESPONSE}" | jq -r '.[0].milestone // empty')"

if [[ -z "${NEW_VERSION}" || -z "${NEW_MILESTONE}" ]]; then
  echo "ERROR: Failed to parse ChromiumDash response." >&2
  exit 1
fi

echo "==> Latest upstream Android Stable: ${NEW_VERSION} (M${NEW_MILESTONE})"

UPDATE_AVAILABLE="false"
UPDATE_TYPE="none"
if [[ "${NEW_VERSION}" != "${OLD_VERSION}" ]]; then
  UPDATE_AVAILABLE="true"
  if [[ "${NEW_MILESTONE}" != "${OLD_MILESTONE}" ]]; then
    UPDATE_TYPE="major"
  else
    UPDATE_TYPE="minor"
  fi
fi

# Fast Patch-Health Dry-Run Check against Chromium Gitiles (fetches only touched files)
PATCH_HEALTH="ok"
PATCH_REPORT=""
TMP_TREE="$(mktemp -d)"
trap 'rm -rf "${TMP_TREE}"' EXIT

mapfile -t TOUCHED_FILES < <(
  awk '
    /^--- a\// { prev = substr($0, 7); next }
    /^--- \/dev\/null/ { prev = ""; next }
    /^\+\+\+ b\// { if (prev != "") print prev; prev = "" }
  ' "${PATCH_DIR}"/*.patch 2>/dev/null | sort -u
)

echo "==> Running fast Gitiles patch dry-run for ${#TOUCHED_FILES[@]} touched upstream files at tag ${NEW_VERSION}"
FETCHED_COUNT=0
MISSING_FILES=()
for rel_path in "${TOUCHED_FILES[@]}"; do
  dest="${TMP_TREE}/${rel_path}"
  mkdir -p "$(dirname "${dest}")"
  raw_url="${GITILES_BASE}/${NEW_VERSION}/${rel_path}?format=TEXT"
  if curl -fsSL --max-time 12 "${raw_url}" | base64 -d > "${dest}" 2>/dev/null && [[ -s "${dest}" ]]; then
    FETCHED_COUNT=$((FETCHED_COUNT + 1))
  else
    rm -f "${dest}"
    MISSING_FILES+=("${rel_path}")
  fi
done

if [[ ${#MISSING_FILES[@]} -gt 0 ]]; then
  PATCH_HEALTH="conflict"
  PATCH_REPORT+="Missing or unreachable upstream files at ${NEW_VERSION}: ${MISSING_FILES[*]}"$'\n'
fi

for patch_file in "${PATCH_DIR}"/*.patch; do
  pname="$(basename "${patch_file}")"
  if dry_out="$(patch -d "${TMP_TREE}" -p1 --dry-run --batch --fuzz=0 < "${patch_file}" 2>&1)"; then
    PATCH_REPORT+="[PASS] ${pname}"$'\n'
  else
    PATCH_HEALTH="conflict"
    PATCH_REPORT+="[FAIL] ${pname}: ${dry_out}"$'\n'
  fi
done

echo "==> Summary"
echo "UPDATE_AVAILABLE=${UPDATE_AVAILABLE}"
echo "UPDATE_TYPE=${UPDATE_TYPE}"
echo "OLD_VERSION=${OLD_VERSION}"
echo "NEW_VERSION=${NEW_VERSION}"
echo "NEW_MILESTONE=${NEW_MILESTONE}"
echo "PATCH_HEALTH=${PATCH_HEALTH}"
echo "FETCHED_FILES=${FETCHED_COUNT}/${#TOUCHED_FILES[@]}"
echo "${PATCH_REPORT}"

if [[ -n "${OUT_ENV}" ]]; then
  {
    echo "UPDATE_AVAILABLE=${UPDATE_AVAILABLE}"
    echo "UPDATE_TYPE=${UPDATE_TYPE}"
    echo "OLD_VERSION=${OLD_VERSION}"
    echo "NEW_VERSION=${NEW_VERSION}"
    echo "NEW_MILESTONE=${NEW_MILESTONE}"
    echo "PATCH_HEALTH=${PATCH_HEALTH}"
    echo "PATCH_REPORT<<EOF"
    echo "${PATCH_REPORT}"
    echo "EOF"
  } >> "${OUT_ENV}"
fi

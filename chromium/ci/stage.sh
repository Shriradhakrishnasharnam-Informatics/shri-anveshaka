#!/usr/bin/env bash
# Shriradhakrishnasharnam Informatics — Shri Software Ecosystem
# Copyright (C) 2026 B. R. Shriradhakrishnasharnam / Shriradhakrishnasharnam Informatics
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Resumable multi-stage Chromium Desktop-Android build helper for GitHub Actions
# free ubuntu-24.04 runners (~4h45m per-stage time budget, zstd chunk checkpoints).

set -euo pipefail

ACTION="${1:-compile}"
REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
WORK_DIR="${CHROMIUM_WORK_DIR:-${RUNNER_TEMP:-/tmp}/chromium-build}"
SRC_DIR="${WORK_DIR}/src"
DEPOT_TOOLS="${WORK_DIR}/depot_tools"
OUT_DIR="${SRC_DIR}/out/Release"
TARGET_CPU="${TARGET_CPU:-arm64}"
BUDGET_SECONDS="${STAGE_BUDGET_SECONDS:-17100}" # 4 hours 45 minutes
CHUNK_SIZE="${CHECKPOINT_CHUNK_SIZE:-1500M}"

# shellcheck disable=SC1090
source "${REPO_ROOT}/chromium/chromium.pin"

reclaim_disk_space() {
  echo "==> Reclaiming disk space on ubuntu-24.04 runner"
  df -h /
  sudo rm -rf /usr/share/dotnet /usr/local/lib/android/sdk/ndk/* \
    /opt/ghc /usr/local/.ghcup /usr/local/share/boost \
    /usr/share/swift /opt/hostedtoolcache/CodeQL 2>/dev/null || true
  sudo apt-get clean || true
  df -h /
}

ensure_depot_tools() {
  mkdir -p "${WORK_DIR}"
  if [[ ! -d "${DEPOT_TOOLS}" ]]; then
    git clone --depth=1 https://chromium.googlesource.com/chromium/tools/depot_tools.git "${DEPOT_TOOLS}"
  fi
  export PATH="${DEPOT_TOOLS}:${PATH}"
  export DEPOT_TOOLS_UPDATE=1
  "${DEPOT_TOOLS}/ensure_bootstrap"
  gclient --version
  if [[ ! -f "${DEPOT_TOOLS}/python3_bin_reldir.txt" ]]; then
    echo "ERROR: depot_tools bootstrap failed (python3_bin_reldir.txt missing in ${DEPOT_TOOLS})" >&2
    exit 1
  fi
}

stage_fetch() {
  reclaim_disk_space
  ensure_depot_tools

  echo "==> Shallow-fetching Chromium tag ${CHROMIUM_VERSION} (Android Desktop-Android)"
  cat > "${WORK_DIR}/.gclient" <<'EOF'
solutions = [
  {
    "name": "src",
    "url": "https://chromium.googlesource.com/chromium/src.git",
    "managed": False,
    "custom_deps": {},
    "custom_vars": {
      "checkout_pgo_profiles": False,
      "checkout_android": True,
    },
  },
]
target_os = ["android"]
EOF

  (
    cd "${WORK_DIR}"
    gclient sync --no-history --shallow --revision "src@refs/tags/${CHROMIUM_VERSION}" -j"$(nproc)"
  )

  if [[ -f "${SRC_DIR}/build/install-build-deps.sh" ]]; then
    sudo bash "${SRC_DIR}/build/install-build-deps.sh" --android --no-prompt
  fi

  bash "${REPO_ROOT}/chromium/apply.sh" "${SRC_DIR}"

  mkdir -p "${OUT_DIR}"
  cp -f "${REPO_ROOT}/chromium/args.gn" "${OUT_DIR}/args.gn"
  if [[ "${TARGET_CPU}" != "arm64" ]]; then
    sed -i "s|^target_cpu = \"arm64\"|target_cpu = \"${TARGET_CPU}\"|" "${OUT_DIR}/args.gn"
  fi

  (
    cd "${SRC_DIR}"
    gn gen "${OUT_DIR}"
  )
  echo "==> Stage 1 (fetch + patch + gn gen) complete."
}

stage_compile() {
  ensure_depot_tools
  mkdir -p "${OUT_DIR}"

  local build_status="complete"
  set +e
  (
    cd "${SRC_DIR}"
    timeout --signal=INT "${BUDGET_SECONDS}" autoninja -C "${OUT_DIR}" chrome_public_apk
  )
  local rc=$?
  set -e

  if [[ ${rc} -eq 124 || ${rc} -eq 130 ]]; then
    build_status="incomplete"
    echo "==> Stage budget reached (rc=${rc}); preparing checkpoint."
  elif [[ ${rc} -ne 0 ]]; then
    echo "ERROR: autoninja failed with exit code ${rc}" >&2
    exit "${rc}"
  fi

  local apk_file="${OUT_DIR}/apks/ChromePublic.apk"
  if [[ "${build_status}" == "complete" && -f "${apk_file}" ]]; then
    echo "BUILD_COMPLETE=true" >> "${GITHUB_OUTPUT:-/dev/null}"
    echo "==> Build complete! Output: ${apk_file}"
  else
    echo "BUILD_COMPLETE=false" >> "${GITHUB_OUTPUT:-/dev/null}"
    echo "==> Checkpoint required."
  fi
}

stage_pack_checkpoint() {
  local ckpt_dir="${WORK_DIR}/checkpoint"
  rm -rf "${ckpt_dir}"
  mkdir -p "${ckpt_dir}"
  echo "==> Compressing ${OUT_DIR} with zstd and splitting into ${CHUNK_SIZE} chunks"
  tar -C "${SRC_DIR}" -cf - out/Release | zstd -T0 -3 | split -b "${CHUNK_SIZE}" - "${ckpt_dir}/out-release.tar.zst.part-"
  ls -lh "${ckpt_dir}"
}

stage_restore_checkpoint() {
  local ckpt_dir="${1:-${WORK_DIR}/checkpoint}"
  if compgen -G "${ckpt_dir}/out-release.tar.zst.part-*" >/dev/null; then
    echo "==> Restoring out/Release checkpoint from ${ckpt_dir}"
    mkdir -p "${SRC_DIR}"
    cat "${ckpt_dir}"/out-release.tar.zst.part-* | zstd -d -T0 | tar -C "${SRC_DIR}" -xf -
  fi
}

stage_sign_and_checksum() {
  local in_apk="${OUT_DIR}/apks/ChromePublic.apk"
  local dist_dir="${REPO_ROOT}/dist"
  local out_apk="${dist_dir}/ShriAnveshaka-${CHROMIUM_VERSION}-arm64-v8a.apk"
  local aligned_apk="${dist_dir}/aligned.apk"
  mkdir -p "${dist_dir}"

  if [[ ! -f "${in_apk}" ]]; then
    echo "ERROR: Built APK not found at ${in_apk}" >&2
    exit 1
  fi

  local build_tools
  build_tools="$(find "${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}/build-tools" -maxdepth 1 -mindepth 1 | sort -V | tail -n 1)"
  "${build_tools}/zipalign" -f -p 4 "${in_apk}" "${aligned_apk}"

  if [[ -n "${KEYSTORE_B64:-}" && -n "${KEYSTORE_PASSWORD:-}" && -n "${KEY_ALIAS:-}" && -n "${KEY_PASSWORD:-}" ]]; then
    echo "==> Signing APK with permanent release keystore from GitHub Secrets"
    local ks_path="${WORK_DIR}/release.keystore"
    echo "${KEYSTORE_B64}" | base64 -d > "${ks_path}"
    "${build_tools}/apksigner" sign \
      --ks "${ks_path}" \
      --ks-pass "env:KEYSTORE_PASSWORD" \
      --ks-key-alias "${KEY_ALIAS}" \
      --key-pass "env:KEY_PASSWORD" \
      --out "${out_apk}" \
      "${aligned_apk}"
    rm -f "${ks_path}"
  else
    echo "::warning::Release signing secrets (KEYSTORE_B64, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD) are not configured; falling back to a temporary debug keystore. Configure permanent secrets so future updates install over existing user data!"
    local dbg_ks="${WORK_DIR}/debug.keystore"
    keytool -genkeypair -v -keystore "${dbg_ks}" -storepass android -keypass android \
      -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
      -dname "CN=Shri Anveshaka Debug,O=Shriradhakrishnasharnam Informatics,C=IN"
    "${build_tools}/apksigner" sign \
      --ks "${dbg_ks}" \
      --ks-pass pass:android \
      --ks-key-alias androiddebugkey \
      --key-pass pass:android \
      --out "${out_apk}" \
      "${aligned_apk}"
    rm -f "${dbg_ks}"
  fi

  rm -f "${aligned_apk}"
  (
    cd "${dist_dir}"
    sha256sum "$(basename "${out_apk}")" | tee SHA256SUMS.txt
  )
  ls -lh "${dist_dir}"
}

case "${ACTION}" in
  reclaim) reclaim_disk_space ;;
  fetch) stage_fetch ;;
  compile) stage_compile ;;
  pack) stage_pack_checkpoint ;;
  restore) stage_restore_checkpoint "${2:-}" ;;
  sign) stage_sign_and_checksum ;;
  *)
    echo "Usage: $0 {reclaim|fetch|compile|pack|restore [dir]|sign}" >&2
    exit 1
    ;;
esac

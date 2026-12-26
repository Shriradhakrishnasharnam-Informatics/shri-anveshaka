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
WORK_DIR="${WORK_DIR%/}"
SRC_DIR="${WORK_DIR}/src"
DEPOT_TOOLS="${WORK_DIR}/depot_tools"
OUT_DIR="${SRC_DIR}/out/Release"
RESUME_CKPT_DIR="${WORK_DIR}/checkpoint"
TARGET_CPU="${TARGET_CPU:-arm64}"
BUDGET_SECONDS="${STAGE_BUDGET_SECONDS:-17100}" # 4 hours 45 minutes
CHUNK_SIZE="${CHECKPOINT_CHUNK_SIZE:-1500M}"

# shellcheck disable=SC1090
source "${REPO_ROOT}/chromium/chromium.pin"

has_checkpoint_chunks() {
  local dir="$1"
  [[ -d "${dir}" ]] && compgen -G "${dir}/out-release.tar.zst.part-*" >/dev/null
}

compute_config_hash() {
  {
    echo "TARGET_CPU=${TARGET_CPU}"
    echo "CHROMIUM_VERSION=${CHROMIUM_VERSION}"
    sha256sum "${REPO_ROOT}/chromium/chromium.pin" \
              "${REPO_ROOT}/chromium/args.gn" \
              "${REPO_ROOT}/chromium/apply.sh"
  } | sha256sum | awk '{print $1}'
}

clamp_source_timestamps() {
  local epoch="$1"
  echo "==> Aligning source timestamps in ${SRC_DIR} to epoch ${epoch} (excluding out/ and .git/)"
  # -h adjusts symlinks without touching targets; -c avoids creating files.
  find "${SRC_DIR}" \
    \( -path "${SRC_DIR}/out" -o -name ".git" \) -prune \
    -o -not -type d -exec touch -h -c -d "@${epoch}" -- {} + \
    || echo "::warning::Some files under ${SRC_DIR} could not have their timestamps adjusted."
}

print_checkpoint_state() {
  echo "==> Checkpoint contents in ${OUT_DIR}:"
  ls -lh "${OUT_DIR}/build.ninja" "${OUT_DIR}/args.gn" \
         "${OUT_DIR}"/.siso_fs_state* \
         "${OUT_DIR}/.ninja_deps" "${OUT_DIR}/.ninja_log" \
         "${OUT_DIR}"/.checkpoint_* 2>/dev/null || true
  local file_count
  file_count="$(find "${OUT_DIR}" -type f 2>/dev/null | wc -l || echo 0)"
  echo "    Total files in out/Release: ${file_count}"
}

reclaim_disk_space() {
  echo "==> Reclaiming disk space on ubuntu-24.04 runner"
  df -h /
  # Keep /usr/local/lib/android/sdk/build-tools and system JDK intact for zipalign/apksigner/keytool.
  sudo rm -rf \
    /usr/share/dotnet \
    /usr/local/lib/android/sdk/ndk/* \
    /usr/local/lib/android/sdk/emulator \
    /usr/local/lib/android/sdk/system-images \
    /usr/local/lib/android/sdk/cmake \
    /opt/ghc /usr/local/.ghcup /usr/local/share/boost \
    /usr/share/swift /opt/hostedtoolcache/CodeQL \
    /opt/az /usr/share/miniconda /usr/local/julia* 2>/dev/null || true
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
  if [[ ! -f "${DEPOT_TOOLS}/python3_bin_reldir.txt" ]]; then
    echo "ERROR: depot_tools bootstrap failed (python3_bin_reldir.txt missing in ${DEPOT_TOOLS})" >&2
    exit 1
  fi
}

stage_fetch() {
  local has_ckpt="false"
  if has_checkpoint_chunks "${RESUME_CKPT_DIR}"; then
    has_ckpt="true"
  fi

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

  if [[ "${has_ckpt}" == "true" ]]; then
    echo "==> Checkpoint chunks detected in ${RESUME_CKPT_DIR}; skipping gn gen and deferring timestamp alignment to restore step."
    return 0
  fi

  local src_epoch
  src_epoch="$(date +%s)"
  clamp_source_timestamps "${src_epoch}"
  # Sleep 1s so generated build.ninja and outputs are strictly newer than src_epoch.
  sleep 1

  mkdir -p "${OUT_DIR}"
  cp -f "${REPO_ROOT}/chromium/args.gn" "${OUT_DIR}/args.gn"
  if [[ "${TARGET_CPU}" != "arm64" ]]; then
    sed -i "s|^target_cpu = \"arm64\"|target_cpu = \"${TARGET_CPU}\"|" "${OUT_DIR}/args.gn"
  fi

  echo "${src_epoch}" > "${OUT_DIR}/.checkpoint_src_epoch"
  compute_config_hash > "${OUT_DIR}/.checkpoint_config_hash"

  (
    cd "${SRC_DIR}"
    gn gen "${OUT_DIR}"
  )
  echo "==> Stage 1 (fetch + patch + gn gen) complete (src_epoch=${src_epoch})."
}

stage_restore_checkpoint() {
  local ckpt_dir="${1:-${RESUME_CKPT_DIR}}"
  if ! has_checkpoint_chunks "${ckpt_dir}"; then
    echo "==> No checkpoint chunks found in ${ckpt_dir}; starting from current out/Release."
    return 0
  fi

  echo "==> Restoring out/Release checkpoint from ${ckpt_dir}"
  rm -rf "${OUT_DIR}"
  mkdir -p "${SRC_DIR}"
  # GNU tar auto-detects PAX/POSIX headers and restores nanosecond mtimes + dotfiles.
  cat "${ckpt_dir}"/out-release.tar.zst.part-* | zstd -d | tar -C "${SRC_DIR}" -xf -

  # Reclaim downloaded chunk space before autoninja runs.
  rm -rf "${ckpt_dir}"

  if [[ ! -f "${OUT_DIR}/build.ninja" ]]; then
    echo "::error::Restored checkpoint is missing ${OUT_DIR}/build.ninja."
    exit 1
  fi

  if [[ -f "${OUT_DIR}/.checkpoint_config_hash" ]]; then
    local saved_hash current_hash
    saved_hash="$(cat "${OUT_DIR}/.checkpoint_config_hash")"
    current_hash="$(compute_config_hash)"
    if [[ "${saved_hash}" != "${current_hash}" ]]; then
      echo "::error::Build config (chromium.pin, args.gn, apply.sh, or TARGET_CPU) changed since checkpoint was created (saved=${saved_hash:0:12}, current=${current_hash:0:12}). Start a fresh Stage 1 build with empty checkpoint_run_id."
      exit 1
    fi
  else
    echo "::warning::Legacy checkpoint has no .checkpoint_config_hash; assuming matching args.gn/pin."
  fi

  local src_epoch=""
  if [[ -f "${OUT_DIR}/.checkpoint_src_epoch" ]]; then
    src_epoch="$(cat "${OUT_DIR}/.checkpoint_src_epoch")"
  fi

  if [[ ! "${src_epoch}" =~ ^[0-9]+$ || "${src_epoch}" -le 0 ]]; then
    local bn_mtime args_mtime
    bn_mtime="$(stat -c %Y "${OUT_DIR}/build.ninja")"
    src_epoch="${bn_mtime}"
    if [[ -f "${OUT_DIR}/args.gn" ]]; then
      args_mtime="$(stat -c %Y "${OUT_DIR}/args.gn")"
      if [[ "${args_mtime}" -lt "${src_epoch}" ]]; then
        src_epoch="${args_mtime}"
      fi
    fi
    src_epoch=$(( src_epoch - 1 ))
    echo "${src_epoch}" > "${OUT_DIR}/.checkpoint_src_epoch"
    echo "::warning::Legacy checkpoint missing .checkpoint_src_epoch; derived fallback epoch=${src_epoch}."
  fi

  clamp_source_timestamps "${src_epoch}"
  touch "${OUT_DIR}/.checkpoint_resumed"
  print_checkpoint_state
}

check_resume_progress() {
  if [[ "${SKIP_RESUME_CHECK:-false}" == "true" ]]; then
    echo "==> SKIP_RESUME_CHECK=true; skipping dry-run gate."
    return 0
  fi

  local dryrun_log="${WORK_DIR}/autoninja-dryrun.log"
  local dry_rc=0
  echo "==> Running autoninja dry-run check to confirm checkpoint is actually reused..."
  set +e
  (
    cd "${SRC_DIR}"
    timeout 300 autoninja -C "${OUT_DIR}" -n chrome_public_apk > "${dryrun_log}" 2>&1
  )
  dry_rc=$?
  set -e

  grep -E 'no work to do|nothing to do|rebuild manifest|schedule pending:|build start:|[0-9]+/[0-9]+' "${dryrun_log}" | tail -n 10 || true

  if [[ ${dry_rc} -eq 124 ]]; then
    echo "::warning::Dry-run check timed out after 300s; continuing without blocking."
    rm -f "${dryrun_log}"
    return 0
  elif [[ ${dry_rc} -ne 0 ]]; then
    echo "::warning::Dry-run exited with rc=${dry_rc}; last 20 lines:"
    tail -n 20 "${dryrun_log}" || true
    rm -f "${dryrun_log}"
    return 0
  fi

  local triggered_manifest="false"
  if grep -q "rebuild manifest" "${dryrun_log}"; then
    triggered_manifest="true"
    echo "==> Dry-run stopped at manifest regeneration; continuing with restored Siso state."
  fi

  local remaining=""
  if grep -qiE 'no work to do|nothing to do' "${dryrun_log}"; then
    remaining="0"
  else
    local start_line ready_n pending_n sched_line
    start_line="$(grep -E 'build start: Ready [0-9]+ Pending [0-9]+' "${dryrun_log}" | tail -n 1 || true)"
    if [[ -n "${start_line}" ]]; then
      ready_n="$(echo "${start_line}" | sed -nE 's/.*Ready ([0-9]+) Pending ([0-9]+).*/\1/p')"
      pending_n="$(echo "${start_line}" | sed -nE 's/.*Ready ([0-9]+) Pending ([0-9]+).*/\2/p')"
      if [[ "${ready_n}" =~ ^[0-9]+$ && "${pending_n}" =~ ^[0-9]+$ ]]; then
        local sum=$(( ready_n + pending_n ))
        if [[ ${sum} -gt 10 ]] || [[ "${triggered_manifest}" == "false" ]]; then
          remaining="${sum}"
        fi
      fi
    fi

    if [[ -z "${remaining}" && "${triggered_manifest}" == "false" ]]; then
      sched_line="$(grep -E 'schedule pending:[0-9]+\+ready:[0-9]+' "${dryrun_log}" | tail -n 1 || true)"
      if [[ -n "${sched_line}" ]]; then
        pending_n="$(echo "${sched_line}" | sed -nE 's/.*pending:([0-9]+)\+ready:([0-9]+).*/\1/p')"
        ready_n="$(echo "${sched_line}" | sed -nE 's/.*pending:([0-9]+)\+ready:([0-9]+).*/\2/p')"
        if [[ "${pending_n}" =~ ^[0-9]+$ && "${ready_n}" =~ ^[0-9]+$ ]]; then
          remaining=$(( pending_n + ready_n ))
        fi
      fi
    fi

    if [[ -z "${remaining}" ]]; then
      local first_prog d_n t_n
      first_prog="$(grep -m 1 -oE '^[[:space:]]*\[[0-9]+/[0-9]+\]' "${dryrun_log}" | tr -d '[:space:][]' || true)"
      if [[ -n "${first_prog}" ]]; then
        d_n="${first_prog%/*}"
        t_n="${first_prog#*/}"
        if [[ "${d_n}" =~ ^[0-9]+$ && "${t_n}" =~ ^[0-9]+$ ]]; then
          remaining=$(( t_n - d_n ))
        fi
      fi
    fi
  fi

  rm -f "${dryrun_log}"

  if [[ -z "${remaining}" ]]; then
    echo "==> Dry-run did not expose post-manifest edge count; proceeding."
    return 0
  fi

  local prev_remaining=""
  if [[ -f "${OUT_DIR}/.checkpoint_last_remaining" ]]; then
    prev_remaining="$(cat "${OUT_DIR}/.checkpoint_last_remaining")"
  fi

  echo "==> Resume check: remaining=${remaining} (previous_remaining=${prev_remaining:-unknown})"
  if [[ "${prev_remaining}" =~ ^[0-9]+$ && "${prev_remaining}" -gt 0 && "${remaining}" -ge "${prev_remaining}" ]]; then
    echo "::error::Checkpoint did NOT reduce work (remaining=${remaining} >= previous=${prev_remaining}). Stopping early to avoid wasting ~5h. Start a fresh Stage 1 build or inspect timestamp/Siso state."
    exit 1
  elif [[ -z "${prev_remaining}" && "${remaining}" -ge 143000 ]]; then
    echo "::error::Legacy checkpoint still schedules ${remaining} edges (>= 95% of ~150,717 full graph). Stopping early instead of burning ~5h. Run a fresh Stage 1 build with the fixed stage.sh."
    exit 1
  fi
}

stage_compile() {
  ensure_depot_tools
  mkdir -p "${OUT_DIR}"

  if [[ -f "${OUT_DIR}/.checkpoint_resumed" ]]; then
    check_resume_progress
    rm -f "${OUT_DIR}/.checkpoint_resumed"
  fi

  local compile_log="${WORK_DIR}/autoninja-compile.log"
  local build_status="complete"
  set +e
  (
    cd "${SRC_DIR}"
    timeout --signal=INT --kill-after=120s "${BUDGET_SECONDS}" \
      autoninja -C "${OUT_DIR}" chrome_public_apk 2>&1 | tee "${compile_log}"
    exit "${PIPESTATUS[0]}"
  )
  local rc=$?
  set -e

  local start_prog end_prog end_done end_total end_rem=""
  start_prog="$(grep -m 1 -oE '^[[:space:]]*\[[0-9]+/[0-9]+\]' "${compile_log}" | tr -d '[:space:]' || true)"
  end_prog="$(grep -oE '^[[:space:]]*\[[0-9]+/[0-9]+\]' "${compile_log}" | tail -n 1 | tr -d '[:space:]' || true)"
  if [[ -n "${end_prog}" ]]; then
    end_done="$(echo "${end_prog}" | tr -d '[]' | cut -d/ -f1)"
    end_total="$(echo "${end_prog}" | tr -d '[]' | cut -d/ -f2)"
    if [[ "${end_done}" =~ ^[0-9]+$ && "${end_total}" =~ ^[0-9]+$ ]]; then
      end_rem=$(( end_total - end_done ))
      echo "${end_rem}" > "${OUT_DIR}/.checkpoint_last_remaining"
      echo "${end_prog}" > "${OUT_DIR}/.checkpoint_last_progress"
    fi
  fi
  rm -f "${compile_log}"

  {
    echo "### Compile Progress (${TARGET_CPU})"
    echo "- **Started:** \`${start_prog:-unknown}\`"
    echo "- **Ended:** \`${end_prog:-unknown}\`"
    echo "- **Remaining:** \`${end_rem:-unknown}\` (exit code \`${rc}\`)"
  } >> "${GITHUB_STEP_SUMMARY:-/dev/null}"

  if [[ ${rc} -eq 124 || ${rc} -eq 130 ]]; then
    build_status="incomplete"
    echo "==> Stage budget reached (rc=${rc}, last=${end_prog:-unknown}); preparing checkpoint."
  elif [[ ${rc} -ne 0 ]]; then
    echo "ERROR: autoninja failed with exit code ${rc}" >&2
    if [[ -f "${OUT_DIR}/siso_output" ]]; then
      echo "=== Last 120 lines of ${OUT_DIR}/siso_output ===" >&2
      tail -n 120 "${OUT_DIR}/siso_output" >&2 || true
    fi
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
  if [[ ! -d "${OUT_DIR}" || ! -f "${OUT_DIR}/build.ninja" ]]; then
    echo "::error::Cannot pack checkpoint: ${OUT_DIR}/build.ninja is missing."
    exit 1
  fi

  local ckpt_dir="${RESUME_CKPT_DIR}"
  rm -rf "${ckpt_dir}"
  mkdir -p "${ckpt_dir}"

  print_checkpoint_state
  df -h /
  echo "==> Compressing ${OUT_DIR} with POSIX tar (preserving nanosecond mtimes) + zstd into ${CHUNK_SIZE} chunks"
  tar --format=posix -C "${SRC_DIR}" -cf - out/Release | zstd -T0 -3 | split -b "${CHUNK_SIZE}" - "${ckpt_dir}/out-release.tar.zst.part-"

  if ! has_checkpoint_chunks "${ckpt_dir}"; then
    echo "::error::No checkpoint chunks were created in ${ckpt_dir}."
    exit 1
  fi
  ls -lh "${ckpt_dir}"
}

stage_sign_and_checksum() {
  local in_apk="${OUT_DIR}/apks/ChromePublic.apk"
  local dist_dir="${REPO_ROOT}/dist"
  local abi="arm64-v8a"
  case "${TARGET_CPU}" in
    arm64) abi="arm64-v8a" ;;
    arm)   abi="armeabi-v7a" ;;
    x64)   abi="x86_64" ;;
    *)     abi="${TARGET_CPU}" ;;
  esac
  local out_apk="${dist_dir}/ShriAnveshaka-${CHROMIUM_VERSION}-${abi}.apk"
  local aligned_apk="${dist_dir}/aligned.apk"
  mkdir -p "${dist_dir}"

  if [[ ! -f "${in_apk}" ]]; then
    echo "ERROR: Built APK not found at ${in_apk}" >&2
    exit 1
  fi

  local build_tools
  build_tools="$(ls -d "${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}/build-tools"/* 2>/dev/null | sort -V | tail -n 1 || true)"
  if [[ -z "${build_tools}" || ! -x "${build_tools}/zipalign" || ! -x "${build_tools}/apksigner" ]]; then
    echo "::error::Android SDK build-tools (zipalign/apksigner) not found under ${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}/build-tools."
    exit 1
  fi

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

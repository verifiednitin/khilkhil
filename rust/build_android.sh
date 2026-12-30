#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
CRATE_MANIFEST="${ROOT_DIR}/rust/ramji_core/Cargo.toml"
JNI_LIBS_DIR="${ROOT_DIR}/app/src/main/jniLibs"
HOST_LIB_DIR="${ROOT_DIR}/rust/ramji_core/target/host-jvm"

# Locate Android NDK (prefers ANDROID_NDK_HOME / ANDROID_NDK_ROOT, else newest under SDK)
NDK_DIR="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
if [[ -z "${NDK_DIR}" ]]; then
  SDK_BASE="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/opt/android-sdk}}"
  if [[ -d "${SDK_BASE}/ndk" ]]; then
    NDK_DIR="$(ls -d "${SDK_BASE}"/ndk/* 2>/dev/null | sort -V | tail -n 1 || true)"
  fi
fi

if [[ -z "${NDK_DIR}" || ! -d "${NDK_DIR}" ]]; then
  echo "ERROR: Android NDK not found. Set ANDROID_NDK_HOME or install NDK via sdkmanager." >&2
  exit 1
fi

TOOLCHAIN_BIN="${NDK_DIR}/toolchains/llvm/prebuilt/linux-x86_64/bin"
if [[ ! -d "${TOOLCHAIN_BIN}" ]]; then
  echo "ERROR: NDK LLVM bin directory missing: ${TOOLCHAIN_BIN}" >&2
  exit 1
fi

echo "Using Android NDK: ${NDK_DIR}"

build_abi() {
  local rust_target="$1"
  local android_abi="$2"
  local clang_prefix="$3"

  local linker="${TOOLCHAIN_BIN}/${clang_prefix}26-clang"
  local ar="${TOOLCHAIN_BIN}/llvm-ar"
  local env_upper
  env_upper="$(echo "${rust_target}" | tr '[:lower:]-' '[:upper:]_')"

  export "CARGO_TARGET_${env_upper}_LINKER=${linker}"
  export "AR_${rust_target//-/_}=${ar}"
  export "CC_${rust_target//-/_}=${linker}"

  echo "--> Building ramji_core for ${android_abi} (${rust_target})"
  cargo build --release --manifest-path "${CRATE_MANIFEST}" --target "${rust_target}"

  mkdir -p "${JNI_LIBS_DIR}/${android_abi}"
  cp "${ROOT_DIR}/rust/ramji_core/target/${rust_target}/release/libramji_core.so" \
     "${JNI_LIBS_DIR}/${android_abi}/libramji_core.so"
}

build_abi "aarch64-linux-android" "arm64-v8a" "aarch64-linux-android"
build_abi "armv7-linux-androideabi" "armeabi-v7a" "armv7a-linux-androideabi"
build_abi "x86_64-linux-android" "x86_64" "x86_64-linux-android"

echo "--> Building host JVM library for JUnit JNI integration tests"
cargo build --release --manifest-path "${CRATE_MANIFEST}"
mkdir -p "${HOST_LIB_DIR}"
cp "${ROOT_DIR}/rust/ramji_core/target/release/libramji_core.so" \
   "${HOST_LIB_DIR}/libramji_core.so"

ls -lh "${JNI_LIBS_DIR}"/*/libramji_core.so "${HOST_LIB_DIR}/libramji_core.so"

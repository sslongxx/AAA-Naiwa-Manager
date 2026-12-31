#!/usr/bin/env bash
# 编译 Rust 桥接层为 Android 动态库，并放进 app/src/main/jniLibs/<abi>/。
# 用法：scripts/build-rust.sh [arm64-v8a|x86_64 ...]（缺省两个 ABI 都编）
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ANDROID_HOME="${ANDROID_HOME:-/opt/android-sdk}"
NDK="${ANDROID_NDK_HOME:-$(ls -d "$ANDROID_HOME"/ndk/* 2>/dev/null | sort -V | tail -1)}"
API=26
HOST_TAG="linux-x86_64"
BIN="$NDK/toolchains/llvm/prebuilt/$HOST_TAG/bin"

if [[ ! -d "$BIN" ]]; then
  echo "找不到 NDK 工具链：$BIN（请设置 ANDROID_NDK_HOME 或先安装 NDK）" >&2
  exit 1
fi

ABIS=("$@")
if [[ ${#ABIS[@]} -eq 0 ]]; then
  ABIS=(arm64-v8a x86_64)
fi

cd "$ROOT/rust"

# 上游 v0.15.2 的 arke-core 只在 target_os = "linux" 下声明 libc，而 Android 同属 unix，
# vcs/sqlite.rs 的 dlopen 分支在 Android 目标会因找不到 libc 而编译失败。这里给 cargo 拉取的
# 固定提交的 Cargo.toml 追加 Android 的 libc 依赖（只改本机 cargo 缓存，不改上游仓库；上游修复后可删）。
REV="$(sed -n 's/.*rev = "\([0-9a-f]\{40\}\)".*/\1/p' Cargo.toml | head -1)"
if [[ -n "$REV" ]]; then
  cargo fetch --locked >/dev/null 2>&1 || cargo fetch >/dev/null 2>&1 || true
  while IFS= read -r manifest; do
    [[ -z "$manifest" ]] && continue
    if ! grep -q 'target_os = "android"' "$manifest"; then
      cat >> "$manifest" <<'TOML'

# 本仓库构建补丁：Android 同属 unix，vcs/sqlite.rs 的 dlopen 分支需要 libc（上游只为 Linux 声明）。
[target.'cfg(target_os = "android")'.dependencies]
libc.workspace = true
TOML
    fi
  done < <(find "${CARGO_HOME:-$HOME/.cargo}/git/checkouts" -path "*/${REV:0:7}/crates/core/Cargo.toml" 2>/dev/null)
fi

for abi in "${ABIS[@]}"; do
  case "$abi" in
    arm64-v8a)
      target="aarch64-linux-android"
      cc="aarch64-linux-android${API}-clang"
      upper="AARCH64"
      ;;
    x86_64)
      target="x86_64-linux-android"
      cc="x86_64-linux-android${API}-clang"
      upper="X86_64"
      ;;
    *)
      echo "不支持的 ABI：$abi" >&2
      exit 1
      ;;
  esac

  echo "==> 编译 $abi ($target)"
  export "CARGO_TARGET_${upper}_LINUX_ANDROID_LINKER=$BIN/$cc"
  export "CC_${target//-/_}=$BIN/$cc"
  export "AR_${target//-/_}=$BIN/llvm-ar"

  cargo build --release --target "$target"

  out_dir="$ROOT/app/src/main/jniLibs/$abi"
  mkdir -p "$out_dir"
  cp "target/$target/release/libarke_android.so" "$out_dir/"
  echo "    已输出 $out_dir/libarke_android.so"
done

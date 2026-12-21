#!/usr/bin/env bash
# Android NDK r27c, arm64-v8a (the ABI packaged by :app).
set -euo pipefail
cd "$(dirname "$0")"
compiler="${ANDROID_NDK_HOME:?Set ANDROID_NDK_HOME to the Android NDK directory}/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android24-clang"
"$compiler" -shared -fPIC -O2 -s -DANDROID_APP -D_DEFAULT_SOURCE -Iapp/src/main/cpp/byedpi \
    app/src/main/cpp/byedpi/{conev,desync,extend,main,mpool,packets,proxy}.c app/src/main/cpp/byedpi-jni.c \
    -Wl,--wrap=daemon,-z,max-page-size=16384,--no-undefined -landroid -llog \
    -o "${1:-app/src/main/jniLibs/arm64-v8a/libbyedpi.so}"

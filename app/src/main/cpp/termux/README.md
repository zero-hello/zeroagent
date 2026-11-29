# Termux terminal JNI

`termux.c` comes from `termux/termux-app` tag `v0.118.0`, path `terminal-emulator/src/main/jni/termux.c`. `LICENSE.md` preserves the upstream licensing notice. The packaged Java API, resources and manifest are still from the matching `terminal-emulator` AAR.

Android SDK/NDK build recipe, from this directory with a complete NDK r28c toolchain on `PATH`:

```sh
for target in aarch64-linux-android31 x86_64-linux-android31; do
  case "$target" in
    aarch64*) abi=arm64-v8a ;;
    *) abi=x86_64 ;;
  esac
  "$target-clang" -O2 -shared -fPIC \
    -Wl,-z,max-page-size=16384 -Wl,-soname,libtermux.so \
    termux.c -o "prebuilt/$abi/libtermux.so"
done
```

The Windows rebuild used NDK r28c clang and sysroot with the Android SDK LLD fallback. Both files have three `PT_LOAD` segments, each with `p_align=0x4000`. The app Gradle task substitutes the rebuilt binaries in the upstream AAR before the APK native merge. The resulting APK should be verified with `scripts/check-apk-native-alignment.py`.

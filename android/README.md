# Android build

A native arm64 APK: the translated game code, `runtime/` and `host/` compiled with the NDK, SDL2 for
the app shell, controllers and audio, wgpu-native on Vulkan for graphics, and a small FFmpeg for the Bink movies.
No emulator, no WebView. The game data stays out of the APK; the app reads it from the phone's app storage.

## Building (Windows, as done for the releases)

Tools (versions used for v0.1.8-android; nothing here is committed):

- Ghidra 12.2 and JDK 25 (Temurin 25.0.5.1) for the function list; Python 3 venv with `pefile` and `capstone`
- Android SDK with NDK 27.2.12479018, CMake 3.22.1, build-tools 35; a JDK 17 for Gradle (`POP3_JAVA_HOME`; Gradle 8.7 and
  AGP 8.5.2 do not run on JDK 25)
- `third_party/SDL2`: SDL `release-2.32.8` source (`git clone --branch release-2.32.8 https://github.com/libsdl-org/SDL third_party/SDL2`)
- `third_party/wgpu`: `include/` and `lib/` of wgpu-native v29.0.1.1, asset `wgpu-android-aarch64-release.zip`
- `third_party/ffmpeg-android-arm64`: made by `android/build_ffmpeg.sh` (FFmpeg 8.0.1 with only the Bink decoders; needs
  `make` and a Linux NDK, e.g. in WSL: `NDK=~/android-ndk-r27c android/build_ffmpeg.sh`)

Steps:

1. Copy your own `POP3.EXE` (unpacked; the Steam one is) to `work/POP3.EXE`.
2. Function list: `GHIDRA=<ghidra> JAVA_HOME=<jdk 25> sh ghidra/export.sh work/POP3.EXE work/functions.json`.
3. `$env:POP3_PYTHON = "<venv>\Scripts\python.exe"; $env:POP3_JAVA_HOME = "<jdk 17>"; android\build.ps1` translates to `out_all/` (gitignored), compiles and writes `android/output/PrinceOfPersiaT2T.apk`
   (the first run also translates the exe).
4. Release signing: `androidsign.ps1 -Keystore <jks> -PassFile <file>` (zipalign, apksigner, verify) with your own keystore. The Gradle build signs with the
   debug key, which is only fine for personal sideloading.

Options of `android\build.ps1`: `-Install`, `-PushGame`, `-Retranslate`, `-Opt "-O3"`, `-Debug`.

## Game files on the phone

The app asks for them on first launch: pick a .zip of the installed game folder, or the folder itself, with Android's
file picker, and the app copies it in (`SetupActivity.java`). The game folder has `POP3.EXE`, `pop3.bf` and `Video`.
The same screen lets you keep the game files, saves and logs on the internal storage or on the SD card.

They end up in `Android/data/com.cleverdee.pop3/files/game/` (on the chosen volume), with `POP3.EXE` directly inside;
saves and settings go in `files/userdata/`. To put them there from a PC, install the APK, open it once so Android creates the
folder, and copy the folder with adb.

Read the log with `adb logcat`.

## Where the Android code lives

- `android/host/window_android.c` replaces `host/window.c` and `host/watch.c`: the surface handoff from Java, controllers,
  the touch pad, logcat and `env.txt`.
- `android/profile_pop3.h` holds the exe name, the guest install path and the registry values.
- `android/app/` holds the Gradle app and `jni/CMakeLists.txt`.
- Upstream files have small `#ifdef __ANDROID__` blocks (`host/render_wgpu.c`, `host/dsound.c`, `host/main.c`).

When the app goes to the background, the game thread waits at its next present until the surface comes back.

## Languages

- The launcher (start screen, game-files screen, updates, crash report, the touch-button labels and settings) is in English or
  French, following the phone's language (`L.java`; other phone languages get English).
- The game's own text (menus, subtitles) comes from the `Menu/<LANGUAGE>` folders of the installed game; the voices stay in the
  installed language (`Sound/soundlocal.big`). A French-only Steam install gives French menus, nothing to set. When the game
  folder holds several languages (a retail copy), the start screen has a Language button: Auto (the phone's language if the
  game has it, else English), then each installed language. The choice becomes `RC_LANGUAGE` (`GameActivity`).

#!/bin/bash
# FFmpeg for the Android app (host/bink.c): static libavformat/libavcodec/libavutil for arm64 with only the Bink
# demuxer, the Bink video and audio decoders and the file protocol (LGPL, no external libraries) ->
# third_party/ffmpeg-android-arm64/{include,lib}. Needs a Unix shell with make and a Linux NDK (r27):
#   NDK=/path/to/android-ndk-r27c android/build_ffmpeg.sh        (on Windows: run it in WSL)
set -euo pipefail
R=$(cd "$(dirname "$0")/.." && pwd)
NDK=${NDK:?set NDK to a Linux Android NDK folder}
TC=$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin
V=8.0.1
SHA=05ee0b03119b45c0bdb4df654b96802e909e0a752f72e4fe3794f487229e5a41
W=${WORK:-$HOME/pop3-ffmpeg-build}
mkdir -p "$W"; cd "$W"
[ -f ffmpeg-$V.tar.xz ] || curl -fsSL -o ffmpeg-$V.tar.xz https://ffmpeg.org/releases/ffmpeg-$V.tar.xz
echo "$SHA  ffmpeg-$V.tar.xz" | sha256sum -c -
rm -rf ffmpeg-$V prefix; tar xf ffmpeg-$V.tar.xz; cd ffmpeg-$V
./configure --prefix="$W/prefix" --enable-cross-compile --target-os=android --arch=aarch64 --cpu=armv8-a \
  --cc="$TC/aarch64-linux-android29-clang" --nm="$TC/llvm-nm" --ar="$TC/llvm-ar" --ranlib="$TC/llvm-ranlib" \
  --strip="$TC/llvm-strip" --enable-static --disable-shared --enable-pic \
  --disable-everything --disable-autodetect --disable-doc --disable-debug --disable-network --disable-programs \
  --disable-avdevice --disable-avfilter --disable-swresample --disable-swscale \
  --enable-protocol=file --enable-demuxer=bink --enable-decoder=bink,binkaudio_dct,binkaudio_rdft
make -j"$(nproc)"; make install
mkdir -p "$R/third_party/ffmpeg-android-arm64"
rm -rf "$R/third_party/ffmpeg-android-arm64/"{include,lib}
cp -r "$W/prefix/include" "$W/prefix/lib" "$R/third_party/ffmpeg-android-arm64/"
rm -rf "$R/third_party/ffmpeg-android-arm64/lib/pkgconfig"
ls -la "$R/third_party/ffmpeg-android-arm64/lib"

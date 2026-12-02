#!/bin/sh
# Compila el motor (ADR 0018) y deja bibliotecas y datos donde Gradle los empaqueta con
# -Pwadbox.motor. Requiere en el SDK: ndk;29.0.14206865 y cmake;3.31.6.
set -eu
APP=$(cd "$(dirname "$0")/.." && pwd)
SDK=${ANDROID_HOME:?define ANDROID_HOME}
NDK=$SDK/ndk/29.0.14206865
CMAKE=$SDK/cmake/3.31.6/bin/cmake
NINJA=$SDK/cmake/3.31.6/bin/ninja
JOBS=${JOBS:-4}
N=$APP/native
B=$N/build

python3 -I "$APP/tools/descargar-motor.py"

# 1. Herramientas que el build cruzado ejecuta en el host
"$CMAKE" -S "$N/host" -B "$B/host" -G Ninja -DCMAKE_MAKE_PROGRAM="$NINJA" -DCMAKE_BUILD_TYPE=Release
"$CMAKE" --build "$B/host" -j "$JOBS"

cruzado() {
    "$CMAKE" -G Ninja -DCMAKE_MAKE_PROGRAM="$NINJA" \
        -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
        -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 -DANDROID_STL=c++_shared \
        -DCMAKE_BUILD_TYPE=Release -DCMAKE_INSTALL_PREFIX="$B/prefix" \
        -DCMAKE_FIND_ROOT_PATH="$B/prefix" -DCMAKE_PREFIX_PATH="$B/prefix" "$@"
}

# 2. Dependencias
cruzado -S "$N/fuentes/sdl2" -B "$B/sdl2" -DSDL_STATIC=OFF -DSDL_SHARED=ON
"$CMAKE" --build "$B/sdl2" -j "$JOBS"
"$CMAKE" --install "$B/sdl2"
cruzado -S "$N/fuentes/openal-soft" -B "$B/openal" -DLIBTYPE=SHARED \
    -DALSOFT_UTILS=OFF -DALSOFT_EXAMPLES=OFF -DALSOFT_TESTS=OFF
"$CMAKE" --build "$B/openal" -j "$JOBS"
"$CMAKE" --install "$B/openal"

# 3. Motor. Sin PkgConfig: encontraría las bibliotecas del host.
cruzado -S "$N/fuentes/uzdoom" -B "$B/motor" \
    -DIMPORT_EXECUTABLES="$B/host/ImportExecutables.cmake" \
    -DHAVE_VULKAN=OFF -DHAVE_GLES2=ON -DBUILD_NONFREE=OFF \
    -DCMAKE_DISABLE_FIND_PACKAGE_PkgConfig=TRUE
"$CMAKE" --build "$B/motor" -j "$JOBS"

# 4. Empaquetado
LLVM=$NDK/toolchains/llvm/prebuilt/linux-x86_64
LIBS=$B/jniLibs/arm64-v8a
DATOS=$B/assets/motor
rm -rf "$B/jniLibs" "$B/assets"
mkdir -p "$LIBS" "$DATOS"
for lib in "$B/motor/src/libmain.so" "$B/prefix/lib/libSDL2.so" "$B/prefix/lib/libopenal.so" \
    "$LLVM/sysroot/usr/lib/aarch64-linux-android/libc++_shared.so" \
    "$(find "$LLVM/lib/clang" -path '*/linux/aarch64/libomp.so' | head -n 1)"; do
    "$LLVM/bin/llvm-strip" --strip-unneeded -o "$LIBS/$(basename "$lib")" "$lib"
done
cp "$B"/motor/*.pk3 "$DATOS/"
# Sin el logotipo ni la marca de UZDoom (ADR 0018). La música usa el sintetizador OPL: el banco
# de sonido de UZDoom declara derechos de Roland y no se distribuye.
zip -q -d "$DATOS/uzdoom.pk3" graphics/bootlogo.png ui/banner-dark.png ui/banner-light.png \
    "credits/UZDoom Logo.txt"
# Avisos de licencia que muestra «Acerca de»
AVISOS=$B/assets/licencias
mkdir -p "$AVISOS"
U=$N/fuentes/uzdoom
Z=$U/libraries/ZMusic
aviso() { cp "$2" "$AVISOS/$1.txt"; }
aviso "UZDoom" "$U/LICENSE"
for f in "$U"/docs/licenses/*.txt; do
    nombre=$(basename "$f" .txt)
    [ "$nombre" = README ] || aviso "UZDoom - $nombre" "$f"
done
for f in "$Z"/licenses/*.txt; do aviso "ZMusic - $(basename "$f" .txt)" "$f"; done
aviso "ZMusic - DUMB" "$Z/thirdparty/dumb/licence.txt"
aviso "ZMusic - Game Music Emu" "$Z/thirdparty/game-music-emu/license.txt"
aviso "ZMusic - TiMidity" "$Z/thirdparty/timidity/COPYING"
aviso "ZWidget" "$U/libraries/ZWidget/LICENSE.md"
aviso "Abseil" "$U/libraries/abseil/LICENSE"
aviso "bzip2" "$U/libraries/bzip2/LICENSE"
aviso "WebP" "$U/libraries/webp/COPYING"
aviso "cppdap" "$U/libraries/cppdap/LICENSE"
aviso "Traducciones de UZDoom" "$U/libraries/Translation/LICENSE"
aviso "SDL2" "$N/fuentes/sdl2/LICENSE.txt"
aviso "OpenAL Soft" "$N/fuentes/openal-soft/COPYING"
aviso "OpenAL Soft - PFFFT" "$N/fuentes/openal-soft/LICENSE-pffft"
aviso "OpenAL Soft - fmt" "$N/fuentes/openal-soft/fmt-11.2.0/LICENSE"
aviso "OpenAL Soft - GSL" "$N/fuentes/openal-soft/gsl/LICENSE"
# Del aviso del NDK, la licencia de LLVM (libc++ y OpenMP)
sed -n '/^The LLVM Project is under/,/^Software from third parties/{p;/^Software from third parties/q}' \
    "$NDK/NOTICE.toolchain" | sed '$d' >"$AVISOS/LLVM libc++ y OpenMP (NDK).txt"
[ -s "$AVISOS/LLVM libc++ y OpenMP (NDK).txt" ]

echo "Motor listo. Ahora: ./gradlew :apps:doom:assembleDebug -Pwadbox.motor"

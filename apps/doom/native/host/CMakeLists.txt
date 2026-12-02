# Compila en el host las herramientas que UZDoom ejecuta durante el build cruzado
# (re2c, lemon, zipdir) y escribe ImportExecutables.cmake. No compila el motor: la raíz de
# UZDoom exigiría SDL2 instalado en el sistema.
cmake_minimum_required(VERSION 3.16)
project(wadbox_host C CXX)

set(UZDOOM "${CMAKE_CURRENT_SOURCE_DIR}/../fuentes/uzdoom")
list(APPEND CMAKE_MODULE_PATH "${UZDOOM}/cmake")

# Macro que la raíz de UZDoom define y las librerías incluidas usan
macro(make_release_only)
endmacro()

add_subdirectory("${UZDOOM}/libraries/miniz" miniz)
add_subdirectory("${UZDOOM}/libraries/bzip2" bzip2)
add_subdirectory("${UZDOOM}/libraries/lzma" lzma)
set(BZIP2_INCLUDE_DIR "${UZDOOM}/libraries/bzip2")
set(BZIP2_LIBRARIES bz2)
set(LZMA_INCLUDE_DIR "${UZDOOM}/libraries/lzma/C")

set(CROSS_EXPORTS "")
add_subdirectory("${UZDOOM}/tools" tools)
export(TARGETS ${CROSS_EXPORTS} FILE "${CMAKE_BINARY_DIR}/ImportExecutables.cmake")

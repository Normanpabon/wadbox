# Contenido de terceros

## Wadbox (`co.qroti.wadbox`)

### Freedoom (IWAD incluido)

La app incluye Freedoom 0.13.0 (`freedoom1.wad`, `freedoom2.wad`) como juego jugable sin importar nada, con su
aviso de licencia en `apps/doom/src/main/assets/freedoom-LICENSE.txt`. Los WAD no van en el repo (29 MB cada uno):
`apps/doom/tools/descargar-freedoom.py` los trae del release oficial
(`https://github.com/freedoom/freedoom/releases/tag/v0.13.0`) y verifica el sha256 del zip contra el checksum
publicado por el proyecto (`3f9b264f3e3ce503b4fb7f6bdcb1f419d93c7b546f4df3e874dd878db9688f59`, firmado con PGP).
La tarea Gradle `descargarFreedoom` de `apps/doom/build.gradle.kts` lo ejecuta solo si faltan.

Fuente: <https://github.com/freedoom/freedoom/releases/tag/v0.13.0>

### Motor nativo (solo en builds con `-Pwadbox.motor`, [ADR 0018](adr/0018-wadbox-motor-uzdoom.md))

| Componente | Versión | Licencia | Cómo se incluye |
| --- | --- | --- | --- |
| [UZDoom](https://github.com/UZDoom/UZDoom) | `5.0.3` | GPL-3.0-or-later; assets con excepciones | `libmain.so` y `.pk3`; `BUILD_NONFREE=OFF`; con parches propios |
| [SDL2](https://github.com/libsdl-org/SDL) | `2.32.10` | zlib | `libSDL2.so` y sus clases Java |
| [OpenAL Soft](https://github.com/kcat/openal-soft) | `1.25.2` | LGPL v2 o posterior | `libopenal.so`, enlace dinámico |
| libc++ y libomp (NDK) | `29.0.14206865` | Apache 2.0 con excepción LLVM | Bibliotecas compartidas |

Fuentes fijadas por sha256 en [`descargar-motor.py`](../apps/doom/tools/descargar-motor.py).

Las bibliotecas que UZDoom trae dentro (ZMusic y sus sintetizadores, ZWidget, abseil, bzip2, WebP, cppdap y otras)
conservan su licencia: [`compilar-motor.sh`](../apps/doom/tools/compilar-motor.sh) copia los avisos al APK y «Acerca
de» los muestra.

**No se distribuyen:** el banco de sonido `uzdoom.sf2` (su cabecera declara derechos de Roland Corporation; la música
usa el sintetizador OPL), el logotipo y los rótulos de UZDoom, y los assets no libres (`BUILD_NONFREE=OFF`).

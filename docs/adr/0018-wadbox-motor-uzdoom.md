# ADR 0018 — Wadbox: motor UZDoom compilado con el NDK

- Estado: **aprobado** por Norman el 30-nov-2026, con las dependencias, descargas e integración de este documento.
- Avance: pasos 0a–0c hechos el 30-nov-2026 ([resultado](#resultado-de-los-pasos-0a0c)); 0d comprobado en un teléfono; 0e sin medición larga.
- Alcance: `apps/doom`. Sustituye la elección de GZDoom/GZDA2 del [SDD](../sdd-doom.md).

## Contexto

Wadbox tiene lanzador pero no motor. Lo comprobado el 30-nov-2026 leyendo los repositorios (**nada se ha compilado
para Android**):

- [UZDoom](https://github.com/UZDoom/UZDoom) `5.0.3` (commit `7910df7102033fd7754a317f3254f24101135926`),
  GPL-3.0-or-later: CMake ≥ 3.16, C++20, 146 MB de fuentes, sin submódulos.
- No tiene soporte oficial de Android: la petición
  [UZDoom#1386](https://github.com/UZDoom/UZDoom/issues/1386) sigue abierta.
- Hay un port previo: [`emileb/gzdoom`, rama `uz_5.0_pre`](https://github.com/emileb/gzdoom/tree/uz_5.0_pre)
  (`6f0a067d`, abril de 2026, el de Delta Touch). Según su autor adapta OpenGL a GLES 3.1, revierte cambios de
  C++23, conecta los controles y usa `Android.mk`. Depende de repositorios externos (`AudioLibs_OpenTouch`,
  `Clibs_OpenTouch`, `MobileTouchControls`, `jwzgles`): GitHub no identifica una licencia en ellos y
  `AudioLibs_OpenTouch` contiene una carpeta `FMOD_studio` (FMOD es propietario).

## Decisión

1. **Base:** UZDoom `5.0.3` sin modificar, compilado con su CMake y el NDK. Solo `arm64-v8a`.
2. **Port previo:** referencia para parches puntuales de archivos bajo GPL de `emileb/gzdoom`, con su autoría. No se
   copia nada de los repositorios externos.
3. **Fuentes fuera del repo:** un script descarga cada fuente fijada por versión y sha256 (como
   `descargar-freedoom.py`); en el repo van el script y los parches. La ficha y «Acerca de» enlazan ambos para
   cumplir la GPL.
4. **Build opcional:** el nativo solo corre con `-Pwadbox.motor`. `lint testDebugUnitTest` y la CI siguen sin NDK.
5. **Fase 0 mínima:** `HAVE_VULKAN=OFF`, GLES, `BUILD_NONFREE=OFF`, sin controles táctiles propios (gamepad).
   Sin el logotipo ni la marca de UZDoom, que tienen licencia aparte.

## Resultado de los pasos 0a–0c

UZDoom, SDL2 y OpenAL Soft compilan y enlazan para `arm64-v8a` desde cero con
[`compilar-motor.sh`](../../apps/doom/tools/compilar-motor.sh); las bibliotecas quedan alineadas a 16 KB. El enlace
del motor salió al segundo intento. Diferencias con lo previsto:

- [Parche de SDL2](../../apps/doom/native/parches/sdl2): receptor USB declarado para Android 14 o superior.
- [Parches](../../apps/doom/native/parches/uzdoom): sin **FluidSynth** (exige glib) y sin vídeo **VP8/VP9** (exige
  libvpx), para no añadir dependencias; biblioteca `libmain.so`, carpeta de datos por variable de entorno y sin
  reinicio por `fexecve`.
- PkgConfig desactivado: `dbus` no llegó a ser obstáculo. No se copió código del port previo.
- El APK incluye además `libc++_shared.so` y `libomp.so` del NDK.
- El motor corre en un **proceso aparte** (`:motor`), no en el principal como decía el SDD: guarda estado global y
  no admite arrancar dos veces en el mismo proceso.

- **1-dic-2026:** el APK deja de incluir `uzdoom.sf2` (declara derechos de Roland) y el logotipo y rótulos de
  UZDoom; la música usa OPL.

## Dependencias y descargas aprobadas

| Qué | Versión | Origen | Tamaño de descarga | Licencia |
| --- | --- | --- | --- | --- |
| Android NDK | `29.0.14206865` (estable) | `sdkmanager` (Google) | 783 MB | Términos del SDK |
| CMake y Ninja | `3.31.6` | `sdkmanager` (Google) | 30 MB | BSD / Apache 2.0 |
| UZDoom | `5.0.3` | GitHub, código fuente | sin medir (146 MB sin comprimir) | GPL-3.0-or-later, con excepciones en assets |
| SDL2 | `2.32.10` | Release oficial de GitHub | 7,6 MB | zlib |
| OpenAL Soft | `1.25.2` | GitHub, código fuente | sin medir (repo de unos 27 MB) | LGPL v2 o posterior, enlace dinámico |

UZDoom trae dentro ZMusic, ZWidget, abseil, bzip2, lzma, miniz, webp y otras. Sus licencias, incluidas las de los
sintetizadores de ZMusic, se registran en [third-party.md](../third-party.md) antes de distribuir un APK.

## Trabajo y criterios de salida

| Paso | Listo cuando | Obstáculo previsto |
| --- | --- | --- |
| 0a Herramientas de build en el host (`re2c`, `lemon`, `zipdir`) | Se genera `ImportExecutables.cmake` y los `.pk3` | La raíz de CMake también exige SDL2 al configurar en el host |
| 0b Dependencias para arm64 | SDL2, OpenAL Soft y ZMusic compilan | ZWidget exige `dbus` en sistemas `UNIX`, y Android cuenta como tal |
| 0c Motor para arm64 | Enlaza `libmain.so` con páginas de 16 KB | GLES en Android, rutas de archivos y arranque por SDL |
| 0d APK en teléfono | Freedoom fase 1 arranca desde «Jugar», con sonido y mando | Ciclo de vida de la actividad |
| 0e Medición | 30 fps estables en el teléfono de pruebas | Rendimiento |

**Se detiene y se reevalúa** (motor ligero) si 0c no enlaza tras tres intentos distintos, o si 0e no llega a 30 fps.

## Riesgos

- El JIT de ZScript solo se activa en `x86_64`: en arm64 el script se interpreta. Puede pesar en mods como Brutal
  Doom, cuya compatibilidad con UZDoom 5 tampoco está comprobada.
- UZDoom avanza rápido: cada actualización exige volver a aplicar los parches.
- La VM no tiene emulador: todo se prueba en un teléfono, que debe permitir la instalación por USB.
- `infra/ansible` tendría que instalar NDK y CMake; ese cambio lo hace Norman.

## Alternativas descartadas

- **Motor ligero (PrBoom, Chocolate Doom):** menos trabajo, sin soporte para mods de ZDoom. Queda como salida.
- **Usar entero el port de Delta Touch:** depende de código sin licencia identificada y de `ndk-build`.
- **GZDA2:** no compila con un NDK actual ni produce arm64, e incluye FMOD.

## Rollback

El motor vive tras `EngineRunner` y una propiedad de Gradle: quitarlo deja el lanzador como está hoy.

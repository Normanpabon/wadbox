# Wadbox

Código fuente de Wadbox (`co.qroti.wadbox`), un lanzador de juegos de motor Doom para Android
que usa [UZDoom](https://github.com/UZDoom/UZDoom). Generado del commit `c5fb2ae0`.

## Licencia

GPL, versión 3 o posterior ([LICENSE](LICENSE)). Los componentes de terceros conservan la suya:
[docs/third-party.md](docs/third-party.md). Freedoom tiene licencia BSD modificada.

## Compilar

Requiere JDK 21, el SDK de Android con `ndk;29.0.14206865` y `cmake;3.31.6`, `ANDROID_HOME`
definido, Python 3 y git.

```bash
apps/doom/tools/compilar-motor.sh
```

```bash
./gradlew :apps:doom:assembleDebug -Pwadbox.motor
```

El primer script descarga las fuentes de UZDoom, SDL2 y OpenAL Soft con sha256 fijado y aplica los
parches de `apps/doom/native/parches/`. El paquete que acompaña a cada versión ya las trae
parcheadas en `apps/doom/native/fuentes/`, sin el banco de sonido ni los assets no libres de UZDoom,
que Wadbox no distribuye.

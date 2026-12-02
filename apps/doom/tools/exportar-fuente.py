#!/usr/bin/env python3
"""Genera el repositorio de código fuente de Wadbox (GPLv3) a partir del commit actual.

Deja en apps/doom/fuente-publica/ un repo git independiente, solo con lo necesario para
compilar la app. Solo entran archivos confirmados en qro-apps: ni binarios ni secretos.
Con --paquete crea además un .tar.gz que incluye las fuentes del motor ya parcheadas, para
entregarlo a quien reciba el APK. No publica nada.
"""

import io
import re
import shutil
import subprocess
import sys
import tarfile
from pathlib import Path

APP = Path(__file__).resolve().parent.parent
RAIZ = APP.parent.parent
DESTINO = APP / "fuente-publica"

RUTAS = [
    "apps/doom", "core/ui", "gradle", "gradlew", "gradlew.bat", "gradle.properties",
    "build.gradle.kts", "settings.gradle.kts", ".gitignore",
    "docs/third-party.md", "docs/adr/0018-wadbox-motor-uzdoom.md",
]
# Del motor, lo que Wadbox no distribuye: el banco de sonido (declara derechos de Roland) y
# los assets no libres que BUILD_NONFREE=OFF deja fuera
SIN_REDISTRIBUIR = ("uzdoom/soundfont", "uzdoom/wadsrc_extra/nonfree")
# Documentación interna de la app, con enlaces a archivos que no se exportan
EXCLUIDOS = ["apps/doom/README.md"]
PLUGINS = ("android.application", "android.library", "kotlin.jvm", "kotlin.compose", "kotlin.serialization")
SECRETOS = re.compile(
    rb"ca-app-pub-\d|(?i:storePassword|keyPassword)\s*=\s*(?!llaveSubida\()(?:\"[^\"$]|[^\s$\"{])|BEGIN [A-Z ]*PRIVATE KEY|ghp_[A-Za-z0-9]{20}"
)

LEEME = """# Wadbox

Código fuente de Wadbox (`co.qroti.wadbox`), un lanzador de juegos de motor Doom para Android
que usa [UZDoom](https://github.com/UZDoom/UZDoom). Generado del commit `{commit}`.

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
"""


def git(*args: str, cwd: Path = RAIZ) -> bytes:
    return subprocess.run(["git", *args], cwd=cwd, check=True, capture_output=True).stdout


def main() -> int:
    paquete = "--paquete" in sys.argv[1:]
    if git("status", "--porcelain", "--", *RUTAS).strip():
        sys.exit("ERROR: hay cambios sin confirmar en las rutas que se exportan.")
    licencia = APP / "native/fuentes/uzdoom/docs/licenses/gpl.txt"
    if not licencia.is_file():
        sys.exit("ERROR: faltan las fuentes del motor; ejecuta antes tools/descargar-motor.py.")
    commit = git("rev-parse", "--short", "HEAD").decode().strip()

    if DESTINO.exists() and not (DESTINO / ".git").is_dir():
        sys.exit(f"ERROR: {DESTINO} existe y no es un repo generado; revísalo a mano.")
    DESTINO.mkdir(exist_ok=True)
    # Se conserva .git: cada exportación queda como un commit sobre la anterior
    for hijo in DESTINO.iterdir():
        if hijo.name != ".git":
            shutil.rmtree(hijo) if hijo.is_dir() else hijo.unlink()

    with tarfile.open(fileobj=io.BytesIO(git("archive", "HEAD", "--", *RUTAS))) as tar:
        tar.extractall(DESTINO, filter="data")
    for ruta in EXCLUIDOS:
        (DESTINO / ruta).unlink(missing_ok=True)

    ajustes = (DESTINO / "settings.gradle.kts").read_text()
    ajustes = ajustes[: ajustes.index("rootProject.name")]
    ajustes += 'rootProject.name = "wadbox"\ninclude(":apps:doom", ":apps:doom:engine")\ninclude(":core:ui")\n'
    (DESTINO / "settings.gradle.kts").write_text(ajustes)
    plugins = "".join(f"    alias(libs.plugins.{p}) apply false\n" for p in PLUGINS)
    (DESTINO / "build.gradle.kts").write_text(f"plugins {{\n{plugins}}}\n")
    terceros = (DESTINO / "docs/third-party.md").read_text()
    (DESTINO / "docs/third-party.md").write_text(
        "# Contenido de terceros\n\n" + terceros[terceros.index("## Wadbox") :]
    )
    shutil.copyfile(licencia, DESTINO / "LICENSE")
    (DESTINO / "README.md").write_text(LEEME.format(commit=commit))

    for archivo in DESTINO.rglob("*"):
        if ".git" in archivo.parts or not archivo.is_file() or archivo.name == "exportar-fuente.py":
            continue
        if SECRETOS.search(archivo.read_bytes()):
            sys.exit(f"ERROR: posible secreto en {archivo.relative_to(DESTINO)}")

    if not (DESTINO / ".git").is_dir():
        git("init", "-q", "-b", "main", cwd=DESTINO)
    git("add", "-A", cwd=DESTINO)
    if git("status", "--porcelain", cwd=DESTINO).strip():
        git("commit", "-q", "-m", f"Fuente de Wadbox (qro-apps {commit})", cwd=DESTINO)
    print(f"Repo de fuente listo en {DESTINO}")

    if paquete:
        salida = APP / f"wadbox-fuente-{commit}.tar.gz"
        fuentes = APP / "native/fuentes"
        arboles = [fuentes / n for n in ("uzdoom", "sdl2", "openal-soft")]
        if not all(a.is_dir() for a in arboles):
            sys.exit("ERROR: faltan fuentes en native/fuentes.")
        if "uzdoom.sf2" in (fuentes / "uzdoom/src/CMakeLists.txt").read_text():
            sys.exit("ERROR: fuentes sin los parches actuales; borra native/fuentes/uzdoom y descarga de nuevo.")

        def filtrar(t: tarfile.TarInfo) -> tarfile.TarInfo | None:
            partes = f"/{t.name}/"
            fuera = ("/.git/", *(f"/native/fuentes/{r}/" for r in SIN_REDISTRIBUIR))
            return None if any(x in partes for x in fuera) else t

        with tarfile.open(salida, "w:gz") as tar:
            tar.add(DESTINO, "wadbox", filter=filtrar)
            for arbol in arboles:
                tar.add(arbol, f"wadbox/apps/doom/native/fuentes/{arbol.name}", filter=filtrar)
        print(f"Paquete completo: {salida}")
    return 0


if __name__ == "__main__":
    sys.exit(main())

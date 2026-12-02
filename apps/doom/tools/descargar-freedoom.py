#!/usr/bin/env python3
"""Descarga los IWAD de Freedoom para apps/doom y verifica su checksum oficial.

Los WAD de Freedoom (BSD modificada) se redistribuyen legalmente, pero pesan ~29 MB
cada uno: no van en el repo. Este script los trae del release oficial y deja los dos
archivos en apps/doom/src/main/assets/. La build de Gradle lo llama solo si faltan.
"""

import hashlib
import io
import sys
import urllib.request
import zipfile
from pathlib import Path

URL = "https://github.com/freedoom/freedoom/releases/download/v0.13.0/freedoom-0.13.0.zip"
SHA256 = "3f9b264f3e3ce503b4fb7f6bdcb1f419d93c7b546f4df3e874dd878db9688f59"
INCLUIDOS = ["freedoom1.wad", "freedoom2.wad"]


def main() -> int:
    destino = Path(__file__).resolve().parent.parent / "src" / "main" / "assets"
    destino.mkdir(parents=True, exist_ok=True)
    if all((destino / n).exists() for n in INCLUIDOS):
        print("Freedoom ya está descargado.")
        return 0
    print(f"Descargando Freedoom 0.13.0 desde {URL} …")
    zip_bytes = urllib.request.urlopen(URL, timeout=120).read()
    calculado = hashlib.sha256(zip_bytes).hexdigest()
    if calculado != SHA256:
        print(f"ERROR: checksum del zip no coincide: {calculado} != {SHA256}", file=sys.stderr)
        return 1
    con_zip = zipfile.ZipFile(io.BytesIO(zip_bytes))
    for nombre in INCLUIDOS:
        miembro = f"freedoom-0.13.0/{nombre}"
        # Temporal y renombrado: un corte no deja un WAD a medias que parezca descargado
        temporal = destino / (nombre + ".tmp")
        temporal.write_bytes(con_zip.read(miembro))
        temporal.replace(destino / nombre)
        print(f"  extraído {nombre} ({(destino / nombre).stat().st_size} bytes)")
    if not (destino / "freedoom-LICENSE.txt").exists():
        licencia = con_zip.read("freedoom-0.13.0/COPYING.txt")
        (destino / "freedoom-LICENSE.txt").write_bytes(licencia)
    return 0


if __name__ == "__main__":
    sys.exit(main())

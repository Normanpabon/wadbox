#!/usr/bin/env python3
"""Descarga las fuentes del motor (ADR 0018), verifica su sha256 y aplica los parches.

Deja las fuentes en apps/doom/native/fuentes/ (fuera del repo). Es idempotente: una fuente
ya extraída y parcheada no se vuelve a tocar. Para rehacerla, borra su carpeta.
"""

import hashlib
import os
import shutil
import subprocess
import sys
import tarfile
import urllib.request
from pathlib import Path

NATIVE = Path(__file__).resolve().parent.parent / "native"

# nombre → (URL, sha256, carpeta dentro del tar)
FUENTES = {
    "uzdoom": (
        "https://github.com/UZDoom/UZDoom/archive/refs/tags/5.0.3.tar.gz",
        "223d7abef2c7a63123824417a2fe5b22e21e7dcb2ac5c840fca43c470794cab7",
        "UZDoom-5.0.3",
    ),
    "sdl2": (
        "https://github.com/libsdl-org/SDL/releases/download/release-2.32.10/SDL2-2.32.10.tar.gz",
        "5f5993c530f084535c65a6879e9b26ad441169b3e25d789d83287040a9ca5165",
        "SDL2-2.32.10",
    ),
    "openal-soft": (
        "https://github.com/kcat/openal-soft/archive/refs/tags/1.25.2.tar.gz",
        "fb27e5839aa11f0e5b9d33756965291fad5d6909ab928ea1f796f4a1a6877894",
        "openal-soft-1.25.2",
    ),
}


def sha256(ruta: Path) -> str:
    resumen = hashlib.sha256()
    with ruta.open("rb") as f:
        for bloque in iter(lambda: f.read(1 << 20), b""):
            resumen.update(bloque)
    return resumen.hexdigest()


def preparar(nombre: str, url: str, esperado: str, raiz: str) -> None:
    destino = NATIVE / "fuentes" / nombre
    if destino.exists():
        print(f"{nombre}: ya está en {destino}")
        return
    archivo = NATIVE / "descargas" / f"{raiz}.tar.gz"
    if nombre == "uzdoom":
        archivo = NATIVE / "descargas" / "uzdoom-5.0.3.tar.gz"
    archivo.parent.mkdir(parents=True, exist_ok=True)
    if not archivo.exists():
        print(f"{nombre}: descargando {url}")
        parcial = archivo.with_suffix(".parcial")
        with urllib.request.urlopen(url, timeout=300) as r, parcial.open("wb") as f:
            shutil.copyfileobj(r, f)
        parcial.replace(archivo)
    calculado = sha256(archivo)
    if calculado != esperado:
        sys.exit(f"ERROR: sha256 de {archivo.name}: {calculado} != {esperado}")

    temporal = NATIVE / "fuentes" / f".{nombre}.tmp"
    shutil.rmtree(temporal, ignore_errors=True)
    with tarfile.open(archivo) as tar:
        tar.extractall(temporal, filter="data")
    fuente = temporal / raiz
    for parche in sorted((NATIVE / "parches" / nombre).glob("*.patch")):
        print(f"{nombre}: parche {parche.name}")
        # El techo evita que git encuentre este repo y salte en silencio los archivos
        subprocess.run(
            ["git", "apply", "--whitespace=nowarn", str(parche)],
            cwd=fuente, env={**os.environ, "GIT_CEILING_DIRECTORIES": str(temporal)}, check=True,
        )
    fuente.replace(destino)
    temporal.rmdir()
    print(f"{nombre}: listo")


def main() -> int:
    for nombre, datos in FUENTES.items():
        preparar(nombre, *datos)
    return 0


if __name__ == "__main__":
    sys.exit(main())

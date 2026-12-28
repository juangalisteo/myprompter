"""MyPrompter para PC · lee los guiones .md de la carpeta GUIONES.

La primera línea que empieza por # es el título; lo de debajo, el texto.
Copyright (C) 2026 Juan Bautista Galisteo Marqués y juanmacasado. Licencia GPL-3.0 o posterior.
"""
import hashlib
import re
from pathlib import Path

PALABRAS_POR_MINUTO = 150
SIN_LIMITE = 0


def limpiar(texto):
    """Quita las marcas de Markdown, para que no salgan al leer."""
    texto = re.sub(r"<!--.*?-->", "", texto, flags=re.S)
    lineas = []
    for linea in texto.split("\n"):
        if re.fullmatch(r"\s*([-*_])(\s*\1){2,}\s*", linea) or re.fullmatch(r"\s*(```|~~~).*", linea):
            continue
        linea = re.sub(r"^\s*(>\s?)+", "", linea)
        linea = re.sub(r"^\s*#{1,6}\s+", "", linea)
        linea = re.sub(r"^\s*[-*+]\s+(\[[ xX]\]\s+)?", "", linea)
        linea = re.sub(r"!\[[^\]]*\]\([^)]*\)", "", linea)
        linea = re.sub(r"\[([^\]]+)\]\([^)]*\)", r"\1", linea)
        linea = re.sub(r"(\*\*\*|\*\*|\*|~~|`)(?=\S)(.+?)(?<=\S)\1", r"\2", linea)
        linea = re.sub(r"(?<!\w)(___|__|_)(?=\S)(.+?)(?<=\S)\1(?!\w)", r"\2", linea)
        linea = re.sub(r"\\([\\`*_{}\[\]()#+\-.!>~])", r"\1", linea)
        lineas.append(linea.strip())
    return re.sub(r"\n{3,}", "\n\n", "\n".join(lineas)).strip()


def separar(contenido, nombre):
    """Devuelve el título y el texto de un guion. Sin título, vale el nombre del archivo."""
    contenido = contenido.replace("\r\n", "\n").replace("\r", "\n").strip()
    primera, _, resto = contenido.partition("\n")
    marca = re.match(r"#(?!#)\s*(\S.*)", primera)
    if marca:
        titulo = limpiar(re.sub(r"\s+#+\s*$", "", marca.group(1)))
        return titulo or nombre, limpiar(resto)
    return nombre, limpiar(contenido)


def abrir(ruta):
    datos = ruta.read_bytes()
    for forma in ("utf-8-sig", "cp1252"):
        try:
            return datos.decode(forma)
        except UnicodeDecodeError:
            pass
    return datos.decode("utf-8", "replace")


def listar(carpeta):
    """Los guiones de la carpeta, el más reciente primero, como en el móvil."""
    encontrados = []
    for ruta in Path(carpeta).glob("*"):
        try:
            if ruta.suffix.lower() != ".md" or not ruta.is_file():
                continue
            titulo, texto = separar(abrir(ruta), ruta.stem)
            fecha = ruta.stat().st_mtime
        except OSError:
            continue  # Se está guardando o borrando ahora mismo.
        huella = hashlib.sha256(f"{titulo}\0{texto}".encode()).hexdigest()[:16]
        encontrados.append(dict(archivo=ruta.name, titulo=titulo, texto=texto, huella=huella, fecha=fecha))
    return sorted(encontrados, key=lambda g: (-g["fecha"], g["archivo"]))


# Palabras que piden la siguiente: una línea no debe acabar en ellas.
ENLACES = set("""a ante bajo con contra de del desde durante en entre hacia hasta para por según sin
sobre tras al el la los las lo un una unos unas y e o u ni que si no mi mis tu tus su sus me te se le les
nos os muy más tan como cuando donde pero aunque porque es son ha he has han hay este esta estos estas
ese esa esos esas cada todo toda todos todas qué cómo cuál quién""".split())


def repartir(texto, mide, ancho):
    """Parte el texto en líneas que quepan y se lean bien: parecidas de largo, sin palabras
    sueltas y sin acabar en «el», «de» o «a». Respeta los saltos y las líneas vacías."""
    lineas = []
    for parrafo in texto.split("\n"):
        lineas += partir(parrafo.split(), mide, ancho)
    return lineas


def partir(palabras, mide, ancho):
    if not palabras:
        return [""]
    total = len(palabras)
    # mejor[i]: lo que cuesta repartir desde la palabra i, y dónde acaba esa línea.
    mejor = [(0.0, total)] * (total + 1)
    for i in range(total - 1, -1, -1):
        opciones = []
        for fin in range(i + 1, total + 1):
            largo = mide(" ".join(palabras[i:fin]))
            if largo > ancho and fin > i + 1:
                break
            hueco = max(0.0, 1 - largo / ancho)
            coste = 0.3 + hueco * hueco
            ultima = palabras[fin - 1]
            if fin < total:
                if ultima.lower().strip("¿¡«\"'(") in ENLACES:
                    coste += 0.5
                elif ultima[-1] in ".,;:?!…»)":
                    coste -= 0.12
            elif i > 0 and fin - i == 1:
                coste += 0.6
            opciones.append((coste + mejor[fin][0], fin))
        mejor[i] = min(opciones)
    lineas, i = [], 0
    while i < total:
        fin = mejor[i][1]
        lineas.append(" ".join(palabras[i:fin]))
        i = fin
    return lineas


def contar_palabras(texto):
    return sum(any(letra.isalnum() for letra in palabra) for palabra in texto.split())


def limite(texto):
    """El tiempo del guion: 1, 2 o 5 minutos, el primero en el que quepa."""
    segundos = contar_palabras(texto) * 60 / PALABRAS_POR_MINUTO
    return next((fijo for fijo in (60, 120, 300) if segundos <= fijo), SIN_LIMITE)


def lineas_por_segundo(lineas, palabras):
    """Lo que sube el texto para leer 150 palabras por minuto, sean largas o cortas las líneas."""
    return lineas * PALABRAS_POR_MINUTO / 60 / max(1, palabras)


def texto_reloj(segundos):
    return f"{int(segundos) // 60}:{int(segundos) % 60:02d}"

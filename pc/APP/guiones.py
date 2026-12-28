"""MyPrompter para PC · lee los guiones .md de la carpeta GUIONES.

La primera línea que empieza por # es el título; lo de debajo, el texto.
Copyright (C) 2026 Juan Bautista Galisteo Marqués y juanmacasado. Licencia GPL-3.0 o posterior.
"""
import hashlib
import re
from pathlib import Path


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


def creado(datos):
    """Cuándo se creó, para que un guion no cambie de sitio al corregirlo."""
    return min(getattr(datos, "st_birthtime", datos.st_mtime), datos.st_mtime)


def listar(carpeta):
    """Los guiones de la carpeta: MyPrompter.md primero y después por fecha, del más antiguo al más nuevo."""
    encontrados = []
    for ruta in Path(carpeta).glob("*"):
        try:
            if ruta.suffix.lower() != ".md" or not ruta.is_file():
                continue
            titulo, texto = separar(abrir(ruta), ruta.stem)
            datos = ruta.stat()
        except OSError:
            continue  # Se está guardando o borrando ahora mismo.
        huella = hashlib.sha256(f"{titulo}\0{texto}".encode()).hexdigest()[:16]
        encontrados.append(dict(archivo=ruta.name, titulo=titulo, texto=texto, huella=huella,
                                fecha=datos.st_mtime, creado=creado(datos)))
    return sorted(encontrados, key=lambda g: (g["archivo"] != "MyPrompter.md", g["creado"], g["archivo"]))


def leer(ruta):
    """El título y el texto tal como están escritos, para cambiarlos sin perder las marcas."""
    contenido = abrir(ruta).replace("\r\n", "\n").replace("\r", "\n").strip()
    primera, _, resto = contenido.partition("\n")
    marca = re.match(r"#(?!#)\s*(\S.*)", primera)
    return (marca.group(1).strip(), resto.strip()) if marca else (ruta.stem, contenido)


def nombre_libre(carpeta, nombre):
    """Un nombre que Windows admita y que no pise ningún otro guion."""
    nombre = re.sub(r'[\\/:*?"<>|#\x00-\x1f]', "", nombre).strip(" .")[:60].strip(" .") or "Guion"
    if re.fullmatch(r"(?i)con|prn|aux|nul|com\d|lpt\d", nombre):
        nombre += " guion"
    ruta, veces = Path(carpeta) / f"{nombre}.md", 1
    while ruta.exists():
        veces += 1
        ruta = Path(carpeta) / f"{nombre} {veces}.md"
    return ruta


def guardar(carpeta, archivo, titulo, texto):
    """Escribe el guion. Sin «archivo» es nuevo; sin título, valen sus primeras palabras."""
    texto = texto.replace("\r\n", "\n").strip()
    titulo = " ".join(titulo.split()) or " ".join(limpiar(texto).split()[:5])
    ruta = Path(carpeta) / archivo if archivo else nombre_libre(carpeta, titulo)
    ruta.write_text(f"# {titulo}\n\n{texto}\n", "utf-8")
    return ruta.name

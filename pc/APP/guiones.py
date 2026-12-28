"""MyPrompter para PC · lee los guiones .md de la carpeta GUIONES.

El nombre del archivo es el título; lo de dentro, el texto.
Copyright (C) 2026 Juan Bautista Galisteo Marqués y juanmacasado. Licencia GPL-3.0 o posterior.
"""
import hashlib
import os
import re
import sys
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


# Un encabezado en la primera línea, «# Uno» o «#Uno»: sobra, porque el título es el archivo.
ENCABEZADO = re.compile(r"#(\s+\S.*|[^\s#]\S*\s*)")


def cuerpo(contenido):
    """El texto tal como está escrito, sin el encabezado que pueda traer."""
    contenido = contenido.replace("\r\n", "\n").replace("\r", "\n").strip()
    primera, _, resto = contenido.partition("\n")
    return resto.strip() if ENCABEZADO.fullmatch(primera) else contenido


def sin_encabezado(texto):
    """Si el texto empieza por «#», lo marca como texto para que no se tome por un encabezado."""
    return "\\" + texto if ENCABEZADO.fullmatch(texto.partition("\n")[0]) else texto


def leer(ruta):
    """El título y el texto tal como están escritos, para cambiarlos sin perder las marcas."""
    texto = cuerpo(abrir(ruta))
    return ruta.stem, texto[1:] if texto.startswith("\\#") else texto


def separar(ruta):
    """El título y el texto que se lee, ya sin marcas."""
    return ruta.stem, limpiar(cuerpo(abrir(ruta)))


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


MINUTO = 60  # El tiempo de un guion mientras no se ponga otro.


def resumir(texto, segundos=MINUTO):
    """Una huella corta del texto y su tiempo, para saber si algo ha cambiado."""
    entero = texto if segundos == MINUTO else f"{texto}\0{segundos}"
    return hashlib.sha256(entero.encode()).hexdigest()[:16]


def listar(carpeta, completa=False):
    """Los guiones de la carpeta: #MyPrompter primero y después por fecha, del más antiguo al más nuevo.

    «completa» es para sincronizar: si algo no se puede leer, avisa en vez de callárselo.
    """
    if completa and not Path(carpeta).is_dir():
        raise FileNotFoundError("No está la carpeta de los guiones")
    encontrados = []
    for ruta in Path(carpeta).glob("*"):
        try:
            if ruta.suffix.lower() != ".md" or not ruta.is_file():
                continue
            titulo, texto = separar(ruta)
            datos = ruta.stat()
        except OSError:
            if completa:
                raise  # Que el móvil no crea que se ha borrado: ya preguntará otra vez.
            continue  # Se está guardando o borrando ahora mismo.
        encontrados.append(dict(archivo=ruta.name, titulo=titulo, texto=texto, huella=resumir(texto),
                                fecha=datos.st_mtime, creado=creado(datos)))
    return sorted(encontrados, key=lambda g: (g["titulo"] not in ("#MyPrompter", "MyPrompter"), g["creado"], g["archivo"]))


def nombre_valido(titulo):
    """El título, sin los signos que Windows no deja usar en el nombre de un archivo."""
    nombre = " ".join(re.sub(r'[\\/:*?"<>|\x00-\x1f]', " ", titulo).split())[:80].strip(" .") or "Guion"
    return nombre + " guion" if re.fullmatch(r"(?i)con|prn|aux|nul|com\d|lpt\d", nombre) else nombre


def nombre_libre(carpeta, titulo, el_suyo=None):
    """Un archivo que no pise ningún otro guion. «el_suyo» es el que ya tiene."""
    nombre = nombre_valido(titulo)
    ruta, veces = Path(carpeta) / f"{nombre}.md", 1
    while ruta.exists() and ruta != el_suyo:
        veces += 1
        ruta = Path(carpeta) / f"{nombre} {veces}.md"
    return ruta


def guardar(carpeta, archivo, titulo, texto):
    """Escribe el guion y devuelve su archivo. Sin «archivo» es nuevo; sin título, valen sus
    primeras palabras. Si cambia el título, cambia el nombre del archivo."""
    texto = texto.replace("\r\n", "\n").strip()
    texto = sin_encabezado(texto)
    titulo = titulo.strip() or " ".join(limpiar(texto).split()[:5])
    ruta = Path(carpeta) / archivo if archivo else nombre_libre(carpeta, titulo)
    ruta.write_text(texto + "\n", "utf-8")
    nombre = nombre_valido(titulo)
    if ruta.stem != nombre and archivo:
        # Solo mayúsculas o minúsculas: para Windows es el mismo archivo.
        mismo = ruta.stem.lower() == nombre.lower()
        ruta = ruta.rename(ruta.with_name(nombre + ".md") if mismo else nombre_libre(carpeta, titulo, ruta))
    return ruta.name


def cambiar(ruta, titulo, texto):
    """Lo que llega cambiado del móvil. Si el texto sigue igual, conserva sus marcas de Markdown."""
    return guardar(ruta.parent, ruta.name, titulo, leer(ruta)[1] if texto == separar(ruta)[1] else texto)


def quitar_encabezado(ruta):
    """De cuando el título iba dentro: quita esa línea y no toca nada más."""
    antes = abrir(ruta)
    texto = cuerpo(antes)
    if texto == antes.replace("\r\n", "\n").replace("\r", "\n").strip():
        return ruta.name
    titulo = antes.strip().splitlines()[0].lstrip("#").strip()
    datos = ruta.stat()
    ruta.write_text(sin_encabezado(texto) + "\n", "utf-8")
    os.utime(ruta, (datos.st_atime, datos.st_mtime))
    ejemplo = ruta.with_name("#MyPrompter.md")
    if ruta.name == "MyPrompter.md" and titulo in ("#MyPrompter", "MyPrompter") and not ejemplo.exists():
        ruta = ruta.rename(ejemplo)
    return ruta.name


def a_la_papelera(ruta):
    """A la papelera de reciclaje: si ha sido sin querer, se recupera de ahí."""
    if sys.platform != "win32":
        ruta.unlink()
        return
    import ctypes
    from ctypes import wintypes as w

    class Orden(ctypes.Structure):
        _fields_ = [("ventana", w.HWND), ("que", w.UINT), ("desde", w.LPCWSTR), ("hasta", w.LPCWSTR),
                    ("como", ctypes.c_ushort), ("cortado", w.BOOL), ("nombres", w.LPVOID), ("titulo", w.LPCWSTR)]

    desde = ctypes.create_unicode_buffer(str(ruta) + "\0")  # La lista acaba en dos ceros.
    orden = Orden(None, 3, ctypes.cast(desde, w.LPCWSTR), None, 0x40 | 0x10 | 0x4 | 0x400, False, None, None)
    shell = ctypes.WinDLL("shell32").SHFileOperationW
    shell.argtypes = [ctypes.POINTER(Orden)]
    if shell(ctypes.byref(orden)) or orden.cortado or ruta.exists():
        raise OSError("No se ha podido eliminar: puede que otro programa lo tenga abierto")

<p align="center">
  <img src="docs/banner.svg" alt="MyPrompter · Tu guion, junto a la cámara" width="100%">
</p>

<p align="center">
  <img src="https://img.shields.io/badge/versi%C3%B3n-1.4.0-FF6B57?style=flat-square&labelColor=121214" alt="Versión 1.4.0">
  <img src="https://img.shields.io/badge/Android-8%2B-FF6B57?style=flat-square&labelColor=121214" alt="Android 8 o posterior">
  <img src="https://img.shields.io/badge/Kotlin-2.0-FF6B57?style=flat-square&labelColor=121214" alt="Kotlin 2.0">
  <img src="https://img.shields.io/badge/licencia-GPL--3.0-FF6B57?style=flat-square&labelColor=121214" alt="Licencia GPL-3.0">
</p>

<p align="center">
  <b>Un teleprompter para Android que te graba mientras lees.</b><br>
  Escribe el guion, elige la duración y pulsa <b>Grabar</b>.<br>
  El texto sube solo junto a la cámara y no sale en el vídeo.
</p>

---

## Índice

- [Qué hace](#qué-hace)
- [Requisitos](#requisitos)
- [Instalación](#instalación)
- [Cómo se usa](#cómo-se-usa)
- [Permisos y privacidad](#permisos-y-privacidad)
- [Estructura del proyecto](#estructura-del-proyecto)
- [Tecnologías](#tecnologías)
- [Diseño](#diseño)
- [Próximamente](#próximamente)
- [Autor](#autor)
- [Licencia](#licencia)

---

## Qué hace

| | |
|---|---|
| **Tus guiones** | Dos listas: **Por grabar** y **Hechos**. Se cambia tocando o deslizando. Al guardar un vídeo, su guion pasa solo a Hechos, y desde ahí puedes abrir la galería. |
| **Guion de ejemplo** | Con la lista vacía, toca el logo y se carga uno de un minuto para probar la app. |
| **Copiar y eliminar** | Mantén pulsado un guion, o su texto, para copiarlo o eliminarlo. Si te equivocas, **Deshacer**. |
| **Duración** | 1, 2, 5 minutos, el tiempo que quieras (icono del reloj) o **sin límite**. |
| **Velocidad constante** | El texto sube siempre igual, a unas 150 palabras por minuto, sea corto o largo. |
| **Reloj con color** | Lo que dura ya el vídeo, con un punto: verde si vas a tiempo, rojo si te has pasado y gris si no hay límite. |
| **Aviso de tiempo** | Al escribir ves cuánto dura el guion, y te avisa si se pasa del tiempo elegido. |
| **Texto junto a la cámara** | Se ven 3 líneas arriba, cerca del objetivo, para no desviar la mirada ni tapar la cara. |
| **Grabación** | Vertical, con la cámara frontal y hasta Full HD. Cuenta atrás 3, 2, 1: empieza a grabar en el 1 para dejar aire al principio del vídeo. |
| **Revisión** | Ves la toma y decides: **Repetir** o **Guardar** en la galería. |

## Requisitos

- **Android 8 o posterior**
- Cámara y micrófono

## Instalación

1. Desde el móvil, abre la última versión en **[Releases](../../releases)** y descarga `MyPrompter.apk`.
2. Ábrela y permite instalar aplicaciones de esta fuente cuando Android lo pida.
3. La primera vez que grabes, acepta los permisos.

Para actualizar, instala la APK nueva encima: los guiones se conservan.

## Cómo se usa

1. **01 · Guion**: pulsa **Nuevo vídeo** y escribe el texto, o toca el icono de pegar si ya lo tienes copiado.
2. **02 · Duración**: elige el tiempo. Debajo verás cuánto dura el texto.
3. **03 · Grabar**: pulsa el botón redondo. Tras el 3, 2, 1, lee la línea que señala la marca roja.
4. Vuelve a pulsar el botón para parar. Si te pasas del tiempo, el punto del reloj se pone rojo, pero la grabación no se corta sola.
5. **04 · Guardar**: mira la toma y guárdala, o repítela. Los vídeos van a `Movies/MyPrompter`.

## Permisos y privacidad

| Permiso | Para qué |
|---|---|
| **Cámara y micrófono** | Grabar el vídeo |
| **Almacenamiento** | Guardar en la galería. Solo se pide en Android 9 o anterior |

MyPrompter no usa internet ni pide cuenta: los guiones y los vídeos se quedan en el móvil.

## Estructura del proyecto

```
MYPROMPTER
├── .github/workflows/apk.yml     Fabrica y publica la APK
├── app/
│   ├── build.gradle.kts          Versión y dependencias
│   └── src/main/
│       ├── java/…/myprompter/
│       │   ├── ListaActivity.kt    Pantalla de guiones
│       │   ├── EditarActivity.kt   Texto y duración
│       │   ├── GrabarActivity.kt   Cámara, texto y revisión
│       │   ├── BaseDatos.kt        Guiones en SQLite
│       │   ├── Avisos.kt           Menús y avisos con «Deshacer»
│       │   ├── Galeria.kt          Guarda el vídeo
│       │   └── Guion.kt            Datos y cálculo del tiempo
│       └── res/                  Pantallas, colores, textos e icono
├── docs/                         Imágenes del README
├── firma/                        Firma de pruebas de la APK
├── README.md
├── CHANGELOG.md
└── LICENSE
```

La firma de `firma/` es pública y solo sirve para pruebas. Para publicar la aplicación en una tienda haría falta una firma privada.

## Tecnologías

| | |
|---|---|
| **Kotlin** | Lenguaje de la aplicación |
| **CameraX** | Cámara y grabación de vídeo |
| **SQLite** | Base de datos de los guiones |
| **GitHub Actions** | Compila la APK y la publica en Releases |

## Diseño

Fondo oscuro y un solo color de señal, el rojo coral. Sigue la misma idea que mis otros programas: [VideoFetch](https://github.com/juangalisteo/videofetch), [StreamFetch](https://github.com/juangalisteo/streamfetch) y [Project Manager](https://github.com/juangalisteo/projectmanager).

| Color | Uso |
|---|---|
| ![#121417](https://img.shields.io/badge/%20-121417-121417?style=flat-square) `#121417` | Fondo |
| ![#1E2126](https://img.shields.io/badge/%20-1E2126-1E2126?style=flat-square) `#1E2126` | Tarjetas |
| ![#F5F6F7](https://img.shields.io/badge/%20-F5F6F7-F5F6F7?style=flat-square) `#F5F6F7` | Texto |
| ![#A6ADB8](https://img.shields.io/badge/%20-A6ADB8-A6ADB8?style=flat-square) `#A6ADB8` | Texto secundario |
| ![#FF6B57](https://img.shields.io/badge/%20-FF6B57-FF6B57?style=flat-square) `#FF6B57` | Acento: botón *Grabar*, marca de lectura y opciones elegidas |

## Próximamente

- [ ] Grabación en horizontal, con el texto pegado al lado de la cámara (v2.0.0)
- [ ] Tamaño de letra, velocidad y pausa
- [ ] Cámara trasera
- [ ] Envío del vídeo al ordenador por wifi

## Autor

| | Papel | GitHub |
|---|---|---|
| **Juan Bautista Galisteo Marqués** | Autor y responsable del proyecto | [@juangalisteo](https://github.com/juangalisteo) |

## Licencia

Distribuido bajo la **Licencia Pública General de GNU v3.0** (GPL-3.0 o posterior). Consulta el archivo [LICENSE](LICENSE).

Puedes usar, estudiar, compartir y modificar MyPrompter. Si repartes una versión modificada, también tiene que publicarse bajo la GPL y con su código fuente.

Copyright © 2026 Juan Bautista Galisteo Marqués.

<p align="center"><sub>MyPrompter v1.4.0 · Juan Bautista Galisteo Marqués</sub></p>

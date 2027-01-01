<p align="center">
  <img src="docs/banner.es.svg" alt="MyPrompter · Tu guion, junto a la cámara" width="100%">
</p>

<p align="center">
  <a href="README.md">English</a> · <b>Español</b>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/versi%C3%B3n-2.1.0-FF6B57?style=flat-square&labelColor=121214" alt="Versión 2.1.0">
  <img src="https://img.shields.io/badge/Android-8%2B-FF6B57?style=flat-square&labelColor=121214" alt="Android 8 o posterior">
  <img src="https://img.shields.io/badge/Kotlin-2.0-FF6B57?style=flat-square&labelColor=121214" alt="Kotlin 2.0">
  <img src="https://img.shields.io/badge/licencia-GPL--3.0-FF6B57?style=flat-square&labelColor=121214" alt="Licencia GPL-3.0">
</p>

<p align="center">
  <b>Un teleprompter para Android que te graba mientras lees.</b><br>
  Escribe el guion y pulsa <b>Grabar</b>.<br>
  El texto sube solo junto a la cámara y no sale en el vídeo.
</p>

<p align="center">
  <img src="docs/capturas/guiones.png" alt="Lista de guiones" width="200">
  <img src="docs/capturas/editar.png" alt="Escribir un guion" width="200">
  <img src="docs/capturas/grabar.png" alt="Pantalla de grabar, con el guion junto a la cámara" width="200">
  <img src="docs/capturas/menu.png" alt="Menú al mantener pulsado un guion" width="200">
</p>

<p align="center"><sub>En la pantalla de grabar, el fondo es un dibujo de ejemplo.</sub></p>

---

## Índice

- [Por qué existe](#por-qué-existe)
- [Qué hace](#qué-hace)
- [Requisitos](#requisitos)
- [Instalación](#instalación)
- [Cómo se usa](#cómo-se-usa)
- [MyPrompter para PC](#myprompter-para-pc)
- [Cómo funciona por dentro](#cómo-funciona-por-dentro)
- [Permisos y privacidad](#permisos-y-privacidad)
- [Estructura del proyecto](#estructura-del-proyecto)
- [Tecnologías](#tecnologías)
- [Compilar y probar](#compilar-y-probar)
- [Diseño](#diseño)
- [Próximamente](#próximamente)
- [Autores](#autores)
- [Licencia](#licencia)

---

## Por qué existe

Grabar un vídeo hablando a cámara obliga a elegir: o te aprendes el texto, o lo lees de otro sitio y se te va la mirada. MyPrompter pone el guion en la misma pantalla con la que te grabas, pegado a la cámara, y lo sube solo a un ritmo cómodo.

## Qué hace

| | |
|---|---|
| **Tus guiones** | Dos pestañas, **Por grabar** y **Hechos**. Se cambia tocando o deslizando. Al guardar un vídeo, su guion pasa solo a Hechos, y desde ahí puedes editarlo o volver a grabarlo. |
| **Texto junto a la cámara** | Se ven 4 líneas arriba, cerca del objetivo, para no desviar la mirada ni tapar la cara. No sale en el vídeo. |
| **Velocidad** | El texto sube a un ritmo constante, unas 150 palabras por minuto. Con el botón **1×** de la pantalla de grabar lo pones más lento (borde rojo, unas 112 palabras) o más rápido (borde verde, unas 169). Se recuerda para la próxima vez. |
| **En horizontal** | Tumba el móvil en la pantalla de grabar y el guion se lee a pantalla completa, sin cámara ni grabación. De pie, vuelve la cámara. |
| **Con el PC** | Un programa para Windows con el mismo teleprompter. Los guiones que guardas en el PC salen solos en el móvil, y un icono manda los vídeos al PC por wifi. |
| **Ajustes** | El engranaje, abajo a la derecha, en el móvil y en el PC: cambia el color de la pantalla. Negro es el de serie; después van seis colores, el blanco y la pipeta, para coger cualquier otro. |
| **Tiempo** | Un minuto de fábrica. Se cambia con el reloj rojo, a la derecha del nombre: al llegar, el punto pasa a rojo. En la tarjeta sale lo que dura el texto. |
| **Reloj con color** | Lo que dura ya el vídeo, con un punto: gris antes de empezar, verde si vas a tiempo y rojo al llegar al tiempo del guion. |
| **Cuenta atrás** | 3, 2, 1. Empieza a grabar durante el 1, que lo avisa con un destello rojo, y deja un poco de aire al principio. |
| **Pausa** | El botón de encima del de parar detiene solo el texto, y al pulsarlo otra vez sigue por donde iba. El vídeo y el tiempo no se paran. |
| **Mover el teleprompter** | Con el icono de las cuatro flechas, al lado del reloj, en la pantalla del guion. En gris está bloqueado arriba; en verde, al grabar lo arrastras con el dedo. |
| **Grabación** | Vertical, con la cámara frontal, sonido y hasta Full HD. |
| **Revisión** | Ves la toma y decides: repetirla (flecha) o guardarla en la galería (disquete). |
| **Pegar de un toque** | Un icono mete en el guion el texto que tengas copiado. |
| **Menús al mantener pulsado** | En un guion: editar, copiar su texto o eliminarlo. En el texto: copiarlo entero, seleccionar un trozo o eliminarlo. |
| **Deslizar para eliminar** | Desliza una tarjeta a la izquierda y aparece la papelera. Para cambiar de pestaña con el dedo, desliza por la zona libre. |
| **Deshacer** | Al eliminar algo tienes unos segundos para recuperarlo. |
| **Guion de ejemplo** | Con la lista vacía, toca el logo y se carga uno de un minuto para probar la app. |

## Requisitos

- **Android 8 o posterior**
- Cámara y micrófono

## Instalación

1. Desde el móvil, abre la última versión en **[Releases](../../releases)** y descarga `MyPrompter.apk`.
2. Ábrela y permite instalar aplicaciones de esta fuente cuando Android lo pida.
3. La primera vez que grabes, acepta los permisos.

Para actualizar, instala la APK nueva encima: los guiones se conservan.

## Cómo se usa

1. **01 · Guion**: pulsa **Vídeo**, ponle un nombre y escribe el texto, o toca el icono de pegar si ya lo tienes copiado.
2. **02 · Tiempo**: un minuto, si no dices otra cosa. Para cambiarlo, toca el reloj rojo y gira las ruedas de minutos y segundos, o toca un número y escríbelo.
3. **03 · Grabar**: elige la velocidad con el botón de la izquierda y pulsa el botón redondo. Tras el 3, 2, 1, lee la línea que señala la marca roja.
4. Vuelve a pulsar el botón para parar. Al llegar al tiempo, el punto del reloj se pone rojo, pero la grabación no se corta sola.
5. **04 · Guardar**: mira la toma y guárdala, o repítela. Los vídeos van a `Movies/MyPrompter`, con el nombre del guion, la fecha y la hora.

En las dos pestañas, toca el nombre de un guion para **editarlo** o el botón redondo para ir directo a **grabarlo**. Para eliminar uno, desliza su tarjeta a la izquierda.

> [!TIP]
> No grabes la pantalla a la vez que usas MyPrompter: las dos aplicaciones piden el micrófono y una puede quedarse sin sonido.

## MyPrompter para PC

<p align="center">
  <img src="docs/capturas/pc.png" alt="Ventana de MyPrompter para PC" width="420">
  <img src="docs/capturas/pc_leer.png" alt="Teleprompter a pantalla completa" width="260">
</p>

1. Descarga `MyPrompter-PC.zip` de **[Releases](../../releases)** y descomprímelo. Necesita Windows y [Python 3.13](https://www.python.org/downloads/), con *Add Python to PATH* marcado.
2. Abre `01_ABRIR.cmd`: el icono sale solo en el escritorio.
3. Pulsa **Vídeo nuevo** para escribir, arrastra un `.md` a la ventana o guárdalo en la carpeta `GUIONES`. El nombre del archivo es el título; dentro va solo el texto.
4. Con los tres puntos de una tarjeta, o con el botón derecho, sale el menú: editar, copiar el texto o eliminar. Lo eliminado va a la papelera de Windows.
5. El triángulo de cada guion abre el teleprompter a pantalla completa. La barra espaciadora lo pone en marcha y lo para, y Escape vuelve a la lista.

**Unir el móvil** (solo la primera vez): con los dos en el mismo wifi, toca el icono de sincronizar del móvil y escribe el código que sale en la ventana del PC. Si Windows pregunta por la red, permite las redes privadas.

Desde entonces, con la app abierta y el PC encendido, los guiones son los mismos en el móvil, en el programa y en la carpeta: lo que creas, cambias o eliminas en un sitio pasa solo a los otros. Los que grabas pasan a **Hechos** en los dos. El icono manda además los vídeos a la carpeta `VIDEOS`. Lo eliminado va a la papelera de Windows. Si cambias el mismo guion en los dos a la vez, se quedan los dos. Los vídeos no se eliminan de un sitio a otro.

## Cómo funciona por dentro

| | |
|---|---|
| **El texto no sale en el vídeo** | Es una capa de la pantalla. La cámara graba por su cuenta, sin pasar por ella. |
| **Velocidad** | 1,2 líneas por segundo a velocidad normal. Se calcula en cada fotograma con el tiempo real, así que no se retrasa aunque el móvil vaya justo. |
| **Arranque** | El reloj empieza cuando la cámara avisa de que ya está grabando. El texto, un segundo y medio después. |
| **Tomas** | Se graban en una carpeta privada. Solo llegan a la galería si pulsas Guardar; al repetir se borran. |
| **Si te llaman** | La toma se corta, pero la app intenta conservarla para que decidas. |
| **Guiones** | En una base de datos SQLite. Se guardan solos al salir de la pantalla. |

## Permisos y privacidad

| Permiso | Para qué |
|---|---|
| **Cámara y micrófono** | Grabar el vídeo |
| **Almacenamiento** | Guardar en la galería. Solo se pide en Android 9 o anterior |
| **Red** | Hablar con tu PC dentro del wifi |

MyPrompter no pide cuenta ni manda nada a internet: los guiones y los vídeos se quedan en el móvil y, si los unes, en tu PC. La conexión pide una llave, pero no va cifrada: úsala en el wifi de casa y no en uno público. Tampoco entran en la copia de seguridad de Android, así que no pasan solos a un móvil nuevo. El icono de pegar solo lee el texto copiado cuando lo tocas.

## Estructura del proyecto

```
MYPROMPTER
├── .github/
│   ├── workflows/apk.yml         Prueba, fabrica y publica la APK
│   ├── workflows/pruebas.yml     Pruebas en un móvil virtual
│   └── probar.sh                 Instala la app, la prueba y hace capturas
├── app/
│   ├── build.gradle.kts          Versión y dependencias
│   └── src/
│       ├── main/
│       │   ├── java/…/myprompter/
│       │   │   ├── ListaActivity.kt    Pestañas y guiones
│       │   │   ├── Interfaz.kt         Cuadrícula, degradado y portada de la marca My
│       │   │   ├── Ajustes.kt          Color de la pantalla y pipeta
│       │   │   ├── EditarActivity.kt   Título y texto
│       │   │   ├── GrabarActivity.kt   Cámara, texto y revisión
│       │   │   ├── Avisos.kt           Menús y avisos con «Deshacer»
│       │   │   ├── FilaDeslizable.kt   Tarjeta que se desliza para eliminar
│       │   │   ├── BaseDatos.kt        Guiones en SQLite
│       │   │   ├── Galeria.kt          Guarda el vídeo
│       │   │   ├── Guion.kt            Datos y cálculo del tiempo
│       │   │   ├── LeerActivity.kt      Teleprompter en horizontal
│       │   │   ├── Giro.kt              Avisa al tumbar el móvil
│       │   │   ├── Mover.kt             Teleprompter fijo o suelto
│       │   │   ├── VentanaTexto.kt      El hueco por el que se lee
│       │   │   ├── Rojas.kt             Palabras en rojo
│       │   │   ├── Punto.kt             Punto de color del tiempo
│       │   │   ├── Rueda.kt             Ruedas para poner el tiempo
│       │   │   ├── Pc.kt                Habla con el PC
│       │   │   ├── Sincronizar.kt       Une los guiones y manda los vídeos
│       │   │   ├── Reparto.kt           Decide qué guion ha cambiado
│       │   │   └── Velocidad.kt        Velocidades del texto
│       │   └── res/              Pantallas, colores, textos e iconos
│       ├── test/                 Pruebas de los cálculos
│       └── androidTest/          Pruebas en el móvil virtual
├── pc/                           Programa para Windows (Python y una página web local)
├── docs/                         Banner y capturas
├── firma/                        Firma de pruebas de la APK
├── README.md / README.es.md     Este documento (inglés / español)
├── CHANGELOG.md / CHANGELOG.es.md
└── LICENSE
```

## Tecnologías

| | |
|---|---|
| **Kotlin** | Lenguaje de la aplicación, con vistas nativas de Android |
| **CameraX** | Cámara y grabación de vídeo |
| **Python** | Programa para Windows, sin nada más que instalar |
| **ViewPager2** | Pestañas que se deslizan |
| **SQLite** | Base de datos de los guiones |
| **UI Automator** | Pruebas que tocan la app como una persona |
| **GitHub Actions** | Prueba la app, compila la APK y la publica en Releases |

## Compilar y probar

Cada cambio del programa en `main` pasa primero por un móvil virtual con Android 10 y pantalla de 1080 × 2340. Si algo falla, la APK no se publica. Las propuestas (*pull requests*) también se prueban. Las pruebas recorren la app entera:

- Escribir, pegar, vaciar, deshacer y guardar un guion.
- Los menús al mantener pulsado, también con la lista llena, y el cambio de pestaña deslizando.
- Deslizar una tarjeta para eliminarla, en las dos pestañas.
- Grabar una toma, comprobar que lleva imagen y sonido, y que llega a la galería.
- Cambiar el color en los ajustes, coger otro con la pipeta y que se quede guardado.
- Salir de la app al revisar una toma: se calla, y sigue al volver.

Las capturas de la última prueba quedan en la rama [`capturas`](../../tree/capturas).

Para compilarla en tu equipo hacen falta JDK 17, el SDK de Android 35 y Gradle 8.9:

```bash
gradle :app:assembleDebug
```

La APK sale en `app/build/outputs/apk/debug/`. La versión se cambia en `app/build.gradle.kts`, junto con `CHANGELOG.md` y `CHANGELOG.es.md`.

> [!NOTE]
> La firma de `firma/` es pública y solo sirve para pruebas. Para publicar la aplicación en una tienda haría falta una firma privada.

## Diseño

Fondo oscuro con cuadrícula y un solo color de señal, el rojo coral. Usa la interfaz común de los programas **My**: la portada, el engranaje y los ajustes son iguales en todos, y cada uno lleva su color. En el PC está en `pc/APP/web/my/`. Sigue la misma idea que mis otros programas: [VideoFetch](https://github.com/juangalisteo/videofetch), [StreamFetch](https://github.com/juangalisteo/streamfetch) y [Project Manager](https://github.com/juangalisteo/projectmanager).

| Color | Uso |
|---|---|
| ![#0B0B0C](https://img.shields.io/badge/%20-0B0B0C-0B0B0C?style=flat-square) `#0B0B0C` | Fondo |
| ![#151516](https://img.shields.io/badge/%20-151516-151516?style=flat-square) `#151516` | Tarjetas |
| ![#EEEEF0](https://img.shields.io/badge/%20-EEEEF0-EEEEF0?style=flat-square) `#EEEEF0` | Texto |
| ![#ABABB2](https://img.shields.io/badge/%20-ABABB2-ABABB2?style=flat-square) `#ABABB2` | Texto secundario |
| ![#FF6B57](https://img.shields.io/badge/%20-FF6B57-FF6B57?style=flat-square) `#FF6B57` | Acento: botón *Grabar*, marca de lectura y opciones elegidas |

## Próximamente

- [ ] Tamaño de letra
- [ ] Cámara trasera

## Autores

| | Papel | GitHub |
|---|---|---|
| **Juan Bautista Galisteo Marqués** | Autor y responsable del proyecto | [@juangalisteo](https://github.com/juangalisteo) |
| **juanmacasado** | Colaborador | [@juanmacasado](https://github.com/juanmacasado) |

## Licencia

Distribuido bajo la **Licencia Pública General de GNU v3.0** (GPL-3.0 o posterior). Consulta el archivo [LICENSE](LICENSE).

Puedes usar, estudiar, compartir y modificar MyPrompter. Si repartes una versión modificada, también tiene que publicarse bajo la GPL y con su código fuente.

Las carátulas de la portada (`fondo.jpg`) son de los vídeos de Juan Galisteo, y el nombre y el logo de My son suyos: no entran en la GPL. Si publicas tu propia versión, pon los tuyos.

Copyright © 2026-2027 Juan Bautista Galisteo Marqués y juanmacasado.

<p align="center"><sub>MyPrompter v2.1.0 · Juan Bautista Galisteo Marqués y juanmacasado</sub></p>

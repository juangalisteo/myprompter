# Historial de versiones

[English](CHANGELOG.md) · **Español**

Todos los cambios importantes de MyPrompter se apuntan aquí.
Formato basado en [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/)
y versiones según [Semantic Versioning](https://semver.org/lang/es/).

## [Sin publicar]

### Cambiado

- En la portada del PC, el botón **+** y el título van centrados, y el nombre empieza en la misma línea que en los demás programas de My y pasa por detrás de las tarjetas.

## [2.1.1] · 01-01-2027

### Cambiado

- Al presentarte, «soy» y tu nombre salen en rojo, en el móvil y en el PC: «Hola, **soy Juan**». El nombre tiene que ir con mayúscula. La palabra importante de cada frase sigue saliendo en rojo.

## [2.1.0] · 01-01-2027

### Añadido

- Los ajustes, en el engranaje de abajo a la derecha, en el móvil y en el PC: el color de la pantalla, los autores y la versión. Negro es el de serie; después van seis colores, el blanco y la pipeta, para coger cualquier otro. Se queda guardado.
- La interfaz común de los programas My: la portada con las carátulas y el nombre grande en línea fina, la cuadrícula de fondo y el degradado del color desde la esquina de abajo.

### Cambiado

- En el PC, el botón principal se llama **Vídeo nuevo** y el nombre va en la portada.
- En el móvil, el botón **Vídeo** queda más separado de los guiones.

## [2.0.0] · 28-12-2026

### Añadido

- El agente de las palabras: lee el guion entero, ve de qué trata y pone en rojo la palabra importante de cada frase. En el móvil y en el PC, sin internet.
- Teleprompter en horizontal en el móvil: al tumbarlo en la pantalla de grabar, el guion se lee a pantalla completa, sin cámara ni grabación. Al ponerlo de pie vuelve la cámara.
- MyPrompter para PC: teleprompter en horizontal, a pantalla completa, con los guiones `.md` de una carpeta. Se pueden escribir en la propia ventana y ver los vídeos que llegan. Cada tarjeta tiene su menú: editar, copiar texto y eliminar, con vuelta atrás.
- Icono con el filo rojo, en el móvil y en el PC. El del escritorio se pone y se actualiza solo.
- En el PC, un solo logo, pequeño y en gris, con el punto en rojo.
- **Hechos** también en el PC: un guion grabado en el móvil pasa solo.
- El móvil y el PC se unen por wifi con un código. Los guiones son los mismos en los dos: lo que creas, cambias o eliminas en uno pasa al otro. El icono de sincronizar manda los vídeos al PC. Puedes unir varios móviles.
- El título de un guion es el nombre de su archivo `.md`: si cambia uno, cambia el otro, en la carpeta, en el programa y en el móvil.
- En horizontal, las líneas se cortan por el sentido: no quedan palabras sueltas ni acaban en «el», «de» o «a».
- Al leer, el texto va pegado a la izquierda, junto a la marca, y la palabra de más peso de cada frase sale en rojo.
- Al grabar, el fondo del teleprompter deja ver un poco la cámara.
- Al grabar, el tiempo sale pequeño arriba a la derecha, junto a la cámara, y los botones quedan más arriba.
- Botón de pausa al grabar, encima del de parar: para solo el texto y lo sigue por donde iba. El vídeo y el tiempo no se paran.
- El teleprompter se puede mover por la pantalla al grabar: se activa antes, en la pantalla del guion, con el icono de las cuatro flechas.
- Por detrás de los puntos de color y de la bola de cada guion sale un círculo gris suave.
- Iconos en los botones de guardar y de repetir la toma.
- Pantalla principal nueva, igual que la del PC: guiones en tarjetas, con el principio del texto y lo que duran.

### Cambiado

- Logo nuevo, el de la marca My: la «m» redondeada con su punto. En el móvil, en el PC y en los iconos.
- La portada lleva el nombre detrás de los guiones y un lema debajo del título.
- El tiempo se pone con el reloj, a la derecha del nombre, en el móvil y en el PC: al llegar, el punto verde pasa a rojo. De fábrica, un minuto.
- La lista va del guion más antiguo al más nuevo, con **#MyPrompter** el primero.
- El botón principal se llama **Vídeo**.
- El menú de un guion queda en editar, copiar texto y eliminar.

## [1.4.0] · 27-12-2026

### Añadido

- Logo en la pantalla principal cuando no hay guiones: al tocarlo se carga el guion de ejemplo, **#MyPrompter**.
- Al mantener pulsado un guion de la lista: editar, copiar su texto o eliminarlo.
- Al mantener pulsado el texto dentro de un guion: copiarlo entero, seleccionar un trozo o eliminarlo.
- Cambio entre **Por grabar** y **Hechos** deslizando con el dedo.
- Al deslizar una tarjeta a la izquierda aparece la papelera; si se desliza hasta más de la mitad, se elimina.
- Pruebas automáticas en un móvil virtual antes de publicar cada APK.
- En la cuenta atrás, el 1 da un destello rojo cuando la cámara empieza a grabar, un tercio de segundo después de salir. El texto arranca un segundo y medio más tarde.
- Botón de velocidad en la pantalla de grabar: **1×**, lenta (borde rojo) y rápida (borde verde), con un velocímetro. Se recuerda, y el tiempo que dura el guion se calcula con ella.
- Raya roja con un punto en el centro, debajo de la última línea del guion, para saber que ha terminado.
- Aviso con **Deshacer** al eliminar un guion o su texto, en vez de preguntar cada vez.

### Cambiado

- El botón principal pasa a llamarse **Nuevo vídeo** y lleva icono.
- Hechos muestra el logo cuando está vacío.
- Volver y borrar son iconos redondos, como en la pantalla de grabar. La papelera deja el guion en blanco sin salir de la pantalla.
- En un guion de Hechos, abajo quedan solo **Guardar** y **Volver a grabar**. Para devolverlo a Por grabar, mantenlo pulsado en la lista.
- Los guiones ya no se suben a la copia de seguridad de Android: se quedan en el móvil ([#2](https://github.com/juangalisteo/myprompter/pull/2), @juanmacasado).
- Las propuestas se prueban antes de aceptarlas y hay pruebas de los cálculos ([#3](https://github.com/juangalisteo/myprompter/pull/3) y [#5](https://github.com/juangalisteo/myprompter/pull/5), @juanmacasado).
- Al guardar sin texto, la app avisa en vez de salir.
- Tarjetas más pequeñas, con el nombre del guion y un botón redondo de grabar, en las dos pestañas.
- El guion de ejemplo ya no aparece solo al instalar la app.

### Corregido

- El menú de una tarjeta de abajo salía cortado: ahora se abre hacia arriba.
- Al revisar la toma, la barra del móvil podía tapar los botones.
- En la pantalla de grabar, el botón de volver se perdía sobre un fondo claro: ahora lleva un fondo transparente oscuro, como el reloj.
- Al salir de la app mientras se revisa una toma, el vídeo se calla y al volver sigue donde estaba ([#1](https://github.com/juangalisteo/myprompter/pull/1), @juanmacasado).

## [1.3.0] · 27-12-2026

### Añadido

- Icono para pegar dentro del recuadro del guion: mete de un toque el texto copiado. Se ve mientras el recuadro está vacío.
- Guion de prueba de un minuto, que viene con la app.

### Cambiado

- El texto sube siempre a la misma velocidad, unas 150 palabras por minuto. Antes, un guion corto iba más lento para llenar el tiempo elegido.
- El tiempo elegido ya no cambia la velocidad: sirve para el punto verde o rojo del reloj.
- Al escribir, la app dice cuánto dura el guion y avisa si se pasa del tiempo.
- Con la lista vacía pone solo «Aún no tienes guiones».

## [1.2.2] · 27-12-2026

### Cambiado

- Cuenta atrás **3, 2, 1**, sin GO!. La cámara empieza a grabar en el 1 y el texto arranca un segundo después.
- El reloj cuenta desde que empieza a grabar, así marca lo que dura el vídeo.
- El texto descuenta ese segundo, para que el vídeo entero dure lo elegido.

## [1.2.1] · 27-12-2026

### Cambiado

- El botón para poner otra duración es un icono de reloj. Al elegir un tiempo, el botón se marca y lo muestra.

## [1.2.0] · 27-12-2026

### Cambiado

- Cuenta atrás **3, 2, 1, GO!**. La cámara empieza a grabar en el 2 y el texto arranca en el GO!, así el vídeo tiene unos dos segundos de aire al principio.
- Si paras antes del GO!, la toma se descarta y vuelves a empezar.

## [1.1.0] · 27-12-2026

### Añadido

- Botón redondo para volver atrás, a la derecha del de grabar. Se esconde mientras se graba.
- Duración **Sin límite**: el guion sube a un ritmo cómodo, unas 150 palabras por minuto.

### Cambiado

- El reloj muestra solo el tiempo que llevas, con un punto de color: verde a tiempo, rojo si te pasas y gris sin límite.
- Duraciones: 1, 2, 5 minutos, otra y sin límite.

## [1.0.2] · 27-12-2026

### Cambiado

- Al grabar, el guion empieza justo donde empieza la imagen, sin pisar la franja negra de arriba, y se ven 3 líneas.

## [1.0.1] · 27-12-2026

### Cambiado

- El nombre con el que se guarda el guion y el vídeo tiene su propio recuadro, con el borde en rojo coral.

## [1.0.0] · 27-12-2026

Primera versión.

### Añadido

- Lista de guiones con dos pestañas: **Por grabar** y **Hechos**.
- Editor con título, texto y duración (1, 2, 3, 5 minutos u otra). Guarda solo al salir.
- Aviso cuando el texto es demasiado largo para el tiempo elegido, con una duración recomendada.
- Grabación en vertical con la cámara frontal, hasta Full HD, con cuenta atrás de 3 segundos.
- El guion sube solo, a la velocidad justa para la duración elegida. Se ven 4 líneas para no tapar la cara, y el texto no sale en el vídeo.
- Revisión de la toma: verla, repetirla o guardarla en la galería (`Movies/MyPrompter`).
- La APK se fabrica y se publica sola con GitHub Actions.

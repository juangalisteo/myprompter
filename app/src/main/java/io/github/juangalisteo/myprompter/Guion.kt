package io.github.juangalisteo.myprompter

/** Duración de un guion que no tiene tiempo máximo. */
const val SIN_LIMITE = 0

/** Un guion de la lista. */
data class Guion(
    val id: Long = 0,
    val titulo: String = "",
    val texto: String = "",
    val segundos: Int = 60,
    val hecho: Boolean = false,
)

fun contarPalabras(texto: String): Int =
    texto.split(Regex("\\s+")).count { palabra -> palabra.any { it.isLetterOrDigit() } }

/** 60 -> «1 min», 90 -> «1 min 30 s», 45 -> «45 s». */
fun textoDuracion(segundos: Int): String {
    val min = segundos / 60
    val seg = segundos % 60
    return when {
        segundos == SIN_LIMITE -> "Sin límite"
        min == 0 -> "$seg s"
        seg == 0 -> "$min min"
        else -> "$min min $seg s"
    }
}

/** 75 -> «1:15». */
fun textoReloj(segundos: Int): String = "%d:%02d".format(segundos / 60, segundos % 60)

/** Ritmo de lectura cómodo, en palabras por minuto. */
const val RITMO_COMODO = 150
const val RITMO_MAXIMO = 175

/** Lo que se tarda en leer el texto a un ritmo cómodo. */
fun segundosComodos(palabras: Int): Int =
    ((palabras * 60 + RITMO_COMODO - 1) / RITMO_COMODO).coerceAtLeast(5)

/** Explica si el texto cabe en el tiempo elegido. */
fun consejoRitmo(palabras: Int, segundos: Int): String {
    if (palabras == 0) return "Escribe el guion y te diré si cabe en el tiempo elegido."
    val base = if (palabras == 1) "1 palabra" else "$palabras palabras"
    if (segundos == SIN_LIMITE) {
        return "$base. A ritmo cómodo dura ${textoDuracion(segundosComodos(palabras))}, más o menos."
    }
    val ritmo = palabras * 60 / segundos
    if (ritmo <= RITMO_MAXIMO) return "$base. Cabe bien en ${textoDuracion(segundos)}."
    // Duración recomendada, redondeada hacia arriba de 15 en 15 segundos.
    val recomendado = (segundosComodos(palabras) + 14) / 15 * 15
    return "$base. Es mucho texto para ${textoDuracion(segundos)}: " +
        "irías muy rápido. Te recomiendo ${textoDuracion(recomendado)}."
}

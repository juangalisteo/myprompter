package io.github.juangalisteo.myprompter

import java.text.Normalizer

/*
 * El agente de las palabras: lee el guion entero y decide cuál importa en cada frase, para ponerla en rojo.
 * Trabaja en el móvil, sin internet. El guion no cambia. Igual que en el PC (pc/APP/web/lectura.js).
 */

/** Lo que pesa cada vez que el guion vuelve a una familia de palabras: eso es su tema. */
private const val TEMA = 5

/** Lo que se les quita a las acabadas en «-mente». */
private const val MENTE = 6

/** Palabras que solo acompañan: valen si en la frase no hay otra. */
private val RELLENO = """propio propia propios propias comienza comienzan comenzar empieza empezar puede puedes pueden poder debes deben debería también
solamente solo algo nada mucho mucha muchos muchas tiene tienes tienen hacer hace manera forma ahora después entonces
está están estás estar estaba estaban estabas estamos estoy será serán sería fuera fueron sido siendo había tenía haber contigo
conmigo consigo nosotros vosotros ellos ellas usted ustedes alguien nadie otro otra otros otras nuestro nuestra nuestros nuestras suyo suya aquí allí siempre nunca"""
    .split(Regex("\\s+")).toSet()

/** Cuando alguien se presenta: «soy Juan», «soy Juan Galisteo». El nombre va con mayúscula, así que «soy consciente» no cuenta. */
private val PRESENTACION = Regex("(?<!\\p{L})[Ss]oy(\\s+\\p{Lu}\\p{Ll}+)+(?!\\p{L})")

private val LETRAS = Regex("\\p{L}+")
private val TILDES = Regex("\\p{M}+")

/** Lo que comparten las palabras de una familia: comprender, comprenderte y comprensión. */
private fun familia(palabra: String): String =
    Normalizer.normalize(palabra.lowercase(), Normalizer.Form.NFD).replace(TILDES, "").take(6)

private fun conSentido(texto: String): List<MatchResult> =
    LETRAS.findAll(texto).filter { it.value.length >= 4 && it.value.lowercase() !in ENLACES }.toList()

/**
 * Dónde está la palabra importante de cada frase y, si alguien se presenta, su «soy» con el nombre.
 * [guion] es el texto entero, del que sale el tema. En las tarjetas solo se ve el principio: [alcance] dice
 * hasta qué letra, y si la elegida queda tapada, la más importante de las que se ven.
 */
fun palabrasConPeso(
    texto: String, cuantas: Int = Int.MAX_VALUE, guion: String = texto, alcance: Int = Int.MAX_VALUE
): List<IntRange> {
    val veces = conSentido(guion).groupingBy { familia(it.value) }.eachCount()
    fun peso(palabra: String) = if (palabra.lowercase() in RELLENO) 0 else
        TEMA * (veces[familia(palabra)] ?: 1) + palabra.length - (if (palabra.endsWith("mente", ignoreCase = true)) MENTE else 0)

    return Regex("[^.!?…]+").findAll(texto).map { frase ->
        val primera = frase.value.indexOfFirst { it.isLetter() }
        fun elegir(palabras: List<MatchResult>): MatchResult? {
            // La primera de la frase solo vale si no hay otra.
            val validas = palabras.filter { it.range.first != primera }.ifEmpty { palabras }
            val mejor = validas.maxByOrNull { peso(it.value) } ?: return null
            // Si en la frase hay dos de la misma familia, la que sale antes.
            return validas.first { familia(it.value) == familia(mejor.value) }
        }

        fun seVe(palabra: MatchResult) = frase.range.first + palabra.range.last < alcance
        val palabras = conSentido(frase.value)
        val elegida = elegir(palabras)
        val buena = if (elegida == null || seVe(elegida)) elegida else elegir(palabras.filter(::seVe)) ?: elegida
        val nombres = PRESENTACION.findAll(frase.value).map { it.range }.toList()
        // Si la importante ya está en la presentación, no se repite.
        val suelta = buena?.range?.takeIf { una -> nombres.none { una.first in it } }
        (nombres + listOfNotNull(suelta)).sortedBy { it.first }.map { frase.range.first + it.first..frase.range.first + it.last }
    }.filter { it.isNotEmpty() }.take(cuantas).flatten().toList()
}

package io.github.juangalisteo.myprompter

import android.content.Context
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan

/** El texto, con la palabra importante de cada frase en rojo, y «soy» con el nombre de quien se presenta. Las elige el agente (Agente.kt). */
fun Context.conRojas(
    texto: String, cuantas: Int = Int.MAX_VALUE, guion: String = texto, alcance: Int = Int.MAX_VALUE
): CharSequence {
    val trozo = SpannableString(texto)
    for (palabra in palabrasConPeso(texto, cuantas, guion, alcance)) {
        trozo.setSpan(
            ForegroundColorSpan(getColor(R.color.acento)),
            palabra.first, palabra.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
    }
    return trozo
}

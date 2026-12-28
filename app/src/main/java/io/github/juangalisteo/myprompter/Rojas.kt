package io.github.juangalisteo.myprompter

import android.content.Context
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan

/** El texto, con la palabra de más peso de cada frase en rojo. */
fun Context.conRojas(texto: String, cuantas: Int = Int.MAX_VALUE): CharSequence {
    val trozo = SpannableString(texto)
    for (palabra in palabrasConPeso(texto, cuantas)) {
        trozo.setSpan(
            ForegroundColorSpan(getColor(R.color.acento)),
            palabra.first, palabra.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
    }
    return trozo
}

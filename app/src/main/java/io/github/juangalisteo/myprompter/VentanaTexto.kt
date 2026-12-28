package io.github.juangalisteo.myprompter

import android.content.Context
import android.util.AttributeSet
import android.widget.ScrollView

/**
 * El hueco por el que se ve el guion al grabar. Lo de abajo se desvanece de verdad, sin un
 * velo encima, porque el fondo deja ver la cámara.
 */
class VentanaTexto(contexto: Context, atributos: AttributeSet?) : ScrollView(contexto, atributos) {
    // El texto no se desplaza aquí dentro, se mueve entero: siempre hay lo mismo que desvanecer.
    override fun getTopFadingEdgeStrength() = 0f
    override fun getBottomFadingEdgeStrength() = 1f
}

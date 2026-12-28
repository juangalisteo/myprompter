package io.github.juangalisteo.myprompter

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.OrientationEventListener

/**
 * Avisa cuando el móvil pasa a estar tumbado o de pie. Usa el sensor, así que funciona
 * aunque el giro de la pantalla esté bloqueado en los ajustes.
 */
class Giro(contexto: Context, private val alCambiar: (tumbado: Boolean) -> Unit) {

    private val espera = Handler(Looper.getMainLooper())
    private var candidato: Boolean? = null

    private val sensor = object : OrientationEventListener(contexto) {
        override fun onOrientationChanged(grados: Int) = mirar(estaTumbado(grados))
    }

    fun escuchar() {
        if (sensor.canDetectOrientation()) sensor.enable()
    }

    fun dejar() {
        sensor.disable()
        espera.removeCallbacksAndMessages(null)
        candidato = null
    }

    /** Tiene que mantenerse un momento, para que un gesto rápido no cambie de pantalla. */
    private fun mirar(tumbado: Boolean?) {
        if (tumbado == candidato) return
        candidato = tumbado
        espera.removeCallbacksAndMessages(null)
        if (tumbado != null) espera.postDelayed({ alCambiar(tumbado) }, 400)
    }
}

/** Sí, no, o nada si está a medias, boca arriba o del revés. */
fun estaTumbado(grados: Int): Boolean? = when (grados) {
    in 60..120, in 240..300 -> true
    in 0..30, in 330..359 -> false
    else -> null
}

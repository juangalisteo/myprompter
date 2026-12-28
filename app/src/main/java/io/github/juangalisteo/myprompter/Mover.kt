package io.github.juangalisteo.myprompter

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.view.View

/**
 * El teleprompter, fijo arriba o suelto para arrastrarlo por la pantalla al grabar.
 * Se activa antes, en la pantalla del guion, y recuerda dónde se dejó.
 */
object Mover {
    private fun ajustes(contexto: Context) = contexto.getSharedPreferences("mover", Context.MODE_PRIVATE)

    fun activado(contexto: Context): Boolean = ajustes(contexto).getBoolean("activado", false)

    fun activar(contexto: Context, si: Boolean) =
        ajustes(contexto).edit().putBoolean("activado", si).apply()

    /** Deja arrastrar [panel] arriba y abajo tocando su [texto]. [tope] dice hasta dónde puede bajar. */
    @SuppressLint("ClickableViewAccessibility")
    fun preparar(panel: View, texto: View, tope: () -> Float) {
        val contexto = panel.context
        if (!activado(contexto)) return
        fun poner(altura: Float) {
            panel.translationY = altura.coerceIn(0f, tope().coerceAtLeast(0f))
            // Suelto, lleva las cuatro esquinas redondas.
            val fondo = if (panel.translationY > 0f) R.drawable.panel_suelto else R.drawable.panel_lectura
            if (panel.tag != fondo) {
                panel.tag = fondo
                val (arriba, abajo) = panel.paddingTop to panel.paddingBottom
                panel.setBackgroundResource(fondo)
                panel.setPadding(0, arriba, 0, abajo)
            }
        }
        // Donde se dejó, cuando ya se sabe lo que mide todo.
        var altura = ajustes(contexto).getFloat("altura", 0f)
        panel.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> panel.post { poner(altura) } }
        var agarre = 0f
        val arrastrar = View.OnTouchListener { _, evento ->
            when (evento.actionMasked) {
                MotionEvent.ACTION_DOWN -> agarre = evento.rawY - panel.translationY
                MotionEvent.ACTION_MOVE -> {
                    poner(evento.rawY - agarre)
                    altura = panel.translationY
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    ajustes(contexto).edit().putFloat("altura", altura).apply()
            }
            true
        }
        panel.setOnTouchListener(arrastrar)
        texto.setOnTouchListener(arrastrar)
    }
}

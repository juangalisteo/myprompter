package io.github.juangalisteo.myprompter

import android.content.Context
import android.view.Gravity
import android.widget.TextView

/** Velocidades del texto. La elegida vale para todos los guiones y se recuerda. */
enum class Velocidad(val factor: Float, val icono: Int?, val nombre: Int) {
    NORMAL(1f, null, R.string.velocidad_normal),
    LENTA(0.75f, R.drawable.ic_lento, R.string.velocidad_lenta),
    RAPIDA(1.125f, R.drawable.ic_rapido, R.string.velocidad_rapida);

    fun siguiente(): Velocidad = values()[(ordinal + 1) % values().size]

    /** 1× si es la normal; si no, un velocímetro: borde verde si va rápido y rojo si va lento. */
    fun pintar(boton: TextView) {
        val contexto = boton.context
        boton.text = if (icono == null) "1×" else ""
        boton.foreground = icono?.let { contexto.getDrawable(it) }
        boton.foregroundGravity = Gravity.CENTER
        boton.isActivated = this == RAPIDA
        boton.isSelected = this == LENTA
        boton.contentDescription =
            contexto.getString(R.string.velocidad_descripcion, contexto.getString(nombre))
    }

    companion object {
        private const val CLAVE = "velocidad"

        fun leer(contexto: Context): Velocidad {
            val guardada = ajustes(contexto).getString(CLAVE, null)
            return values().firstOrNull { it.name == guardada } ?: NORMAL
        }

        fun guardar(contexto: Context, velocidad: Velocidad) =
            ajustes(contexto).edit().putString(CLAVE, velocidad.name).apply()

        private fun ajustes(contexto: Context) =
            contexto.getSharedPreferences("ajustes", Context.MODE_PRIVATE)
    }
}

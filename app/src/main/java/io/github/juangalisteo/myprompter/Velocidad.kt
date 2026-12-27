package io.github.juangalisteo.myprompter

import android.content.Context

/** Velocidades del texto. La elegida vale para todos los guiones y se recuerda. */
enum class Velocidad(val factor: Float, val etiqueta: String, val nombre: Int) {
    NORMAL(1f, "1×", R.string.velocidad_normal),
    LENTA(0.75f, "0,75×", R.string.velocidad_lenta),
    MUY_LENTA(0.5f, "0,5×", R.string.velocidad_muy_lenta);

    fun siguiente(): Velocidad = values()[(ordinal + 1) % values().size]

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

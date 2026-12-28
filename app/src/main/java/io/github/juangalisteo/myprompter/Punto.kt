package io.github.juangalisteo.myprompter

import android.content.res.ColorStateList
import android.graphics.drawable.Animatable
import android.widget.ImageView

/** El punto, quieto y de su color; por detrás sale un círculo gris, más claro si el punto es gris. */
fun ImageView.pintarPunto(color: Int) {
    val circulo = if (color == R.color.tiempo_libre) R.color.texto else R.color.tiempo_libre
    imageTintList = ColorStateList.valueOf(context.getColor(color))
    backgroundTintList = ColorStateList.valueOf(context.getColor(circulo))
    (background as? Animatable)?.start()
}

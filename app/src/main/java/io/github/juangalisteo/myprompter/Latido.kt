package io.github.juangalisteo.myprompter

import android.graphics.drawable.Animatable
import android.view.View
import android.widget.ImageButton

/** Pone a latir el punto o la bola de esta vista. */
fun View.latir() {
    (background as? Animatable)?.start()
    ((this as? ImageButton)?.drawable as? Animatable)?.start()
}

/** El botón grande: la bola que late, o el cuadrado de parar. */
fun ImageButton.pintarMarcha(enMarcha: Boolean) {
    setBackgroundResource(if (enMarcha) R.drawable.boton_parar else R.drawable.boton_grabar)
    setImageResource(if (enMarcha) 0 else R.drawable.bola_grande_late)
    latir()
}

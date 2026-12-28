package io.github.juangalisteo.myprompter

import android.graphics.drawable.Animatable
import android.view.View
import android.widget.ImageButton

/** Pone a latir el punto o la bola de esta vista. */
fun View.latir() {
    (background as? Animatable)?.start()
    ((this as? ImageButton)?.drawable as? Animatable)?.start()
}

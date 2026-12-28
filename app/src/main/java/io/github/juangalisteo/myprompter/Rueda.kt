package io.github.juangalisteo.myprompter

import android.content.Context
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.LinearSnapHelper
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.abs

/** Una rueda de números que se gira con el dedo, como la del despertador. Se ven tres. */
class Rueda @JvmOverloads constructor(context: Context, atributos: AttributeSet? = null) :
    RecyclerView(context, atributos) {

    private val alto = (36 * resources.displayMetrics.density).toInt()
    private val letra = resources.getFont(R.font.geist_semi)
    private var cuantos = 1
    private var vueltas = false

    /** Al tocar el número del centro: para escribirlo con el teclado. */
    var alTocarElCentro: (() -> Unit)? = null

    init {
        layoutManager = LinearLayoutManager(context)
        overScrollMode = OVER_SCROLL_NEVER
        clipToPadding = false
        // Ni ella ni sus números le quitan el turno al que se está escribiendo.
        isFocusable = false
        isFocusableInTouchMode = false
        descendantFocusability = FOCUS_BLOCK_DESCENDANTS
        setPadding(0, alto, 0, alto)
        // Al soltar se queda siempre en un número entero.
        LinearSnapHelper().attachToRecyclerView(this)
    }

    /** Números del 0 a [cuantos], sin contarlo. Con [vueltas], después del último viene el primero. */
    fun preparar(cuantos: Int, valor: Int, vueltas: Boolean) {
        this.cuantos = cuantos
        this.vueltas = vueltas
        adapter = Numeros(if (vueltas) cuantos * 200 else cuantos, vueltas)
        poner(valor)
    }

    fun poner(valor: Int) {
        stopScroll()
        val sitio = if (vueltas) cuantos * 100 + valor else valor
        (layoutManager as LinearLayoutManager).scrollToPositionWithOffset(sitio, 0)
    }

    /** El número que está en el centro. */
    val valor: Int
        get() = (0 until childCount).map { getChildAt(it) }
            .minByOrNull { abs(it.top - alto) }
            ?.let { getChildAdapterPosition(it) % cuantos } ?: 0

    override fun onScrolled(dx: Int, dy: Int) = atenuar()

    override fun onLayout(cambia: Boolean, izquierda: Int, arriba: Int, derecha: Int, abajo: Int) {
        super.onLayout(cambia, izquierda, arriba, derecha, abajo)
        atenuar()
    }

    /** Los de arriba y abajo, más apagados y pequeños que el del centro. */
    private fun atenuar() {
        for (i in 0 until childCount) getChildAt(i).apply {
            val lejos = (abs(top - alto) / alto.toFloat()).coerceIn(0f, 1f)
            alpha = 1f - .7f * lejos
            scaleX = 1f - .2f * lejos
            scaleY = scaleX
        }
    }

    private class Hueco(val numero: TextView) : ViewHolder(numero)

    private inner class Numeros(private val total: Int, private val dosCifras: Boolean) : Adapter<Hueco>() {
        override fun getItemCount() = total

        override fun onCreateViewHolder(parent: ViewGroup, tipo: Int) = Hueco(TextView(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, alto)
            gravity = Gravity.CENTER
            typeface = letra
            fontFeatureSettings = "tnum"
            setTextColor(context.getColor(R.color.texto))
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 21f)
            // Al tocar uno, se pone en el centro; el que ya está ahí, se escribe.
            setOnClickListener {
                if (abs(top - alto) < alto / 2) alTocarElCentro?.invoke() else smoothScrollBy(0, top - alto)
            }
        })

        override fun onBindViewHolder(hueco: Hueco, sitio: Int) {
            val numero = sitio % cuantos
            hueco.numero.text = if (dosCifras) "%02d".format(numero) else numero.toString()
        }
    }
}

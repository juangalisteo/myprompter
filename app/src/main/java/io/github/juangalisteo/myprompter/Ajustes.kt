package io.github.juangalisteo.myprompter

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.InsetDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

/** Los ajustes, desde abajo. Cada color se ve al momento en la pantalla de detrás: [alCambiar]. */
fun Activity.mostrarAjustes(alCambiar: () -> Unit) {
    val densidad = resources.displayMetrics.density
    val ventana = Dialog(this, R.style.DesdeAbajo)
    ventana.setContentView(R.layout.ajustes)
    ventana.findViewById<View>(R.id.panelAjustes).clipToOutline = true
    ventana.findViewById<TextView>(R.id.version).text =
        getString(R.string.version, packageManager.getPackageInfo(packageName, 0).versionName)

    val tapa = ventana.findViewById<View>(R.id.tapaAjustes)
    val mapa = ventana.findViewById<MapaColores>(R.id.mapa)
    val colores = ventana.findViewById<LinearLayout>(R.id.colores)
    fun pintar() {
        val elegido = Interfaz.elegido(this)
        val suyo = Interfaz.COLORES.none { it.second == elegido }
        tapa.background = Portada(this, sombra = false)
        for (n in 0 until colores.childCount) (colores.getChildAt(n) as Bola).apply {
            if (pipeta) color = if (suyo) elegido else Color.TRANSPARENT
            isSelected = if (pipeta) suyo else color == elegido
            invalidate()
        }
    }
    fun elegir(color: Int) {
        Interfaz.elegir(this, color)
        pintar()
        alCambiar()
    }

    val hueco = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
    for ((nombre, color) in Interfaz.COLORES) colores.addView(
        Bola(this, color).apply {
            contentDescription = nombre
            setOnClickListener {
                mapa.visibility = View.GONE
                elegir(color)
            }
        },
        LinearLayout.LayoutParams(hueco),
    )
    colores.addView(
        Bola(this, Color.TRANSPARENT, pipeta = true).apply {
            contentDescription = getString(R.string.otro_color)
            setOnClickListener {
                mapa.visibility = if (mapa.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            }
        },
        LinearLayout.LayoutParams(hueco),
    )
    mapa.alElegir = ::elegir
    pintar()

    ventana.setCanceledOnTouchOutside(true)
    ventana.window?.apply {
        setGravity(Gravity.BOTTOM)
        // A 16 dp de los lados, como las tarjetas.
        val lado = (16 * densidad).toInt()
        setBackgroundDrawable(InsetDrawable(ColorDrawable(Color.TRANSPARENT), lado, 0, lado, lado))
        setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }
    ventana.show()
}

/** Un color de los ajustes; la última es la pipeta. */
@SuppressLint("ViewConstructor")
class Bola(contexto: Context, var color: Int, val pipeta: Boolean = false) : View(contexto) {
    private val densidad = resources.displayMetrics.density
    private val lleno = Paint(Paint.ANTI_ALIAS_FLAG)
    private val filo = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val dibujo = if (pipeta) context.getDrawable(R.drawable.ic_pipeta)!!.mutate() else null

    init {
        isClickable = true
        isFocusable = true
    }

    override fun onDraw(canvas: Canvas) {
        val x = width / 2f
        val y = height / 2f
        val radio = 12.5f * densidad
        lleno.color = color
        canvas.drawCircle(x, y, radio, lleno)
        if (pipeta || color == Interfaz.NEGRO) {
            filo.color = 0x47FFFFFF
            filo.strokeWidth = densidad
            canvas.drawCircle(x, y, radio - densidad / 2, filo)
        }
        if (isSelected) {
            filo.color = Color.WHITE
            filo.strokeWidth = 1.6f * densidad
            canvas.drawCircle(x, y, radio + 3.4f * densidad, filo)
        }
        dibujo?.apply {
            val lado = (7.5f * densidad).toInt()
            setBounds(x.toInt() - lado, y.toInt() - lado, x.toInt() + lado, y.toInt() + lado)
            setTint(if (isSelected) context.getColor(R.color.fondo) else context.getColor(R.color.suave))
            draw(canvas)
        }
    }
}

/** Todos los colores: de lado a lado el tono y, de arriba abajo, de claro a vivo. */
class MapaColores(contexto: Context, atributos: AttributeSet?) : View(contexto, atributos) {
    var alElegir: (Int) -> Unit = {}
    private val tonos = Paint()
    private val claros = Paint()
    private val marca = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.WHITE
        strokeWidth = 2 * resources.displayMetrics.density
        setShadowLayer(strokeWidth, 0f, 0f, 0x99000000.toInt())
    }
    private val marco = RectF()
    private var dedo: Pair<Float, Float>? = null

    override fun onSizeChanged(w: Int, h: Int, antesW: Int, antesH: Int) {
        marco.set(0f, 0f, w.toFloat(), h.toFloat())
        val vuelta = IntArray(7) { Color.HSVToColor(floatArrayOf(it * 60f % 360, 1f, 1f)) }
        tonos.shader = LinearGradient(0f, 0f, w.toFloat(), 0f, vuelta, null, Shader.TileMode.CLAMP)
        claros.shader =
            LinearGradient(0f, 0f, 0f, h.toFloat(), Color.WHITE, 0x00FFFFFF, Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        val radio = 12 * resources.displayMetrics.density
        canvas.drawRoundRect(marco, radio, radio, tonos)
        canvas.drawRoundRect(marco, radio, radio, claros)
        dedo?.let { (x, y) -> canvas.drawCircle(x, y, radio * .75f, marca) }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(evento: MotionEvent): Boolean {
        if (evento.action != MotionEvent.ACTION_DOWN && evento.action != MotionEvent.ACTION_MOVE) return true
        parent.requestDisallowInterceptTouchEvent(true)
        val x = evento.x.coerceIn(0f, marco.width())
        val y = evento.y.coerceIn(0f, marco.height())
        dedo = x to y
        invalidate()
        alElegir(Color.HSVToColor(floatArrayOf(x / marco.width() * 359.9f, y / marco.height(), 1f)))
        return true
    }
}

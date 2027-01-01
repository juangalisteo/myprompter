package io.github.juangalisteo.myprompter

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.RippleDrawable

/**
 * La interfaz de los programas de My, igual que en el PC: la cuadrícula con el degradado del
 * color y la portada con las carátulas. Si cambia allí, hay que cambiarla también aquí.
 */
object Interfaz {
    /** Negro: el de la marca. La ventana, negra, y lo demás en el color de MyPrompter. */
    const val NEGRO = Color.BLACK

    /** Los de los ajustes, en su orden. */
    val COLORES = listOf(
        "Negro" to NEGRO,
        "Rojo" to 0xFFFF5A5F.toInt(),
        "Naranja" to 0xFFFF9A45.toInt(),
        "Amarillo" to 0xFFFFD93D.toInt(),
        "Verde" to 0xFF4FD17F.toInt(),
        "Azul" to 0xFF4AA8FF.toInt(),
        "Morado" to 0xFFA26BFF.toInt(),
        "Blanco" to Color.WHITE,
    )

    private fun guardado(contexto: Context) = contexto.getSharedPreferences("interfaz", Context.MODE_PRIVATE)

    fun elegido(contexto: Context) = guardado(contexto).getInt("color", NEGRO)

    fun elegir(contexto: Context, color: Int) = guardado(contexto).edit().putInt("color", color).apply()

    /** El que tiñe la pantalla: el elegido o, en negro, el de MyPrompter. */
    fun tinte(contexto: Context): Int =
        elegido(contexto).let { if (it == NEGRO) contexto.getColor(R.color.acento) else it }
}

/** Mezcla dos colores: [parte] es lo que hay de [uno]. */
fun mezcla(uno: Int, otro: Int, parte: Float): Int {
    fun canal(a: Int, b: Int) = (a * parte + b * (1 - parte)).toInt().coerceIn(0, 255)
    return Color.rgb(
        canal(Color.red(uno), Color.red(otro)),
        canal(Color.green(uno), Color.green(otro)),
        canal(Color.blue(uno), Color.blue(otro)),
    )
}

private fun transparente(color: Int, parte: Float) =
    Color.argb((255 * parte).toInt(), Color.red(color), Color.green(color), Color.blue(color))

/** El fondo de la pantalla: cuadrícula y, desde abajo a la derecha, el degradado del color. */
class Cuadricula(contexto: Context) : Drawable() {
    private val paso = 28 * contexto.resources.displayMetrics.density
    private val grosor = maxOf(1f, contexto.resources.displayMetrics.density / 2)
    private val tinte = Interfaz.tinte(contexto)
    private val deSerie = Interfaz.elegido(contexto) == Interfaz.NEGRO
    private val fondo = contexto.getColor(R.color.fondo).let { if (deSerie) it else mezcla(tinte, it, .07f) }
    private val luz = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val raya = Paint().apply { color = transparente(Color.WHITE, .055f) }

    override fun onBoundsChange(bounds: Rect) {
        if (bounds.isEmpty) return
        val fuerza = if (deSerie) .40f else .50f
        luz.shader = RadialGradient(
            0f, 0f, 1f,
            intArrayOf(
                transparente(tinte, fuerza), transparente(tinte, fuerza * .46f),
                transparente(tinte, fuerza * .12f), transparente(tinte, 0f),
            ),
            floatArrayOf(0f, .38f, .72f, 1f), Shader.TileMode.CLAMP,
        ).apply {
            setLocalMatrix(Matrix().apply {
                setScale(bounds.width() * .95f, bounds.height() * .62f)
                postTranslate(bounds.right.toFloat(), bounds.bottom.toFloat())
            })
        }
    }

    override fun draw(canvas: Canvas) {
        canvas.drawColor(fondo)
        canvas.drawRect(bounds, luz)
        var x = bounds.left + paso * .43f
        while (x < bounds.right) {
            canvas.drawRect(x, bounds.top.toFloat(), x + grosor, bounds.bottom.toFloat(), raya)
            x += paso
        }
        var y = bounds.top + paso
        while (y < bounds.bottom) {
            canvas.drawRect(bounds.left.toFloat(), y, bounds.right.toFloat(), y + grosor, raya)
            y += paso
        }
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(filtro: ColorFilter?) = Unit
    @Deprecated("Lo pide Android") override fun getOpacity() = PixelFormat.OPAQUE
}

/** Las carátulas en gris, con el color encima. Con [sombra], más oscuras donde va el título. */
class Portada(contexto: Context, private val sombra: Boolean) : Drawable() {
    private val radio = 20 * contexto.resources.displayMetrics.density
    private val tinte = Interfaz.tinte(contexto)
    private val foto = caratulas(contexto)
    private val gris = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        // En gris, más clara y con algo menos de contraste: así el color manda.
        colorFilter = ColorMatrixColorFilter(ColorMatrix().apply {
            setSaturation(0f)
            postConcat(
                ColorMatrix(
                    floatArrayOf(
                        3.15f, 0f, 0f, 0f, 13f,
                        0f, 3.15f, 0f, 0f, 13f,
                        0f, 0f, 3.15f, 0f, 13f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
            )
        })
    }
    private val color = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY) }
    private val oscuro = Paint()
    private val encaje = Matrix()

    override fun onBoundsChange(bounds: Rect) {
        if (bounds.isEmpty) return
        val ancho = bounds.width().toFloat()
        // Mucho más grande que el hueco, para que se reconozcan las carátulas.
        val escala = maxOf(ancho * 2.1f / foto.width, bounds.height().toFloat() / foto.height)
        encaje.setScale(escala, escala)
        encaje.postTranslate(
            bounds.left + (ancho - foto.width * escala) * .62f,
            bounds.top + (bounds.height() - foto.height * escala) * .4f,
        )
        val noche = Color.rgb(7, 6, 12)
        color.shader = LinearGradient(
            0f, 0f, ancho, bounds.height().toFloat(),
            mezcla(tinte, noche, .74f), mezcla(tinte, noche, .56f), Shader.TileMode.CLAMP,
        )
        oscuro.shader = LinearGradient(
            0f, 0f, ancho, 0f,
            intArrayOf(transparente(noche, .55f), transparente(noche, .45f), transparente(noche, 0f)),
            floatArrayOf(.08f, .36f, .62f), Shader.TileMode.CLAMP,
        )
    }

    override fun draw(canvas: Canvas) {
        val capa = canvas.saveLayer(
            bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat(), null
        )
        canvas.drawBitmap(foto, encaje, gris)
        canvas.drawRect(bounds, color)
        if (sombra) canvas.drawRect(bounds, oscuro)
        canvas.restoreToCount(capa)
    }

    override fun getOutline(outline: Outline) = outline.setRoundRect(bounds, radio)
    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(filtro: ColorFilter?) = Unit
    @Deprecated("Lo pide Android") override fun getOpacity() = PixelFormat.OPAQUE

    companion object {
        private var leida: Bitmap? = null

        private fun caratulas(contexto: Context): Bitmap = leida
            ?: BitmapFactory.decodeResource(contexto.resources, R.drawable.fondo).also { leida = it }

        /** La de la pantalla de inicio, que además se pulsa. */
        fun boton(contexto: Context) =
            RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), Portada(contexto, sombra = true), null)
    }
}

package io.github.juangalisteo.myprompter

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Copia la toma buena a la galería, en la carpeta Movies/MyPrompter. */
object Galeria {
    private const val CARPETA = "MyPrompter"

    /** Hay que llamarla fuera del hilo principal. Lanza una excepción si falla. */
    fun guardar(context: Context, toma: File, titulo: String) {
        val nombre = nombreArchivo(titulo)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            guardarModerno(context, toma, nombre)
        } else {
            guardarAntiguo(context, toma, nombre)
        }
    }

    private fun nombreArchivo(titulo: String): String {
        val limpio = titulo.replace(Regex("[^\\p{L}\\p{N}]+"), "_").trim('_').take(40)
        val fecha = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "${limpio.ifEmpty { "guion" }}_$fecha.mp4"
    }

    private fun guardarModerno(context: Context, toma: File, nombre: String) {
        val galeria = context.contentResolver
        val ficha = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, nombre)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/$CARPETA")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val coleccion = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val destino = galeria.insert(coleccion, ficha) ?: throw IOException("Sin destino")
        try {
            val salida = galeria.openOutputStream(destino) ?: throw IOException("Sin salida")
            salida.use { s -> toma.inputStream().use { it.copyTo(s) } }
            val lista = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            galeria.update(destino, lista, null, null)
        } catch (e: Exception) {
            galeria.delete(destino, null, null)
            throw e
        }
    }

    @Suppress("DEPRECATION")
    private fun guardarAntiguo(context: Context, toma: File, nombre: String) {
        val peliculas = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        val carpeta = File(peliculas, CARPETA)
        if (!carpeta.isDirectory && !carpeta.mkdirs()) throw IOException("Sin carpeta")
        val destino = File(carpeta, nombre)
        try {
            toma.copyTo(destino)
        } catch (e: Exception) {
            destino.delete()
            throw e
        }
        MediaScannerConnection.scanFile(
            context.applicationContext, arrayOf(destino.path), arrayOf("video/mp4"), null
        )
    }
}

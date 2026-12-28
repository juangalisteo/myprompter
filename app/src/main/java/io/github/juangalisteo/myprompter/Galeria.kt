package io.github.juangalisteo.myprompter

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Un vídeo ya guardado en la galería. */
data class Video(val nombre: String, val bytes: Long, val sitio: Uri)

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

    /** Los vídeos que ha guardado la app, del más antiguo al más nuevo. */
    fun videos(context: Context): List<Video> {
        val moderno = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val coleccion = if (moderno) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        @Suppress("DEPRECATION")
        val donde = if (moderno) MediaStore.MediaColumns.RELATIVE_PATH else MediaStore.MediaColumns.DATA
        val lista = mutableListOf<Video>()
        context.contentResolver.query(
            coleccion,
            arrayOf(
                MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.SIZE,
            ),
            "$donde LIKE ?",
            arrayOf("%${Environment.DIRECTORY_MOVIES}/$CARPETA/%"),
            "${MediaStore.MediaColumns._ID} ASC"
        )?.use { c ->
            while (c.moveToNext()) {
                val nombre = c.getString(1) ?: continue
                val sitio = ContentUris.withAppendedId(coleccion, c.getLong(0))
                // El tamaño de verdad: el de la ficha puede no estar al día.
                val bytes = try {
                    context.contentResolver.openFileDescriptor(sitio, "r")?.use { it.statSize }
                } catch (e: IOException) {
                    null
                } ?: continue
                if (bytes > 0) lista += Video(nombre, bytes, sitio)
            }
        }
        return lista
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

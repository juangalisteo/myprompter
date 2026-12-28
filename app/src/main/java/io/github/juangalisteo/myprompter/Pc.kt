package io.github.juangalisteo.myprompter

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.Proxy
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Un guion tal como llega del PC. */
data class GuionPc(
    val archivo: String, val titulo: String, val texto: String, val huella: String,
    val hecho: Boolean = false, val creado: Long = 0,
    val segundos: Int = MINUTO,
)

/** El PC ya no reconoce la llave: hay que volver a unirlos con el código. */
class SinPermiso : IOException()

/**
 * Habla con MyPrompter para PC dentro del wifi. Nada sale a internet.
 * Todas las funciones esperan a la red: hay que llamarlas fuera del hilo principal.
 */
class Pc(contexto: Context) {

    companion object {
        const val PUERTO = 47811

        fun firmar(llave: String, reto: String): String =
            Mac.getInstance("HmacSHA256").run {
                init(SecretKeySpec(llave.toByteArray(), "HmacSHA256"))
                hexadecimal(doFinal(reto.toByteArray()))
            }

        private fun hexadecimal(datos: ByteArray) = datos.joinToString("") { "%02x".format(it) }
    }

    private val ajustes =
        contexto.applicationContext.getSharedPreferences("pc", Context.MODE_PRIVATE)

    private var llave: String?
        get() = ajustes.getString("llave", null)
        set(valor) = ajustes.edit().putString("llave", valor).apply()

    /** Dirección del PC que ha contestado, como «192.168.1.20:47811». */
    @Volatile
    private var direccion: String? = null

    val unido: Boolean get() = llave != null

    fun olvidar() {
        llave = null
        direccion = null
    }

    // --- Encontrarlo ---

    /**
     * Pregunta por la red dónde está el PC. Si ya están unidos, solo vale el que demuestre
     * que tiene la misma llave: así no se le manda nada a otro equipo. Con «cualquiera» vale
     * también uno nuevo, para volver a unirlos con el código.
     */
    fun buscar(cualquiera: Boolean = false): Boolean {
        val reto = ByteArray(16).also { SecureRandom().nextBytes(it) }.let { hexadecimal(it) }
        val pregunta = JSONObject().put("app", "MyPrompter").put("reto", reto).toString().toByteArray()
        val esperada = if (cualquiera) null else llave?.let { firmar(it, reto) }
        val guardada = ajustes.getString("ip", null)
        direccion = try {
            DatagramSocket().use { enchufe ->
                enchufe.broadcast = true
                guardada?.let { enviar(enchufe, pregunta, InetAddress.getByName(it)) }
                encontrar(enchufe, esperada, 400) ?: run {
                    // No está donde siempre: se pregunta a todo el wifi.
                    todos().forEach { enviar(enchufe, pregunta, it) }
                    encontrar(enchufe, esperada, 1500)
                }
            }
        } catch (e: IOException) {
            null
        }
        return direccion != null
    }

    private fun enviar(enchufe: DatagramSocket, datos: ByteArray, destino: InetAddress) {
        try {
            enchufe.send(DatagramPacket(datos, datos.size, destino, PUERTO))
        } catch (e: IOException) {
            // Esa dirección no existe; se prueba con la siguiente.
        }
    }

    private fun encontrar(enchufe: DatagramSocket, esperada: String?, espera: Int): String? {
        val limite = System.nanoTime() + espera * 1_000_000L
        val sobre = DatagramPacket(ByteArray(1024), 1024)
        while (true) {
            val queda = ((limite - System.nanoTime()) / 1_000_000).toInt()
            if (queda <= 0) return null
            enchufe.soTimeout = queda
            sobre.length = 1024
            try {
                enchufe.receive(sobre)
            } catch (e: SocketTimeoutException) {
                return null
            }
            val puerto = puertoDe(String(sobre.data, 0, sobre.length), esperada) ?: continue
            val ip = sobre.address.hostAddress ?: continue
            ajustes.edit().putString("ip", ip).apply()
            return "$ip:$puerto"
        }
    }

    private fun puertoDe(respuesta: String, esperada: String?): Int? = try {
        val datos = JSONObject(respuesta)
        val esEl = esperada == null || MessageDigest.isEqual(
            esperada.toByteArray(), datos.getString("prueba").toByteArray()
        )
        datos.getInt("puerto").takeIf { datos.getString("app") == "MyPrompter" && esEl }
    } catch (e: Exception) {
        null
    }

    /** La dirección de aviso general y, por si el router no la deja pasar, los equipos uno a uno. */
    private fun todos(): List<InetAddress> {
        val lista = mutableListOf<InetAddress>(InetAddress.getByName("255.255.255.255"))
        for (red in NetworkInterface.getNetworkInterfaces()) {
            if (!red.isUp || red.isLoopback || red.isPointToPoint) continue
            for (direccion in red.interfaceAddresses) {
                val propia = direccion.address as? Inet4Address ?: continue
                if (!propia.isSiteLocalAddress) continue
                direccion.broadcast?.let { lista += it }
                val partes = propia.address
                for (n in 1..254) {
                    if (n.toByte() == partes[3]) continue
                    lista += InetAddress.getByAddress(byteArrayOf(partes[0], partes[1], partes[2], n.toByte()))
                }
            }
        }
        return lista
    }

    // --- Hablar con él ---

    /** Cambia el código que sale en el PC por la llave. Falso si el código no es ese. */
    fun unir(codigo: String): Boolean {
        val conexion = abrir("/emparejar", "POST", conLlave = false)
        return try {
            val datos = JSONObject().put("codigo", codigo).toString().toByteArray()
            conexion.doOutput = true
            conexion.setFixedLengthStreamingMode(datos.size)
            conexion.outputStream.use { it.write(datos) }
            if (conexion.responseCode != 200) return false
            llave = JSONObject(leer(conexion)).getString("llave")
            true
        } finally {
            conexion.disconnect()
        }
    }

    /** Falso si el programa del PC es de antes y no sabe recibir guiones. */
    var alDia = false
        private set

    fun guiones(): List<GuionPc> {
        val lista = JSONArray(pedir("/guiones"))
        return (0 until lista.length()).map { i ->
            val uno = lista.getJSONObject(i)
            GuionPc(
                uno.getString("archivo"), uno.getString("titulo"),
                uno.getString("texto"), uno.getString("huella"),
                uno.optBoolean("hecho"), (uno.optDouble("creado", 0.0) * 1000).toLong(),
                uno.optInt("segundos", MINUTO),
            )
        }.also { alDia = (0 until lista.length()).all { i -> lista.getJSONObject(i).has("hecho") } }
    }

    /**
     * Crea o cambia un guion en el PC. Devuelve cómo ha quedado allí, o nada si allí también
     * ha cambiado: en la próxima vuelta se verá qué hacer.
     */
    fun guardar(guion: Guion): GuionPc? {
        val datos = JSONObject().put("titulo", guion.titulo).put("texto", guion.texto)
            .put("hecho", guion.hecho).put("segundos", guion.segundos)
        guion.archivo?.let { datos.put("archivo", it).put("huella", guion.huella) }
        val respuesta = mandar("/guion", datos) ?: return null
        val archivo = respuesta.getString("archivo")
        return GuionPc(
            archivo, respuesta.optString("titulo", guion.titulo), guion.texto,
            respuesta.getString("huella"), segundos = guion.segundos,
        )
    }

    /** Lo manda a la papelera del PC. */
    fun eliminar(uno: Eliminado) {
        mandar("/eliminar", JSONObject().put("archivo", uno.archivo).put("huella", uno.huella))
    }

    /** Nada si el PC dice que no puede ser: no lo entiende, ya no está o ha cambiado. */
    private fun mandar(ruta: String, datos: JSONObject): JSONObject? {
        val conexion = abrir(ruta, "POST")
        try {
            val bytes = datos.toString().toByteArray()
            conexion.doOutput = true
            conexion.setFixedLengthStreamingMode(bytes.size)
            conexion.outputStream.use { it.write(bytes) }
            if (conexion.responseCode in listOf(400, 404, 409)) return null
            comprobar(conexion)
            return JSONObject(leer(conexion))
        } finally {
            conexion.disconnect()
        }
    }

    /** Le dice al PC cuáles de sus guiones están hechos, para que salgan igual allí. */
    fun hechos(cuales: Map<String, Boolean>) {
        mandar("/hechos", JSONObject(cuales))
    }

    /** Los vídeos que el PC ya tiene. */
    fun videos(): Set<String> {
        val lista = JSONArray(pedir("/videos"))
        return (0 until lista.length()).map { lista.getString(it) }.toSet()
    }

    fun mandar(nombre: String, bytes: Long, entrada: InputStream) {
        val conexion = abrir("/videos/" + URLEncoder.encode(nombre, "UTF-8").replace("+", "%20"), "PUT")
        try {
            conexion.doOutput = true
            conexion.setFixedLengthStreamingMode(bytes)
            conexion.outputStream.use { entrada.copyTo(it, 1 shl 16) }
            comprobar(conexion)
        } finally {
            conexion.disconnect()
        }
    }

    private fun pedir(ruta: String): String {
        val conexion = abrir(ruta, "GET")
        try {
            comprobar(conexion)
            return leer(conexion)
        } finally {
            conexion.disconnect()
        }
    }

    private fun abrir(ruta: String, forma: String, conLlave: Boolean = true): HttpURLConnection {
        val sitio = direccion ?: throw IOException("El PC no está")
        val conexion = URL("http://$sitio$ruta").openConnection(Proxy.NO_PROXY) as HttpURLConnection
        conexion.requestMethod = forma
        conexion.connectTimeout = 3000
        conexion.readTimeout = 30000
        conexion.instanceFollowRedirects = false
        if (conLlave) llave?.let { conexion.setRequestProperty("Authorization", "Bearer $it") }
        return conexion
    }

    private fun comprobar(conexion: HttpURLConnection) {
        when (conexion.responseCode) {
            200 -> Unit
            401 -> throw SinPermiso()
            else -> throw IOException("Respuesta ${conexion.responseCode}")
        }
    }

    private fun leer(conexion: HttpURLConnection) =
        conexion.inputStream.bufferedReader().use { it.readText() }
}

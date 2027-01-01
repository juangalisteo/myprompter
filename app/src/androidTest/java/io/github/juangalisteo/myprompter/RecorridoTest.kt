package io.github.juangalisteo.myprompter

import android.Manifest
import android.content.Context
import android.content.Intent
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.AudioManager
import android.os.SystemClock
import android.provider.MediaStore
import android.view.View
import android.widget.TextView
import android.widget.VideoView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Configurator
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import java.io.File

/** Recorre la app como lo haría una persona, tocando los botones, y hace capturas. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class RecorridoTest {

    @get:Rule
    val permisos: GrantPermissionRule =
        GrantPermissionRule.grant(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)

    private val app: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val movil = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    @Before
    fun abrir() {
        // El reloj cambia sin parar: no hay que esperar a que la pantalla esté quieta.
        Configurator.getInstance().waitForIdleTimeout = 300
        BaseDatos.de(app).listar().forEach { BaseDatos.de(app).borrar(it.id) }
        Velocidad.guardar(app, Velocidad.NORMAL)
        app.getSharedPreferences("pc", 0).edit().clear().commit()
        app.getSharedPreferences("interfaz", 0).edit().clear().commit()
        abrirApp()
    }

    private fun abrirApp() {
        val intento = app.packageManager.getLaunchIntentForPackage(app.packageName)!!
        app.startActivity(intento.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK))
        ver("nuevo")
        Thread.sleep(800)
    }

    private fun ver(id: String, espera: Long = 8000): UiObject2 {
        val vista = movil.wait(Until.findObject(By.res(app.packageName, id)), espera)
        assertNotNull("No se ve «$id»", vista)
        return vista
    }

    private fun hay(texto: String, espera: Long = 5000): UiObject2 {
        val vista = movil.wait(Until.findObject(By.text(texto)), espera)
        assertNotNull("No se ve el texto «$texto»", vista)
        return vista
    }

    private fun foto(nombre: String) {
        movil.waitForIdle(1000)
        Thread.sleep(400)
        val carpeta = File(app.getExternalFilesDir(null), "fotos").apply { mkdirs() }
        movil.takeScreenshot(File(carpeta, "$nombre.png"))
    }

    private fun texto(id: Int) = app.getString(id)

    /** Lo que hay escrito de verdad: vacío si solo se ve la ayuda del recuadro. */
    private fun escrito(id: String, ayuda: Int): String {
        val visto = ver(id).text ?: ""
        return if (visto == texto(ayuda)) "" else visto
    }

    /** Los guiones de la versión anterior siguen ahí al actualizar. */
    @Test
    fun a_actualizar() {
        android.database.sqlite.SQLiteDatabase.create(null).use { db ->
            db.execSQL("CREATE TABLE guiones (id INTEGER PRIMARY KEY AUTOINCREMENT, titulo TEXT NOT NULL, texto TEXT NOT NULL, segundos INTEGER NOT NULL, hecho INTEGER NOT NULL DEFAULT 0, archivo TEXT, huella TEXT)")
            db.execSQL("CREATE TABLE eliminados (archivo TEXT PRIMARY KEY, huella TEXT NOT NULL)")
            db.execSQL("INSERT INTO guiones (titulo, texto, segundos, hecho, archivo, huella) VALUES ('Uno', 'Hola', 120, 1, 'uno.md', 'h')")
            db.execSQL("INSERT INTO eliminados VALUES ('dos.md', 'x')")
            BaseDatos.de(app).onUpgrade(db, 4, 6)
            db.rawQuery("SELECT titulo, texto, hecho, archivo, huella, tocado, creado, segundos FROM guiones", null).use { c ->
                assertEquals(1, c.count)
                c.moveToFirst()
                assertEquals(listOf("Uno", "Hola", "1", "uno.md", "h", "2", "1", "60"), (0..7).map { c.getString(it) })
            }
            db.rawQuery("SELECT archivo, huella, cuando FROM eliminados", null).use { c ->
                c.moveToFirst()
                assertEquals(listOf("dos.md", "x", "0"), (0..2).map { c.getString(it) })
            }
        }
    }

    /** La foto de la documentación, con guiones como los de verdad. */
    @Test
    fun a_escaparate() {
        BaseDatos.de(app).cargarEjemplo()
        for ((titulo, texto) in listOf(
            "Era de Acuario" to "Vivimos un cambio de era. La pregunta no es cuándo empieza, sino qué vas a hacer tú con él.",
            "¿Qué ha dicho?" to "La conciencia no se busca fuera: se despierta dentro. Cuando observas tus pensamientos sin pelearte con ellos, descubres que tú no eres el ruido.",
            "Despertar" to "Despertar no es un destino. Es una decisión pequeña que se toma cada mañana, antes de mirar el móvil.",
            "El silencio" to "El silencio no está vacío. Está lleno de respuestas que no sabías que estabas buscando.",
            "Primado Negativo" to "Hay frases que se quedan contigo toda la vida. Esta es una de ellas, y hoy te cuento por qué.",
        )) BaseDatos.de(app).guardar(Guion(titulo = titulo, texto = texto))
        abrirApp()
        assertEquals("#MyPrompter", ver("titulo").text)
        foto("00_escaparate")
    }

    @Test
    fun a_escribirGuardarYBorrar() {
        foto("01_sin_guiones")
        ver("nuevo").click()
        ver("pegar")
        foto("02_nuevo")

        ver("listo").click()
        hay(texto(R.string.falta_texto_guardar))
        foto("03_guardar_vacio")
        ver("listo")
        ver("grabar").click()
        hay(texto(R.string.falta_texto))

        InstrumentationRegistry.getInstrumentation().runOnMainSync { app.copiarTexto("Texto pegado para probar") }
        ver("pegar").click()
        hay("Texto pegado para probar")
        ver("titulo").text = "Mi prueba"
        movil.pressBack().let { }
        if (movil.findObject(By.res(app.packageName, "borrar")) == null) {
            // El teclado no estaba abierto y se ha salido: se vuelve a entrar.
            hay("Mi prueba").click()
        }

        ver("borrar").click()
        hay(texto(R.string.deshacer))
        assertEquals("", escrito("titulo", R.string.titulo))
        assertEquals("", escrito("texto", R.string.texto_guion))
        foto("04_papelera")
        hay(texto(R.string.deshacer)).click()
        hay("Texto pegado para probar")
        hay("Mi prueba")

        ver("texto").longClick()
        hay(texto(R.string.seleccionar))
        foto("05_menu_texto")
        hay(texto(R.string.seleccionar)).click()
        Thread.sleep(1200)
        foto("06_seleccionar")
        movil.pressBack()
        Thread.sleep(500)
        if (movil.findObject(By.res(app.packageName, "listo")) != null) ver("listo").click()
        hay("Mi prueba")
        assertEquals(1, BaseDatos.de(app).listar().size)
    }

    /** El engranaje: los colores, la pipeta y que se quede guardado. */
    @Test
    fun b_ajustes() {
        ver("logo").click()
        hay(texto(R.string.guion_ejemplo))
        ver("ajustes").click()
        ver("panelAjustes")
        foto("40_ajustes")
        hay("© 2027 Juan Galisteo y juanmacasado")
        movil.findObject(By.desc("Azul")).click()
        Thread.sleep(400)
        assertEquals(0xFF4AA8FF.toInt(), Interfaz.elegido(app))
        foto("41_azul_ajustes")
        movil.findObject(By.desc(texto(R.string.otro_color))).click()
        val mapa = ver("mapa").visibleBounds
        movil.click(mapa.left + mapa.width() / 2, mapa.bottom - 20)
        Thread.sleep(400)
        assertTrue("La pipeta no coge el color", Interfaz.COLORES.none { it.second == Interfaz.elegido(app) })
        foto("42_pipeta")
        movil.findObject(By.desc("Azul")).click()
        movil.pressBack()
        ver("nuevo")
        foto("43_azul")
        abrirApp()
        assertEquals(0xFF4AA8FF.toInt(), Interfaz.elegido(app))
        ver("ajustes").click()
        ver("panelAjustes")
        movil.findObject(By.desc("Negro")).click()
        Thread.sleep(300)
        assertEquals(Interfaz.NEGRO, Interfaz.elegido(app))
    }

    @Test
    fun b_menuDeLaLista() {
        ver("logo").click()
        hay(texto(R.string.guion_ejemplo))
        foto("07_ejemplo")
        ver("titulo").longClick()
        Thread.sleep(600)
        foto("08_menu_lista")
        hay(texto(R.string.copiar_texto))
        hay(texto(R.string.eliminar)).click()
        hay(texto(R.string.guion_eliminado))
        assertEquals(0, BaseDatos.de(app).listar().size)
        foto("09_deshacer")
        hay(texto(R.string.deshacer)).click()
        hay(texto(R.string.guion_ejemplo))
        assertEquals(1, BaseDatos.de(app).listar().size)

        ver("titulo").click()
        ver("listo")
        // El tiempo: un minuto de fábrica, y se cambia con las ruedas.
        foto("18_editor")
        ver("reloj").click()
        val (ruedaMin, ruedaSeg) = ver("minutos").visibleBounds to ver("segundos").visibleBounds
        Thread.sleep(800)
        foto("18_tiempo")
        // El de debajo del 1 es el 2, y el de encima del 00, el 59.
        movil.click(ruedaMin.centerX(), ruedaMin.bottom - 30)
        Thread.sleep(800)
        movil.click(ruedaSeg.centerX(), ruedaSeg.top + 30)
        Thread.sleep(800)
        foto("18_tiempo_girado")
        ver("aceptar").click()
        Thread.sleep(500)
        // Tocando los números se escriben: 20 y 45. Un 90 se queda en 59.
        ver("reloj").click()
        Thread.sleep(800)
        movil.click(ruedaMin.centerX(), ruedaMin.centerY())
        ver("minutosEscritos")
        Thread.sleep(1200)
        assertEquals("2", ver("minutosEscritos").text)
        for (n in listOf(2, 0)) movil.pressKeyCode(android.view.KeyEvent.KEYCODE_0 + n)
        foto("18_tiempo_escrito")
        // El botón de siguiente del teclado, varias veces: siempre pasa a los segundos.
        repeat(3) { vez ->
            movil.pressEnter()
            foto("18_tiempo_siguiente$vez")
            ver("segundosEscritos")
            if (vez < 2) {
                movil.click(ver("minutos").visibleBounds.centerX(), ver("minutos").visibleBounds.centerY())
                Thread.sleep(600)
                assertEquals("20", ver("minutosEscritos").text)
            }
        }
        Thread.sleep(500)
        for (n in listOf(9, 0)) movil.pressKeyCode(android.view.KeyEvent.KEYCODE_0 + n)
        ver("aceptar").click()
        Thread.sleep(500)
        ver("reloj").click()
        Thread.sleep(800)
        movil.click(ver("segundos").visibleBounds.centerX(), ver("segundos").visibleBounds.centerY())
        Thread.sleep(800)
        assertEquals("59", ver("segundosEscritos").text)
        ver("segundosEscritos").text = "45"
        ver("aceptar").click()
        Thread.sleep(500)
        ver("titulo").text = "Un nombre muy largo que no cabe entero al lado del tiempo"
        ver("texto").click()
        Thread.sleep(1200)
        foto("18_nombre_largo")
        movil.pressBack()
        Thread.sleep(800)
        ver("volver").click()
        ver("nuevo")
        assertEquals(20 * 60 + 45, BaseDatos.de(app).listar().single().segundos)

        // Deslizar a «Hechos» y volver.
        movil.swipe(900, 1300, 150, 1300, 20)
        Thread.sleep(900)
        assertTrue("No se ha pasado a Hechos", ver("pestanaHechos").isSelected)
        foto("10_hechos_vacio")
        movil.swipe(150, 1300, 900, 1300, 20)
        Thread.sleep(900)
        assertTrue("No se ha vuelto a Por grabar", ver("pestanaPendientes").isSelected)
    }

    @Test
    fun c_grabarYGuardar() {
        ver("logo").click()
        hay(texto(R.string.guion_ejemplo))
        ver("grabar").click()
        ver("boton")
        movil.wait(Until.findObject(By.res(app.packageName, "boton").enabled(true)), 20000)
        Thread.sleep(1500)
        foto("11_antes_de_grabar")
        for (paso in listOf("lenta", "rápida", "normal", "lenta", "rápida")) {
            ver("velocidad").click()
            assertNotNull("No está la velocidad $paso",
                movil.wait(Until.findObject(By.desc("Velocidad del texto: $paso")), 5000))
            if (paso == "lenta") foto("11_velocidad_lenta")
        }
        foto("11_velocidad_rapida")
        assertFalse("La pausa sale antes de grabar", movil.hasObject(By.res(app.packageName, "pausa")))
        val empieza = SystemClock.elapsedRealtime()
        ver("boton").click()
        ver("cuenta")
        comprobarDestello()
        comprobarRitmo(1.125f)
        Thread.sleep(3000)
        foto("13_grabando")
        assertFalse("Velocidad debería estar escondida", movil.hasObject(By.res(app.packageName, "velocidad")))
        // El tiempo, arriba a la derecha y sin pisar el texto; el botón, a mano.
        val sitioReloj = ver("reloj").visibleBounds
        assertTrue("El tiempo no está arriba a la derecha", sitioReloj.left > movil.displayWidth * 2 / 3)
        assertTrue("El tiempo no está a la altura de la marca", sitioReloj.top in ver("ventana").visibleBounds.let { it.top..it.top + 90 })
        comprobarHueco()
        // La pausa, encima del botón de parar y centrada con él.
        val (sitioPausa, sitioParar) = ver("pausa").visibleBounds to ver("boton").visibleBounds
        assertTrue("La pausa no está encima", sitioPausa.bottom < sitioParar.top)
        assertEquals("La pausa no está centrada", sitioParar.centerX().toFloat(), sitioPausa.centerX().toFloat(), 2f)
        assertTrue("El botón está muy abajo", ver("boton").visibleBounds.bottom < movil.displayHeight - 280)
        val marcado = ver("reloj").text.split(":").let { it[0].toInt() * 60 + it[1].toInt() }
        assertTrue("El reloj no corre", marcado > 0)
        assertFalse("Volver debería estar escondido", movil.hasObject(By.res(app.packageName, "volver")))

        // La pausa para solo el texto: el tiempo y el vídeo siguen. Después sigue por donde iba, dos veces.
        repeat(2) { vez ->
            ver("pausa").click()
            hayBoton(R.string.continuar)
            Thread.sleep(500)
            val (antes, altura) = ver("reloj").text to alturaTexto()
            Thread.sleep(6000)
            if (vez == 0) foto("13_pausa")
            assertNotEquals("El reloj se para en pausa", antes, ver("reloj").text)
            assertEquals("El texto se mueve en pausa", altura, alturaTexto(), 0f)
            ver("pausa").click()
            hayBoton(R.string.pausa)
            assertTrue("El texto da un salto al seguir", altura - alturaTexto() < 400)
            comprobarRitmo(1.125f)
        }
        ver("boton").click()
        val tope = (SystemClock.elapsedRealtime() - empieza) / 1000.0

        val guardar = ver("guardar", 20000)
        Thread.sleep(1500)
        foto("14_revision")
        // Atrás pregunta antes de perder el vídeo; con «Cancelar» sigue ahí.
        movil.pressBack()
        hay(texto(R.string.descartar_pregunta))
        Thread.sleep(500)
        foto("16_descartar")
        hay(texto(R.string.cancelar)).click()
        ver("guardar")
        comprobarToma(marcado + 20, tope + 1.5)
        assertTrue("La barra del móvil tapa Guardar", guardar.visibleBounds.bottom < movil.displayHeight - 130)
        comprobarSegundoPlano()
        ver("guardar").click()
        ver("nuevo", 20000)
        hay(texto(R.string.guardado))
        assertTrue("El guion no ha pasado a Hechos", BaseDatos.de(app).listar().single().hecho)
        comprobarGaleria()

        ver("pestanaHechos").click()
        hay(texto(R.string.guion_ejemplo))
        Thread.sleep(2500)
        foto("15_hechos")
        ver("titulo").longClick()
        val cerrado = { movil.wait(Until.gone(By.text(texto(R.string.eliminar))), 3000) }
        hay(texto(R.string.eliminar))
        foto("17_menu_hechos")
        // Se quita tocando en otro lado, y también con atrás.
        movil.click(movil.displayWidth - 60, movil.displayHeight / 2)
        assertTrue("El menú no se cierra al tocar fuera", cerrado())
        ver("titulo").longClick()
        hay(texto(R.string.eliminar))
        movil.pressBack()
        assertTrue("El menú no se cierra con atrás", cerrado())
        ver("nuevo")
    }

    @Test
    fun c_rayaDelFinal() {
        BaseDatos.de(app).guardar(Guion(titulo = "Final", texto = "Mañana por la noche\nfin\n\n"))
        abrirApp()
        ver("grabar").click()
        ver("boton")
        movil.wait(Until.findObject(By.res(app.packageName, "boton").enabled(true)), 20000)
        Thread.sleep(1000)
        foto("24_raya_principio")
        ver("boton").click()
        Thread.sleep(9000)
        foto("24_raya_final")
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val pantalla = ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED).first()
            val raya = pantalla.findViewById<View>(R.id.raya)
            val marca = pantalla.findViewById<View>(R.id.marca)
            val panel = pantalla.findViewById<View>(R.id.panel)
            assertTrue("La raya no está debajo de la última línea", raya.y >= marca.y + marca.height * 0.8f)
            assertTrue("La raya no se ve", raya.y + raya.height < panel.height)
            assertEquals("Largo de la raya", 244f, raya.width / app.resources.displayMetrics.density, 1f)
        }
        ver("boton").click()
        ver("guardar", 20000)
    }

    @Test
    fun c_horizontal() {
        ver("logo").click()
        ver("grabar").click()
        ver("boton")
        movil.wait(Until.findObject(By.res(app.packageName, "boton").enabled(true)), 20000)
        // El giro de la pantalla está bloqueado: tiene que funcionar igual.
        movil.freezeRotation()
        girar("tumbado")
        assertTrue("No se pone en horizontal", esperarPantalla("LeerActivity"))
        Thread.sleep(1500)
        foto("25_horizontal")
        val redondo = ver("boton").visibleBounds
        assertEquals("Algo tapa el botón: $redondo", 76f, redondo.width() / app.resources.displayMetrics.density, 1f)
        ver("velocidad").click()
        ver("velocidad").click()
        ver("velocidad").click()

        // En marcha: el texto sube, y ponerlo de pie no lo corta.
        ver("boton").click()
        Thread.sleep(300)
        foto("25_horizontal_cuenta")
        comprobarDestello()
        val subido = subida()
        assertNotEquals("El reloj no corre", "0:00", ver("reloj").text)
        assertTrue("El texto no sube", subido > 0)
        foto("25_horizontal_leyendo")
        assertFalse(movil.hasObject(By.res(app.packageName, "volver")))
        girar("depie")
        Thread.sleep(2000)
        assertTrue("Se ha cortado la lectura", esperarPantalla("LeerActivity"))
        girar("tumbado")
        Thread.sleep(1500)

        // Parado se queda donde estaba, y al ponerlo en marcha sigue.
        ver("boton").click()
        Thread.sleep(500)
        val parado = subida()
        val hora = ver("reloj").text
        Thread.sleep(1500)
        assertEquals("El texto no se para", parado, subida(), 0.5f)
        assertNotEquals("El reloj se para con el texto", hora, ver("reloj").text)
        ver("boton").click()
        Thread.sleep(1500)
        assertTrue("El texto no sigue", subida() > parado)
        ver("boton").click()

        // De pie vuelve la cámara; tumbado otra vez, y con volver se sale a la lista.
        girar("depie")
        assertTrue("No vuelve a la cámara", esperarPantalla("GrabarActivity"))
        Thread.sleep(2500)
        foto("26_de_pie")
        girar("tumbado")
        assertTrue(esperarPantalla("LeerActivity"))
        ver("volver").click()
        ver("nuevo")
        girar("depie")
    }

    /** Con el programa del PC de verdad, que «probar.sh» arranca fuera del móvil virtual. */
    @Test
    fun f_conElPc() {
        pcEsta("PC sin conectar", 5000)
        assertEquals("PC", ver("textoPc").text)
        // El móvil virtual ve el equipo que lo mueve en esta dirección.
        app.getSharedPreferences("pc", 0).edit().putString("ip", "10.0.2.2").commit()
        ver("sincronizar").click()
        hay(texto(R.string.codigo_pc), 15000)
        Thread.sleep(1200)
        foto("30_codigo")
        assertTrue("No sale el teclado", movil.executeShellCommand("dumpsys input_method").contains("mInputShown=true"))
        ver("codigo").text = "000000"
        hay(texto(R.string.aceptar)).click()
        hay(texto(R.string.codigo_mal), 10000)
        Thread.sleep(800)
        foto("30_codigo_mal")
        ver("codigo").text = "123456"
        hay(texto(R.string.aceptar)).click()

        // Los guiones llegan solos.
        pcEsta("PC conectado", 15000)
        hay("¿Qué ha dicho")
        hay("Sin título")
        foto("31_conectado")
        val llegado = BaseDatos.de(app).listar().first { it.titulo == "¿Qué ha dicho" }
        assertEquals("Mañana por la noche\nveremos One Piece.\n\nNos vemos en el salón.", llegado.texto)
        assertEquals(60, llegado.segundos)

        // Al archivo de uno que aquí ya está hecho le cambian el nombre: cambia aquí y sigue hecho.
        BaseDatos.de(app).guardar(llegado.copy(hecho = true))
        // Uno eliminado aquí se elimina en el PC, y uno creado aquí sale allí.
        val otro = BaseDatos.de(app).listar().first { it.titulo == "Sin título" }
        BaseDatos.de(app).borrar(otro.id)
        BaseDatos.de(app).guardar(Guion(titulo = "Desde el móvil", texto = "Escrito aquí."))
        android.util.Log.i("Girar", "pccambia")
        hay("Nuevo de ahora", 25000)
        val lista = BaseDatos.de(app).listar()
        assertEquals(setOf("¿Qué ha dicho ahora", "Nuevo de ahora", "Desde el móvil"), lista.map { it.titulo }.toSet())
        assertTrue(lista.first { it.id == llegado.id }.hecho)

        // Lo que se cambia aquí, cambia en el PC; lo que se elimina en el PC, se elimina aquí.
        val nuevo = lista.first { it.titulo == "Nuevo de ahora" }
        BaseDatos.de(app).guardar(nuevo.copy(segundos = 90, titulo = "¿Cambiado: aquí?", texto = "Cambiado en el móvil."))
        Thread.sleep(25000)
        val subido = BaseDatos.de(app).listar().first { it.titulo == "Desde el móvil" }
        assertEquals("Desde el móvil.md", subido.archivo)
        assertEquals("¿Cambiado aquí", BaseDatos.de(app).buscar(nuevo.id)!!.titulo)
        assertEquals("¿Cambiado aquí.md", BaseDatos.de(app).buscar(nuevo.id)!!.archivo)
        assertEquals(emptyList<Eliminado>(), BaseDatos.de(app).eliminados())
        android.util.Log.i("Girar", "pcborra")
        assertTrue("No se ha eliminado aquí", movil.wait(Until.gone(By.text("Desde el móvil")), 30000))
        assertEquals(
            setOf("¿Qué ha dicho ahora", "¿Cambiado aquí"),
            BaseDatos.de(app).listar().map { it.titulo }.toSet()
        )
        assertEquals("Cambiado en el móvil.", BaseDatos.de(app).buscar(nuevo.id)!!.texto)
        assertEquals("Otro texto.", BaseDatos.de(app).buscar(llegado.id)!!.texto)
        foto("35_iguales")

        // Otro móvil graba uno: aquí también pasa a Hechos, y lo de aquí sigue hecho.
        android.util.Log.i("Girar", "pcotro")
        assertNotNull("No sabe lo grabado con otro móvil", movil.wait(Until.findObject(By.text("Hechos (2)")), 25000))
        Thread.sleep(8000)
        assertTrue("Se ha deshecho", BaseDatos.de(app).listar().all { it.hecho })

        // El icono manda los vídeos.
        assertTrue("No hay vídeos que mandar", Galeria.videos(app).isNotEmpty())
        ver("sincronizar").click()
        assertTrue(movil.wait(Until.hasObject(By.text("Sincronizando")), 5000))
        foto("32_pasando")
        pcEsta("PC conectado", 60000)
        foto("33_pasado")

        android.util.Log.i("Girar", "pcapaga")
        pcEsta("PC sin conectar", 25000)
        foto("34_pc_apagado")
    }

    private fun pcEsta(como: String, espera: Long) = assertNotNull(
        "No pone «$como»", movil.wait(Until.findObject(By.desc(como)), espera)
    )

    /** Lo hace «probar.sh» desde fuera, con el sensor del móvil virtual. */
    private fun girar(como: String) {
        android.util.Log.i("Girar", como)
        Thread.sleep(800)
    }

    private fun esperarPantalla(nombre: String): Boolean {
        repeat(50) {
            var actual: String? = null
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                actual = ActivityLifecycleMonitorRegistry.getInstance()
                    .getActivitiesInStage(Stage.RESUMED).firstOrNull()?.javaClass?.simpleName
            }
            if (actual == nombre) return true
            Thread.sleep(200)
        }
        return false
    }

    private fun subida(): Float {
        var cuanto = 0f
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            cuanto = -ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED).first()
                .findViewById<TextView>(R.id.guion).translationY
        }
        return cuanto
    }

    @Test
    fun d_listaLlenaPorGrabar() = listaLlena(hechos = false)

    @Test
    fun e_listaLlenaHechos() = listaLlena(hechos = true)

    private fun listaLlena(hechos: Boolean) {
        val letra = if (hechos) "hechos" else "grabar"
        for (n in 1..30) {
            BaseDatos.de(app).guardar(Guion(titulo = "Vídeo $n", texto = "Texto $n", hecho = hechos))
        }
        abrirApp()
        if (hechos) {
            ver("pestanaHechos").click()
            Thread.sleep(900)
        }
        hay("Vídeo 1")
        foto("20_llena_$letra")

        // El menú de la tarjeta de más abajo tiene que verse entero.
        movil.findObjects(By.textStartsWith("Vídeo ")).maxByOrNull { it.visibleBounds.bottom }!!.longClick()
        Thread.sleep(700)
        foto("21_menu_abajo_$letra")
        val eliminar = hay(texto(R.string.eliminar)).visibleBounds
        assertTrue("El menú se corta: ${eliminar.height()}", eliminar.height() >= 90)
        assertTrue("El menú se sale por abajo", eliminar.bottom < movil.displayHeight - 130)
        movil.pressBack()
        Thread.sleep(500)

        // Deslizar un poco: se ve la papelera. Tocarla elimina, y se puede deshacer.
        hay("Vídeo 1")
        val ficha = ver("deslizable").visibleBounds
        val alto = ficha.top + 150
        movil.swipe(ficha.right - 60, alto, ficha.right - 280, alto, 40)
        Thread.sleep(600)
        foto("22_papelera_$letra")
        movil.click(ficha.right - 80, alto)
        hay(texto(R.string.guion_eliminado))
        assertEquals(29, BaseDatos.de(app).listar().size)
        hay(texto(R.string.deshacer)).click()
        hay("Vídeo 1")
        assertEquals(30, BaseDatos.de(app).listar().size)

        // Deslizar del todo: se elimina al soltar.
        movil.swipe(ficha.right - 15, alto, ficha.left + 15, alto, 40)
        hay(texto(R.string.guion_eliminado))
        assertEquals(29, BaseDatos.de(app).listar().size)

        // La lista sigue subiendo, y la pestaña no ha cambiado.
        repeat(9) { movil.swipe(300, 1900, 300, 1000, 15) }
        Thread.sleep(1200)
        foto("23_abajo_$letra")
        // El último se ve entero.
        val ultimo = hay("Vídeo 30").visibleBounds
        assertTrue("El último guion se corta", ultimo.bottom < movil.displayHeight - 130)
        assertFalse(movil.hasObject(By.text("Vídeo 2")))
        // Y se vuelve arriba del todo.
        repeat(9) { movil.swipe(300, 1000, 300, 1900, 15) }
        Thread.sleep(1200)
        hay("Vídeo 2")
        assertTrue(ver(if (hechos) "pestanaHechos" else "pestanaPendientes").isSelected)
    }

    /** Mide cuántas líneas por segundo sube el texto: 150 palabras por minuto, por la velocidad. */
    private fun comprobarRitmo(rapidez: Float) {
        var esperado = 0f
        fun lineas(): Pair<Long, Float> {
            var medida = 0L to 0f
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                val guion = ActivityLifecycleMonitorRegistry.getInstance()
                    .getActivitiesInStage(Stage.RESUMED).first().findViewById<TextView>(R.id.guion)
                esperado = lineasPorSegundo(guion.lineCount, contarPalabras(guion.text.toString())) * rapidez
                medida = SystemClock.elapsedRealtime() to -guion.translationY / guion.lineHeight
            }
            return medida
        }
        val antes = lineas()
        Thread.sleep(4000)
        val despues = lineas()
        val ritmo = (despues.second - antes.second) / ((despues.first - antes.first) / 1000f)
        assertEquals("Líneas por segundo", esperado, ritmo, 0.07f)
    }

    /** Al salir de la app, la revisión se calla; al volver, sigue ahí y se reproduce. */
    private fun comprobarSegundoPlano() {
        assertTrue("La revisión no se reproduce", reproduce())
        movil.pressHome()
        Thread.sleep(2000)
        val sonido = app.getSystemService(AudioManager::class.java)
        assertFalse("Sigue sonando fuera de la app", sonido.isMusicActive)
        app.startActivity(
            app.packageManager.getLaunchIntentForPackage(app.packageName)!!
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        ver("guardar", 15000)
        assertTrue("La revisión no se reanuda al volver", reproduce())
        foto("19_vuelta_revision")
    }

    private fun reproduce(): Boolean {
        repeat(40) {
            var enMarcha = false
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                enMarcha = ActivityLifecycleMonitorRegistry.getInstance()
                    .getActivitiesInStage(Stage.RESUMED).firstOrNull()
                    ?.findViewById<VideoView>(R.id.video)?.isPlaying == true
            }
            if (enMarcha) return true
            Thread.sleep(200)
        }
        return false
    }

    /** El 1 sale en blanco, da un solo destello rojo y vuelve a blanco. */
    private fun comprobarDestello() {
        val blanco = app.getColor(R.color.texto)
        val rojo = app.getColor(R.color.tiempo_pasado)
        val pasos = mutableListOf<String>()
        var enRojo = 0L
        var enMarcha = 0L
        val inicio = SystemClock.elapsedRealtime()
        while (SystemClock.elapsedRealtime() - inicio < 5000) {
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                val pantalla = ActivityLifecycleMonitorRegistry.getInstance()
                    .getActivitiesInStage(Stage.RESUMED).firstOrNull()
                val cuenta = pantalla?.findViewById<TextView>(R.id.cuenta)
                val movido = pantalla?.findViewById<TextView>(R.id.guion)?.translationY ?: 0f
                if (movido < 0f && enMarcha == 0L) enMarcha = SystemClock.elapsedRealtime()
                if (cuenta != null && cuenta.visibility == View.VISIBLE) {
                    val color = when (cuenta.currentTextColor) {
                        blanco -> "blanco"
                        rojo -> "rojo"
                        else -> null
                    }
                    val paso = color?.let { "${cuenta.text} $it" }
                    if (paso != null && pasos.lastOrNull() != paso) pasos += paso
                    if (color == "rojo" && enRojo == 0L) enRojo = SystemClock.elapsedRealtime()
                }
            }
            Thread.sleep(15)
        }
        val delUno = pasos.filter { it.startsWith("1") }
        assertEquals("Pasos: $pasos", listOf("1 blanco", "1 rojo", "1 blanco"), delUno)
        // El texto espera un segundo y medio desde que empieza a grabar.
        val aire = enMarcha - enRojo
        assertTrue("El texto arrancó a los $aire ms", aire in 1200..2500)
    }

    private fun hayBoton(nombre: Int) = assertNotNull(
        "No sale ${texto(nombre)}", movil.wait(Until.findObject(By.desc(texto(nombre))), 5000)
    )

    private fun alturaTexto(): Float {
        var altura = 0f
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            altura = ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED).first().findViewById<TextView>(R.id.guion).translationY
        }
        return altura
    }

    /** La toma tiene imagen y sonido, dura lo que marcaba el reloj. */
    private fun comprobarToma(marcado: Int, tope: Double) {
        val toma = File(app.noBackupFilesDir, "tomas").listFiles()!!.single()
        val lector = MediaExtractor().apply { setDataSource(toma.path) }
        val pistas = (0 until lector.trackCount).map { lector.getTrackFormat(it) }
        lector.release()
        val tipos = pistas.map { it.getString(MediaFormat.KEY_MIME)!! }
        assertTrue("Falta la imagen: $tipos", tipos.any { it.startsWith("video/") })
        assertTrue("Falta el sonido: $tipos", tipos.any { it.startsWith("audio/") })
        val duracion = pistas.first { it.getString(MediaFormat.KEY_MIME)!!.startsWith("video/") }
            .getLong(MediaFormat.KEY_DURATION) / 1_000_000.0
        assertTrue("Dura $duracion s y tocaba entre $marcado y $tope", duracion in marcado - 1.0..tope)
    }

    /** Ninguna línea llega hasta el tiempo. */
    private fun comprobarHueco() {
        var peor = "" to 0f
        var tiempo = 0f
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val pantalla = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).first()
            val guion = pantalla.findViewById<TextView>(R.id.guion)
            peor = guion.text.lines().map { it.toString() to guion.paddingLeft + guion.paint.measureText(it.toString()) }.maxByOrNull { it.second }!!
            tiempo = pantalla.findViewById<android.view.View>(R.id.tiempo).left.toFloat()
        }
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val pantalla = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).first()
            val hora = pantalla.findViewById<android.view.View>(R.id.tiempo)
            val panel = pantalla.findViewById<android.view.View>(R.id.panel)
            assertEquals("El tiempo y la raya, con el mismo hueco", pantalla.findViewById<android.view.View>(R.id.marca).left, panel.width - hora.right)
        }
        assertTrue("«${peor.first}» llega a ${peor.second} y el tiempo empieza en $tiempo", peor.second + 6 < tiempo)
    }

    /** Se activa antes de grabar, se arrastra y se queda donde se deja; bloqueado, vuelve arriba. */
    @Test
    fun c_moverElTeleprompter() {
        val abrir = {
            hay(texto(R.string.guion_ejemplo)).click()
            ver("mover")
        }
        val alGrabar = {
            ver("listo").click()
            ver("nuevo")
            ver("grabar").click()
            movil.wait(Until.findObject(By.res(app.packageName, "boton").enabled(true)), 20000)
            Thread.sleep(1500)
            ver("panel").visibleBounds
        }
        app.getSharedPreferences("mover", 0).edit().clear().commit()
        ver("logo").click()
        assertEquals(texto(R.string.mover_bloqueado), abrir().contentDescription)
        val arriba = alGrabar()
        val franja = (movil.displayHeight - movil.displayWidth * 16 / 9) / 2f
        assertEquals("No empieza donde la cámara", franja, arriba.top.toFloat(), 4f)
        foto("26_bloqueado")
        movil.swipe(500, arriba.centerY(), 500, arriba.centerY() + 500, 30)
        assertEquals("Bloqueado y se mueve", arriba, ver("panel").visibleBounds)
        ver("volver").click()

        abrir().click()
        assertEquals(texto(R.string.mover_activado), ver("mover").contentDescription)
        foto("26_mover_activado")
        val suelto = alGrabar()
        movil.swipe(500, suelto.centerY(), 500, suelto.centerY() + 500, 30)
        Thread.sleep(500)
        val movido = ver("panel").visibleBounds
        assertEquals("No se mueve con el dedo", 500f, (movido.top - suelto.top).toFloat(), 60f)
        foto("26_movido")
        movil.swipe(500, movido.centerY(), 500, movil.displayHeight - 20, 30)
        Thread.sleep(500)
        assertTrue("Tapa los botones", ver("panel").visibleBounds.bottom < ver("boton").visibleBounds.top - 100)
        foto("26_abajo")
        ver("volver").click()
        abrir().click()
        assertEquals("Bloqueado no vuelve arriba", arriba, alGrabar())
        ver("volver").click()
    }

    private fun comprobarGaleria() {
        val videos = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val columnas = arrayOf(MediaStore.Video.Media.DISPLAY_NAME, MediaStore.Video.Media.SIZE)
        app.contentResolver.query(videos, columnas, null, null, null)!!.use { c ->
            assertTrue("El vídeo no está en la galería", c.moveToFirst())
            assertTrue(c.getString(0), c.getString(0).startsWith("MyPrompter_"))
            assertTrue("El vídeo está vacío", c.getLong(1) > 10_000)
        }
    }
}

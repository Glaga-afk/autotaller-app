package com.example.autotallerapp.ui.screens.comprobante

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.autotallerapp.domain.model.InformeTecnico
import com.example.autotallerapp.domain.model.OrdenServicio
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * HU10: texto que va dentro del QR del comprobante.
 * Solo lleva el id de la OST; los datos se leen de Firestore al escanearlo.
 * No depende de Android, por eso se prueba con JUnit (CodigoQrOstTest).
 */
object CodigoQrOst {

    private const val PREFIJO = "AUTOTALLER-OST:"

    fun generar(idOrden: String): String = PREFIJO + idOrden

    /** Devuelve el id de la OST, o null si el QR no es de AutoTaller. */
    fun leer(texto: String): String? =
        texto.trim()
            .takeIf { it.startsWith(PREFIJO) }
            ?.removePrefix(PREFIJO)
            ?.takeIf { it.isNotBlank() }
}

/**
 * HU10: genera el QR y el comprobante PDF de la OST, y lo comparte o imprime.
 * Todo usa clases de Android: PdfDocument (PDF), ZXing (QR), FileProvider
 * (compartir) y PrintManager (imprimir).
 */
object GeneradorComprobante {

    // Hoja A4 en puntos (1/72 de pulgada)
    private const val ANCHO = 595
    private const val ALTO = 842
    private const val MARGEN = 40f
    private const val TAMANO_QR = 150

    private val formatoFecha = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("es-PE"))

    // ---------------- QR ----------------

    /** Dibuja el QR en un Bitmap: cada modulo negro del QR es un pixel negro. */
    fun crearQr(texto: String, tamano: Int = 512): Bitmap {
        val matriz = QRCodeWriter().encode(
            texto, BarcodeFormat.QR_CODE, tamano, tamano, mapOf(EncodeHintType.MARGIN to 1)
        )
        val pixeles = IntArray(tamano * tamano) { i ->
            if (matriz.get(i % tamano, i / tamano)) Color.BLACK else Color.WHITE
        }
        return Bitmap.createBitmap(pixeles, tamano, tamano, Bitmap.Config.ARGB_8888)
    }

    // ---------------- PDF ----------------

    /** Crea el PDF en la cache de la app y devuelve el archivo. */
    fun crearPdf(
        contexto: Context,
        orden: OrdenServicio,
        informe: InformeTecnico?,
        qr: Bitmap
    ): File {
        val documento = PdfDocument()
        val hoja = Hoja(documento)

        // Encabezado y QR (arriba a la derecha)
        hoja.titulo("AutoTaller")
        hoja.escribir("Comprobante de Orden de Servicio Tecnico", tamano = 13f)
        hoja.canvas.drawBitmap(
            Bitmap.createScaledBitmap(qr, TAMANO_QR, TAMANO_QR, false),
            ANCHO - MARGEN - TAMANO_QR, MARGEN, null
        )
        hoja.canvas.drawText(
            "Escanee para consultar el estado", ANCHO - MARGEN - TAMANO_QR, MARGEN + TAMANO_QR + 12f,
            Paint().apply { textSize = 8f; color = Color.DKGRAY }
        )
        hoja.espacio(100f)

        // Datos de la OST (HU05)
        hoja.seccion("Orden")
        hoja.campo("Numero", orden.numeroFormateado ?: "Pendiente de numeracion")
        hoja.campo("Fecha de registro", formatoFecha.format(Date(orden.fechaRegistro)))
        hoja.campo("Estado", orden.estado.etiqueta)

        hoja.seccion("Cliente y vehiculo")
        hoja.campo("Cliente", "${orden.clienteNombre} (DNI ${orden.clienteDni})")
        hoja.campo("Vehiculo", "${orden.marca} ${orden.modelo} - placa ${orden.placa}")

        hoja.seccion("Falla reportada")
        hoja.parrafo(orden.falla)

        // Informe tecnico (HU08), solo si la OST ya fue atendida
        if (informe != null) {
            hoja.seccion("Solucion aplicada")
            hoja.parrafo(informe.solucionAplicada)
            hoja.seccion("Tecnicos y trabajo realizado")
            informe.trabajos.forEach { trabajo ->
                hoja.parrafo("- ${trabajo.nombreTecnico}: ${trabajo.trabajoRealizado}")
            }
        }

        hoja.espacio(20f)
        hoja.escribir("Emitido el ${formatoFecha.format(Date())}", tamano = 9f, color = Color.GRAY)
        hoja.terminar()

        val carpeta = File(contexto.cacheDir, "comprobantes").apply { mkdirs() }
        val archivo = File(carpeta, "${orden.numeroFormateado ?: orden.idLocal}.pdf")
        FileOutputStream(archivo).use { documento.writeTo(it) }
        documento.close()
        return archivo
    }

    /**
     * Ayuda a escribir el PDF linea por linea: lleva la posicion vertical (y)
     * y crea una pagina nueva cuando el texto no entra.
     */
    private class Hoja(private val documento: PdfDocument) {
        private var numeroPagina = 0
        private lateinit var pagina: PdfDocument.Page
        lateinit var canvas: Canvas
        private var y = 0f

        init {
            nuevaPagina()
        }

        private fun nuevaPagina() {
            numeroPagina++
            pagina = documento.startPage(PdfDocument.PageInfo.Builder(ANCHO, ALTO, numeroPagina).create())
            canvas = pagina.canvas
            y = MARGEN + 10f
        }

        private fun asegurarEspacio(alto: Float) {
            if (y + alto > ALTO - MARGEN) {
                documento.finishPage(pagina)
                nuevaPagina()
            }
        }

        fun espacio(alto: Float) {
            y += alto
        }

        fun titulo(texto: String) = escribir(texto, tamano = 22f, negrita = true)

        fun seccion(texto: String) {
            espacio(10f)
            escribir(texto.uppercase(Locale.ROOT), tamano = 11f, negrita = true, color = Color.rgb(30, 70, 130))
        }

        fun campo(etiqueta: String, valor: String) = parrafo("$etiqueta: $valor")

        fun escribir(texto: String, tamano: Float = 11f, negrita: Boolean = false, color: Int = Color.BLACK) {
            val pincel = Paint().apply {
                textSize = tamano
                this.color = color
                typeface = if (negrita) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                isAntiAlias = true
            }
            asegurarEspacio(tamano + 6f)
            y += tamano
            canvas.drawText(texto, MARGEN, y, pincel)
            y += 6f
        }

        /** Texto largo: lo parte en lineas que entran en el ancho de la hoja. */
        fun parrafo(texto: String) {
            val pincel = Paint().apply { textSize = 11f; isAntiAlias = true }
            val anchoMaximo = ANCHO - 2 * MARGEN
            var linea = ""
            texto.split(" ").forEach { palabra ->
                val prueba = if (linea.isEmpty()) palabra else "$linea $palabra"
                if (pincel.measureText(prueba) > anchoMaximo && linea.isNotEmpty()) {
                    escribir(linea)
                    linea = palabra
                } else {
                    linea = prueba
                }
            }
            if (linea.isNotEmpty()) escribir(linea)
        }

        fun terminar() = documento.finishPage(pagina)
    }

    // ---------------- Compartir e imprimir ----------------

    /** Abre el menu de Android para enviar el PDF (WhatsApp, correo, Drive...). */
    fun compartir(contexto: Context, archivo: File) {
        val uri = FileProvider.getUriForFile(contexto, "${contexto.packageName}.archivos", archivo)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        contexto.startActivity(Intent.createChooser(intent, "Enviar comprobante"))
    }

    /** Envia el PDF al servicio de impresion de Android (impresora o "Guardar como PDF"). */
    fun imprimir(contexto: Context, archivo: File) {
        val adaptador = object : PrintDocumentAdapter() {
            override fun onLayout(
                anterior: PrintAttributes?,
                nuevo: PrintAttributes?,
                cancelacion: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancelacion?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(archivo.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                paginas: Array<out PageRange>?,
                destino: ParcelFileDescriptor,
                cancelacion: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                archivo.inputStream().use { entrada ->
                    FileOutputStream(destino.fileDescriptor).use { salida -> entrada.copyTo(salida) }
                }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            }
        }
        val impresora = contexto.getSystemService(Context.PRINT_SERVICE) as PrintManager
        impresora.print(archivo.nameWithoutExtension, adaptador, null)
    }
}

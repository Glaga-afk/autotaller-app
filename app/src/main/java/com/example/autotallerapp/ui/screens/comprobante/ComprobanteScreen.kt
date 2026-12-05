package com.example.autotallerapp.ui.screens.comprobante

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.autotallerapp.ui.components.BarraSuperior
import com.example.autotallerapp.ui.theme.PlayfairDisplay
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

/**
 * HU10: comprobante de la OST con su codigo QR.
 * Muestra el QR y los datos, y permite enviar o imprimir el PDF.
 */
@Composable
fun ComprobanteScreen(
    volver: () -> Unit,
    viewModel: ComprobanteViewModel = hiltViewModel()
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val contexto = LocalContext.current

    Scaffold(
        topBar = {
            BarraSuperior(
                titulo = estado.orden?.numeroFormateado ?: "Comprobante",
                alVolver = volver,
                fuenteTitulo = PlayfairDisplay,
                iconoPantalla = Icons.Outlined.QrCode2
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val orden = estado.orden
            when {
                estado.cargando -> CircularProgressIndicator(Modifier.align(Alignment.Center))

                estado.error != null || orden == null -> Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(estado.error ?: "No se encontro la orden", textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = viewModel::cargar) { Text("Reintentar") }
                }

                else -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // QR generado con ZXing
                    estado.qr?.let { qr ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Image(
                                bitmap = qr.asImageBitmap(),
                                contentDescription = "Codigo QR de la orden",
                                modifier = Modifier
                                    .padding(12.dp)
                                    .size(220.dp)
                            )
                        }
                    }
                    Text(
                        "Escanee el QR para consultar el estado de la orden",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AssistChip(onClick = {}, label = { Text("Estado: ${orden.estado.etiqueta}") })

                    // Resumen de lo que lleva el PDF
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "${orden.placa} - ${orden.marca} ${orden.modelo}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text("Cliente: ${orden.clienteNombre} (DNI ${orden.clienteDni})")
                            Text("Falla: ${orden.falla}", style = MaterialTheme.typography.bodySmall)
                            estado.informe?.let {
                                Text(
                                    "Solucion: ${it.solucionAplicada}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    // Enviar (WhatsApp, correo...) o imprimir el PDF
                    estado.pdf?.let { pdf ->
                        Button(
                            onClick = { GeneradorComprobante.compartir(contexto, pdf) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Enviar PDF")
                        }
                        OutlinedButton(
                            onClick = { GeneradorComprobante.imprimir(contexto, pdf) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.Print, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Imprimir")
                        }
                    }
                }
            }
        }
    }
}

/**
 * HU10: lee el QR de un comprobante con el escaner de Google (Play Services).
 * El escaner abre su propia camara, asi que la app no necesita pedir permiso.
 * Si el QR es de una OST de AutoTaller, abre su comprobante con el estado actual.
 */
@Composable
fun EscanearOstScreen(
    volver: () -> Unit,
    alEncontrar: (String) -> Unit
) {
    val contexto = LocalContext.current
    var mensaje by remember { mutableStateOf("Apunta la camara al QR del comprobante") }

    // Solo QR: asi el escaner no se confunde con codigos de barras de otros productos
    val escaner = remember {
        GmsBarcodeScanning.getClient(
            contexto,
            GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        )
    }

    fun escanear() {
        escaner.startScan()
            .addOnSuccessListener { codigo ->
                val idOrden = CodigoQrOst.leer(codigo.rawValue.orEmpty())
                if (idOrden != null) {
                    alEncontrar(idOrden)
                } else {
                    mensaje = "Ese QR no es de una orden de AutoTaller"
                }
            }
            .addOnCanceledListener { volver() }
            .addOnFailureListener { mensaje = "No se pudo abrir el escaner. Revisa Google Play Services" }
    }

    // El escaner se abre apenas entra a la pantalla
    LaunchedEffect(Unit) { escanear() }

    Scaffold(
        topBar = {
            BarraSuperior(
                titulo = "Escanear OST",
                alVolver = volver,
                fuenteTitulo = PlayfairDisplay,
                iconoPantalla = Icons.Outlined.QrCodeScanner
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(72.dp))
            Spacer(Modifier.height(16.dp))
            Text(mensaje, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            Button(onClick = { escanear() }) { Text("Escanear de nuevo") }
        }
    }
}

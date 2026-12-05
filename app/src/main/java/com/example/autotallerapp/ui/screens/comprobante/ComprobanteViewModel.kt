package com.example.autotallerapp.ui.screens.comprobante

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.autotallerapp.core.Resultado
import com.example.autotallerapp.domain.model.EstadoOrden
import com.example.autotallerapp.domain.model.InformeTecnico
import com.example.autotallerapp.domain.model.OrdenServicio
import com.example.autotallerapp.domain.repository.OrdenRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/** Todo lo que muestra la pantalla del comprobante (HU10). */
data class ComprobanteUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val orden: OrdenServicio? = null,
    val informe: InformeTecnico? = null,
    val qr: Bitmap? = null,
    val pdf: File? = null
)

/**
 * HU10: carga la OST, genera su QR y su comprobante PDF.
 * Llama directo al repositorio porque no hay reglas de negocio que aplicar:
 * solo se leen datos y se arma el documento.
 */
@HiltViewModel
class ComprobanteViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val ordenRepository: OrdenRepository,
    @ApplicationContext private val contexto: Context
) : ViewModel() {

    /** Viene del argumento {ordenId} de la ruta (desde la lista o desde el QR escaneado). */
    private val idOrden: String = savedStateHandle.get<String>("ordenId").orEmpty()

    private val _estado = MutableStateFlow(ComprobanteUiState())
    val estado: StateFlow<ComprobanteUiState> = _estado.asStateFlow()

    init {
        cargar()
    }

    fun cargar() {
        viewModelScope.launch {
            _estado.update { it.copy(cargando = true, error = null) }

            // 1. La OST desde Firestore (HU05)
            val orden = when (val resultado = ordenRepository.obtenerPorId(idOrden)) {
                is Resultado.Exito -> resultado.dato
                is Resultado.Error -> {
                    _estado.update { it.copy(cargando = false, error = resultado.mensaje) }
                    return@launch
                }
            }

            // 2. El informe tecnico (HU08), solo si la OST ya fue atendida
            val informe = if (orden.estado == EstadoOrden.ATENDIDA) {
                when (val resultado = ordenRepository.obtenerInforme(idOrden)) {
                    is Resultado.Exito -> resultado.dato
                    is Resultado.Error -> null  // sin informe, el PDF sale solo con los datos de la OST
                }
            } else {
                null
            }

            // 3. QR y PDF: trabajo pesado, fuera del hilo principal
            try {
                val qr = withContext(Dispatchers.Default) {
                    GeneradorComprobante.crearQr(CodigoQrOst.generar(orden.idLocal))
                }
                val pdf = withContext(Dispatchers.IO) {
                    GeneradorComprobante.crearPdf(contexto, orden, informe, qr)
                }
                _estado.update {
                    it.copy(cargando = false, orden = orden, informe = informe, qr = qr, pdf = pdf)
                }
            } catch (e: Exception) {
                _estado.update { it.copy(cargando = false, error = "No se pudo generar el comprobante") }
            }
        }
    }
}

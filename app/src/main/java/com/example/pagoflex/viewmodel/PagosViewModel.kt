package com.example.pagoflex.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.pagoflex.data.repository.CompromisoRepository
import com.example.pagoflex.data.repository.EmpresaRepository
import com.example.pagoflex.data.repository.PagoRepository
import com.example.pagoflex.data.repository.RepositoryProvider
import com.example.pagoflex.data.session.SessionManager
import com.example.pagoflex.model.Compromiso
import com.example.pagoflex.model.EstadoCompromiso
import com.example.pagoflex.model.Pago
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class PagosViewModel(application: Application) : AndroidViewModel(application) {

    private val compromisoRepo: CompromisoRepository = RepositoryProvider.compromisos(application)
    private val pagoRepo: PagoRepository = RepositoryProvider.pagos(application)
    private val empresaRepo: EmpresaRepository = RepositoryProvider.empresas(application)

    private val formatoFecha = DateTimeFormatter.ofPattern("dd-MM-uuuu")
    private val formatoFechaHora = DateTimeFormatter.ofPattern("dd-MM-uuuu HH:mm")

    private val _compromisos = MutableStateFlow<List<Compromiso>>(emptyList())
    val compromisos: StateFlow<List<Compromiso>> = _compromisos.asStateFlow()

    private val _pagos = MutableStateFlow<List<Pago>>(emptyList())
    val pagos: StateFlow<List<Pago>> = _pagos.asStateFlow()

    /** Error de las operaciones del ejecutivo (crear, modificar, anular). */
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        viewModelScope.launch {
            compromisoRepo.getAll().collect { list ->
                _compromisos.value = list
            }
        }
        viewModelScope.launch {
            pagoRepo.getAll().collect { list ->
                _pagos.value = list
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            refrescarVencimientosInternal()
        }
    }

    private fun currentUserId(): Long {
        return SessionManager.userId(getApplication())
    }

    /** El recargo al vencer es el que tiene configurado la empresa en el servidor. */
    private suspend fun actualizarVencimiento(compromiso: Compromiso): Compromiso {
        if (compromiso.estado != EstadoCompromiso.PENDIENTE) return compromiso
        val vencimiento = runCatching {
            LocalDate.parse(compromiso.fechaVencimiento, formatoFecha)
        }.getOrNull() ?: return compromiso
        if (vencimiento.isBefore(LocalDate.now())) {
            val recargo = empresaRepo.getById(compromiso.idEmpresa)?.recargo ?: 0
            return compromiso.copy(estado = EstadoCompromiso.VENCIDO, recargoAplicado = recargo)
        }
        return compromiso
    }

    fun refrescarVencimientos() {
        viewModelScope.launch(Dispatchers.IO) { refrescarVencimientosInternal() }
    }

    private suspend fun refrescarVencimientosInternal() {
        val userId = currentUserId()
        if (userId <= 0) return

        val list = compromisoRepo.getByUsuario(userId).first()

        list.forEach { compromiso ->
            if (compromiso.estado == EstadoCompromiso.PENDIENTE) {
                val updated = actualizarVencimiento(compromiso)

                if (
                    updated.estado != compromiso.estado ||
                    updated.recargoAplicado != compromiso.recargoAplicado
                ) {
                    compromisoRepo.update(updated)
                }
            }
        }
    }

    fun obtenerCompromisos(): List<Compromiso> =
        _compromisos.value.filter { it.idUsuario == currentUserId() }

    fun filtrarCompromisos(estado: EstadoCompromiso): List<Compromiso> =
        obtenerCompromisos().filter { it.estado == estado }

    fun obtenerCompromiso(id: Long): Compromiso? =
        obtenerCompromisos().find { it.id == id }

    fun obtenerTotalCompromiso(compromiso: Compromiso): Int =
        compromiso.monto + compromiso.recargoAplicado

    fun obtenerTotalPendiente(): Int =
        obtenerCompromisos().filter { it.estado == EstadoCompromiso.PENDIENTE || it.estado == EstadoCompromiso.VENCIDO }
            .sumOf { obtenerTotalCompromiso(it) }

    fun obtenerCantidadVencidos(): Int =
        obtenerCompromisos().count { it.estado == EstadoCompromiso.VENCIDO }

    fun obtenerProximoVencimiento(): Compromiso? =
        obtenerCompromisos().filter { it.estado == EstadoCompromiso.PENDIENTE }
            .minByOrNull { LocalDate.parse(it.fechaVencimiento, formatoFecha) }

    fun validarPago(compromiso: Compromiso): String? {
        val actual = obtenerCompromiso(compromiso.id) ?: return "Compromiso no encontrado"
        return validarPagoInterno(
            actual = actual,
            compromisosUsuario = obtenerCompromisos(),
            pagos = _pagos.value
        )
    }

    /**
     * Reglas de pago evaluadas contra una foto consistente de los datos: un pago por
     * cuota y primero el compromiso activo mas antiguo de la misma empresa.
     */
    private fun validarPagoInterno(
        actual: Compromiso,
        compromisosUsuario: List<Compromiso>,
        pagos: List<Pago>
    ): String? {
        when (actual.estado) {
            EstadoCompromiso.PAGADO -> return "Este compromiso ya está pagado"
            EstadoCompromiso.ANULADO -> return "Este compromiso está anulado"
            EstadoCompromiso.EN_REVISION -> return "Este compromiso está en revisión"
            EstadoCompromiso.PENDIENTE, EstadoCompromiso.VENCIDO -> Unit
        }
        // Una fila representa una cuota: mientras queden cuotas por delante se
        // permite un pago, aunque ya existan pagos de cuotas anteriores.
        val tieneCuotasPendientes = actual.numeroCuota != null &&
                actual.totalCuotas != null &&
                actual.numeroCuota < actual.totalCuotas
        val pagoExistente = pagos.any { it.idCompromiso == actual.id }
        if (pagoExistente && !tieneCuotasPendientes) {
            return "Este compromiso ya tiene un pago registrado"
        }

        val fechaActual = LocalDate.parse(actual.fechaVencimiento, formatoFecha)
        val tieneAnterior = compromisosUsuario.any { otro ->
            val fechaOtro = LocalDate.parse(otro.fechaVencimiento, formatoFecha)
            val estaActivo = otro.estado == EstadoCompromiso.PENDIENTE || otro.estado == EstadoCompromiso.VENCIDO
            val esAnterior = fechaOtro.isBefore(fechaActual) || (
                    fechaOtro.isEqual(fechaActual) &&
                            otro.numeroCuota != null && actual.numeroCuota != null &&
                            otro.numeroCuota < actual.numeroCuota
                    )
            otro.id != actual.id && otro.idEmpresa == actual.idEmpresa && estaActivo && esAnterior
        }
        if (tieneAnterior) return "Primero debes pagar el compromiso anterior de esta empresa"
        return null
    }

    /**
     * El servidor asigna el folio unico al registrar el pago, asi que ya no hay
     * nada que generar al abrir el detalle. Se mantiene por compatibilidad.
     */
    fun asegurarFolioCompromiso(id: Long) = Unit

    /**
     * Registra el pago del compromiso sin bloquear la pantalla.
     * [onResultado] recibe null si todo salio bien, o el mensaje de error.
     */
    fun pagar(id: Long, onResultado: (String?) -> Unit) {
        viewModelScope.launch { onResultado(pagarInterno(id)) }
    }

    @Deprecated("Bloquea la pantalla durante la llamada de red; usa pagar(id) { error -> }.")
    fun pagarCompromiso(id: Long): String? = runBlocking(Dispatchers.IO) { pagarInterno(id) }

    private suspend fun pagarInterno(id: Long): String? {
        refrescarVencimientosInternal()

        val userId = currentUserId()
        val compromisosUsuario = compromisoRepo.getByUsuario(userId).first()
        val compromiso = compromisosUsuario.find { it.id == id }
            ?: return "Compromiso no encontrado"

        val pagosActuales = try {
            pagoRepo.getAllSync()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return e.message ?: "No pudimos consultar tus pagos. Inténtalo nuevamente."
        }

        validarPagoInterno(compromiso, compromisosUsuario, pagosActuales)?.let { return it }

        // El servidor asigna ID, comprobante y folio, marca la cuota como PAGADO y
        // crea la cuota siguiente cuando quedan cuotas por delante.
        val nuevoPago = Pago(
            id = 0L,
            numeroComprobante = "",
            idCompromiso = compromiso.id,
            fechaHora = LocalDateTime.now().format(formatoFechaHora),
            montoPagado = obtenerTotalCompromiso(compromiso),
            canal = "App",
            medioPago = "Pago simulado",
            folioUnico = null,
            cuotaPagada = compromiso.numeroCuota,
            fechaVencimientoCuota = compromiso.fechaVencimiento
        )
        return pagoRepo.insert(nuevoPago).exceptionOrNull()
            ?.let { it.message ?: "No pudimos registrar el pago. Inténtalo nuevamente." }
    }

    fun obtenerHistorial(): List<Pago> {
        val idsCompromisos = obtenerCompromisos().map { it.id }.toSet()
        return _pagos.value.filter { it.idCompromiso in idsCompromisos }
    }

    fun obtenerComprobante(idCompromiso: Long): Pago? =
        obtenerHistorial()
            .filter { it.idCompromiso == idCompromiso }
            .maxByOrNull { it.id }

    // Executive helpers
    fun crearCompromiso(compromiso: Compromiso) {
        viewModelScope.launch(Dispatchers.IO) {
            compromisoRepo.insert(compromiso).onFailure { _error.value = it.message }
        }
    }

    fun modificarCompromiso(compromiso: Compromiso) {
        viewModelScope.launch(Dispatchers.IO) {
            compromisoRepo.update(compromiso).onFailure { _error.value = it.message }
        }
    }

    fun anularCompromiso(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            compromisoRepo.anular(id).onFailure { _error.value = it.message }
        }
    }

    fun limpiarError() { _error.value = null }
}
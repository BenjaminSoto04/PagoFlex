package com.example.pagoflex.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.pagoflex.data.local.entity.UserEntity
import com.example.pagoflex.data.repository.CompromisoRepository
import com.example.pagoflex.data.repository.PagoRepository
import com.example.pagoflex.data.repository.Reporte
import com.example.pagoflex.data.repository.ReporteRepository
import com.example.pagoflex.data.repository.RepositoryProvider
import com.example.pagoflex.data.repository.UserRepository
import com.example.pagoflex.data.session.SessionManager
import com.example.pagoflex.model.Compromiso
import com.example.pagoflex.model.EstadoCompromiso
import com.example.pagoflex.model.Pago
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

/**
 * Datos compartidos por las pantallas del rol ejecutivo: panel de la empresa,
 * gestion/anulacion de compromisos y reportes de recaudacion.
 */
class EjecutivoViewModel(application: Application) : AndroidViewModel(application) {
    private val repo: CompromisoRepository = RepositoryProvider.compromisos(application)
    private val pagoRepo: PagoRepository = RepositoryProvider.pagos(application)
    private val userRepo: UserRepository = RepositoryProvider.users(application)
    private val reporteRepo: ReporteRepository = RepositoryProvider.reportes(application)

    private val _compromisos = MutableStateFlow<List<Compromiso>>(emptyList())
    val compromisos: StateFlow<List<Compromiso>> = _compromisos.asStateFlow()

    private val _pagos = MutableStateFlow<List<Pago>>(emptyList())
    val pagos: StateFlow<List<Pago>> = _pagos.asStateFlow()

    private val _usuarios = MutableStateFlow<List<UserEntity>>(emptyList())
    val usuarios: StateFlow<List<UserEntity>> = _usuarios.asStateFlow()

    private val _reportes = MutableStateFlow<List<Reporte>>(emptyList())
    val reportes: StateFlow<List<Reporte>> = _reportes.asStateFlow()

    private val _usuarioActual = MutableStateFlow<UserEntity?>(null)
    val usuarioActual: StateFlow<UserEntity?> = _usuarioActual.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _success = MutableStateFlow<String?>(null)
    val success: StateFlow<String?> = _success.asStateFlow()

    data class ResumenEjecutivo(
        val totalComprometido: Int = 0,
        val totalRecaudado: Int = 0,
        val pendientes: Int = 0,
        val vencidos: Int = 0
    )

    private val _resumen = MutableStateFlow(ResumenEjecutivo())
    val resumen: StateFlow<ResumenEjecutivo> = _resumen.asStateFlow()

    private val _actualizando = MutableStateFlow(false)
    val actualizando: StateFlow<Boolean> = _actualizando.asStateFlow()

    init {
        val userId = SessionManager.userId(application)

        // getById devuelve null si no hay conexion: se reintenta hasta obtener al ejecutivo.
        viewModelScope.launch {
            var usuario = userRepo.getById(userId)
            while (usuario == null && userId > 0) {
                delay(3_000)
                usuario = userRepo.getById(userId)
            }
            _usuarioActual.value = usuario
        }

        // El resumen se deriva de los datos del servidor y se recalcula cuando cambia
        // cualquiera de ellos, incluido el usuario (que puede llegar mas tarde).
        viewModelScope.launch {
            combine(repo.getAll(), pagoRepo.getAll(), _usuarioActual) { compromisos, pagos, usuario ->
                Triple(compromisos, pagos, usuario)
            }.collect { (compromisos, pagos, usuario) ->
                _compromisos.value = compromisos
                _pagos.value = pagos
                _resumen.value = calcularResumen(
                    compromisos = compromisos,
                    pagos = pagos,
                    empresaId = usuario?.empresaId
                )
            }
        }
        viewModelScope.launch { userRepo.getAll().collect { _usuarios.value = it } }
        viewModelScope.launch { reporteRepo.getAll().collect { _reportes.value = it } }
    }

    fun validarCompromiso(c: Compromiso): String? {
        if (c.empresa.isBlank()) return "Empresa obligatoria"
        if (c.concepto.isBlank()) return "Concepto obligatorio"
        if (c.monto <= 0) return "Monto inválido"
        if (c.fechaVencimiento.isBlank()) return "Fecha de vencimiento obligatoria"
        return try {
            LocalDate.parse(c.fechaVencimiento, DateTimeFormatter.ofPattern("dd-MM-uuuu"))
            null
        } catch (e: Exception) {
            "Formato de fecha inválido (dd-MM-aaaa)"
        }
    }

    fun crearCompromiso(c: Compromiso) {
        val err = validarCompromiso(c)
        if (err != null) { _error.value = err; return }
        viewModelScope.launch {
            repo.insert(c)
                .onSuccess { _success.value = "Compromiso creado" }
                .onFailure { _error.value = it.message ?: "No pudimos crear el compromiso." }
        }
    }

    fun modificarCompromiso(c: Compromiso) {
        val err = validarCompromiso(c)
        if (err != null) { _error.value = err; return }
        viewModelScope.launch {
            repo.update(c)
                .onSuccess { _success.value = "Compromiso modificado" }
                .onFailure { _error.value = it.message ?: "No pudimos modificar el compromiso." }
        }
    }

    fun anularCompromiso(id: Long, motivo: String) {
        if (motivo.isBlank()) { _error.value = "Indica el motivo de la anulación"; return }
        _error.value = null
        viewModelScope.launch {
            repo.anular(id, motivo)
                .onSuccess { _success.value = "Compromiso anulado" }
                .onFailure { _error.value = it.message ?: "No pudimos anular el compromiso. Inténtalo nuevamente." }
        }
    }

    /** Vuelve a leer Room y actualiza el resumen de la empresa del ejecutivo. */
    fun actualizarResumen(empresaId: Long? = _usuarioActual.value?.empresaId) {
        viewModelScope.launch {
            _actualizando.value = true
            _error.value = null
            try {
                _resumen.value = calcularResumen(
                    compromisos = repo.getAllSync(),
                    pagos = pagoRepo.getAllSync(),
                    empresaId = empresaId ?: _usuarioActual.value?.empresaId
                )
                _success.value = "Datos actualizados desde el servidor."
            } catch (e: Exception) {
                _error.value = "No se pudieron actualizar los datos. Inténtalo nuevamente."
            } finally {
                _actualizando.value = false
            }
        }
    }

    /**
     * Calcula las tarjetas del panel ejecutivo a partir de una foto de Room.
     * Los compromisos PAGADO y ANULADO no suman al monto comprometido y los
     * contadores solo consideran compromisos activos con saldo pendiente.
     */
    private fun calcularResumen(
        compromisos: List<Compromiso>,
        pagos: List<Pago>,
        empresaId: Long?
    ): ResumenEjecutivo {
        if (empresaId == null) return ResumenEjecutivo()

        val compromisosEmpresa = compromisos.filter { it.idEmpresa == empresaId }
        val idsCompromisos = compromisosEmpresa.map { it.id }.toSet()
        val pagosEmpresa = pagos
            .filter { it.idCompromiso in idsCompromisos }
            .distinctBy { it.id }
        val pagosPorCompromiso = pagosEmpresa.groupBy { it.idCompromiso }

        var totalComprometido = 0
        var pendientes = 0
        var vencidos = 0

        for (compromiso in compromisosEmpresa) {
            val totalCompromiso = compromiso.monto + compromiso.recargoAplicado
            val pagado = pagosPorCompromiso[compromiso.id]?.sumOf { it.montoPagado } ?: 0
            val saldo = (totalCompromiso - pagado).coerceAtLeast(0)

            if (compromiso.estado != EstadoCompromiso.PAGADO &&
                compromiso.estado != EstadoCompromiso.ANULADO
            ) {
                totalComprometido += saldo
            }

            when (compromiso.estado) {
                EstadoCompromiso.PENDIENTE -> if (saldo > 0) pendientes++
                EstadoCompromiso.VENCIDO -> if (saldo > 0) vencidos++
                else -> Unit
            }
        }

        return ResumenEjecutivo(
            totalComprometido = totalComprometido,
            totalRecaudado = pagosEmpresa.sumOf { it.montoPagado },
            pendientes = pendientes,
            vencidos = vencidos
        )
    }

    /** Compatibilidad con llamadas existentes. */
    fun refrescar() = actualizarResumen()

    fun limpiarMensajes() {
        _error.value = null
        _success.value = null
    }

    fun clear() = limpiarMensajes()
}

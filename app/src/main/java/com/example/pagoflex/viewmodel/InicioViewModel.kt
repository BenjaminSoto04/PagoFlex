package com.example.pagoflex.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.pagoflex.data.repository.CompromisoRepository
import com.example.pagoflex.data.repository.RepositoryProvider
import com.example.pagoflex.data.session.SessionManager
import com.example.pagoflex.model.Compromiso
import com.example.pagoflex.model.EstadoCompromiso
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/**
 * Resumen reactivo de la pantalla de inicio del usuario.
 *
 * Los montos y contadores se calculan solo con compromisos activos
 * (PENDIENTE o VENCIDO); cualquier compromiso PAGADO o ANULADO queda fuera.
 */
data class ResumenInicio(
    val totalPendiente: Int = 0,
    val totalDelMes: Int = 0,
    val cantidadActivos: Int = 0,
    val cantidadDelMes: Int = 0,
    val cantidadVencidos: Int = 0,
    val proximoVencimiento: Compromiso? = null
)

class InicioViewModel(application: Application) : AndroidViewModel(application) {

    private val compromisoRepo: CompromisoRepository = RepositoryProvider.compromisos(application)
    private val formatoFecha = DateTimeFormatter.ofPattern("dd-MM-uuuu")
    private val userId = SessionManager.userId(application)

    /**
     * Observa directamente el Flow de Room del usuario actual. Cada vez que se
     * registra un pago (o cambia un estado) Room invalida la consulta y el
     * resumen se recalcula en tiempo real.
     */
    val resumen: StateFlow<ResumenInicio> = compromisoRepo.getByUsuario(userId)
        .map { compromisos -> calcularResumen(compromisos) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ResumenInicio()
        )

    private fun calcularResumen(compromisos: List<Compromiso>): ResumenInicio {
        val activos = compromisos.filter { compromiso ->
            compromiso.estado == EstadoCompromiso.PENDIENTE ||
                compromiso.estado == EstadoCompromiso.VENCIDO
        }
        val mesActual = YearMonth.now()
        val compromisosDelMes = activos.filter { compromiso ->
            fechaDe(compromiso)?.let { YearMonth.from(it) == mesActual } == true
        }

        return ResumenInicio(
            totalPendiente = activos.sumOf { it.monto + it.recargoAplicado },
            totalDelMes = compromisosDelMes.sumOf { it.monto + it.recargoAplicado },
            cantidadActivos = activos.size,
            cantidadDelMes = compromisosDelMes.size,
            cantidadVencidos = activos.count { it.estado == EstadoCompromiso.VENCIDO },
            proximoVencimiento = activos
                .filter { it.estado == EstadoCompromiso.PENDIENTE }
                .minByOrNull { fechaDe(it) ?: LocalDate.MAX }
        )
    }

    private fun fechaDe(compromiso: Compromiso): LocalDate? =
        runCatching { LocalDate.parse(compromiso.fechaVencimiento, formatoFecha) }.getOrNull()
}

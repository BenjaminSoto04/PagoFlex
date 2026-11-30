package com.example.pagoflex.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pagoflex.ui.components.*
import com.example.pagoflex.ui.theme.*
import com.example.pagoflex.viewmodel.InicioViewModel
import java.text.NumberFormat
import java.util.Locale

@Composable
fun InicioScreen(
    nombreUsuario: String? = null,
    onVerCompromisos: () -> Unit,
    onVerHistorial: () -> Unit,
    onVerPerfil: () -> Unit = {},
    onVerAgente: () -> Unit = {},
    onVerReportarProblema: () -> Unit = {},
    onVerMisReportes: () -> Unit = {},
    onVerAsistente: () -> Unit = {},
    onVerPanelEjecutivo: () -> Unit = {},
    onVerGestionCompromisos: () -> Unit = {},
    onVerReportes: () -> Unit = {},
    inicioViewModel: InicioViewModel = viewModel()
) {
    // El resumen se recalcula solo con compromisos activos (PENDIENTE/VENCIDO)
    // cada vez que Room notifica un cambio, por ejemplo al registrar un pago.
    val resumen by inicioViewModel.resumen.collectAsStateWithLifecycle()
    val formatoPesos = NumberFormat.getNumberInstance(Locale.forLanguageTag("es-CL"))

    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("Hola, ${nombreUsuario ?: "Usuario"}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TextoOscuro)
                Text("Resumen de tus compromisos", style = MaterialTheme.typography.bodyMedium, color = GrisDeshabilitado)
            }
        }
        PagoFlexCard {
            Text("Total pendiente", style = MaterialTheme.typography.titleMedium)
            Text("$ ${formatoPesos.format(resumen.totalPendiente)}", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = Primario)
            Text("${resumen.cantidadActivos} compromisos activos", style = MaterialTheme.typography.bodyMedium)
        }
        PagoFlexCard {
            Text("Próximo vencimiento", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(resumen.proximoVencimiento?.fechaVencimiento ?: "Sin vencimientos próximos", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            resumen.proximoVencimiento?.let { Text(it.empresa, style = MaterialTheme.typography.bodyMedium) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PagoFlexCard(Modifier.weight(1f)) {
                Text("Este mes", style = MaterialTheme.typography.titleSmall)
                Text("$ ${formatoPesos.format(resumen.totalDelMes)}", fontWeight = FontWeight.Bold)
                Text("${resumen.cantidadDelMes} compromisos", style = MaterialTheme.typography.bodySmall)
            }
            PagoFlexCard(Modifier.weight(1f)) {
                Text("Vencidos", style = MaterialTheme.typography.titleSmall)
                Text(resumen.cantidadVencidos.toString(), fontWeight = FontWeight.Bold, color = Color(0xFFE53935))
                Text(if (resumen.cantidadVencidos == 0) "Al día" else "Revisar", style = MaterialTheme.typography.bodySmall)
            }
        }
        SectionHeader("Accesos rápidos")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PagoFlexPrimaryButton("Pagar", onVerCompromisos, Modifier.weight(1f))
            PagoFlexSecondaryButton("Compromisos", onVerCompromisos, Modifier.weight(1f))
        }
        PagoFlexSecondaryButton("Reportar problema", onVerReportarProblema)
        PagoFlexSecondaryButton("Mis reportes", onVerMisReportes)
        PagoFlexSecondaryButton("Asistente virtual", onVerAsistente)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PagoFlexSecondaryButton("Historial", onVerHistorial, Modifier.weight(1f))
            PagoFlexSecondaryButton("Mi perfil", onVerPerfil, Modifier.weight(1f))
        }
        if (resumen.cantidadActivos == 0) EmptyState("No tienes compromisos pendientes")
    }
}

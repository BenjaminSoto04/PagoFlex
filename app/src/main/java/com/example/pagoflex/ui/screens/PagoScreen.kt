package com.example.pagoflex.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.example.pagoflex.data.session.SessionManager
import com.example.pagoflex.ui.styles.BotonPrimario
import com.example.pagoflex.ui.styles.BotonSecundario
import com.example.pagoflex.ui.styles.BotonTexto
import com.example.pagoflex.ui.styles.EstilosTarjeta
import com.example.pagoflex.viewmodel.PagosViewModel
import androidx.compose.ui.platform.LocalContext
import com.example.pagoflex.model.EstadoCompromiso

import java.text.NumberFormat
import java.util.Locale

@Composable
fun PagoScreen(
    idCompromiso: Long,
    pagosViewModel: PagosViewModel,
    onVolver: () -> Unit,
    onVerComprobante: (Long) -> Unit
) {

    // Observar los compromisos
    val compromisos by pagosViewModel
        .compromisos
        .collectAsStateWithLifecycle()

    // Observar los pagos
    val pagos by pagosViewModel
        .pagos
        .collectAsStateWithLifecycle()

    // Buscar el compromiso seleccionado
    val currentUserId = SessionManager.userId(LocalContext.current)
    val compromiso = compromisos.find {
        it.id == idCompromiso &&
                it.idUsuario == currentUserId
    }

    // Controlar el resultado
    var mensajeError by rememberSaveable {
        mutableStateOf<String?>(null)
    }

    var pagoExitoso by rememberSaveable {
        mutableStateOf(false)
    }

    // Pago en curso. No es "saveable" a proposito: si la pantalla se recrea a mitad
    // del pago, el estado real del compromiso decide que se muestra.
    var pagando by remember { mutableStateOf(false) }

    // Formatear montos
    val formatoPesos = NumberFormat.getNumberInstance(
        Locale.forLanguageTag("es-CL")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),

        verticalArrangement =
            Arrangement.spacedBy(12.dp)
    ) {

        TextButton(onClick = onVolver) {
            Text("← Volver")
        }

        Text(
            text = "Pago simulado",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        if (compromiso == null) {

            Text("Compromiso no encontrado")

        } else {

            // Buscar el ultimo comprobante generado
            val comprobante = pagos
                .filter { it.idCompromiso == compromiso.id }
                .maxByOrNull { it.id }

            // Comprobar si el compromiso ya fue pagado por completo
            val yaEstaPagado =
                compromiso.estado == EstadoCompromiso.PAGADO

            // Mostrar el exito cuando se acaba de pagar o cuando ya no hay
            // cuotas pendientes por pagar.
            val mostrarExito = pagoExitoso || yaEstaPagado

            // El pago se registro pero el comprobante aun no llega desde el servidor.
            val cargandoComprobante = pagoExitoso && comprobante == null

            // Comprobar si puede realizarse un nuevo pago
            val mensajeValidacion =
                pagosViewModel.validarPago(compromiso)

            if (cargandoComprobante) {

                EstilosTarjeta.Tarjeta(
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "¡Pago registrado!",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )

                    Text(text = "Cargando tu comprobante...")
                }

                BotonSecundario(
                    text = "Volver al compromiso",
                    onClick = onVolver
                )

            } else if (comprobante != null && mostrarExito) {

                // Pantalla de exito
                EstilosTarjeta.Tarjeta(
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = if (pagoExitoso)
                            "¡Pago registrado!"
                        else
                            "Este compromiso ya fue pagado",

                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = "Tu pago simulado fue confirmado correctamente."
                    )

                    HorizontalDivider()

                    Text(
                        text = "Comprobante: ${comprobante.numeroComprobante}"
                    )

                    Text(
                        text = "Folio único: ${comprobante.folioUnico ?: "No asignado"}"
                    )

                    val cuotaTexto = if (
                        comprobante.cuotaPagada != null &&
                        compromiso.totalCuotas != null
                    ) {
                        "${comprobante.cuotaPagada} de ${compromiso.totalCuotas}"
                    } else {
                        null
                    }
                    if (cuotaTexto != null) {
                        Text(
                            text = "Cuota pagada: $cuotaTexto"
                        )
                    }

                    Text(
                        text = "Fecha: ${comprobante.fechaHora}"
                    )

                    Text(
                        text = "Total pagado: $ ${
                            formatoPesos.format(
                                comprobante.montoPagado
                            )
                        }"
                    )

                    Text(
                        text = "Canal: ${comprobante.canal}"
                    )
                }

                BotonPrimario(
                    text = "Ver comprobante completo",
                    onClick = { onVerComprobante(compromiso.id) }
                )

                BotonSecundario(
                    text = "Volver al compromiso",
                    onClick = onVolver
                )

            } else if (mensajeValidacion != null) {

                // Mostrar por que no puede pagar
                EstilosTarjeta.Tarjeta(
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = "No es posible realizar el pago",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = mensajeValidacion
                    )

                    BotonTexto(
                        text = "Volver al compromiso",
                        onClick = onVolver
                    )
                }

            } else {

                // Informacion del compromiso
                EstilosTarjeta.Tarjeta {
                    Text(
                        text = compromiso.empresa,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )

                    Text(compromiso.concepto)

                    HorizontalDivider()

                    Text("Monto del compromiso")

                    Text(
                        text = "$ ${
                            formatoPesos.format(
                                compromiso.monto
                            )
                        }"
                    )

                    Text(
                        text = "Recargo: $ ${
                            formatoPesos.format(
                                compromiso.recargoAplicado
                            )
                        }"
                    )

                    HorizontalDivider()

                    val total = compromiso.monto +
                            compromiso.recargoAplicado

                    Text(
                        text = "Total a pagar: $ ${
                            formatoPesos.format(total)
                        }",

                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = "Folio: ${compromiso.folio}"
                    )

                    Text("Medio: Pago simulado")

                    if (compromiso.numeroCuota != null && compromiso.totalCuotas != null) {
                        Text(
                            text = "Cuota a pagar: ${compromiso.numeroCuota} de ${compromiso.totalCuotas}"
                        )
                    }

                    if (comprobante != null && !pagoExitoso) {
                        val ultimaCuota = comprobante.cuotaPagada
                        Text(
                            text = if (ultimaCuota != null) {
                                "Último pago registrado: cuota $ultimaCuota (${comprobante.fechaHora})"
                            } else {
                                "Último pago registrado: ${comprobante.fechaHora}"
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Text(
                    text = "Este pago es una simulación. No se cobrará dinero real.",
                    style = MaterialTheme.typography.bodySmall
                )

                // Mostrar errores
                if (mensajeError != null) {

                    Text(
                        text = mensajeError ?: "",
                        color = MaterialTheme.colorScheme.error
                    )
                }

                // Confirmar el pago (sin bloquear la pantalla)
                BotonPrimario(
                    text = if (pagando) "Procesando pago..." else "Confirmar pago simulado",
                    enabled = !pagando,
                    onClick = {
                        pagando = true
                        mensajeError = null
                        pagosViewModel.pagar(compromiso.id) { error ->
                            pagando = false
                            if (error == null) {
                                pagoExitoso = true
                            } else {
                                mensajeError = error
                            }
                        }
                    }
                )

                // Cancelar sin registrar
                BotonSecundario(
                    text = "Cancelar",
                    onClick = onVolver
                )
            }
        }
    }
}
package com.example.pagoflex.data.remote

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object Fechas {
    private val APP = DateTimeFormatter.ofPattern("dd-MM-uuuu")
    private val APP_HORA = DateTimeFormatter.ofPattern("dd-MM-uuuu HH:mm")

    /** "10-10-2026" -> "2026-10-10" */
    fun fechaAIso(fechaApp: String): String = LocalDate.parse(fechaApp, APP).toString()

    /** "2026-10-10" -> "10-10-2026" (acepta tambien "2026-10-10T..."). */
    fun fechaDesdeIso(iso: String?): String {
        if (iso.isNullOrBlank()) return ""
        return runCatching { LocalDate.parse(iso.take(10)).format(APP) }.getOrDefault(iso)
    }

    /** "2026-09-09T13:05:00" -> "09-09-2026 13:05" */
    fun fechaHoraDesdeIso(iso: String?): String {
        if (iso.isNullOrBlank()) return ""
        return runCatching { LocalDateTime.parse(iso).format(APP_HORA) }.getOrDefault(iso)
    }
}
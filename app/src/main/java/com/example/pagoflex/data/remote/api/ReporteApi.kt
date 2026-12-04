package com.example.pagoflex.data.remote.api

import com.example.pagoflex.data.remote.dto.EstadoRequest
import com.example.pagoflex.data.remote.dto.ReporteDto
import com.example.pagoflex.data.remote.dto.ReporteMensajeDto
import com.example.pagoflex.data.remote.dto.ReporteMensajeRequest
import com.example.pagoflex.data.remote.dto.ReporteRegistroRequest
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface ReporteApi {
    @POST("api/reportes")
    suspend fun crear(@Body body: ReporteRegistroRequest): ReporteDto

    @GET("api/reportes")
    suspend fun listar(): List<ReporteDto>

    @GET("api/reportes/{id}")
    suspend fun obtener(@Path("id") id: Long): ReporteDto

    @GET("api/reportes/usuario/{usuarioId}")
    suspend fun porUsuario(@Path("usuarioId") usuarioId: Long): List<ReporteDto>

    @PUT("api/reportes/{id}/estado")
    suspend fun actualizarEstado(@Path("id") id: Long, @Body body: EstadoRequest): ReporteDto

    @GET("api/reportes/{id}/mensajes")
    suspend fun mensajes(@Path("id") id: Long): List<ReporteMensajeDto>

    @POST("api/reportes/{id}/mensajes")
    suspend fun enviarMensaje(@Path("id") id: Long, @Body body: ReporteMensajeRequest): ReporteMensajeDto
}
package com.example.pagoflex.data.remote.api

import com.example.pagoflex.data.remote.dto.*
import retrofit2.http.*

interface CompromisoApi {
    @POST("api/compromisos")
    suspend fun registrar(@Body body: CompromisoRegistroRequest): CompromisoDto

    @GET("api/compromisos")
    suspend fun listar(): List<CompromisoDto>

    @GET("api/compromisos/{id}")
    suspend fun obtener(@Path("id") id: Long): CompromisoDto

    @GET("api/compromisos/usuario/{usuarioId}")
    suspend fun porUsuario(@Path("usuarioId") usuarioId: Long): List<CompromisoDto>

    @PUT("api/compromisos/{id}")
    suspend fun actualizar(@Path("id") id: Long, @Body body: CompromisoActualizacionRequest): CompromisoDto

    @PUT("api/compromisos/{id}/pago")
    suspend fun actualizarPago(@Path("id") id: Long, @Body body: ActualizacionPagoRequest): CompromisoDto

    @PUT("api/compromisos/{id}/vencimiento")
    suspend fun actualizarVencimiento(@Path("id") id: Long, @Body body: VencimientoRequest): CompromisoDto

    @PUT("api/compromisos/{id}/revision")
    suspend fun marcarRevision(@Path("id") id: Long): CompromisoDto

    @POST("api/compromisos/{id}/anulacion")
    suspend fun anular(@Path("id") id: Long, @Body body: AnulacionRequest): AnulacionDto
}
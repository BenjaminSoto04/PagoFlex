package com.example.pagoflex.data.remote.api

import com.example.pagoflex.data.remote.dto.PagoDto
import com.example.pagoflex.data.remote.dto.PagoRegistroRequest
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

interface PagoApi {
    @POST("api/pagos")
    suspend fun registrar(@Body body: PagoRegistroRequest): PagoDto

    @GET("api/pagos")
    suspend fun listar(): List<PagoDto>

    @GET("api/pagos/compromiso/{compromisoId}")
    suspend fun porCompromiso(@Path("compromisoId") compromisoId: Long): List<PagoDto>
}
package com.example.pagoflex.data.remote.api

import com.example.pagoflex.data.remote.dto.ConversacionDto
import com.example.pagoflex.data.remote.dto.ConversacionRegistroRequest
import com.example.pagoflex.data.remote.dto.EstadoRequest
import com.example.pagoflex.data.remote.dto.MensajeDto
import com.example.pagoflex.data.remote.dto.MensajeRegistroRequest
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface ConversacionApi {
    @POST("api/conversaciones")
    suspend fun crear(@Body body: ConversacionRegistroRequest): ConversacionDto

    @GET("api/conversaciones")
    suspend fun listar(): List<ConversacionDto>

    @GET("api/conversaciones/{id}")
    suspend fun obtener(@Path("id") id: Long): ConversacionDto

    @GET("api/conversaciones/usuario/{usuarioId}")
    suspend fun porUsuario(@Path("usuarioId") usuarioId: Long): List<ConversacionDto>

    @PUT("api/conversaciones/{id}/estado")
    suspend fun actualizarEstado(@Path("id") id: Long, @Body body: EstadoRequest): ConversacionDto

    @GET("api/conversaciones/{id}/mensajes")
    suspend fun mensajes(@Path("id") id: Long): List<MensajeDto>

    @POST("api/conversaciones/{id}/mensajes")
    suspend fun enviarMensaje(@Path("id") id: Long, @Body body: MensajeRegistroRequest): MensajeDto
}
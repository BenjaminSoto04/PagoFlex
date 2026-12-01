package com.example.pagoflex.data.remote.api

import com.example.pagoflex.data.remote.dto.EmpresaDto
import retrofit2.http.GET
import retrofit2.http.Path

interface EmpresaApi {
    @GET("api/empresas")
    suspend fun listar(): List<EmpresaDto>

    @GET("api/empresas/{id}")
    suspend fun obtener(@Path("id") id: Long): EmpresaDto
}
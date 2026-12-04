package com.example.pagoflex.data.repository

import com.example.pagoflex.data.local.entity.EmpresaEntity
import com.example.pagoflex.data.remote.RetrofitClient
import com.example.pagoflex.data.remote.dto.EmpresaDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart

interface EmpresaRepository {
    fun getAll(): Flow<List<EmpresaEntity>>
    suspend fun getFirst(): EmpresaEntity?
    suspend fun getById(id: Long): EmpresaEntity?
}

private fun EmpresaDto.aEntidad() = EmpresaEntity(
    id = id,
    codigo = codigo,
    razonSocial = razonSocial,
    nombreFantasia = nombreFantasia,
    rut = rut,
    rubro = rubro,
    email = email,
    telefono = telefono,
    recargo = recargo ?: 0
)

/** Lista de empresas compartida: tambien sirve para nombres y recargos de los compromisos. */
internal object EmpresasCache {
    val lista = MutableStateFlow<List<EmpresaEntity>>(emptyList())

    private suspend fun cargar() {
        lista.value = RetrofitClient.empresas.listar().map { it.aEntidad() }
    }

    suspend fun refrescarSilencioso() {
        try {
            cargar()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Se conserva la ultima lista conocida.
        }
    }

    suspend fun asegurarCargada() {
        if (lista.value.isEmpty()) refrescarSilencioso()
    }

    suspend fun nombres(): Map<Long, String> {
        asegurarCargada()
        return lista.value.associate { it.id to it.nombreFantasia }
    }

    suspend fun recargoDe(idEmpresa: Long): Int {
        asegurarCargada()
        return lista.value.find { it.id == idEmpresa }?.recargo ?: 0
    }
}

class EmpresaRepositoryImpl : EmpresaRepository {
    override fun getAll(): Flow<List<EmpresaEntity>> =
        EmpresasCache.lista.onStart { EmpresasCache.refrescarSilencioso() }

    override suspend fun getFirst(): EmpresaEntity? {
        EmpresasCache.asegurarCargada()
        return EmpresasCache.lista.value.minByOrNull { it.id }
    }

    override suspend fun getById(id: Long): EmpresaEntity? {
        EmpresasCache.asegurarCargada()
        return EmpresasCache.lista.value.find { it.id == id }
    }
}
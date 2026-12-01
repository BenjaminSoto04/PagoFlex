package com.example.pagoflex.data.repository

import android.content.Context
import com.example.pagoflex.data.local.AppDatabase

object RepositoryProvider {
    fun database(context: Context) = AppDatabase.getDatabase(context)

    // Usuarios ahora consume la API (Retrofit), ya no necesita la base Room.
    fun users(context: Context) = UserRepositoryImpl()

    fun empresas(context: Context) = EmpresaRepositoryImpl(database(context))
    fun compromisos(context: Context) = CompromisoRepositoryImpl(database(context))
    fun pagos(context: Context) = PagoRepositoryImpl(database(context))
    fun reportes(context: Context) = ReporteRepositoryImpl(database(context))
    fun chat(context: Context) = ChatRepositoryImpl(database(context))
}
package com.example.pagoflex.data.repository

import android.content.Context
import com.example.pagoflex.data.session.SessionManager

object RepositoryProvider {
    // Todos los modulos consumen la API (Retrofit) a traves del gateway.
    fun users(context: Context) = UserRepositoryImpl()
    fun empresas(context: Context) = EmpresaRepositoryImpl()
    fun compromisos(context: Context) =
        CompromisoRepositoryImpl(usuarioActual = { SessionManager.userId(context) })
    fun pagos(context: Context) = PagoRepositoryImpl()
    fun reportes(context: Context) = ReporteRepositoryImpl()
    fun chat(context: Context) = ChatRepositoryImpl()
}
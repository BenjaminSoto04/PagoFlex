package com.example.pagoflex.data.remote

import com.example.pagoflex.data.remote.api.CompromisoApi
import com.example.pagoflex.data.remote.api.ConversacionApi
import com.example.pagoflex.data.remote.api.EmpresaApi
import com.example.pagoflex.data.remote.api.PagoApi
import com.example.pagoflex.data.remote.api.ReporteApi
import com.example.pagoflex.data.remote.api.UsuarioApi
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {

    private val okHttp: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            // BASIC no registra el cuerpo de las peticiones, asi las claves no aparecen en Logcat.
            .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
            .build()
    }

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(ApiConfig.BASE_URL)
            .client(okHttp)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val usuarios: UsuarioApi by lazy { retrofit.create(UsuarioApi::class.java) }
    val empresas: EmpresaApi by lazy { retrofit.create(EmpresaApi::class.java) }
    val compromisos: CompromisoApi by lazy { retrofit.create(CompromisoApi::class.java) }
    val pagos: PagoApi by lazy { retrofit.create(PagoApi::class.java) }
    val reportes: ReporteApi by lazy { retrofit.create(ReporteApi::class.java) }
    val conversaciones: ConversacionApi by lazy { retrofit.create(ConversacionApi::class.java) }
}
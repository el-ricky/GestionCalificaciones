package com.ricardo.gestioncalificaciones.data.network

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitInstance {

    private const val BASE_URL = "https://calificaciones-api.alanomar2006.workers.dev/"

    // Sin timeouts, con señal debil o intermitente una peticion puede quedarse
    // "cargando" para siempre porque nunca llega a onFailure ni a onResponse.
    // Con estos limites, si el servidor no responde a tiempo, Retrofit si
    // dispara onFailure y la app puede ocultar el spinner y avisar del error.
    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        // Sin esto, OkHttp reintenta automaticamente a bajo nivel cuando la
        // conexion parece establecerse pero no fluyen datos (tipico de "hay
        // señal pero sin datos moviles"), lo que puede sumar 30-40s en total
        // aunque cada timeout individual sea corto.
        .retryOnConnectionFailure(false)
        .build()

    val api: ApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }
}
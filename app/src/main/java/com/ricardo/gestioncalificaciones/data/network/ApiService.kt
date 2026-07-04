package com.ricardo.gestioncalificaciones.data.network

import com.ricardo.gestioncalificaciones.data.model.Curso
import com.ricardo.gestioncalificaciones.data.model.CursoDetalle
import com.ricardo.gestioncalificaciones.data.model.FirmaRequest
import com.ricardo.gestioncalificaciones.data.model.FirmaResponse
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path
import com.ricardo.gestioncalificaciones.data.model.FirmasResponse
import com.ricardo.gestioncalificaciones.data.model.SincronizarRequest
import com.ricardo.gestioncalificaciones.data.model.SincronizarResponse


interface ApiService {

    @GET("api/cursos")
    fun getCursos(): Call<List<Curso>>

    @GET("api/cursos/{id}")
    fun getCursoDetalle(@Path("id") id: Int): Call<CursoDetalle>

    @PUT("api/alumnos/firma")
    fun registrarFirma(@Body body: FirmaRequest): Call<FirmaResponse>

    @GET("api/alumnos/firmas/curso/{cursoId}/mes/{mes}")
    fun getFirmasCurso(
        @Path("cursoId") cursoId: Int,
        @Path("mes") mes: Int
    ): Call<FirmasResponse>

    @PUT("api/alumnos/firmas/sincronizar")
    fun sincronizarFirmas(@Body body: SincronizarRequest): Call<SincronizarResponse>

}
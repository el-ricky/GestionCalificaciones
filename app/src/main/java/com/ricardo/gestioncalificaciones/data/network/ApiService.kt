package com.ricardo.gestioncalificaciones.data.network

import com.ricardo.gestioncalificaciones.data.model.Curso
import com.ricardo.gestioncalificaciones.data.model.CursoDetalle
import com.ricardo.gestioncalificaciones.data.model.FirmaRequest
import com.ricardo.gestioncalificaciones.data.model.FirmaResponse
import com.ricardo.gestioncalificaciones.data.model.LoginRequest
import com.ricardo.gestioncalificaciones.data.model.LoginResponse
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import com.ricardo.gestioncalificaciones.data.model.FirmasResponse
import com.ricardo.gestioncalificaciones.data.model.SincronizarRequest
import com.ricardo.gestioncalificaciones.data.model.SincronizarResponse


interface ApiService {

    @POST("api/auth/profesores/login")
    fun login(@Body body: LoginRequest): Call<LoginResponse>

    // idProfesor es obligatorio: el backend ahora requiere filtrar los
    // cursos por profesor, ya no se puede pedir la lista completa sin filtro.
    @GET("api/cursos")
    fun getCursos(@Query("idProfesor") idProfesor: Int): Call<List<Curso>>

    // El detalle de curso sigue usando el id numerico normal, sin cambios.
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
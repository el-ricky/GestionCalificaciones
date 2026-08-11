package com.ricardo.gestioncalificaciones.data.network

import com.ricardo.gestioncalificaciones.data.model.Curso
import com.ricardo.gestioncalificaciones.data.model.CursoDetalle
import com.ricardo.gestioncalificaciones.data.model.FirmaRequest
import com.ricardo.gestioncalificaciones.data.model.FirmaResponse
import com.ricardo.gestioncalificaciones.data.model.LoginRequest
import com.ricardo.gestioncalificaciones.data.model.LoginResponse
import com.ricardo.gestioncalificaciones.data.model.ValidarSesionRequest
import com.ricardo.gestioncalificaciones.data.model.ValidarSesionResponse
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

    // Confirma que la sesion (token) del profesor logueado en este celular
    // siga siendo valida: cuenta activa y password sin cambiar desde el
    // login. Se usa en segundo plano, no en el flujo normal de uso.
    @POST("api/auth/profesores/validar")
    fun validarSesion(@Body body: ValidarSesionRequest): Call<ValidarSesionResponse>

    // Avisa al servidor que este token ya no se va a usar (logout manual
    // desde la app), para que quede revocado ahi tambien y no solo
    // olvidado localmente.
    @POST("api/auth/profesores/cerrar-sesion")
    fun cerrarSesionServidor(@Body body: ValidarSesionRequest): Call<Unit>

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
package com.ricardo.gestioncalificaciones.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [CursoEntity::class, AlumnoEntity::class, FirmaLocalEntity::class, MaximoGrupoEntity::class, ProfesorEntity::class],
    version = 10,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun appDao(): AppDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "ALTER TABLE cursos ADD COLUMN totalAlumnos INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "ALTER TABLE alumnos ADD COLUMN totalFirmas_mes1 INTEGER NOT NULL DEFAULT 0"
                )
                database.execSQL(
                    "ALTER TABLE alumnos ADD COLUMN totalFirmas_mes2 INTEGER NOT NULL DEFAULT 0"
                )
                database.execSQL(
                    "ALTER TABLE alumnos ADD COLUMN totalFirmas_mes3 INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE alumnos ADD COLUMN firmasExcel_mes1 INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE alumnos ADD COLUMN firmasExcel_mes2 INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE alumnos ADD COLUMN firmasExcel_mes3 INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE alumnos ADD COLUMN firmasMovil_mes1 INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE alumnos ADD COLUMN firmasMovil_mes2 INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE alumnos ADD COLUMN firmasMovil_mes3 INTEGER NOT NULL DEFAULT 0")
            }
        }

        // Los cursos que ya existian antes de esta migracion ya tenian su
        // detalle descargado en Room, por eso tieneDetalle nace en 1 (true).
        // visible tambien nace en 1 (true) para no ocultar nada de golpe.
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE cursos ADD COLUMN visible INTEGER NOT NULL DEFAULT 1")
                database.execSQL("ALTER TABLE cursos ADD COLUMN tieneDetalle INTEGER NOT NULL DEFAULT 1")
            }
        }

        // Tabla nueva para guardar el maximo de firmas por grupo/mes,
        // permite mostrarlo en pantalla sin necesidad de internet.
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS maximos_grupo (
                        cursoId INTEGER NOT NULL,
                        mes INTEGER NOT NULL,
                        grupo TEXT NOT NULL,
                        maximo INTEGER NOT NULL,
                        PRIMARY KEY (cursoId, mes, grupo)
                    )
                    """.trimIndent()
                )
            }
        }

        // Columna nueva para el identificador estable claveCurso, usado por
        // QR y sincronizacion (reemplaza al id numerico en esos dos flujos).
        // Nace vacia para cursos ya existentes; se llena en el proximo
        // refresco de la lista de cursos con el profesor logueado.
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE cursos ADD COLUMN claveCurso TEXT NOT NULL DEFAULT ''")
            }
        }

        // Columna uuid para poder sincronizar firmas de forma idempotente
        // (identificador estable por firma en vez de solo un conteo). Las
        // filas que ya existian antes de esta migracion (firmas locales ya
        // guardadas, sincronizadas o no) no traen uuid todavia, asi que se
        // rellena cada una con un identificador distinto: no pueden quedar
        // todas con el mismo valor por defecto, porque si dos firmas
        // pendientes distintas comparten uuid, el servidor las trataria
        // como si fueran la misma.
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE firmas_locales ADD COLUMN uuid TEXT NOT NULL DEFAULT ''")
                val cursor = database.query("SELECT id FROM firmas_locales WHERE uuid = ''")
                cursor.use {
                    while (it.moveToNext()) {
                        val id = it.getInt(0)
                        database.execSQL(
                            "UPDATE firmas_locales SET uuid = ? WHERE id = ?",
                            arrayOf(java.util.UUID.randomUUID().toString(), id)
                        )
                    }
                }
            }
        }

        // Tabla nueva para la copia local del profesor logueado (token +
        // estado activo/inactivo), usada para validar la sesion contra el
        // servidor en segundo plano sin depender de que la app este abierta.
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS profesor_sesion (
                        id INTEGER NOT NULL PRIMARY KEY,
                        nombre TEXT NOT NULL,
                        token TEXT NOT NULL,
                        activo INTEGER NOT NULL DEFAULT 1,
                        ultimaVerificacion INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
            }
        }

        // Recuerda el ultimo grupo filtrado por curso en Alumnos, para que
        // sobreviva a cerrar/reabrir la app (con o sin pasar por Scanner).
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE cursos ADD COLUMN ultimoGrupoSeleccionado TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "gestion_calificaciones.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
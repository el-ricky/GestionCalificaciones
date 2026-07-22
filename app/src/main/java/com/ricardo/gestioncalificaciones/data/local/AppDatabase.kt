package com.ricardo.gestioncalificaciones.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [CursoEntity::class, AlumnoEntity::class, FirmaLocalEntity::class, MaximoGrupoEntity::class],
    version = 7,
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

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "gestion_calificaciones.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
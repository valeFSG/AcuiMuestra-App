package com.acuimuestra.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.acuimuestra.app.data.model.Centro
import com.acuimuestra.app.data.model.Linea
import com.acuimuestra.app.data.model.Muestra
import com.acuimuestra.app.data.model.Tren
import com.acuimuestra.app.data.model.Usuario

@Database(
    entities = [Usuario::class, Centro::class, Tren::class, Linea::class, Muestra::class],
    version = 11,
    exportSchema = false
)
abstract class AcuiMuestraDatabase : RoomDatabase() {
    abstract fun usuarioDao(): UsuarioDao
    abstract fun catalogoDao(): CatalogoDao
    abstract fun muestraDao(): MuestraDao

    companion object {
        val MIGRACION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE muestras ADD COLUMN analisisIa TEXT")
            }
        }

        val MIGRACION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE muestras ADD COLUMN latitud REAL")
                db.execSQL("ALTER TABLE muestras ADD COLUMN longitud REAL")
                db.execSQL("ALTER TABLE muestras ADD COLUMN precisionGpsM REAL")
            }
        }

        val MIGRACION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE muestras ADD COLUMN urgente INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRACION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE muestras ADD COLUMN enTallaPct INTEGER")
                db.execSQL("ALTER TABLE muestras ADD COLUMN pesoTotalKg REAL")
                db.execSQL("ALTER TABLE muestras ADD COLUMN medicionFoto TEXT")
                db.execSQL("ALTER TABLE muestras ADD COLUMN duracionSeg INTEGER")
                db.execSQL("ALTER TABLE muestras ADD COLUMN pesoEstimadoG REAL")
                db.execSQL("ALTER TABLE muestras ADD COLUMN fotosExtra TEXT")
            }
        }

        val MIGRACION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE muestras ADD COLUMN sueltos INTEGER")
                db.execSQL("ALTER TABLE muestras ADD COLUMN individuosPesados INTEGER")
                db.execSQL("ALTER TABLE muestras ADD COLUMN pesoIndividuosG REAL")
                db.execSQL("ALTER TABLE muestras ADD COLUMN calibreDesvMm REAL")
                db.execSQL("ALTER TABLE muestras ADD COLUMN tallaCosechaMm INTEGER")
            }
        }

        @Volatile private var instancia: AcuiMuestraDatabase? = null

        fun obtener(context: Context): AcuiMuestraDatabase =
            instancia ?: synchronized(this) {
                instancia ?: Room.databaseBuilder(
                    context.applicationContext,
                    AcuiMuestraDatabase::class.java,
                    "acuimuestra.db"
                )
                    .addMigrations(MIGRACION_6_7, MIGRACION_7_8, MIGRACION_8_9, MIGRACION_9_10, MIGRACION_10_11)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instancia = it }
            }
    }
}
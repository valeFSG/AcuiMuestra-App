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
    version = 8,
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

        @Volatile private var instancia: AcuiMuestraDatabase? = null

        fun obtener(context: Context): AcuiMuestraDatabase =
            instancia ?: synchronized(this) {
                instancia ?: Room.databaseBuilder(
                    context.applicationContext,
                    AcuiMuestraDatabase::class.java,
                    "acuimuestra.db"
                )
                    .addMigrations(MIGRACION_6_7, MIGRACION_7_8)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instancia = it }
            }
    }
}
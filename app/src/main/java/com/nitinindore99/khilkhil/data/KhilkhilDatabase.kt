package com.nitinindore99.khilkhil.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

@Database(entities = [CreatureEntity::class], version = 1, exportSchema = true)
abstract class KhilkhilDatabase : RoomDatabase() {
    abstract fun creatureDao(): CreatureDao

    companion object {
        @Volatile
        private var INSTANCE: KhilkhilDatabase? = null

        fun getInstance(context: Context): KhilkhilDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KhilkhilDatabase::class.java,
                    "khilkhil_zoo.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class CreatureRepository(private val dao: CreatureDao) {
    val allCreatures: Flow<List<CreatureEntity>> = dao.observeAll()

    suspend fun save(entity: CreatureEntity) = withContext(Dispatchers.IO) {
        dao.upsert(entity)
    }

    suspend fun rename(entity: CreatureEntity, newName: String): CreatureEntity =
        withContext(Dispatchers.IO) {
            val dna = entity.toDna()
            val updatedQr = dna?.copy(name = newName)?.toQrString() ?: entity.qrDna
            dao.rename(entity.id, newName, updatedQr)
            entity.copy(name = newName, qrDna = updatedQr)
        }

    suspend fun deleteWithAudio(entity: CreatureEntity) = withContext(Dispatchers.IO) {
        entity.audioFilePath?.let { path ->
            runCatching {
                val f = File(path)
                if (f.exists()) f.delete()
            }
        }
        dao.delete(entity)
    }
}

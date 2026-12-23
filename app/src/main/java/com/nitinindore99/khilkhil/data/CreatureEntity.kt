package com.nitinindore99.khilkhil.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.nitinindore99.khilkhil.model.CreatureDna

@Entity(tableName = "creatures")
data class CreatureEntity(
    @PrimaryKey val id: String,
    val seed: Long,
    val qrDna: String,
    val name: String,
    val laughTypeName: String,
    val generation: Int,
    val isRare: Boolean,
    val parent1Name: String?,
    val parent2Name: String?,
    val parent1Qr: String?,
    val parent2Qr: String?,
    val audioFilePath: String?,
    val createdAtMs: Long
) {
    fun toDna(): CreatureDna? = CreatureDna.fromQrString(qrDna)
}

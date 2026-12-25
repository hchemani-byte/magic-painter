package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_drawings")
data class DrawingEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val shapeType: String,
    val imagePath: String,
    val modeName: String,
    val accuracyScore: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

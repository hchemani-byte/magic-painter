package com.example.data

import kotlinx.coroutines.flow.Flow

class DrawingRepository(private val drawingDao: DrawingDao) {
    val allDrawings: Flow<List<DrawingEntity>> = drawingDao.getAllDrawings()

    suspend fun saveDrawing(drawing: DrawingEntity): Long = drawingDao.insertDrawing(drawing)

    suspend fun deleteDrawing(id: Int) = drawingDao.deleteDrawingById(id)
}

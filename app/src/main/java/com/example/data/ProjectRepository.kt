package com.example.data

import android.content.Context
import android.graphics.Bitmap
import com.example.data.db.CeliaStudioDatabase
import com.example.data.db.SavedProjectEntity
import com.example.model.PhotoEditState
import com.example.model.SavedProjectSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class ProjectRepository(private val context: Context) {

    private val dao = CeliaStudioDatabase.getInstance(context).savedProjectDao()
    private val draftsDir: File by lazy { File(context.filesDir, "drafts").apply { mkdirs() } }

    val allProjects: Flow<List<SavedProjectSummary>> = dao.observeAllProjects().map { list ->
        list.filter { File(it.workingImagePath).exists() }.map { entity ->
            SavedProjectSummary(
                id = entity.id,
                title = entity.title,
                workingImagePath = entity.workingImagePath,
                thumbnailPath = entity.thumbnailPath,
                editStateJson = entity.editStateJson,
                activeTemplateId = entity.activeTemplateId,
                updatedAtMs = entity.updatedAtMs
            )
        }
    }

    suspend fun saveProject(
        existingProjectId: String?,
        title: String,
        baseBitmap: Bitmap,
        previewBitmap: Bitmap,
        editState: PhotoEditState,
        activeTemplateId: String?
    ): SavedProjectSummary = withContext(Dispatchers.IO) {
        val id = existingProjectId ?: UUID.randomUUID().toString()
        val workingFile = File(draftsDir, "${id}_base.png")
        if (!workingFile.exists() || existingProjectId == null) {
            FileOutputStream(workingFile).use { fos ->
                baseBitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
        }

        val thumbFile = File(draftsDir, "${id}_thumb.jpg")
        FileOutputStream(thumbFile).use { fos ->
            previewBitmap.compress(Bitmap.CompressFormat.JPEG, 88, fos)
        }

        val json = EditStateSerializer.toJson(editState)
        val now = System.currentTimeMillis()
        val entity = SavedProjectEntity(
            id = id,
            title = title,
            workingImagePath = workingFile.absolutePath,
            thumbnailPath = thumbFile.absolutePath,
            editStateJson = json,
            activeTemplateId = activeTemplateId,
            updatedAtMs = now
        )
        dao.upsertProject(entity)

        SavedProjectSummary(
            id = id,
            title = title,
            workingImagePath = workingFile.absolutePath,
            thumbnailPath = thumbFile.absolutePath,
            editStateJson = json,
            activeTemplateId = activeTemplateId,
            updatedAtMs = now
        )
    }

    suspend fun saveAiBitmapVersion(projectIdSeed: String, bitmap: Bitmap): String =
        withContext(Dispatchers.IO) {
            val file = File(draftsDir, "ai_${projectIdSeed}_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            file.absolutePath
        }

    suspend fun deleteProject(id: String) = withContext(Dispatchers.IO) {
        val existing = dao.getProjectById(id)
        if (existing != null) {
            runCatching { File(existing.workingImagePath).delete() }
            runCatching { File(existing.thumbnailPath).delete() }
        }
        dao.deleteProjectById(id)
    }
}

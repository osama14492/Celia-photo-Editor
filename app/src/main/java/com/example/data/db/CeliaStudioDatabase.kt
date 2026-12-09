package com.example.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "saved_projects")
data class SavedProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val workingImagePath: String,
    val thumbnailPath: String,
    val editStateJson: String,
    val activeTemplateId: String?,
    val updatedAtMs: Long
)

@Dao
interface SavedProjectDao {
    @Query("SELECT * FROM saved_projects ORDER BY updatedAtMs DESC")
    fun observeAllProjects(): Flow<List<SavedProjectEntity>>

    @Query("SELECT * FROM saved_projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: String): SavedProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: SavedProjectEntity)

    @Query("DELETE FROM saved_projects WHERE id = :id")
    suspend fun deleteProjectById(id: String)
}

@Database(entities = [SavedProjectEntity::class], version = 1, exportSchema = false)
abstract class CeliaStudioDatabase : RoomDatabase() {
    abstract fun savedProjectDao(): SavedProjectDao

    companion object {
        @Volatile
        private var instance: CeliaStudioDatabase? = null

        fun getInstance(context: Context): CeliaStudioDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CeliaStudioDatabase::class.java,
                    "celia_studio_db"
                ).build().also { instance = it }
            }
        }
    }
}

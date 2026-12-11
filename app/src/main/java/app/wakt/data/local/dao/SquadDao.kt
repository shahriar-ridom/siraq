package app.wakt.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import app.wakt.data.local.entity.SquadEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SquadDao {
    @Query("SELECT * FROM squad_cache ORDER BY name")
    fun observeAll(): Flow<List<SquadEntity>>

    @Upsert
    suspend fun upsert(squad: SquadEntity)

    @Query("DELETE FROM squad_cache WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM squad_cache")
    suspend fun clear()

    @Query("SELECT id FROM squad_cache")
    suspend fun ids(): List<String>
}

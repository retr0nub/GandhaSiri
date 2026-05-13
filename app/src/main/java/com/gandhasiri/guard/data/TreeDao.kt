package com.gandhasiri.guard.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TreeDao {
    @Query("SELECT * FROM trees ORDER BY id DESC")
    fun getAllTrees(): Flow<List<Tree>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTree(tree: Tree): Long

    @Query("SELECT COUNT(*) FROM trees")
    suspend fun countTrees(): Int
}

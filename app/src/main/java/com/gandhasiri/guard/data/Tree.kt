package com.gandhasiri.guard.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "trees",
    indices = [Index(value = ["treeId"], unique = true)]
)
data class Tree(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val treeId: String,
    val age: Int,
    val girth: Float,
    val latitude: Double,
    val longitude: Double,
    val photoPath: String
) {
    companion object {
        fun calculateMaturity(age: Int, breadth: Float): String {
            return when {
                age >= 15 && breadth >= 20f -> "Mature Tree"
                age >= 10 -> "Growing Well"
                else -> "Young Tree"
            }
        }
    }
}

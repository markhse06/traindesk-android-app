package com.example.traindesk.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

object SyncOperation {
    const val NONE = "none"
    const val CREATE = "create"
    const val UPDATE = "update"
    const val DELETE = "delete"
}

@Entity(tableName = "clients")
data class ClientEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val firstName: String,
    val lastName: String,
    val phone: String,
    val height: Double,
    val weight: Double,
    val goal: String,
    val totalSessions: Int,
    val leftSessions: Int,
    val createdAt: String,
    val updatedAt: String,
    val pendingOperation: String = SyncOperation.NONE,
    val isDeleted: Boolean = false
)

@Entity(tableName = "workouts")
data class WorkoutEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val packageId: String?,
    val dateTime: String,
    val durationMin: Int,
    val type: String,
    val status: String,
    val notes: String,
    val price: Double,
    val clientIds: String,
    val createdAt: String,
    val updatedAt: String,
    val pendingOperation: String = SyncOperation.NONE,
    val isDeleted: Boolean = false
)

@Entity(tableName = "workout_packages")
data class WorkoutPackageEntity(
    @PrimaryKey val id: String,
    val trainerId: String,
    val clientId: String,
    val totalCount: Int,
    val usedCount: Int,
    val isActive: Boolean,
    val price: Double,
    val createdAt: String,
    val updatedAt: String,
    val pendingOperation: String = SyncOperation.NONE,
    val isDeleted: Boolean = false
)

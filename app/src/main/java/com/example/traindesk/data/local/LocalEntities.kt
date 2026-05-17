package com.example.traindesk.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

// 1. ТАБЛИЦА КЛИЕНТОВ (client.go)
@Entity(tableName = "clients")
data class ClientEntity(
    @PrimaryKey val id: String, // UUID клиента
    val userId: String,        // ID тренера, которому принадлежит клиент
    val firstName: String,
    val lastName: String,
    val height: Double,
    val weight: Double,
    val goal: String,
    val totalSessions: Int,
    val leftSessions: Int,      // Считается на клиенте/сервере
    val createdAt: String,      // Для синхронизации
    val updatedAt: String
)

// 2. ТАБЛИЦА ТРЕНИРОВОК (workout.go)
@Entity(tableName = "workouts")
data class WorkoutEntity(
    @PrimaryKey val id: String, // UUID тренировки
    val userId: String,        // ID тренера
    val packageId: String?,    // UUID абонемента (может быть null)
    val dateTime: String,      // Дата и время тренировки
    val durationMin: Int,
    val type: String,          // cardio, strength, stretch, functional
    val notes: String,
    val price: Double,
    val clientIds: String,     // ID клиентов через запятую "uuid1,uuid2"
    val createdAt: String,
    val updatedAt: String
)

// 3. ТАБЛИЦА АБОНЕМЕНТОВ (workout_packages.go)
@Entity(tableName = "workout_packages")
data class WorkoutPackageEntity(
    @PrimaryKey val id: String, // UUID абонемента
    val trainerId: String,     // ID тренера
    val clientId: String,      // ID клиента
    val totalCount: Int,       // Всего тренировок в блоке
    val usedCount: Int,        // Сколько уже отбегал
    val isActive: Boolean,     // Активен ли блок
    val price: Double,         // Стоимость блока
    val createdAt: String
)
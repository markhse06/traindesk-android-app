package com.example.traindesk.data.repository

import com.example.traindesk.data.local.BaseDao
import com.example.traindesk.data.local.WorkoutEntity
import com.example.traindesk.data.local.WorkoutPackageEntity
import com.example.traindesk.data.network.ApiService
import com.example.traindesk.data.network.CreatePackageRequest
import com.example.traindesk.data.network.CreateWorkoutRequest
import com.example.traindesk.data.network.UpdateWorkoutRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class WorkoutRepository(
    private val apiService: ApiService,
    private val baseDao: BaseDao
) {

    private fun getCurrentIsoString(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.getDefault())
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }

    // --- ТРЕНИРОВКИ ---

    suspend fun getWorkouts(forceUpdate: Boolean = false): List<WorkoutEntity> = withContext(Dispatchers.IO) {
        val cached = baseDao.getAllWorkouts()
        if (cached.isEmpty() || forceUpdate) {
            try {
                val response = apiService.getWorkouts()
                if (response.isSuccessful && response.body() != null) {
                    val networkWorkouts = response.body()!!.map { dto ->
                        WorkoutEntity(
                            id = dto.id,
                            userId = "", // Заполнится сервером при необходимости
                            packageId = null,
                            dateTime = dto.dateTime,
                            durationMin = dto.durationMin,
                            type = dto.type,
                            notes = dto.notes,
                            price = dto.price,
                            clientIds = dto.clientIds.joinToString(","), // Схлопываем List в String через запятую
                            createdAt = getCurrentIsoString(),
                            updatedAt = getCurrentIsoString()
                        )
                    }
                    baseDao.insertWorkouts(networkWorkouts)
                    return@withContext networkWorkouts
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return@withContext cached
    }

    suspend fun createWorkout(request: CreateWorkoutRequest): Result<WorkoutEntity> = withContext(Dispatchers.IO) {
        val tempId = UUID.randomUUID().toString()
        val localWorkout = WorkoutEntity(
            id = tempId,
            userId = "",
            packageId = request.packageId,
            dateTime = request.dateTime,
            durationMin = request.durationMin,
            type = request.type,
            notes = request.notes,
            price = request.price,
            clientIds = request.clientIds.joinToString(","),
            createdAt = getCurrentIsoString(),
            updatedAt = getCurrentIsoString()
        )

        baseDao.insertWorkout(localWorkout)

        return@withContext try {
            val response = apiService.createWorkout(request)
            if (response.isSuccessful && response.body() != null) {
                val dto = response.body()!!
                val finalWorkout = localWorkout.copy(
                    id = dto.id,
                    dateTime = dto.dateTime,
                    durationMin = dto.durationMin,
                    type = dto.type,
                    notes = dto.notes,
                    price = dto.price,
                    clientIds = dto.clientIds.joinToString(",")
                )
                baseDao.deleteWorkoutById(tempId)
                baseDao.insertWorkout(finalWorkout)
                Result.success(finalWorkout)
            } else {
                Result.success(localWorkout)
            }
        } catch (e: Exception) {
            Result.success(localWorkout)
        }
    }

    // --- АБОНЕМЕНТЫ (PACKAGES) ---

    suspend fun createPackage(clientId: String, totalCount: Int, price: Double): Result<Unit> = withContext(Dispatchers.IO) {
        return@withContext try {
            val response = apiService.createPackage(CreatePackageRequest(clientId, totalCount, price))
            if (response.isSuccessful) {
                Result.success(Unit)
            } else {
                Result.failure(Exception("Не удалось создать абонемент на сервере"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
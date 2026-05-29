package com.example.traindesk.data.repository

import com.example.traindesk.data.local.BaseDao
import com.example.traindesk.data.local.SyncOperation
import com.example.traindesk.data.local.TokenManager
import com.example.traindesk.data.local.WorkoutEntity
import com.example.traindesk.data.local.WorkoutPackageEntity
import com.example.traindesk.data.network.ApiService
import com.example.traindesk.data.network.CreatePackageRequest
import com.example.traindesk.data.network.CreateWorkoutRequest
import com.example.traindesk.data.network.UpdateWorkoutRequest
import com.example.traindesk.data.network.WorkoutPackageResponse
import com.example.traindesk.data.network.WorkoutResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

class WorkoutRepository(
    private val apiService: ApiService,
    private val baseDao: BaseDao,
    private val tokenManager: TokenManager
) {

    private fun nowIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }

    private fun WorkoutResponse.toEntity(existing: WorkoutEntity? = null) = WorkoutEntity(
        id = id,
        userId = tokenManager.getUserId().orEmpty(),
        packageId = packageId ?: existing?.packageId,
        dateTime = dateTime,
        durationMin = durationMin,
        type = type,
        status = status,
        notes = notes,
        price = price,
        clientIds = clientIds.joinToString(","),
        createdAt = createdAt,
        updatedAt = updatedAt,
        pendingOperation = SyncOperation.NONE,
        isDeleted = false
    )

    private fun WorkoutPackageResponse.toEntity() = WorkoutPackageEntity(
        id = id,
        trainerId = trainerId,
        clientId = clientId,
        totalCount = totalCount,
        usedCount = usedCount,
        isActive = isActive,
        price = price,
        createdAt = createdAt,
        updatedAt = updatedAt,
        pendingOperation = SyncOperation.NONE,
        isDeleted = false
    )

    suspend fun getWorkouts(forceUpdate: Boolean = false): List<WorkoutEntity> = withContext(Dispatchers.IO) {
        val currentUserId = tokenManager.getUserId().orEmpty()
        if (currentUserId.isNotBlank()) {
            baseDao.deleteWorkoutsNotOwnedBy(currentUserId)
        }
        suspend fun cachedWorkouts() = if (currentUserId.isBlank()) baseDao.getAllWorkouts() else baseDao.getWorkoutsForUser(currentUserId)
        val cached = cachedWorkouts()
        if (cached.isEmpty() || forceUpdate) {
            syncPendingChanges()
            try {
                val response = apiService.getWorkouts()
                if (response.isSuccessful && response.body() != null) {
                    val workouts = response.body()!!.map { it.toEntity() }
                    if (currentUserId.isNotBlank()) {
                        baseDao.deleteWorkoutsNotOwnedBy(currentUserId)
                        baseDao.deleteSyncedWorkoutsForUser(currentUserId)
                    }
                    baseDao.insertWorkouts(workouts)
                    return@withContext workouts
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return@withContext cached
    }

    suspend fun createWorkout(request: CreateWorkoutRequest): Result<WorkoutEntity> = withContext(Dispatchers.IO) {
        val timestamp = request.updatedAt ?: nowIso()
        val localWorkout = WorkoutEntity(
            id = UUID.randomUUID().toString(),
            userId = tokenManager.getUserId().orEmpty(),
            packageId = request.packageId,
            dateTime = request.dateTime,
            durationMin = request.durationMin,
            type = request.type,
            status = request.status,
            notes = request.notes,
            price = request.price,
            clientIds = request.clientIds.joinToString(","),
            createdAt = timestamp,
            updatedAt = timestamp,
            pendingOperation = SyncOperation.CREATE
        )

        return@withContext try {
            val response = apiService.createWorkout(localWorkout.toCreateRequest())
            val body = response.body()
            if (response.isSuccessful && body != null) {
                val synced = body.toEntity(localWorkout)
                baseDao.insertWorkout(synced)
                Result.success(synced)
            } else {
                Result.failure(Exception("Не удалось создать тренировку. Проверьте данные."))
            }
        } catch (e: Exception) {
            baseDao.insertWorkout(localWorkout)
            localWorkout.packageId?.let { packageId -> incrementLocalPackageUsage(packageId) }
            Result.success(localWorkout)
        }
    }

    suspend fun updateWorkout(id: String, request: UpdateWorkoutRequest): Result<WorkoutEntity> = withContext(Dispatchers.IO) {
        val cached = baseDao.getWorkoutById(id)
            ?: return@withContext Result.failure(Exception("Workout not found in local database"))
        val local = cached.copy(
            dateTime = request.dateTime ?: cached.dateTime,
            durationMin = request.durationMin ?: cached.durationMin,
            type = request.type ?: cached.type,
            status = request.status ?: cached.status,
            notes = request.notes ?: cached.notes,
            price = request.price ?: cached.price,
            clientIds = request.clientIds?.joinToString(",") ?: cached.clientIds,
            updatedAt = request.updatedAt ?: nowIso(),
            pendingOperation = if (cached.pendingOperation == SyncOperation.CREATE) SyncOperation.CREATE else SyncOperation.UPDATE
        )
        return@withContext try {
            val response = apiService.updateWorkout(id, local.toUpdateRequest())
            val body = response.body()
            if (response.isSuccessful && body != null) {
                val synced = body.toEntity(local)
                baseDao.insertWorkout(synced)
                Result.success(synced)
            } else if (response.code() == 404 || response.code() == 403) {
                baseDao.deleteWorkoutById(id)
                Result.failure(Exception("Тренировка не найдена на сервере. Локальная запись удалена."))
            } else {
                Result.failure(Exception("Не удалось обновить тренировку. Попробуйте позже."))
            }
        } catch (e: Exception) {
            baseDao.insertWorkout(local)
            Result.success(local)
        }
    }

    suspend fun deleteWorkout(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cached = baseDao.getWorkoutById(id)
        if (cached?.pendingOperation == SyncOperation.CREATE) {
            baseDao.deleteWorkoutById(id)
            return@withContext Result.success(Unit)
        }
        if (cached != null) {
            baseDao.insertWorkout(
                cached.copy(
                    isDeleted = true,
                    updatedAt = nowIso(),
                    pendingOperation = SyncOperation.DELETE
                )
            )
        }

        return@withContext try {
            val response = apiService.deleteWorkout(id)
            if (response.isSuccessful) {
                baseDao.deleteWorkoutById(id)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.success(Unit)
        }
    }

    suspend fun createPackage(clientId: String, totalCount: Int, price: Double): Result<WorkoutPackageEntity> =
        withContext(Dispatchers.IO) {
            val timestamp = nowIso()
            val localPackage = WorkoutPackageEntity(
                id = UUID.randomUUID().toString(),
                trainerId = tokenManager.getUserId().orEmpty(),
                clientId = clientId,
                totalCount = totalCount,
                usedCount = 0,
                isActive = true,
                price = price,
                createdAt = timestamp,
                updatedAt = timestamp,
                pendingOperation = SyncOperation.CREATE
            )
            baseDao.insertPackage(localPackage)

            return@withContext try {
                val response = apiService.createPackage(localPackage.toCreateRequest())
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    baseDao.deletePackageById(localPackage.id)
                    val synced = body.toEntity()
                    baseDao.insertPackage(synced)
                    Result.success(synced)
                } else {
                    Result.success(localPackage)
                }
            } catch (e: Exception) {
                Result.success(localPackage)
            }
        }

    suspend fun getActivePackages(clientId: String, forceUpdate: Boolean = false): Result<List<WorkoutPackageEntity>> =
        withContext(Dispatchers.IO) {
            val cached = baseDao.getActivePackages(clientId)
            if (cached.isNotEmpty() && !forceUpdate) {
                return@withContext Result.success(cached)
            }

            return@withContext try {
                val response = apiService.getActivePackages(clientId)
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    val packages = body.map { it.toEntity() }
                    if (forceUpdate) {
                        baseDao.deleteSyncedPackagesForClient(clientId)
                    }
                    baseDao.insertPackages(packages)
                    Result.success(packages)
                } else {
                    Result.success(cached)
                }
            } catch (e: Exception) {
                Result.success(cached)
            }
        }

    suspend fun syncPendingChanges(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            syncPendingWorkouts()
            syncPendingPackages()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun syncPendingWorkouts() {
        val currentUserId = tokenManager.getUserId().orEmpty()
        for (workout in baseDao.getPendingWorkouts().filter { it.userId == currentUserId }) {
            when (workout.pendingOperation) {
                SyncOperation.CREATE -> {
                    val response = apiService.createWorkout(workout.toCreateRequest())
                    val body = response.body()
                    if (response.isSuccessful && body != null) {
                        baseDao.deleteWorkoutById(workout.id)
                        baseDao.insertWorkout(body.toEntity(workout))
                    } else if (response.code() in listOf(400, 409, 422)) {
                        baseDao.deleteWorkoutById(workout.id)
                    }
                }
                SyncOperation.UPDATE -> {
                    val response = apiService.updateWorkout(workout.id, workout.toUpdateRequest())
                    val body = response.body()
                    if (response.isSuccessful && body != null) {
                        baseDao.insertWorkout(body.toEntity(workout))
                    } else if (response.code() == 404 || response.code() == 403) {
                        baseDao.deleteWorkoutById(workout.id)
                    }
                }
                SyncOperation.DELETE -> {
                    val response = apiService.deleteWorkout(workout.id)
                    if (response.isSuccessful || response.code() == 404 || response.code() == 403) {
                        baseDao.deleteWorkoutById(workout.id)
                    }
                }
            }
        }
    }

    private suspend fun syncPendingPackages() {
        val currentUserId = tokenManager.getUserId().orEmpty()
        for (pkg in baseDao.getPendingPackages().filter { it.trainerId == currentUserId }) {
            if (pkg.pendingOperation == SyncOperation.CREATE) {
                val response = apiService.createPackage(pkg.toCreateRequest())
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    baseDao.deletePackageById(pkg.id)
                    baseDao.insertPackage(body.toEntity())
                } else if (response.code() in listOf(400, 409, 422)) {
                    baseDao.deletePackageById(pkg.id)
                }
            }
        }
    }

    private fun WorkoutEntity.toCreateRequest() = CreateWorkoutRequest(
        dateTime = dateTime,
        durationMin = durationMin,
        price = price,
        type = type,
        status = status,
        clientIds = clientIds.toIdList(),
        notes = notes,
        packageId = packageId,
        updatedAt = updatedAt
    )

    private fun WorkoutEntity.toUpdateRequest() = UpdateWorkoutRequest(
        dateTime = dateTime,
        durationMin = durationMin,
        price = price,
        type = type,
        status = status,
        clientIds = clientIds.toIdList(),
        notes = notes,
        updatedAt = updatedAt
    )

    private fun WorkoutPackageEntity.toCreateRequest() = CreatePackageRequest(
        clientId = clientId,
        totalCount = totalCount,
        price = price,
        updatedAt = updatedAt
    )

    private suspend fun incrementLocalPackageUsage(packageId: String) {
        val pkg = baseDao.getPackageById(packageId) ?: return
        val used = (pkg.usedCount + 1).coerceAtMost(pkg.totalCount)
        baseDao.insertPackage(
            pkg.copy(
                usedCount = used,
                isActive = used < pkg.totalCount,
                updatedAt = nowIso()
            )
        )
    }

    private fun String.toIdList(): List<String> =
        split(",").map { it.trim() }.filter { it.isNotEmpty() }
}

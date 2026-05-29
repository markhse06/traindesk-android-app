package com.example.traindesk.data.repository

import com.example.traindesk.data.local.BaseDao
import com.example.traindesk.data.local.ClientEntity
import com.example.traindesk.data.local.SyncOperation
import com.example.traindesk.data.local.TokenManager
import com.example.traindesk.data.network.ApiService
import com.example.traindesk.data.network.ClientResponse
import com.example.traindesk.data.network.CreateClientRequest
import com.example.traindesk.data.network.UpdateClientRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

class ClientRepository(
    private val apiService: ApiService,
    private val baseDao: BaseDao,
    private val tokenManager: TokenManager,
) {

    private fun nowIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }

    private fun ClientResponse.toEntity(existing: ClientEntity? = null) = ClientEntity(
        id = id,
        userId = userId,
        firstName = firstName,
        lastName = lastName,
        phone = phone?.takeIf { it.isNotBlank() } ?: existing?.phone.orEmpty(),
        height = height,
        weight = weight,
        goal = goal,
        totalSessions = totalSessions,
        leftSessions = leftSessions,
        createdAt = createdAt,
        updatedAt = updatedAt,
        pendingOperation = SyncOperation.NONE,
        isDeleted = false
    )

    suspend fun getClients(forceUpdate: Boolean = false): List<ClientEntity> = withContext(Dispatchers.IO) {
        val currentUserId = tokenManager.getUserId().orEmpty()
        if (currentUserId.isNotBlank()) {
            baseDao.deleteClientsNotOwnedBy(currentUserId)
        }
        suspend fun cachedClients() = if (currentUserId.isBlank()) baseDao.getAllClients() else baseDao.getClientsForUser(currentUserId)
        val cached = cachedClients()
        if (cached.isEmpty() || forceUpdate) {
            syncPendingChanges()
            try {
                val response = apiService.getClients()
                if (response.isSuccessful && response.body() != null) {
                    val clients = response.body()!!
                        .map { it.toEntity() }
                        .filter { currentUserId.isBlank() || it.userId == currentUserId }
                    if (currentUserId.isNotBlank()) {
                        baseDao.deleteClientsNotOwnedBy(currentUserId)
                        baseDao.deleteSyncedClientsForUser(currentUserId)
                    }
                    baseDao.insertClients(clients)
                    return@withContext clients
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return@withContext cached
    }

    suspend fun createClient(
        firstName: String,
        lastName: String,
        phone: String,
        height: Double,
        weight: Double,
        goal: String
    ): Result<ClientEntity> = withContext(Dispatchers.IO) {
        val timestamp = nowIso()
        val localClient = ClientEntity(
            id = UUID.randomUUID().toString(),
            userId = tokenManager.getUserId().orEmpty(),
            firstName = firstName.trim(),
            lastName = lastName.trim(),
            phone = phone.trim(),
            height = height,
            weight = weight,
            goal = goal,
            totalSessions = 0,
            leftSessions = 0,
            createdAt = timestamp,
            updatedAt = timestamp,
            pendingOperation = SyncOperation.CREATE
        )

        return@withContext try {
            val response = apiService.createClient(localClient.toCreateRequest())
            val body = response.body()
            if (response.isSuccessful && body != null) {
                val synced = body.toEntity(localClient)
                baseDao.insertClient(synced)
                Result.success(synced)
            } else {
                Result.failure(Exception("Не удалось создать клиента. Проверьте данные."))
            }
        } catch (e: Exception) {
            baseDao.insertClient(localClient)
            Result.success(localClient)
        }
    }

    suspend fun updateClient(id: String, request: UpdateClientRequest): Result<ClientEntity> = withContext(Dispatchers.IO) {
        val cached = baseDao.getClientById(id)
            ?: return@withContext Result.failure(Exception("Client not found in local database"))
        val timestamp = nowIso()
        val local = cached.copy(
            firstName = request.firstName?.trim() ?: cached.firstName,
            lastName = request.lastName?.trim() ?: cached.lastName,
            phone = request.phone?.trim() ?: cached.phone,
            height = request.height ?: cached.height,
            weight = request.weight ?: cached.weight,
            goal = request.goal ?: cached.goal,
            updatedAt = request.updatedAt ?: timestamp,
            pendingOperation = if (cached.pendingOperation == SyncOperation.CREATE) SyncOperation.CREATE else SyncOperation.UPDATE
        )
        return@withContext try {
            val response = apiService.updateClient(id, local.toUpdateRequest())
            val body = response.body()
            if (response.isSuccessful && body != null) {
                val synced = body.toEntity(local)
                baseDao.insertClient(synced)
                Result.success(synced)
            } else if (response.code() == 404 || response.code() == 403) {
                baseDao.deleteClientById(id)
                Result.failure(Exception("Клиент не найден на сервере. Локальная запись удалена."))
            } else {
                Result.failure(Exception("Не удалось обновить клиента. Попробуйте позже."))
            }
        } catch (e: Exception) {
            baseDao.insertClient(local)
            Result.success(local)
        }
    }

    suspend fun deleteClient(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cached = baseDao.getClientById(id)
        if (cached?.pendingOperation == SyncOperation.CREATE) {
            baseDao.deleteClientById(id)
            return@withContext Result.success(Unit)
        }
        if (cached != null) {
            baseDao.insertClient(
                cached.copy(
                    isDeleted = true,
                    updatedAt = nowIso(),
                    pendingOperation = SyncOperation.DELETE
                )
            )
        }

        return@withContext try {
            val response = apiService.deleteClient(id)
            if (response.isSuccessful) {
                baseDao.deleteClientById(id)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.success(Unit)
        }
    }

    suspend fun syncPendingChanges(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val currentUserId = tokenManager.getUserId().orEmpty()
            for (client in baseDao.getPendingClients().filter { it.userId == currentUserId }) {
                when (client.pendingOperation) {
                    SyncOperation.CREATE -> {
                        val response = apiService.createClient(client.toCreateRequest())
                        val body = response.body()
                        if (response.isSuccessful && body != null) {
                            baseDao.deleteClientById(client.id)
                            baseDao.insertClient(body.toEntity(client))
                        } else if (response.code() in listOf(400, 409, 422)) {
                            baseDao.deleteClientById(client.id)
                        }
                    }
                    SyncOperation.UPDATE -> {
                        val response = apiService.updateClient(client.id, client.toUpdateRequest())
                        val body = response.body()
                        if (response.isSuccessful && body != null) {
                            baseDao.insertClient(body.toEntity(client))
                        } else if (response.code() == 404 || response.code() == 403) {
                            baseDao.deleteClientById(client.id)
                        }
                    }
                    SyncOperation.DELETE -> {
                        val response = apiService.deleteClient(client.id)
                        if (response.isSuccessful || response.code() == 404 || response.code() == 403) {
                            baseDao.deleteClientById(client.id)
                        }
                    }
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun ClientEntity.toCreateRequest() = CreateClientRequest(
        firstName = firstName,
        lastName = lastName,
        phone = phone,
        height = height,
        weight = weight,
        goal = goal,
        updatedAt = updatedAt
    )

    private fun ClientEntity.toUpdateRequest() = UpdateClientRequest(
        firstName = firstName,
        lastName = lastName,
        phone = phone,
        height = height,
        weight = weight,
        goal = goal,
        updatedAt = updatedAt
    )
}

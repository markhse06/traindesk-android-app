package com.example.traindesk.data.repository

import com.example.traindesk.data.local.BaseDao
import com.example.traindesk.data.local.ClientEntity
import com.example.traindesk.data.network.ApiService
import com.example.traindesk.data.network.CreateClientRequest
import com.example.traindesk.data.network.UpdateClientRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class ClientRepository(
    private val apiService: ApiService,
    private val baseDao: BaseDao,
) {

    // Вспомогательный метод для получения текущего времени в формате ISO (как на бэкенде)
    private fun getCurrentIsoString(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.getDefault())
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }

    // 1. Получить всех клиентов (сначала берем из локальной БД, потом обновляем из сети)
    suspend fun getClients(forceUpdate: Boolean = false): List<ClientEntity> = withContext(Dispatchers.IO) {
        // Сразу отдаем то, что есть в локальном кэше Room
        val cachedClients = baseDao.getAllClients()

        // Если кэш пустой или передан флаг принудительного обновления — ломимся в сеть
        if (cachedClients.isEmpty() || forceUpdate) {
            try {
                val response = apiService.getClients()
                if (response.isSuccessful && response.body() != null) {
                    val networkClients = response.body()!!.map { dto ->
                        ClientEntity(
                            id = dto.id,
                            userId = dto.userId,
                            firstName = dto.firstName,
                            lastName = dto.lastName,
                            height = dto.height,
                            weight = dto.weight,
                            goal = dto.goal,
                            totalSessions = dto.totalSessions,
                            leftSessions = dto.leftSessions,
                            createdAt = getCurrentIsoString(), // Если бэкенд не прислал даты в DTO, ставим текущие
                            updatedAt = getCurrentIsoString()
                        )
                    }
                    // Обновляем локальный кэш в Room
                    baseDao.insertClients(networkClients)
                    return@withContext networkClients
                }
            } catch (e: Exception) {
                // Если сеть упала, а у нас были хоть какие-то кэшированные данные — просто игнорируем ошибку сети
                e.printStackTrace()
            }
        }
        return@withContext cachedClients
    }

    // 2. Создание нового клиента (Офлайн-режим + Сервер)
    suspend fun createClient(firstName: String, lastName: String, height: Double, weight: Double, goal: String): Result<ClientEntity> = withContext(Dispatchers.IO) {
        val tempId = UUID.randomUUID().toString() // Генерируем UUID на клиенте
        val currentTime = getCurrentIsoString()

        // Создаем сущность для локальной БД
        val localClient = ClientEntity(
            id = tempId,
            userId = "", // ID тренера подставится/обновится при синхронизации
            firstName = firstName,
            lastName = lastName,
            height = height,
            weight = weight,
            goal = goal,
            totalSessions = 0,
            leftSessions = 0,
            createdAt = currentTime,
            updatedAt = currentTime
        )

        // Шаг А: Мгновенно сохраняем в локальную базу данных, чтобы тренер сразу увидел его в списке
        baseDao.insertClient(localClient)

        // Шаг Б: Пытаемся отправить на бэкенд
        return@withContext try {
            val request = CreateClientRequest(firstName, lastName, height, weight, goal)
            val response = apiService.createClient(request)

            if (response.isSuccessful && response.body() != null) {
                val serverDto = response.body()!!

                // Перезаписываем клиента в БД уже с реальным серверным ID и userId тренера
                val finalClient = localClient.copy(
                    id = serverDto.id,
                    userId = serverDto.userId,
                    totalSessions = serverDto.totalSessions,
                    leftSessions = serverDto.leftSessions
                )
                // Если ID поменялся, старую временную запись удаляем, новую вставляем
                if (tempId != serverDto.id) {
                    baseDao.deleteClientById(tempId)
                }
                baseDao.insertClient(finalClient)
                Result.success(finalClient)
            } else {
                // Если сервер ответил ошибкой (например, 500), оставляем локальную копию
                Result.success(localClient)
            }
        } catch (e: Exception) {
            // Если интернета вообще нет — не падаем, возвращаем локально созданного клиента
            e.printStackTrace()
            Result.success(localClient)
        }
    }

    // 3. Обновление данных клиента
    suspend fun updateClient(id: String, request: UpdateClientRequest): Result<Unit> = withContext(Dispatchers.IO) {
        // Сначала обновляем локально, если клиент уже есть в кэше
        val cached = baseDao.getClientById(id)
        if (cached != null) {
            val updatedLocal = cached.copy(
                firstName = request.firstName ?: cached.firstName,
                lastName = request.lastName ?: cached.lastName,
                height = request.height ?: cached.height,
                weight = request.weight ?: cached.weight,
                goal = request.goal ?: cached.goal,
                updatedAt = getCurrentIsoString()
            )
            baseDao.insertClient(updatedLocal)
        }

        // Отправляем изменения на сервер
        return@withContext try {
            val response = apiService.updateClient(id, request)
            if (response.isSuccessful) {
                Result.success(Unit)
            } else {
                Result.failure(Exception("Сервер вернул ошибку при обновлении"))
            }
        } catch (e: Exception) {
            // Офлайн: изменения примутся локально, а сеть вернет успех локального сохранения
            e.printStackTrace()
            Result.success(Unit)
        }
    }

    // 4. Удаление клиента
    suspend fun deleteClient(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        // Удаляем из Room локально
        baseDao.deleteClientById(id)

        // Удаляем на бэкенде
        return@withContext try {
            val response = apiService.deleteClient(id)
            if (response.isSuccessful) {
                Result.success(Unit)
            } else {
                Result.failure(Exception("Не удалось удалить на сервере"))
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Result.success(Unit)
        }
    }
}
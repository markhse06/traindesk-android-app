package com.example.traindesk

import android.content.Context
import com.example.traindesk.data.local.AppDatabase
import com.example.traindesk.data.local.TokenManager
import com.example.traindesk.data.network.NetworkClient
import com.example.traindesk.data.repository.ClientRepository
import com.example.traindesk.data.repository.ReportRepository
import com.example.traindesk.data.repository.WorkoutRepository
import com.example.traindesk.data.repository.UserRepository

class AppContainer(private val context: Context) {

    // 1. Инициализируем защищенный менеджер токенов
    val tokenManager: TokenManager by lazy {
        TokenManager(context)
    }

    // 2. Локальная база данных Room и её DAO
    private val database: AppDatabase by lazy {
        AppDatabase.getDatabase(context)
    }

    private val baseDao by lazy {
        database.baseDao()
    }

    // 3. Сетевой клиент (использует наш синглтон из NetworkClient)
    private val apiService by lazy {
        NetworkClient.getApiService(context)
    }

    // 4. Репозитории, которые мы отдадим во ViewModel
    val userRepository: UserRepository by lazy {
        UserRepository(apiService, tokenManager, baseDao)
    }

    val clientRepository: ClientRepository by lazy {
        ClientRepository(apiService, baseDao, tokenManager)
    }

    val workoutRepository: WorkoutRepository by lazy {
        WorkoutRepository(apiService, baseDao, tokenManager)
    }

    val reportRepository: ReportRepository by lazy {
        ReportRepository(apiService)
    }
}

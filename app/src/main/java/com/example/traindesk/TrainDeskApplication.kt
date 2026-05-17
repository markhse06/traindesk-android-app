package com.example.traindesk

import android.app.Application

class TrainDeskApplication : Application() {

    // Глобальная точка доступа к зависимостям приложения
    // Теперь из любой ViewModel мы сможем достучаться до репозиториев
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // Инициализируем контейнер, передавая контекст приложения
        container = AppContainer(this)
    }
}
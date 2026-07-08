package com.example

import android.app.Application
import com.example.database.AppDatabase
import com.example.repository.AppRepository

class AuraApplication : Application() {
    val database by lazy { AppDatabase.getDatabase(this) }
    val repository by lazy { AppRepository(database) }

    override fun onCreate() {
        super.onCreate()
    }
}

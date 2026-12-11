package com.example

import android.app.Application
import com.example.data.TuitionDeskDatabase
import com.example.data.repository.TuitionRepository
import com.example.services.ReminderService

class TuitionDeskApp : Application() {

    @Volatile
    private var _repository: TuitionRepository? = null

    val repository: TuitionRepository
        get() = _repository ?: synchronized(this) {
            _repository ?: TuitionRepository(TuitionDeskDatabase.getInstance(this)).also {
                _repository = it
            }
        }

    override fun onCreate() {
        super.onCreate()
        ReminderService.ensureChannel(this)
    }

    fun reloadDatabaseAndRepository(): TuitionRepository {
        val db = TuitionDeskDatabase.getInstance(this)
        val newRepo = TuitionRepository(db)
        synchronized(this) {
            _repository = newRepo
        }
        return newRepo
    }
}

package com.example.tubespabaplikasiskormahjongyuks

import android.app.Application
import com.example.tubespabaplikasiskormahjongyuks.data.remote.SessionManager

class MahjongyuksApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        SessionManager.init(this)
    }
}

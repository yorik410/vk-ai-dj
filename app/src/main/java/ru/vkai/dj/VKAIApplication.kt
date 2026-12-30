package ru.vkai.dj

import android.app.Application
import com.vk.id.VKID

class VKAIApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        VKID.init(this)
    }
}

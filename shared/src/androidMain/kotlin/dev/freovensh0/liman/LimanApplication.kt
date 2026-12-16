package dev.freovensh0.liman

import android.app.Application
import dev.freovensh0.liman.companion.companionModule
import dev.freovensh0.liman.di.sharedModule
import dev.freovensh0.liman.platform.AndroidContextHolder
import dev.freovensh0.liman.platform.androidPlatformModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class LimanApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AndroidContextHolder.appContext = this
        startKoin {
            androidContext(this@LimanApplication)
            modules(sharedModule, companionModule, androidPlatformModule(this@LimanApplication))
        }
    }
}

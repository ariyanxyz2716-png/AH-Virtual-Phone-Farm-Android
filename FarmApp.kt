package com.ah.virtualphonefarm

import android.app.Application
import com.ah.virtualphonefarm.di.AppContainer

class FarmApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}

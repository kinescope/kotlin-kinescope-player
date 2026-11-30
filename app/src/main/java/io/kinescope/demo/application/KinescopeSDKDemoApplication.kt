package io.kinescope.demo.application

import android.app.Application
import io.kinescope.demo.KinescopeDemoConfig
import io.kinescope.sdk.api.KinescopeApiConfig
import io.kinescope.sdk.api.KinescopeApiHelper

class KinescopeSDKDemoApplication : Application() {
    private var apiHelperKey: String? = null
    private var cachedApiHelper: KinescopeApiHelper? = null

    /** API client for the token entered on the main screen; rebuilt when the token changes. */
    val apiHelper: KinescopeApiHelper
        @Synchronized get() {
            val key = KinescopeDemoConfig.apiKey
            val cached = cachedApiHelper
            if (cached != null && apiHelperKey == key) return cached
            return KinescopeApiConfig.createApiHelper(key).also {
                cachedApiHelper = it
                apiHelperKey = key
            }
        }

    override fun onCreate() {
        super.onCreate()
        KinescopeDemoConfig.loadApiKey(this)
    }
}
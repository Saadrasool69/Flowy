package com.saadrasool69.flow.data.provider

import android.content.Context
import com.liskovsoft.mediaserviceinterfaces.ServiceManager
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import com.liskovsoft.youtubeapi.service.YouTubeSignInService
import com.liskovsoft.youtubeapi.service.YouTubeMediaItemService
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers
import io.reactivex.rxjava3.disposables.Disposable
import io.reactivex.rxjava3.schedulers.Schedulers

/**
 * Owns initialization of NewTube's service core. GlobalPreferences must be
 * initialized before any MediaServiceCore singleton is accessed.
 */
object NewTubeRuntime {
    @Volatile private var services: ServiceManager? = null

    fun initialize(context: Context) {
        GlobalPreferences.instance(context.applicationContext)
        if (services == null) {
            synchronized(this) {
                if (services == null) {
                    // Construct the sign-in service after preferences; it restores the account store.
                    YouTubeSignInService.instance()
                    // Enable NewTube's mobile single-flight cache and media-host preconnect.
                    // This removes duplicate /player requests and warms googlevideo before tap.
                    YouTubeMediaItemService.setSingleFlightEnabled(true)
                    YouTubeMediaItemService.setPreconnectMediaHost(true)
                    services = YouTubeServiceManager.instance()
                }
            }
        }
    }

    fun serviceManager(): ServiceManager =
        checkNotNull(services) { "NewTubeRuntime.initialize(context) must run first." }

    fun isSignedIn(): Boolean = serviceManager().signInService.isSigned

    fun beginSignIn(
        onUserCode: (String) -> Unit,
        onComplete: () -> Unit,
        onError: (Throwable) -> Unit
    ): Disposable {
        return serviceManager().signInService.signInObserve()
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe(onUserCode, onError, onComplete)
    }
}

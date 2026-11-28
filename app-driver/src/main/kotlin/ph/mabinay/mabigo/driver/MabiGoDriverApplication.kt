package ph.mabinay.mabigo.driver

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import dagger.hilt.android.HiltAndroidApp
import okhttp3.OkHttpClient
import ph.mabinay.mabigo.core.ui.MabiImageLoader
import ph.mabinay.mabigo.driver.tracking.OfferRinger
import ph.mabinay.mabigo.driver.tracking.TrackingNotifications
import javax.inject.Inject

@HiltAndroidApp
class MabiGoDriverApplication : Application(), Configuration.Provider, SingletonImageLoader.Factory {
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var okHttpClient: OkHttpClient
    @Inject lateinit var offerRinger: OfferRinger

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun newImageLoader(context: PlatformContext): ImageLoader = MabiImageLoader.create(this, okHttpClient)

    override fun onCreate() {
        super.onCreate()
        TrackingNotifications.createChannels(this)
        offerRinger.start()
    }
}

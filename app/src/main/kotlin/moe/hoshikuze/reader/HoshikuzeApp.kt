package moe.hoshikuze.reader
import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import moe.hoshikuze.reader.core.cache.ReaderFileCaches
import moe.hoshikuze.reader.data.prefs.AppPrefs
import moe.hoshikuze.reader.data.prefs.ReaderPrefs
import moe.hoshikuze.reader.di.appModule
import moe.hoshikuze.reader.ui.reader.ImageMemory
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
class HoshikuzeApp : Application(), SingletonImageLoader.Factory {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    override fun onCreate() {
        super.onCreate()
        val koin = startKoin {
            androidContext(this@HoshikuzeApp)
            modules(appModule)
        }.koin
        koin.get<ReaderPrefs>()
        koin.get<AppPrefs>()
        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    ImageMemory.foreground()
                }
                override fun onStop(owner: LifecycleOwner) {
                    ImageMemory.background()
                    appScope.launch(Dispatchers.IO) { maintain { ReaderFileCaches.trim(cacheDir) } }
                }
            }
        )
    }
    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        ImageMemory.trim(level)
    }
    private suspend fun maintain(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .memoryCache { ImageMemory.newCoverCache() }
            .components { add(OkHttpNetworkFetcherFactory(callFactory = {
                okhttp3.OkHttpClient.Builder().addInterceptor(moe.hoshikuze.reader.data.comic.JmImages).build()
            })) }
            .build()
}

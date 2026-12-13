package org.hatirlatici

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import org.hatirlatici.locale.AppLanguage
import org.hatirlatici.widget.WidgetKeepAlive
import org.hatirlatici.widget.refreshWidgets
import kotlinx.coroutines.launch

open class HatirlaticiApp : Application() {
    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        AppLanguage.applyLegacy(this)
        container = createContainer()
        container.notifier.createChannels()
        container.engine.onChange = { refreshWidgets(this) }
        WidgetKeepAlive.ensure(this)
        shownLocale = resources.configuration.locales[0]
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Android 12 and older reset the app's resources to the phone's language on rotation etc.
        AppLanguage.applyLegacy(this)
        onLanguageMaybeChanged()
    }

    private var shownLocale: java.util.Locale? = null

    /** Notification channel names and widgets follow a language change (app setting or the phone's). */
    fun onLanguageMaybeChanged() {
        val now = resources.configuration.locales[0]
        if (now == shownLocale) return
        val first = shownLocale == null
        shownLocale = now
        if (first || !::container.isInitialized) return
        runCatching { container.notifier.createChannels() }
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch { refreshWidgets(this@HatirlaticiApp) }
    }

    protected open fun createContainer() = AppContainer(this)
}

val Context.container: AppContainer get() = (applicationContext as HatirlaticiApp).container

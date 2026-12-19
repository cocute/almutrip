package es.almudevar.ntrip

import android.app.Application
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
    }
    companion object {
        lateinit var instance: App
    }
}

/** Recursos en el idioma elegido en la app (o el del móvil). Sirve también fuera de las pantallas. */
object L {
    private var cachedTags: String? = null
    private var cached: Resources? = null

    fun res(): Resources {
        val ctx = App.instance
        val tags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        if (tags.isEmpty()) return ctx.resources
        if (tags != cachedTags || cached == null) {
            val cfg = Configuration(ctx.resources.configuration)
            cfg.setLocales(LocaleList.forLanguageTags(tags))
            cached = ctx.createConfigurationContext(cfg).resources
            cachedTags = tags
        }
        return cached!!
    }
}

fun tr(@StringRes id: Int, vararg args: Any): String =
    if (args.isEmpty()) L.res().getString(id) else L.res().getString(id, *args)

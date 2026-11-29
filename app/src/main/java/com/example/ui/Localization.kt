package com.example.ui

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.example.data.model.AppLanguage
import java.util.Locale

fun Context.withAppLanguage(language: AppLanguage): Context {
    if (language == AppLanguage.SYSTEM) return this
    val locale = Locale.forLanguageTag(language.tag)
    val config = Configuration(resources.configuration)
    config.setLocale(locale)
    return createConfigurationContext(config)
}

val LocalAppResources = staticCompositionLocalOf<Resources?> { null }

@Composable
@ReadOnlyComposable
fun lStr(@StringRes id: Int, vararg args: Any): String {
    val res = LocalAppResources.current ?: LocalContext.current.resources
    return if (args.isEmpty()) res.getString(id) else res.getString(id, *args)
}

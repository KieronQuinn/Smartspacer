package com.kieronquinn.app.smartspacer.utils.extensions

import android.content.Context
import android.graphics.Typeface
import android.os.Build
import androidx.core.content.res.ResourcesCompat
import com.kieronquinn.app.smartspacer.R
import com.kieronquinn.app.smartspacer.repositories.ExpandedRepository
import org.koin.java.KoinJavaComponent.inject

private val googleSansText by lazy {
    val context by inject<Context>(Context::class.java)
    ResourcesCompat.getFont(context, R.font.google_sans_text)
}

private val googleSansTextMono by lazy {
    val context by inject<Context>(Context::class.java)
    ResourcesCompat.getFont(context, R.font.google_sans_mono)
}

private val shouldInjectGoogleSans: Boolean
    get() {
        val expandedRepository by inject<ExpandedRepository>(ExpandedRepository::class.java)
        return expandedRepository.widgetUseGoogleSans
    }

fun Typeface.convertToGoogleSans(): Typeface {
    if(!shouldInjectGoogleSans) return this
    return when(this) {
        Typeface.DEFAULT if(isBold) -> googleSansText?.copy(weight = 700, isItalic)
        Typeface.DEFAULT_BOLD -> googleSansText?.copy(weight = 700, italic = isItalic)
        Typeface.DEFAULT -> googleSansText?.copy(weight = weight, italic = isItalic)
        Typeface.MONOSPACE -> googleSansTextMono?.copy(weight = weight, italic = isItalic)
        else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // We can try to use the system font name here to decipher what was requested
            systemFontFamilyName?.getTypeface()
        } else null
    } ?: this
}

fun Typeface.copy(weight: Int = this.weight, italic: Boolean = this.isItalic): Typeface {
    return Typeface.create(this, weight, italic)
}

private fun String.getTypeface(): Typeface? {
    return when (this) {
        "sans-serif" -> googleSansText
        "sans-serif-thin" -> googleSansText?.copy(weight = 100)
        "sans-serif-light" -> googleSansText?.copy(weight = 300)
        "sans-serif-medium" -> googleSansText?.copy(weight = 500)
        "sans-serif-black" -> googleSansText?.copy(weight = 900)
        else -> null
    }
}

private fun supportsFont(name: String): Boolean {
    return Typeface.create(name, Typeface.NORMAL) != Typeface.DEFAULT
}

val supportsNativeGoogleSansFlex by lazy {
    supportsFont("variable-title-medium-emphasized") && supportsFont("variable-title-medium")
}
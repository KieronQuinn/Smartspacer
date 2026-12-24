package com.kieronquinn.app.smartspacer.sdk.client.utils

import android.content.Context
import android.content.pm.PackageManager
import android.content.res.TypedArray
import android.view.View
import androidx.annotation.AttrRes
import androidx.annotation.RestrictTo

@RestrictTo(RestrictTo.Scope.LIBRARY)
fun Context.getAttrColor(@AttrRes attr: Int): Int {
    val obtainStyledAttributes: TypedArray = obtainStyledAttributes(intArrayOf(attr))
    val color = obtainStyledAttributes.getColor(0, 0)
    obtainStyledAttributes.recycle()
    return color
}

@get:RestrictTo(RestrictTo.Scope.LIBRARY)
val Context.isDesktopFormFactor: Boolean
    get() = packageManager.hasSystemFeature(PackageManager.FEATURE_PC)

@get:RestrictTo(RestrictTo.Scope.LIBRARY)
val Context.isRtl: Boolean
    get() = resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
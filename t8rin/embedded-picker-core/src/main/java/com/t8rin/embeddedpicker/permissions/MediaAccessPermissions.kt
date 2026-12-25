package com.t8rin.embeddedpicker.permissions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

enum class MediaAccessLevel {
    FULL,
    PARTIAL,
    NONE;

    val isGranted: Boolean
        get() = this != NONE
}

object MediaAccessPermissions {

    fun accessLevel(context: Context): MediaAccessLevel {
        return when {
            isGranted(context, Manifest.permission.READ_MEDIA_IMAGES) -> MediaAccessLevel.FULL
            isGranted(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) -> MediaAccessLevel.PARTIAL
            else -> MediaAccessLevel.NONE
        }
    }

    fun permissionsForRequest(): Array<String> = arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
    )

    private fun isGranted(context: Context, permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED
    }
}

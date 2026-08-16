package com.blindlauncher

import android.content.Intent
import android.graphics.drawable.Drawable

/**
 * A single launchable app: its package, activity, display label and icon.
 *
 * [key] is the stable identifier used when persisting page layout. It is
 * packageName + "/" + activityName, which is unique for a launcher entry.
 */
data class AppEntry(
    val packageName: String,
    val activityName: String,
    val label: String,
    val icon: Drawable?
) {
    val key: String
        get() = "$packageName/$activityName"

    fun launchIntent(): Intent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
        setClassName(packageName, activityName)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
    }
}

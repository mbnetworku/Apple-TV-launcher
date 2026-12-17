package com.mb.tvlauncher

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri

/** Read-only bridge used by the AirPlay companion to follow the launcher's Light or Dark choice. */
class LauncherAppearanceProvider : ContentProvider() {
    /** Return the selected theme as one boolean column without exposing any other launcher data. */
    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        val dark = context?.let { appContext -> LauncherAppearance.isDark(appContext) } ?: false
        return MatrixCursor(arrayOf(LauncherAppearance.DARK_KEY)).apply {
            addRow(arrayOf(if (dark) 1 else 0))
        }
    }

    /** Identify the single theme row returned by this provider. */
    override fun getType(uri: Uri): String = "vnd.android.cursor.item/vnd.mb.launcher.appearance"

    /** This provider only publishes the current theme and never accepts inserted values. */
    override fun insert(uri: Uri, values: ContentValues?) = null

    /** This provider is read-only; deleting values has no effect. */
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0

    /** This provider is read-only; callers cannot change the selected theme through it. */
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0

    /** ContentProvider needs no startup work because the value is read straight from preferences. */
    override fun onCreate(): Boolean = true
}

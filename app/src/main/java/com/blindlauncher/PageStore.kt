package com.blindlauncher

import android.content.Context
import org.json.JSONArray

/**
 * Persists the home screen layout (ordered pages of app keys) and the set of
 * apps hidden from Home in SharedPreferences, as JSON.
 */
class PageStore(context: Context) {

    private val prefs = context.getSharedPreferences("launcher_state", Context.MODE_PRIVATE)

    /** False when the saved layout is from an older version and should be rebuilt. */
    fun hasCurrentLayout(): Boolean = prefs.getInt(KEY_VERSION, 0) == CURRENT_VERSION

    fun loadPages(): MutableList<MutableList<String>> {
        val raw = prefs.getString(KEY_PAGES, null) ?: return mutableListOf()
        return try {
            val root = JSONArray(raw)
            val result = mutableListOf<MutableList<String>>()
            for (i in 0 until root.length()) {
                val pageArray = root.getJSONArray(i)
                val page = mutableListOf<String>()
                for (j in 0 until pageArray.length()) {
                    page.add(pageArray.getString(j))
                }
                result.add(page)
            }
            result
        } catch (e: Exception) {
            mutableListOf()
        }
    }

    fun savePages(pages: List<List<String>>) {
        val root = JSONArray()
        for (page in pages) {
            val pageArray = JSONArray()
            for (key in page) pageArray.put(key)
            root.put(pageArray)
        }
        prefs.edit()
            .putString(KEY_PAGES, root.toString())
            .putInt(KEY_VERSION, CURRENT_VERSION)
            .apply()
    }

    fun loadHidden(): MutableSet<String> {
        val raw = prefs.getString(KEY_HIDDEN, null) ?: return mutableSetOf()
        return try {
            val root = JSONArray(raw)
            val result = mutableSetOf<String>()
            for (i in 0 until root.length()) result.add(root.getString(i))
            result
        } catch (e: Exception) {
            mutableSetOf()
        }
    }

    fun saveHidden(hidden: Set<String>) {
        val root = JSONArray()
        for (key in hidden) root.put(key)
        prefs.edit().putString(KEY_HIDDEN, root.toString()).apply()
    }

    fun loadDock(): MutableList<String> {
        val raw = prefs.getString(KEY_DOCK, null) ?: return mutableListOf()
        return try {
            val root = JSONArray(raw)
            val result = mutableListOf<String>()
            for (i in 0 until root.length()) result.add(root.getString(i))
            result
        } catch (e: Exception) {
            mutableListOf()
        }
    }

    fun saveDock(dock: List<String>) {
        val root = JSONArray()
        for (key in dock) root.put(key)
        prefs.edit().putString(KEY_DOCK, root.toString()).apply()
    }

    companion object {
        private const val KEY_PAGES = "pages"
        private const val KEY_HIDDEN = "hidden"
        private const val KEY_DOCK = "dock"
        private const val KEY_VERSION = "layout_version"
        private const val CURRENT_VERSION = 3
    }
}

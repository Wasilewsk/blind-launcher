package com.blindlauncher

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

/**
 * Single source of truth for the launcher's app data.
 *
 * Responsibilities:
 *  - Enumerate every launchable app via PackageManager.
 *  - Keep apps arranged into pages, each holding up to [PAGE_CAPACITY] apps.
 *  - Auto-index newly installed apps (append them to the last page that has room).
 *  - Track apps hidden from Home (available only in the App Library).
 *  - Persist layout and persist changes, then notify listeners on the main thread.
 */
class AppRepository private constructor(context: Context) {

    interface Listener {
        fun onDataChanged()
    }

    private val appContext = context.applicationContext
    private val packageManager = appContext.packageManager
    private val store = PageStore(appContext)
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArrayList<Listener>()
    private val lock = Any()

    @Volatile
    private var allApps: List<AppEntry> = emptyList()

    private var pages: MutableList<MutableList<String>> =
        if (store.hasCurrentLayout()) store.loadPages() else mutableListOf()
    private var hidden: MutableSet<String> =
        if (store.hasCurrentLayout()) store.loadHidden() else mutableSetOf()
    private var dock: MutableList<String> =
        if (store.hasCurrentLayout()) store.loadDock() else mutableListOf()

    val allAppsSnapshot: List<AppEntry>
        get() = allApps

    val totalAppCount: Int
        get() = allApps.size

    val pageCount: Int
        get() = synchronized(lock) { pages.size }

    fun addListener(listener: Listener) {
        listeners.add(listener)
    }

    fun removeListener(listener: Listener) {
        listeners.remove(listener)
    }

    /**
     * Re-query installed apps on a background thread. New apps are auto-indexed,
     * uninstalled apps are pruned, then listeners are notified on the main thread.
     */
    fun refresh() {
        executor.execute {
            val entries = queryLaunchableApps()
            synchronized(lock) {
                val installedKeys = HashSet<String>(entries.size)
                for (entry in entries) installedKeys.add(entry.key)

                pruneInstalled(installedKeys)

                // Auto-index: any installed app not on a page and not hidden.
                val known = HashSet<String>()
                for (page in pages) known.addAll(page)
                known.addAll(hidden)

                for (entry in entries) {
                    if (entry.key !in known) addToPagesLocked(entry.key)
                }

                allApps = entries
            }
            persist()
            notifyListeners()
        }
    }

    /** Apps for one page, in their stored order. */
    fun pageApps(pageIndex: Int): List<AppEntry> {
        val page = pagesSnapshot().getOrNull(pageIndex) ?: return emptyList()
        val byKey = allAppsSnapshot.associateBy { it.key }
        return page.mapNotNull { byKey[it] }
    }

    fun pagesSnapshot(): List<List<String>> = synchronized(lock) {
        pages.map { it.toList() }
    }

    fun hiddenSnapshot(): Set<String> = synchronized(lock) {
        hidden.toSet()
    }

    fun isHidden(key: String): Boolean = synchronized(lock) { key in hidden }

    /** Index of the page containing [key], or -1 if it is not on any page. */
    fun pageIndexOf(key: String): Int = synchronized(lock) {
        pages.indexOfFirst { it.contains(key) }
    }

    /** Move an app to [toPage] at [position]. If [fromPage] is invalid, the app is just added. */
    fun moveApp(key: String, fromPage: Int, toPage: Int, position: Int) {
        executor.execute {
            synchronized(lock) {
                if (fromPage in pages.indices) {
                    pages[fromPage].remove(key)
                }
                if (toPage !in pages.indices) {
                    pages.add(mutableListOf())
                }
                val target = pages[toPage]
                target.add(position.coerceIn(0, target.size), key)
            }
            persist()
            notifyListeners()
        }
    }

    /** Remove an app from Home; it stays available in the App Library. */
    fun removeFromHome(key: String) {
        executor.execute {
            synchronized(lock) {
                for (page in pages) page.remove(key)
                hidden.add(key)
            }
            persist()
            notifyListeners()
        }
    }

    /** Put an app back on Home (appended to the last page with room). */
    fun addToHome(key: String) {
        executor.execute {
            synchronized(lock) {
                hidden.remove(key)
                if (!isOnAnyPageLocked(key)) addToPagesLocked(key)
            }
            persist()
            notifyListeners()
        }
    }

    fun dockApps(): List<AppEntry> {
        val keys = synchronized(lock) { dock.toList() }
        val byKey = allAppsSnapshot.associateBy { it.key }
        return keys.mapNotNull { byKey[it] }
    }

    fun isPinned(key: String): Boolean = synchronized(lock) { key in dock }

    /** Adds [key] to the dock. Returns false when the dock is full. */
    fun pinToDock(key: String): Boolean {
        val added = synchronized(lock) {
            when {
                key in dock -> true
                dock.size < DOCK_CAPACITY -> {
                    dock.add(key)
                    true
                }
                else -> false
            }
        }
        if (added) {
            persist()
            notifyListeners()
        }
        return added
    }

    fun unpinFromDock(key: String) {
        synchronized(lock) { dock.remove(key) }
        persist()
        notifyListeners()
    }

    /** Rebuild pages from scratch, with essential apps first and nothing hidden. */
    fun resetLayout() {
        executor.execute {
            synchronized(lock) {
                pages.clear()
                hidden.clear()
                for (entry in allApps) addToPagesLocked(entry.key)
            }
            persist()
            notifyListeners()
        }
    }

    // ----- internals (lock must be held) -----

    private fun addToPagesLocked(key: String) {
        var target = pages.lastOrNull { it.size < PAGE_CAPACITY }
        if (target == null) {
            target = mutableListOf()
            pages.add(target)
        }
        target.add(key)
    }

    private fun isOnAnyPageLocked(key: String): Boolean =
        pages.any { it.contains(key) }

    private fun pruneInstalled(installedKeys: Set<String>) {
        for (page in pages) page.retainAll(installedKeys)
        hidden.retainAll(installedKeys)
        dock.retainAll(installedKeys)
    }

    private fun queryLaunchableApps(): List<AppEntry> {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolves = try {
            packageManager.queryIntentActivities(intent, 0)
        } catch (e: Exception) {
            emptyList()
        }
        return resolves.mapNotNull { resolve ->
            val info = resolve.activityInfo ?: return@mapNotNull null
            val name = resolve.loadLabel(packageManager)?.toString()?.trim()
                ?: info.name
                ?: info.packageName
            val icon = try {
                resolve.loadIcon(packageManager)
            } catch (e: Exception) {
                null
            }
            AppEntry(info.packageName, info.name, name, icon)
        }.sortedWith(
            compareBy<AppEntry>(
                { essentialRank(it) },
                { installTimeMillis(it.packageName) }
            )
        )
    }

    /** Essential apps (phone, camera, clock, …) sort first so they land on page 1. */
    private fun essentialRank(entry: AppEntry): Int {
        val hay = (entry.packageName + " " + entry.label).lowercase()
        for (i in ESSENTIAL_KEYWORDS.indices) {
            if (ESSENTIAL_KEYWORDS[i] in hay) return i
        }
        return ESSENTIAL_KEYWORDS.size
    }

    /** Oldest apps first, so the layout is stable and new apps append at the end. */
    private fun installTimeMillis(packageName: String): Long =
        try {
            packageManager.getPackageInfo(packageName, 0).firstInstallTime
        } catch (e: Exception) {
            Long.MAX_VALUE
        }

    private fun persist() {
        val pagesCopy: List<List<String>>
        val hiddenCopy: Set<String>
        val dockCopy: List<String>
        synchronized(lock) {
            pagesCopy = pages.map { it.toList() }
            hiddenCopy = hidden.toSet()
            dockCopy = dock.toList()
        }
        store.savePages(pagesCopy)
        store.saveHidden(hiddenCopy)
        store.saveDock(dockCopy)
    }

    private fun notifyListeners() {
        mainHandler.post {
            for (listener in listeners) listener.onDataChanged()
        }
    }

    companion object {
        const val PAGE_CAPACITY = 12
        const val DOCK_CAPACITY = 6

        // Priority order for page 1: essential system apps first, like iOS.
        private val ESSENTIAL_KEYWORDS = listOf(
            "dialer", "phone",
            "messaging", "mms",
            "camera",
            "photos", "gallery",
            "deskclock", "clock",
            "settings",
            "contacts",
            "gmail", "email", "mail",
            "calendar",
            "chrome", "browser",
            "maps",
            "calculator",
            "music",
            "play store", "vending",
            "files", "documents",
            "weather",
            "youtube"
        )

        @Volatile
        private var instance: AppRepository? = null

        fun get(context: Context): AppRepository =
            instance ?: synchronized(this) {
                instance ?: AppRepository(context).also { instance = it }
            }
    }
}

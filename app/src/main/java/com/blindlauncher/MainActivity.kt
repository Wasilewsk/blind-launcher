package com.blindlauncher

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast

/**
 * The launcher home screen.
 *
 * Shows the current page of apps as a text-only list, in install order with
 * essential apps (phone, camera, clock, …) on page 1. A dock at the bottom
 * holds pinned apps, always visible. Pages are flipped with the Previous/Next
 * buttons or the page switcher, and every change is spoken ("Page 2 of 5").
 */
class MainActivity : Activity(), AppRepository.Listener {

    private lateinit var repository: AppRepository
    private lateinit var pageList: ListView
    private lateinit var pagerStrip: PagerStripView
    private lateinit var editButton: Button
    private lateinit var editHint: TextView
    private lateinit var previousButton: Button
    private lateinit var nextButton: Button
    private lateinit var dock: LinearLayout
    private lateinit var dockLabel: TextView

    private var currentPage = 0
    private var editing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        repository = AppRepository.get(this)

        pageList = findViewById(R.id.page_list)
        pagerStrip = findViewById(R.id.pager_strip)
        editButton = findViewById(R.id.edit_button)
        editHint = findViewById(R.id.edit_hint)
        previousButton = findViewById(R.id.previous_page_button)
        nextButton = findViewById(R.id.next_page_button)
        dock = findViewById(R.id.dock)
        dockLabel = findViewById(R.id.dock_label)

        pagerStrip.onNextPage = { goToPage(currentPage + 1) }
        pagerStrip.onPreviousPage = { goToPage(currentPage - 1) }

        previousButton.setOnClickListener { goToPage(currentPage - 1) }
        nextButton.setOnClickListener { goToPage(currentPage + 1) }

        editButton.setOnClickListener { setEditing(!editing) }

        findViewById<Button>(R.id.app_library_button).setOnClickListener {
            startActivity(Intent(this, AppLibraryActivity::class.java))
        }

        renderPage()
    }

    override fun onResume() {
        super.onResume()
        repository.addListener(this)
        repository.refresh()
    }

    override fun onPause() {
        super.onPause()
        repository.removeListener(this)
    }

    override fun onDataChanged() {
        renderPage()
    }

    private fun setEditing(value: Boolean) {
        editing = value
        editButton.text = getString(if (editing) R.string.done else R.string.edit_mode)
        editHint.visibility = if (editing) View.VISIBLE else View.GONE
        if (editing) {
            editHint.announceForAccessibility(getString(R.string.edit_mode_hint))
        }
        renderPage()
    }

    private fun renderPage() {
        val pageCount = repository.pageCount

        if (pageCount == 0) {
            currentPage = 0
            pageList.adapter = PageAdapter(this, emptyList(), editing, { }, { })
            pagerStrip.setPage(0, 0)
            pagerStrip.visibility = View.INVISIBLE
            previousButton.isEnabled = false
            nextButton.isEnabled = false
            renderDock()
            return
        }

        currentPage = currentPage.coerceIn(0, pageCount - 1)
        pagerStrip.visibility = View.VISIBLE
        pagerStrip.setPage(currentPage, pageCount)
        previousButton.isEnabled = currentPage > 0
        nextButton.isEnabled = currentPage < pageCount - 1

        val apps = repository.pageApps(currentPage)
        pageList.adapter = PageAdapter(
            context = this,
            apps = apps,
            editing = editing,
            onClick = { app ->
                if (editing) showAppActions(app) else launchApp(app)
            },
            onLongClick = { app ->
                if (!editing) setEditing(true)
                showAppActions(app)
            }
        )

        renderDock()
    }

    private fun renderDock() {
        dock.removeAllViews()
        val apps = repository.dockApps()
        val hasDock = apps.isNotEmpty()
        dock.visibility = if (hasDock) View.VISIBLE else View.GONE
        dockLabel.visibility = if (hasDock) View.VISIBLE else View.GONE
        if (!hasDock) return

        val inflater = LayoutInflater.from(this)
        for (app in apps) {
            val item = inflater.inflate(R.layout.item_dock, dock, false) as Button
            item.text = app.label
            item.contentDescription = app.label
            item.setOnClickListener { launchApp(app) }
            item.setOnLongClickListener { showAppActions(app); true }
            dock.addView(item)
        }
    }

    private fun goToPage(index: Int) {
        val pageCount = repository.pageCount
        if (pageCount == 0) return
        val target = index.coerceIn(0, pageCount - 1)
        if (target != currentPage) {
            currentPage = target
            renderPage()
        }
        announcePage(currentPage, pageCount)
    }

    private fun announcePage(page: Int, count: Int) {
        pagerStrip.announceForAccessibility(
            getString(R.string.page_announcement, page + 1, count)
        )
    }

    private fun launchApp(app: AppEntry) {
        try {
            startActivity(app.launchIntent())
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, getString(R.string.app_unavailable, app.label), Toast.LENGTH_SHORT).show()
        }
    }

    private fun showAppActions(app: AppEntry) {
        val labels = mutableListOf<String>()
        val actions = mutableListOf<() -> Unit>()

        labels.add(getString(R.string.action_open))
        actions.add { launchApp(app) }

        if (repository.isPinned(app.key)) {
            labels.add(getString(R.string.action_unpin))
            actions.add { repository.unpinFromDock(app.key) }
        } else {
            labels.add(getString(R.string.action_pin))
            actions.add {
                if (!repository.pinToDock(app.key)) {
                    Toast.makeText(this, getString(R.string.dock_full), Toast.LENGTH_SHORT).show()
                }
            }
        }

        labels.add(getString(R.string.action_move))
        actions.add { showMoveDialog(app) }

        labels.add(getString(R.string.action_remove))
        actions.add {
            repository.removeFromHome(app.key)
            Toast.makeText(this, getString(R.string.removed_from_home), Toast.LENGTH_SHORT).show()
        }

        labels.add(getString(R.string.action_info))
        actions.add { openAppInfo(app.packageName) }

        labels.add(getString(R.string.action_uninstall))
        actions.add { openUninstall(app.packageName) }

        AlertDialog.Builder(this)
            .setTitle(app.label)
            .setItems(labels.toTypedArray()) { _, which -> actions[which].invoke() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showMoveDialog(app: AppEntry) {
        val pageCount = repository.pageCount
        val fromPage = repository.pageIndexOf(app.key)

        val labels = mutableListOf<String>()
        for (i in 0 until pageCount) {
            labels.add(getString(R.string.page_of, i + 1, pageCount))
        }
        labels.add(getString(R.string.new_page))

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.move_to_page_title, app.label))
            .setItems(labels.toTypedArray()) { _, which ->
                repository.moveApp(app.key, fromPage, which, 0)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun openAppInfo(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
        }
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            // Ignore: system settings are always present on real devices.
        }
    }

    private fun openUninstall(packageName: String) {
        val intent = Intent(Intent.ACTION_UNINSTALL_PACKAGE).apply {
            data = Uri.parse("package:$packageName")
        }
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, getString(R.string.app_unavailable, packageName), Toast.LENGTH_SHORT).show()
        }
    }
}

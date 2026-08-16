package com.blindlauncher

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.ListView
import android.widget.Toast

/**
 * The App Library: an alphabetical list of every installed app.
 *
 * Tapping launches an app. Long-pressing offers actions: open, add/remove
 * from Home (depending on its current state), app info, and uninstall.
 */
class AppLibraryActivity : Activity(), AppRepository.Listener {

    private lateinit var repository: AppRepository
    private lateinit var list: ListView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_app_library)

        repository = AppRepository.get(this)
        list = findViewById(R.id.library_list)

        findViewById<View>(R.id.back_button).setOnClickListener { finish() }

        reload()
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
        reload()
    }

    private fun reload() {
        list.adapter = LibraryAdapter(
            context = this,
            apps = repository.allAppsSnapshot,
            hiddenKeys = repository.hiddenSnapshot(),
            onClick = { launch(it) },
            onLongClick = { showActions(it) }
        )
    }

    private fun launch(app: AppEntry) {
        try {
            startActivity(app.launchIntent())
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, getString(R.string.app_unavailable, app.label), Toast.LENGTH_SHORT).show()
        }
    }

    private fun showActions(app: AppEntry) {
        val labels = mutableListOf<String>()
        val actions = mutableListOf<() -> Unit>()

        labels.add(getString(R.string.action_open))
        actions.add { launch(app) }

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

        if (repository.isHidden(app.key)) {
            labels.add(getString(R.string.action_add))
            actions.add {
                repository.addToHome(app.key)
                Toast.makeText(this, getString(R.string.added_to_home), Toast.LENGTH_SHORT).show()
            }
        } else {
            labels.add(getString(R.string.action_remove))
            actions.add {
                repository.removeFromHome(app.key)
                Toast.makeText(this, getString(R.string.removed_from_home), Toast.LENGTH_SHORT).show()
            }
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

    private fun openAppInfo(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
        }
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            // Ignore.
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

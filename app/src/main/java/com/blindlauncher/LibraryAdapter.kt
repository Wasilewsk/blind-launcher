package com.blindlauncher

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.TextView

/** Adapter for the App Library: every installed app in alphabetical order. */
class LibraryAdapter(
    private val context: Context,
    private val apps: List<AppEntry>,
    private val hiddenKeys: Set<String>,
    private val onClick: (AppEntry) -> Unit,
    private val onLongClick: (AppEntry) -> Unit
) : BaseAdapter() {

    override fun getCount(): Int = apps.size

    override fun getItem(position: Int): AppEntry = apps[position]

    override fun getItemId(position: Int): Long = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView
            ?: LayoutInflater.from(context).inflate(R.layout.item_library_app, parent, false)
        val app = apps[position]

        view.findViewById<ImageView>(R.id.icon).setImageDrawable(app.icon)
        view.findViewById<TextView>(R.id.label).text = app.label

        val hidden = app.key in hiddenKeys
        view.contentDescription = if (hidden) {
            "${app.label}, ${context.getString(R.string.hidden_suffix)}"
        } else {
            app.label
        }
        view.isClickable = true
        view.isLongClickable = true
        view.setOnClickListener { onClick(app) }
        view.setOnLongClickListener { onLongClick(app); true }

        return view
    }
}

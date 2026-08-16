package com.blindlauncher

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.TextView

/** Text-only adapter for a single page of the Home screen. */
class PageAdapter(
    private val context: Context,
    private val apps: List<AppEntry>,
    private val editing: Boolean,
    private val onClick: (AppEntry) -> Unit,
    private val onLongClick: (AppEntry) -> Unit
) : BaseAdapter() {

    override fun getCount(): Int = apps.size

    override fun getItem(position: Int): AppEntry = apps[position]

    override fun getItemId(position: Int): Long = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView
            ?: LayoutInflater.from(context).inflate(R.layout.item_page_app, parent, false)
        val app = apps[position]

        view.findViewById<TextView>(R.id.label).text = app.label
        view.contentDescription = if (editing) {
            context.getString(R.string.app_edit_content, app.label)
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

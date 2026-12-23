package com.suku616miao.meow.miaowuwu.update

import android.content.Context
import android.view.LayoutInflater
import android.widget.TextView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.suku616miao.meow.miaowuwu.R
import com.suku616miao.meow.miaowuwu.ui.UiPreferences
import io.noties.markwon.Markwon

object UpdateDialog {
    @JvmStatic
    fun show(context: Context, tag: String, title: String, createdAt: String, commit: String,
             body: String, onDownload: Runnable) {
        val builder = MaterialAlertDialogBuilder(context)
        val content = LayoutInflater.from(builder.context).inflate(R.layout.update, null)
        content.findViewById<TextView>(R.id.update_time).text = createdAt
        content.findViewById<TextView>(R.id.update_commit).text = commit
        Markwon.create(builder.context).setMarkdown(content.findViewById(R.id.update_content), body)
        UiPreferences.applyViewColors(content)
        builder.setTitle(title).setView(content).setCancelable(false)
            .setNeutralButton(R.string.update_ignore_version) { _, _ -> UpdatePreferences.ignoreVersion(context, tag) }
            .setNegativeButton(R.string.update_ignore, null)
            .setPositiveButton(R.string.update_download) { _, _ -> onDownload.run() }
            .show()
    }
}

package com.smokelog.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build

/**
 * Feedback goes to the project's GitHub issues, using the same templates as the website,
 * with the app version and phone filled in. The person reviews and posts it in the browser.
 */
object Feedback {
    private const val NEW_ISSUE = "https://github.com/handzelrm/smokelog/issues/new"

    enum class Kind(val label: String, val ghLabel: String, val body: String) {
        BUG(
            "Report a problem", "bug",
            "**What happened?**\n\n\n**What did you expect?**\n\n\n**Steps to reproduce**\n1.\n2.\n",
        ),
        FEATURE(
            "Suggest a feature", "enhancement",
            "**What would you like SmokeLog to do?**\n\n\n**Why? What cook or situation would it help with?**\n\n\n" +
                "**Anything else (screenshots, examples, other apps that do it well)?**\n",
        ),
    }

    fun url(context: Context, kind: Kind): Uri {
        val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
        val body = kind.body + "\n---\nSmokeLog $version · Android ${Build.VERSION.RELEASE} · ${Build.MANUFACTURER} ${Build.MODEL}"
        return Uri.parse(NEW_ISSUE).buildUpon()
            .appendQueryParameter("labels", kind.ghLabel)
            .appendQueryParameter("body", body)
            .build()
    }

    fun open(context: Context, kind: Kind) = context.startActivity(Intent(Intent.ACTION_VIEW, url(context, kind)))
}

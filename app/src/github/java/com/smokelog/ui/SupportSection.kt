package com.smokelog.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

const val DONATE_URL = "https://buymeacoffee.com/handzelo"

/** GitHub build: a link to Buy Me a Coffee, where people pick any amount. */
@Composable
fun SupportSection() {
    val context = LocalContext.current
    Section("Support SmokeLog") {
        Text(
            "SmokeLog is free, with no ads. If it helped your cook, you can buy me a coffee.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(DONATE_URL))) }) {
            Text("☕ Buy me a coffee")
        }
    }
}

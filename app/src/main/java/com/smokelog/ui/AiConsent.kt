package com.smokelog.ui

import android.content.Context
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * Asks once before SmokeLog sends anything to Anthropic (or hands it to the Claude app).
 * App stores require explicit permission before personal data goes to a third-party AI.
 */
object AiConsent {
    private const val PREFS = "smokelog_prefs"
    private const val KEY = "ai_consent"

    fun granted(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false)

    fun set(context: Context, value: Boolean) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply()

    const val TITLE = "Share cook data with Claude?"
    const val MESSAGE =
        "The AI pitmaster sends what it needs to answer to Anthropic, the company that makes Claude: " +
            "the cook's details (meat, weight, times, temperatures and temperature readings), your notes, " +
            "details and notes from your similar past cooks, and your question. Photos and your Traeger login " +
            "are never sent.\n\n" +
            "With the API key option SmokeLog sends it directly; with the Claude app option SmokeLog opens " +
            "Claude with that text. Anthropic handles it under its own privacy policy.\n\n" +
            "You can withdraw this in Settings. Nothing is sent unless you tap an AI button."
}

/**
 * Returns a function that runs an AI action, first asking for consent if it hasn't been
 * given. Call it from a composable that shows the dialog while the request is pending.
 */
@Composable
fun rememberAiConsent(): (() -> Unit) -> Unit {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    pending?.let { action ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(AiConsent.TITLE) },
            text = { Text(AiConsent.MESSAGE) },
            confirmButton = {
                TextButton(onClick = { AiConsent.set(context, true); pending = null; action() }) { Text("Allow") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Don't allow") } },
        )
    }
    return { action -> if (AiConsent.granted(context)) action() else pending = action }
}

package com.smokelog.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smokelog.ai.ClaudeApp
import com.smokelog.data.Settings

const val PRIVACY_URL = "https://github.com/handzelrm/smokelog/blob/main/docs/PRIVACY.md"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, vm: SettingsViewModel = viewModel()) {
    val saved by vm.state.collectAsState()
    val test by vm.test.collectAsState()
    var s by remember { mutableStateOf(saved) }
    val note = MaterialTheme.typography.bodySmall
    val noteColor = MaterialTheme.colorScheme.onSurfaceVariant
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = { TextButton(onClick = { vm.save(s); onBack() }) { Text("Save") } },
            )
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Section("Traeger account") {
                Text(
                    "Uses your Traeger app (WiFIRE) login to read pit and probe temperatures. Traeger has no official " +
                        "public API, so this uses the same cloud service as the Traeger app and could stop working if Traeger changes it.",
                    style = note, color = noteColor,
                )
                TextRow("Email", s.traegerEmail, { s = s.copy(traegerEmail = it) })
                SecretRow("Password", s.traegerPassword) { s = s.copy(traegerPassword = it) }
                IntRow("Save a reading every", s.readingIntervalSec, { s = s.copy(readingIntervalSec = it ?: 60) }, suffix = "sec")
                OutlinedButton(onClick = { vm.testTraeger(s) }, enabled = s.hasTraeger) { Text("Test connection") }
                test?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }

            Section("AI assistant") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = s.usesClaudeApp, onClick = { s = s.copy(aiProvider = Settings.PROVIDER_CLAUDE_APP) },
                        label = { Text("Claude app on this phone") })
                    FilterChip(selected = !s.usesClaudeApp, onClick = { s = s.copy(aiProvider = Settings.PROVIDER_API) },
                        label = { Text("API key") })
                }
                if (s.usesClaudeApp) {
                    val installed = remember { ClaudeApp.isInstalled(context) }
                    Text(
                        "Uses the Claude app and your Claude subscription, no API key needed. SmokeLog opens Claude with " +
                            "your notes or cook data; you copy Claude's reply and paste it back into SmokeLog.",
                        style = note, color = noteColor,
                    )
                    Text(
                        if (installed) "✓ Claude app found" else "Claude app not found. Install it from the Play Store.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (installed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                } else {
                    Text(
                        "Fully automatic, using an API key from console.anthropic.com (billed separately from a Claude " +
                            "subscription). Your notes and cook data are sent to Anthropic only when you tap an AI button.",
                        style = note, color = noteColor,
                    )
                    SecretRow("Anthropic API key", s.anthropicKey) { s = s.copy(anthropicKey = it) }
                    TextRow("Model", s.aiModel, { s = s.copy(aiModel = it) })
                }
            }

            Text("Credentials are stored encrypted on this device.", style = note, color = noteColor)

            Section("Feedback") {
                Text(
                    "Found a bug or have an idea? Send it to the developer. It opens a form on GitHub (free account needed) " +
                        "with your app version and phone model filled in, which you can edit before posting. " +
                        "Posts there are public.",
                    style = note, color = noteColor,
                )
                Feedback.Kind.entries.forEach { k -> OutlinedButton(onClick = { Feedback.open(context, k) }) { Text(k.label) } }
            }

            SupportSection()

            Section("Privacy") {
                var consent by remember { mutableStateOf(AiConsent.granted(context)) }
                Text(
                    "Your cooks, photos and readings stay on this phone. SmokeLog has no servers and no accounts, " +
                        "and doesn't use analytics or ads.",
                    style = note, color = noteColor,
                )
                if (consent) {
                    Text("You've allowed the AI pitmaster to share cook data with Anthropic.", style = note, color = noteColor)
                    OutlinedButton(onClick = { AiConsent.set(context, false); consent = false }) { Text("Withdraw AI permission") }
                }
                TextButton(onClick = {
                    context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(PRIVACY_URL)))
                }) { Text("Privacy policy") }
                Text(
                    "SmokeLog is an independent app, not made by or affiliated with Traeger or Anthropic. " +
                        "Traeger and WiFIRE are trademarks of Traeger Pellet Grills, LLC.",
                    style = note, color = noteColor,
                )
            }
        }
    }
}

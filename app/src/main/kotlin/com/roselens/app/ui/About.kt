package com.roselens.app.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.roselens.app.BuildConfig

/** What happens to the camera image. Also shown before the camera permission is requested. */
val CAMERA_DISCLOSURE = if (BuildConfig.AI_API_KEY.isBlank()) {
    "RoséLens uses the camera to show and adjust the live view, name colors you tap, and take " +
        "photos and videos. Images are processed on your phone and are not sent to us or anyone else."
} else {
    "Development build: when you tap to name something, a crop of the camera image is sent to " +
        "the AI service set up in this build."
}

private const val DISCLAIMER =
    "RoséLens is an educational and accessibility tool. Its simulations and corrections are " +
        "approximations. It is not a medical device and does not diagnose, treat, cure, or prevent " +
        "any medical condition. Consult a healthcare professional for medical advice, diagnosis, or treatment."

/** The full policy, copied at build time from docs/play-store/roselens-privacy.html. */
private fun Context.privacyPolicy(): AnnotatedString {
    val html = assets.open("privacy.html").bufferedReader().use { it.readText() }
    // Only the body: the page's title and CSS would otherwise show up as text.
    val body = html.substringAfter("<body>").substringBefore("</body>")
        // fromHtml puts blocks on consecutive lines; leave a blank one after each.
        .replace("</p>", "</p><br>")
        .replace("</ul>", "</ul><br>")
    val link = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))
    return AnnotatedString.fromHtml(body, linkStyles = link)
}

/** Text button that opens the privacy and disclaimer dialog. Works offline. */
@Composable
fun AboutButton() {
    var open by rememberSaveable { mutableStateOf(false) }
    var showPolicy by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val colors = ButtonDefaults.textButtonColors(contentColor = Plum)

    TextButton(onClick = { showPolicy = false; open = true }, colors = colors) { Text("About & privacy") }
    if (!open) return

    if (showPolicy) {
        val policy = remember { context.privacyPolicy() }
        AlertDialog(
            onDismissRequest = { showPolicy = false },
            text = {
                Text(
                    text = policy,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(onClick = { showPolicy = false }, colors = colors) { Text("Back") }
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("RoséLens ${BuildConfig.VERSION_NAME}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(CAMERA_DISCLOSURE, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Photos and videos are saved to your phone's gallery. Your settings, including the " +
                        "vision conditions you pick, are stored only in the app.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(DISCLAIMER, style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = { TextButton(onClick = { open = false }, colors = colors) { Text("Close") } },
        dismissButton = {
            TextButton(onClick = { showPolicy = true }, colors = colors) { Text("Privacy policy") }
        },
    )
}

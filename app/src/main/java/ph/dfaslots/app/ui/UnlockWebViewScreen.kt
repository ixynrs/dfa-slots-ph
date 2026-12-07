package ph.dfaslots.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import ph.dfaslots.app.data.engine.WebState
import ph.dfaslots.app.data.engine.WebViewEngine
import ph.dfaslots.app.ui.components.EmptyState

/**
 * Shows the hidden engine WebView so the user can complete a Cloudflare
 * challenge once. Detects completion automatically and pops back.
 */
@Composable
fun UnlockWebViewScreen(
    engine: WebViewEngine,
    onDone: () -> Unit
) {
    val state by engine.state.collectAsStateWithLifecycle()

    // Done as soon as the engine says the page is usable again.
    LaunchedEffect(state) {
        if (state is WebState.Ready) {
            delay(500)
            onDone()
        }
    }

    // While a challenge is showing, watch for the real page title to appear
    // (Cloudflare managed challenges often resolve without interaction once rendered).
    LaunchedEffect(Unit) {
        while (true) {
            delay(700)
            val s = engine.state.value
            if (s is WebState.Ready || s is WebState.Idle) break
            if (s is WebState.Challenge || s is WebState.Loading) {
                val title = engine.pollTitle()
                if (title.isNotBlank() &&
                    !title.contains("just a moment", true) &&
                    !title.contains("attention", true)
                ) {
                    engine.markReady()
                    break
                }
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text("Verify connection", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(4.dp))
        Text(
            "Complete the security check below once - the app continues automatically.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        val wv = engine.sharedWebView
        if (wv != null) {
            AndroidView(
                factory = { wv },
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
        } else {
            EmptyState(
                icon = Icons.Rounded.WarningAmber,
                title = "Engine not started yet",
                body = "Go back, run 'Test connection' or a check first, then reopen this screen."
            )
        }
    }
}

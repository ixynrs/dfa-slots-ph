package ph.dfaslots.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ph.dfaslots.app.ui.AppRoot
import ph.dfaslots.app.ui.theme.DfaSlotsTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as DfaSlotsApp).container
        handleDeepLink(intent)
        setContent {
            DfaSlotsTheme {
                AppRoot(container)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "dfaslots" && data.host == "office") {
            (application as DfaSlotsApp).container.deepLinkOfficeId.value =
                data.lastPathSegment
        }
    }
}

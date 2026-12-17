package dev.scoutcode.android

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.scoutcode.android.auth.SignIn
import dev.scoutcode.android.ui.App
import dev.scoutcode.android.ui.ScoutTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // The app is always dark, so the status and navigation bar icons are always light.
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        val state = AppState.get(this)
        signedIn(intent)
        setContent {
            ScoutTheme {
                App(state, onSignIn = { state.startSignIn(this) })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        signedIn(intent)
    }

    /** The browser opens the app again at dev.scoutcode.android:/oauth when the sign-in is answered. */
    private fun signedIn(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme != SignIn.SCHEME) return
        AppState.get(this).finishSignIn(uri)
    }
}

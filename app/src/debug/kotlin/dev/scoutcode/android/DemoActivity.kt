package dev.scoutcode.android

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.scoutcode.android.api.Model
import dev.scoutcode.android.ui.App
import dev.scoutcode.android.ui.ScoutTheme

/**
 * The real screens with made-up content, for the README's pictures: `am start -n dev.scoutcode.android/.DemoActivity
 * --es screen sign-in|empty|chat|working`. Only in debug builds, and it never signs in or sends anything.
 */
class DemoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // The app is always dark, so the status and navigation bar icons are always light.
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        val models = listOf(Model("deepseek-v4.1-flash", "DeepSeek v4.1 Flash", true))
        val question = ChatLine(true, "Why does my Python script say list index out of range?")
        val answer = ChatLine(
            false,
            "That error means the code asked for a position the list doesn't have. A list with 3 items has positions 0, 1 and 2, so items[3] fails.\n\n" +
                "The usual causes are a loop that runs one step too far, like range(len(items) + 1), or reading items[0] from a list that turned out to be empty.\n\n" +
                "Print len(items) and the index right before the line that fails, and you'll see which one it is. If you paste the loop here, I can point at the exact line.",
        )
        val state = when (intent.getStringExtra("screen")) {
            "empty" -> AppState.demo(this, models, emptyList(), running = false)
            "chat" -> AppState.demo(this, models, listOf(question, answer), running = false)
            "working" -> AppState.demo(this, models, listOf(question, ChatLine(false, answer.text.substringBefore("\n\n"))), running = true)
            else -> AppState.get(this)
        }
        setContent {
            ScoutTheme {
                App(state, onSignIn = {})
            }
        }
    }
}

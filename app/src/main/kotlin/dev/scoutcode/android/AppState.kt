package dev.scoutcode.android

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.scoutcode.android.api.ApiException
import dev.scoutcode.android.api.ApiMessage
import dev.scoutcode.android.api.Model
import dev.scoutcode.android.api.ScoutApi
import dev.scoutcode.android.auth.Account
import dev.scoutcode.android.auth.SignIn
import dev.scoutcode.android.auth.TokenStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

data class ChatLine(val fromUser: Boolean, val text: String)

/**
 * Everything the screens draw from. One for the whole app, so a chat keeps streaming while the screen turns or the
 * app is in the background. All of it is read and written on the main thread.
 */
class AppState private constructor(private val context: Context) {
    private val scope = MainScope()
    private val tokens = TokenStore(context)
    private val settings = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var account by mutableStateOf(tokens.load())
        private set
    var signingIn by mutableStateOf(false)
        private set
    var signInError by mutableStateOf<String?>(null)
        private set

    var models by mutableStateOf<List<Model>>(emptyList())
        private set
    var modelsLoading by mutableStateOf(false)
        private set
    var model by mutableStateOf<Model?>(null)
        private set

    val lines = mutableStateListOf<ChatLine>()
    var running by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var turn: Job? = null

    init {
        if (account != null) loadModels()
    }

    fun startSignIn(activity: Context) {
        signInError = null
        signingIn = true
        SignIn.start(activity)
    }

    /** The browser came back to the app with the sign-in's answer. */
    fun finishSignIn(uri: Uri) {
        val code = when (val r = SignIn.answer(context, uri)) {
            SignIn.Result.Stale -> return
            SignIn.Result.Cancelled -> return failSignIn(context.getString(R.string.sign_in_cancelled))
            SignIn.Result.Mismatch -> return failSignIn(context.getString(R.string.sign_in_mismatch))
            is SignIn.Result.Code -> r
        }
        signingIn = true
        scope.launch {
            try {
                val signedIn = SignIn.exchange(code)
                tokens.save(signedIn)
                account = signedIn
                signingIn = false
                loadModels()
            } catch (e: ApiException) {
                failSignIn(e.message.orEmpty())
            }
        }
    }

    private fun failSignIn(why: String) {
        signingIn = false
        signInError = why
    }

    fun signOut(why: String? = null) {
        stop()
        tokens.clear()
        account = null
        models = emptyList()
        model = null
        lines.clear()
        error = null
        signingIn = false
        signInError = why
    }

    /** A 401 means the sign-in was revoked on the account page, so the app goes back to the sign-in screen. */
    private fun refused(e: ApiException): Boolean {
        if (e.status != 401) return false
        signOut(context.getString(R.string.signed_out_refused))
        return true
    }

    fun loadModels() {
        val token = account?.token ?: return
        if (modelsLoading) return
        modelsLoading = true
        scope.launch {
            try {
                val list = ScoutApi.models(token)
                models = list
                val saved = settings.getString("model", null)
                model = list.find { it.id == saved } ?: list.find { it.free } ?: list.firstOrNull()
            } catch (e: ApiException) {
                if (!refused(e) && models.isEmpty()) error = e.message
            } finally {
                modelsLoading = false
            }
        }
    }

    fun choose(m: Model) {
        model = m
        settings.edit().putString("model", m.id).apply()
    }

    fun newChat() {
        stop()
        lines.clear()
        error = null
    }

    fun send(text: String) {
        val account = account ?: return
        val model = model ?: return
        val prompt = text.trim()
        if (prompt.isEmpty() || running) return
        error = null
        lines += ChatLine(true, prompt)
        val history = lines.map { ApiMessage(if (it.fromUser) "user" else "assistant", it.text) }
        lines += ChatLine(false, "")
        val at = lines.lastIndex
        running = true
        turn = scope.launch {
            try {
                ScoutApi.chat(account.token, model.id, history).collect { piece ->
                    lines[at] = lines[at].copy(text = lines[at].text + piece)
                }
            } catch (e: ApiException) {
                if (!refused(e)) error = e.message
            } finally {
                // An answer that never started leaves no empty bubble behind.
                if (lines.getOrNull(at)?.let { !it.fromUser && it.text.isEmpty() } == true) lines.removeAt(at)
                running = false
            }
        }
    }

    fun stop() {
        turn?.cancel()
        turn = null
    }

    companion object {
        @Volatile
        private var instance: AppState? = null

        fun get(context: Context): AppState =
            instance ?: synchronized(this) { instance ?: AppState(context.applicationContext).also { instance = it } }

        /** A made-up signed-in state for screenshots (the debug build's DemoActivity). It never talks to the network. */
        internal fun demo(context: Context, models: List<Model>, lines: List<ChatLine>, running: Boolean): AppState =
            AppState(context.applicationContext).apply {
                account = Account("", "scout")
                this.models = models
                model = models.firstOrNull()
                this.lines += lines
                this.running = running
            }
    }
}

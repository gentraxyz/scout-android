package dev.scoutcode.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.scoutcode.android.AppState
import dev.scoutcode.android.ChatLine
import dev.scoutcode.android.R

@Composable
fun App(state: AppState, onSignIn: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.safeDrawingPadding()) {
            if (state.account == null) SignInScreen(state, onSignIn) else ChatScreen(state)
        }
    }
}

@Composable
private fun SignInScreen(state: AppState, onSignIn: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.sign_in_title), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Medium)
        Text(
            stringResource(R.string.sign_in_about),
            Modifier.padding(top = 10.dp, bottom = 28.dp).widthIn(max = 320.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onSignIn, Modifier.widthIn(max = 320.dp).fillMaxWidth().heightIn(min = 52.dp)) {
            Text(stringResource(R.string.sign_in_button))
        }
        val note = state.signInError ?: if (state.signingIn) stringResource(R.string.sign_in_waiting) else null
        if (note != null) {
            Text(
                note,
                Modifier.padding(top = 16.dp).widthIn(max = 320.dp),
                color = if (state.signInError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ChatScreen(state: AppState) {
    Column(Modifier.fillMaxSize()) {
        TopBar(state)
        Transcript(state, Modifier.weight(1f))
        state.error?.let { ErrorLine(it, onRetry = if (state.models.isEmpty()) state::loadModels else null) }
        PromptBox(state)
    }
}

@Composable
private fun TopBar(state: AppState) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            var open by remember { mutableStateOf(false) }
            val label = state.model?.name
                ?: stringResource(if (state.modelsLoading) R.string.model_loading else R.string.model_none)
            TextButton(onClick = { open = true }, enabled = state.models.isNotEmpty()) {
                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            DropdownMenu(open, onDismissRequest = { open = false }) {
                state.models.forEach { m ->
                    DropdownMenuItem(
                        text = { Text(m.name, fontWeight = if (m.id == state.model?.id) FontWeight.SemiBold else FontWeight.Normal) },
                        trailingIcon = if (m.free) ({ Text(stringResource(R.string.model_free), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium) }) else null,
                        onClick = {
                            state.choose(m)
                            open = false
                        },
                    )
                }
            }
        }
        Box {
            var open by remember { mutableStateOf(false) }
            var confirmSignOut by remember { mutableStateOf(false) }
            TextButton(onClick = { open = true }) { Text(stringResource(R.string.menu)) }
            DropdownMenu(open, onDismissRequest = { open = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.new_chat)) }, onClick = {
                    state.newChat()
                    open = false
                })
                DropdownMenuItem(text = { Text(stringResource(R.string.sign_out)) }, onClick = {
                    confirmSignOut = true
                    open = false
                })
            }
            if (confirmSignOut) {
                AlertDialog(
                    onDismissRequest = { confirmSignOut = false },
                    title = { Text(stringResource(R.string.sign_out_title)) },
                    text = { Text(stringResource(R.string.sign_out_body)) },
                    confirmButton = {
                        TextButton(onClick = {
                            confirmSignOut = false
                            state.signOut()
                        }) { Text(stringResource(R.string.sign_out)) }
                    },
                    dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text(stringResource(R.string.cancel)) } },
                )
            }
        }
    }
}

@Composable
private fun Transcript(state: AppState, modifier: Modifier) {
    if (state.lines.isEmpty()) {
        Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.empty_chat), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleLarge)
        }
        return
    }
    val list = rememberLazyListState()
    val last = state.lines.lastOrNull()
    // Follows the answer as it grows.
    LaunchedEffect(state.lines.size, last?.text?.length) {
        list.scrollToItem(state.lines.lastIndex, Int.MAX_VALUE)
    }
    LazyColumn(
        modifier.fillMaxWidth(),
        state = list,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        itemsIndexed(state.lines) { i, line ->
            Line(line, waiting = state.running && i == state.lines.lastIndex && line.text.isEmpty())
        }
    }
}

@Composable
private fun Line(line: ChatLine, waiting: Boolean) {
    if (line.fromUser) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            Text(
                line.text,
                Modifier
                    .widthIn(max = 320.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    } else if (waiting) {
        Text("…", color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        SelectionContainer { Text(line.text, Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun ErrorLine(text: String, onRetry: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        SelectionContainer(Modifier.weight(1f)) {
            Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        if (onRetry != null) TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}

@Composable
private fun PromptBox(state: AppState) {
    var text by rememberSaveable { mutableStateOf("") }
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .background(MaterialTheme.colorScheme.surfaceContainer, shape)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f).padding(vertical = 14.dp)) {
            if (text.isEmpty()) Text(stringResource(R.string.prompt_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                maxLines = 6,
            )
        }
        Spacer(Modifier.padding(start = 6.dp))
        if (state.running) {
            TextButton(onClick = state::stop) { Text(stringResource(R.string.stop)) }
        } else {
            TextButton(
                onClick = {
                    state.send(text)
                    text = ""
                },
                enabled = text.isNotBlank() && state.model != null,
            ) { Text(stringResource(R.string.send)) }
        }
    }
}

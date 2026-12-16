package com.vitanest.app

// © 2026 Sumeet Garg — VitaNest
// BuddieAskScreen — ask about your own data. Opens empty. Follow-ups send only the last answer's id.

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.vitanest.app.data.remote.AskHistoryItem
import com.vitanest.app.data.remote.Position
import com.vitanest.app.data.repository.VitaClawRepository
import com.vitanest.app.ui.theme.VitaNestTheme as T
import kotlinx.coroutines.launch

private data class AskTurn(
    val mine: Boolean,
    val text: String,
    val queryId: Int? = null,
    val canApprove: Boolean = false,
    val approved: Boolean = false,
    val note: String = "",
    val question: String = "",
    val prevId: Int? = null
)

private val boldTag = Regex("<b>(.*?)</b>")

private fun styled(text: String): AnnotatedString = buildAnnotatedString {
    var at = 0
    boldTag.findAll(text).forEach { m ->
        append(text.substring(at, m.range.first))
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(m.groupValues[1]) }
        at = m.range.last + 1
    }
    append(text.substring(at))
}

private fun chatText(turns: List<AskTurn>): String = turns.joinToString("\n\n") {
    (if (it.mine) "You: " else "Buddie: ") + styled(it.text).text
}

@Composable
fun BuddieAskScreen(navController: NavController, repository: VitaClawRepository) {
    val turns = remember { mutableStateListOf<AskTurn>() }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var lastId by remember { mutableStateOf<Int?>(null) }
    var chatNo by remember { mutableStateOf(0) }   // replies to a cleared chat are dropped
    var menuOpen by remember { mutableStateOf(false) }
    var past by remember { mutableStateOf<List<AskHistoryItem>?>(null) }
    var unrated by remember { mutableStateOf(false) }
    var unratedCount by remember { mutableStateOf(0) }
    var pickTicker by remember { mutableStateOf(false) }
    var held by remember { mutableStateOf<List<Position>?>(null) }
    var heldError by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf<String?>(null) }
    var exposureOpen by remember { mutableStateOf(false) }   // EXPOSURE_MENU_V1
    var exposureName by remember { mutableStateOf("") }
    var councilOpen by remember { mutableStateOf(false) }   // COUNCIL_MENU_V1
    var councilText by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(Unit) {
        repository.getUnratedObservations().onSuccess { r ->
            unrated = r.count > 0
            unratedCount = r.count
        }
    }
    LaunchedEffect(turns.size) {
        // keep the question at the top so a long answer reads from its start
        if (turns.size >= 2) listState.animateScrollToItem(turns.size - 2)
    }

    fun send(text: String, previousId: Int?) {
        val question = text.trim()
        if (question.isEmpty() || busy) return
        val chat = chatNo
        busy = true
        input = ""
        turns.add(AskTurn(true, question))
        turns.add(AskTurn(false, "thinking…"))
        scope.launch {
            val result = repository.askBuddie(question, previousId)
            if (chat != chatNo) return@launch
            result.fold(
                onSuccess = { r ->
                    val copied = question.equals("exposure prompt", ignoreCase = true)
                    if (copied) clipboard.setText(AnnotatedString(styled(r.answer).text))
                    turns[turns.lastIndex] = AskTurn(
                        mine = false, text = r.answer, queryId = r.queryId,
                        canApprove = r.canApprove, approved = r.approved, question = question, prevId = previousId,
                        note = if (copied) "Copied: paste it into an online LLM" else if (r.approved) "Saved query, run on current data" else ""
                    )
                    if (r.queryId != null) lastId = r.queryId
                },
                onFailure = { e ->
                    turns[turns.lastIndex] = AskTurn(false, "Couldn't reach VitaClaw: ${e.message}")
                }
            )
            busy = false
        }
    }

    fun refresh(index: Int) {
        val turn = turns[index]
        if (turn.question.isEmpty() || busy) return
        val chat = chatNo
        busy = true
        turns[index] = AskTurn(false, "thinking…")
        scope.launch {
            val result = repository.askBuddie(turn.question, turn.prevId, fresh = true)
            if (chat != chatNo) return@launch
            result.fold(
                onSuccess = { r ->
                    turns[index] = AskTurn(
                        mine = false, text = r.answer, queryId = r.queryId,
                        canApprove = r.canApprove, approved = r.approved,
                        question = turn.question, prevId = turn.prevId,
                        note = if (r.canApprove) "Run again: planned afresh. Tap 👍 to save it in place of the old one" else "Run again"
                    )
                    if (r.queryId != null) lastId = r.queryId
                },
                onFailure = { e ->
                    turns[index] = turn.copy(note = "Couldn't run again: ${e.message}")
                }
            )
            busy = false
        }
    }

    fun thumb(index: Int) {
        val turn = turns[index]
        val id = turn.queryId ?: return
        val chat = chatNo
        scope.launch {
            val result = repository.approveAsk(id, !turn.approved)
            if (chat != chatNo) return@launch
            result.fold(
                onSuccess = { r ->
                    turns[index] = turn.copy(
                        approved = r.approved,
                        note = when {
                            !r.approved -> ""
                            r.reusable  -> "Saved: the same question reruns this query"
                            else        -> "Saved, but it has fixed dates, so it will be asked afresh"
                        }
                    )
                },
                onFailure = { e -> turns[index] = turn.copy(note = "Not saved: ${e.message}") }
            )
        }
    }

    fun newChat() {
        chatNo++
        turns.clear()
        lastId = null
        busy = false
        input = ""
    }

    fun openTickers() {
        pickTicker = true
        picked = null
        search = ""
        heldError = null
        scope.launch {
            repository.getPortfolio().fold(
                onSuccess = { r -> held = r.positions.sortedBy { it.ticker } },
                onFailure = { e -> heldError = e.message ?: "unknown error" }
            )
        }
    }

    // A shortcut only writes a question: same pipeline as typing it, so 👍 works
    fun askShortcut(question: String) {
        pickTicker = false
        send(question, null)
    }

    Column(
        modifier = Modifier.fillMaxSize().background(T.Paper).statusBarsPadding().imePadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = T.screenPadding),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Ask", fontFamily = T.Serif, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = T.Ink)
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Menu", tint = T.Ink)
                }
                if (unrated) {
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(10.dp).size(8.dp)
                            .background(Color(0xFFC0392B), CircleShape)
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    modifier = Modifier.background(T.Paper)
                ) {
                    DropdownMenuItem(text = { Text("New chat") }, onClick = { menuOpen = false; newChat() })
                    DropdownMenuItem(text = { Text("History") }, onClick = {
                        menuOpen = false
                        scope.launch {
                            repository.getAskHistory().fold(
                                onSuccess = { past = it.items },
                                onFailure = { past = emptyList() }
                            )
                        }
                    })
                    DropdownMenuItem(text = { Text("Copy chat") }, enabled = turns.isNotEmpty(), onClick = {
                        menuOpen = false
                        clipboard.setText(AnnotatedString(chatText(turns)))
                    })
                    DropdownMenuItem(text = { Text("Share") }, enabled = turns.isNotEmpty(), onClick = {
                        menuOpen = false
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, chatText(turns))
                        }
                        context.startActivity(Intent.createChooser(intent, "Share chat"))
                    })
                    DropdownMenuItem(text = { Text("Exposure") }, onClick = {
                        menuOpen = false
                        exposureName = ""
                        exposureOpen = true
                    })
                    DropdownMenuItem(text = { Text("Council") }, onClick = {
                        menuOpen = false
                        councilText = ""
                        councilOpen = true
                    })
                    DropdownMenuItem(text = { Text("Modelling") }, onClick = {
                        menuOpen = false
                        navController.navigate("modelling") { launchSingleTop = true }
                    })
                    DropdownMenuItem(text = { Text(if (unratedCount > 0) "Observations ($unratedCount)" else "Observations") }, onClick = {
                        menuOpen = false
                        navController.navigate("buddie_observations") { launchSingleTop = true }
                    })
                    DropdownMenuItem(text = { Text("Paper trades") }, onClick = {
                        menuOpen = false
                        navController.navigate("buddie_trades") { launchSingleTop = true }
                    })
                    DropdownMenuItem(text = { Text("Money report") }, onClick = {
                        menuOpen = false
                        navController.navigate("buddie_money") { launchSingleTop = true }
                    })
                    DropdownMenuItem(text = { Text("Old Buddie screen") }, onClick = {
                        menuOpen = false
                        navController.navigate("buddie_old") { launchSingleTop = true }
                    })
                }
            }
        }
        HorizontalDivider(thickness = T.heavyRule, color = T.Ink)

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = T.screenPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            itemsIndexed(turns) { index, turn ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (turn.mine) Alignment.End else Alignment.Start
                ) {
                    Box(
                        Modifier.fillMaxWidth(if (turn.mine) 0.8f else 1f)
                            .background(if (turn.mine) T.Rule else Color.White, RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    ) {
                        SelectionContainer {
                            Text(styled(turn.text), fontSize = 13.sp, lineHeight = 17.sp, color = T.Ink)
                        }
                    }
                    if (turn.canApprove && turn.queryId != null) {
                        Row {
                            TextButton(onClick = { thumb(index) }) {
                                Text(if (turn.approved) "👍 Saved" else "👍", fontSize = 13.sp,
                                    color = if (turn.approved) T.Ink else T.Muted)
                            }
                            if (turn.question.isNotEmpty()) {
                                TextButton(onClick = { refresh(index) }, enabled = !busy) {
                                    Text("🔄 Run again", fontSize = 13.sp, color = T.Muted)
                                }
                            }
                        }
                    }
                    if (turn.note.isNotEmpty()) Text(turn.note, fontSize = 10.sp, color = T.Muted)
                }
            }
        }

        if (turns.isEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = T.screenPadding, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = { openTickers() }, shape = RoundedCornerShape(4.dp)) {
                    Text("Ticker", fontSize = 12.sp, color = T.Ink)
                }
                OutlinedButton(
                    onClick = { askShortcut("Every holding with its security type: value, price PnL and total dividends") },
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text("By type", fontSize = 12.sp, color = T.Ink)
                }
            }
        }

        HorizontalDivider(thickness = T.ruleThickness, color = T.Rule)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = T.screenPadding, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask about your data…", style = T.meta) },
                maxLines = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send(input, lastId) }),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { send(input, lastId) },
                enabled = input.isNotBlank() && !busy,
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(containerColor = T.Ink, contentColor = T.Paper)
            ) { Text("Send", fontSize = 12.sp) }
        }
        InkBottomNav(current = "buddie", navController = navController, modifier = Modifier.navigationBarsPadding())
    }

    if (pickTicker) {
        val ticker = picked
        AlertDialog(
            onDismissRequest = { pickTicker = false },
            title = { Text(ticker ?: "Pick a ticker") },
            text = {
                Column {
                    if (ticker != null) {
                        listOf(
                            "Position" to "$ticker position: quantity, average cost, value, price PnL and total dividends",
                            "Orders" to "$ticker orders, newest first: date, quantity, price paid, value and price PnL of each order",
                            "Should I buy more?" to "Should I buy more $ticker?"
                        ).forEach { (label, question) ->
                            TextButton(onClick = { askShortcut(question) }, modifier = Modifier.fillMaxWidth()) {
                                Text(label, color = T.Ink)
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            singleLine = true,
                            placeholder = { Text("Search ticker or name", style = T.meta) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        val list = held
                        if (list != null) {
                            val find = search.trim()
                            val matches = list.filter {
                                it.ticker.contains(find, ignoreCase = true) || it.name.contains(find, ignoreCase = true)
                            }
                            LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                                items(matches) { p ->
                                    Text(
                                        text = if (p.name.isBlank() || p.name == p.ticker) p.ticker else "${p.ticker}  ${p.name}",
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        modifier = Modifier.fillMaxWidth()
                                            .clickable { picked = p.ticker }
                                            .padding(vertical = 10.dp)
                                    )
                                }
                            }
                        } else {
                            Text(heldError?.let { "Couldn't load holdings: $it" } ?: "Loading…", fontSize = 13.sp)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickTicker = false }) { Text("Close") } },
            dismissButton = if (ticker != null) {
                { TextButton(onClick = { picked = null }) { Text("Back") } }
            } else null
        )
    }

    if (councilOpen) {
        // COUNCIL_MENU_V1: paid online council (about 40 s). Money amounts are redacted on the server.
        fun councilReview() {
            val t = councilText.trim()
            if (t.length >= 20) { councilOpen = false; askShortcut("council $t") }
        }
        AlertDialog(
            onDismissRequest = { councilOpen = false },
            title = { Text("Council") },
            text = {
                Column {
                    TextButton(
                        onClick = { councilOpen = false; askShortcut("exposure council") },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Review my exposure (about 40 s)", color = T.Ink) }
                    Text("Or paste an answer to review. Money amounts are replaced before sending.", style = T.meta)
                    OutlinedTextField(
                        value = councilText,
                        onValueChange = { councilText = it },
                        placeholder = { Text("Paste an answer to review", style = T.meta) },
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { councilReview() }, enabled = councilText.trim().length >= 20) {
                    Text("Review pasted text")
                }
            },
            dismissButton = { TextButton(onClick = { councilOpen = false }) { Text("Close") } }
        )
    }

    if (exposureOpen) {
        // EXPOSURE_MENU_V1: same pipeline as typing the question
        fun exposureCompany() {
            val name = exposureName.trim()
            if (name.isNotEmpty()) { exposureOpen = false; askShortcut("exposure $name") }
        }
        AlertDialog(
            onDismissRequest = { exposureOpen = false },
            title = { Text("Exposure") },
            text = {
                Column {
                    listOf(
                        "Summary" to "exposure",
                        "All companies" to "exposure all",
                        "Prompt for an online LLM (copied)" to "exposure prompt"
                    ).forEach { (label, question) ->
                        TextButton(
                            onClick = { exposureOpen = false; askShortcut(question) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(label, color = T.Ink) }
                    }
                    OutlinedTextField(
                        value = exposureName,
                        onValueChange = { exposureName = it },
                        singleLine = true,
                        placeholder = { Text("One company, e.g. micron", style = T.meta) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { exposureCompany() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { exposureCompany() }, enabled = exposureName.isNotBlank()) {
                    Text("Show company")
                }
            },
            dismissButton = { TextButton(onClick = { exposureOpen = false }) { Text("Close") } }
        )
    }

    past?.let { items ->
        AlertDialog(
            onDismissRequest = { past = null },
            title = { Text("History") },
            text = {
                if (items.isEmpty()) {
                    Text("No past questions yet.")
                } else {
                    LazyColumn {
                        items(items) { item ->
                            Text(
                                text = (if (item.approved) "👍 " else "") + item.question,
                                fontSize = 13.sp,
                                modifier = Modifier.fillMaxWidth()
                                    .clickable { past = null; send(item.question, null) }
                                    .padding(vertical = 10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { past = null }) { Text("Close") } }
        )
    }
}

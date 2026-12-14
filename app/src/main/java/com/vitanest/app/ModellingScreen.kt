package com.vitanest.app

// © 2026 Sumeet Garg — VitaNest
// ModellingScreen — size one buy. Every figure comes from VitaClaw code; nothing is worked out here.

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.vitanest.app.data.remote.ModellingLine
import com.vitanest.app.data.remote.ModellingOption
import com.vitanest.app.data.remote.ModellingRequest
import com.vitanest.app.data.remote.ModellingResponse
import com.vitanest.app.data.repository.VitaClawRepository
import com.vitanest.app.ui.theme.VitaNestTheme as T
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

private fun money(v: Double): String =
    if (v == Math.floor(v)) "£" + String.format(Locale.UK, "%,.0f", v)
    else "£" + String.format(Locale.UK, "%,.2f", v)

private fun pence(v: Double): String = "£" + String.format(Locale.UK, "%,.2f", v)

private fun incomeText(line: ModellingLine): String {
    val year = line.incomeYear
    return when {
        line.basis == "acc" -> "accumulating"
        year == null -> "income unknown"
        line.basis == "short" -> "at least ${pence(year)}/yr"
        line.basis == "watchlist" -> "${pence(year)}/yr (watchlist)"
        else -> "${pence(year)}/yr"
    }
}

private fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.UK).format(Date())

// The plan as plain text, for copy, share and save. Same figures as the cards.
private fun planText(res: ModellingResponse, picked: String?): String = buildString {
    appendLine(
        "Modelling ${today()}: ${money(res.amount)} " +
            (if (res.mode == "monthly") "monthly" else "one-off") +
            (res.sessionId?.let { " (plan #$it)" } ?: "")
    )
    val base = res.options.firstOrNull()
    res.options.forEach { o ->
        appendLine()
        appendLine("${o.label}: ${o.title}" + if (picked == o.label) " (picked)" else "")
        appendLine("Income ${money(o.incomeAmount)}, growth ${money(o.growthAmount)}")
        o.lines.forEach {
            appendLine("${it.ticker} ${money(it.amount)} | ${it.units} @ ${pence(it.price)} | ${incomeText(it)}")
        }
        val atLeast = if (o.atLeast) "at least " else ""
        val excluded = if (o.unknown.isEmpty()) "" else " (excludes unknown: ${o.unknown.joinToString()})"
        appendLine("This buy adds $atLeast${pence(o.incomeYear)}/yr$excluded")
        o.runRate12?.let { appendLine("After 12 monthly buys: $atLeast${pence(it)}/yr") }
        appendLine("Not invested at today's price: ${pence(o.uninvested)}")
        if (base != null && o.label != base.label) {
            appendLine("Against ${base.label}: +${pence(o.incomeYear - base.incomeYear)}/yr per buy")
        }
    }
    if (res.notes.isNotEmpty()) {
        appendLine()
        res.notes.forEach { appendLine("- ${it.trim()}") }
    }
    appendLine()
    if (res.mode == "monthly") appendLine("£ figures are regular-investing entries, with 3% price headroom.")
    append("Past payments, not a forecast and not advice.")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModellingScreen(navController: NavController, repository: VitaClawRepository) {
    // rememberSaveable: folding or unfolding the phone keeps what was typed
    var amount by rememberSaveable { mutableStateOf("") }
    var oneOff by rememberSaveable { mutableStateOf(false) }
    var split by rememberSaveable { mutableStateOf("") }
    var extras by rememberSaveable { mutableStateOf("") }
    var watchlist by rememberSaveable { mutableStateOf(false) }
    var result by remember { mutableStateOf<ModellingResponse?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var menuOpen by remember { mutableStateOf(false) }
    var toSave by rememberSaveable { mutableStateOf("") }   // survives a fold while the file picker is open
    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)!!.use { it.write(toSave.toByteArray()) }
            }.onFailure { error = "File not saved: ${it.message}" }
        }
    }

    val sum = amount.trim().replace(",", "").removePrefix("£").toDoubleOrNull()
    val pct = split.trim().toDoubleOrNull()
    val ready = sum != null && sum > 0 && (split.isBlank() || (pct != null && pct in 0.0..100.0))

    fun show() {
        val value = sum ?: return
        focus.clearFocus()
        busy = true
        error = null
        result = null
        picked = null
        scope.launch {
            repository.getModelling(
                ModellingRequest(
                    amount = value,
                    mode = if (oneOff) "oneoff" else "monthly",
                    incomePct = pct,
                    extras = extras.trim(),
                    watchlist = watchlist
                )
            ).fold(
                onSuccess = { result = it },
                onFailure = { error = "Couldn't reach VitaClaw: ${it.message}" }
            )
            busy = false
        }
    }

    fun pick(label: String) {
        val id = result?.sessionId ?: return
        scope.launch {
            repository.pickModelling(label, id).fold(
                onSuccess = { picked = label; error = null },
                onFailure = { error = "Not saved: ${it.message}" }
            )
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(T.Paper).statusBarsPadding().imePadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(end = T.screenPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { navController.popBackStack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = T.Ink)
            }
            Text("Modelling", fontFamily = T.Serif, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = T.Ink,
                modifier = Modifier.weight(1f))
            val plan = result?.takeIf { it.status == "ok" }
            Box {
                IconButton(onClick = { menuOpen = true }, enabled = plan != null) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Copy, share or save",
                        tint = if (plan != null) T.Ink else T.Muted)
                }
                DropdownMenu(
                    expanded = menuOpen && plan != null,
                    onDismissRequest = { menuOpen = false },
                    modifier = Modifier.background(T.Paper)
                ) {
                    DropdownMenuItem(text = { Text("Copy") }, onClick = {
                        menuOpen = false
                        plan?.let { clipboard.setText(AnnotatedString(planText(it, picked))) }
                    })
                    DropdownMenuItem(text = { Text("Share") }, onClick = {
                        menuOpen = false
                        plan?.let {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, planText(it, picked))
                            }
                            context.startActivity(Intent.createChooser(intent, "Share plan"))
                        }
                    })
                    DropdownMenuItem(text = { Text("Save as file") }, onClick = {
                        menuOpen = false
                        plan?.let {
                            toSave = planText(it, picked)
                            saveFile.launch("modelling-${today()}.txt")
                        }
                    })
                }
            }
        }
        HorizontalDivider(thickness = T.heavyRule, color = T.Ink)

        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = T.screenPadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount £", fontSize = 12.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = split,
                    onValueChange = { split = it },
                    label = { Text("Income % (blank = list)", fontSize = 12.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !oneOff, onClick = { oneOff = false }, label = { Text("Monthly") })
                FilterChip(selected = oneOff, onClick = { oneOff = true }, label = { Text("One-off") })
            }
            OutlinedTextField(
                value = extras,
                onValueChange = { extras = it },
                label = { Text("Extra tickers (optional)", fontSize = 12.sp) },
                placeholder = { Text("TICKER or TICKER:income", style = T.meta) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Allow unheld watchlist funds", fontSize = 13.sp, color = T.Ink, modifier = Modifier.weight(1f))
                Switch(checked = watchlist, onCheckedChange = { watchlist = it })
            }
            Button(
                onClick = { show() },
                enabled = ready && !busy,
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(containerColor = T.Ink, contentColor = T.Paper),
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (busy) "Working…" else "Show options", fontSize = 13.sp) }

            error?.let { Text(it, fontSize = 13.sp, color = T.Ink) }

            val res = result
            if (res != null && res.status != "ok") {
                Text(res.message, fontSize = 13.sp, color = T.Ink)
            }
            if (res != null && res.status == "ok") {
                val base = res.options.firstOrNull()
                res.options.forEach { option ->
                    OptionCard(
                        option = option,
                        base = base,
                        picked = picked == option.label,
                        canPick = res.sessionId != null,
                        onPick = { pick(option.label) }
                    )
                }
                res.notes.forEach { Text("• ${it.trim()}", fontSize = 11.sp, color = T.Muted) }
                if (res.mode == "monthly") {
                    Text("£ figures are regular-investing entries, with 3% price headroom.", fontSize = 11.sp, color = T.Muted)
                }
                Text("Past payments, not a forecast and not advice.", fontSize = 11.sp, color = T.Muted)
            }
        }
        InkBottomNav(current = "buddie", navController = navController, modifier = Modifier.navigationBarsPadding())
    }
}

@Composable
private fun OptionCard(
    option: ModellingOption,
    base: ModellingOption?,
    picked: Boolean,
    canPick: Boolean,
    onPick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(8.dp)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text("${option.label}: ${option.title}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = T.Ink)
        Text("Income ${money(option.incomeAmount)} · Growth ${money(option.growthAmount)}", fontSize = 12.sp, color = T.Muted)
        HorizontalDivider(thickness = T.ruleThickness, color = T.Rule)
        option.lines.forEach { line ->
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("${line.ticker}  ${money(line.amount)}", fontSize = 13.sp, color = T.Ink)
                    Text("${line.units} @ ${pence(line.price)}", fontSize = 11.sp, color = T.Muted)
                }
                Text(incomeText(line), fontSize = 12.sp, color = T.Ink)
            }
        }
        HorizontalDivider(thickness = T.ruleThickness, color = T.Rule)
        val atLeast = if (option.atLeast) "at least " else ""
        val excluded = if (option.unknown.isEmpty()) "" else " (excludes unknown: ${option.unknown.joinToString()})"
        Text("This buy adds $atLeast${pence(option.incomeYear)}/yr$excluded", fontSize = 13.sp,
            fontWeight = FontWeight.Bold, color = T.Ink)
        option.runRate12?.let {
            Text("After 12 monthly buys: $atLeast${pence(it)}/yr", fontSize = 12.sp, color = T.Ink)
        }
        Text("Not invested at today's price: ${pence(option.uninvested)}", fontSize = 12.sp, color = T.Ink)
        if (base != null && option.label != base.label) {
            Text("Against ${base.label}: +${pence(option.incomeYear - base.incomeYear)}/yr per buy",
                fontSize = 12.sp, color = T.Ink)
        }
        if (canPick) {
            OutlinedButton(onClick = onPick, enabled = !picked, shape = RoundedCornerShape(4.dp)) {
                Text(if (picked) "✓ Picked ${option.label}" else "Pick ${option.label}", fontSize = 12.sp, color = T.Ink)
            }
        }
    }
}

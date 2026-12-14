package com.vitanest.app

// © 2026 Sumeet Garg — VitaNest
// Observations: unrated, last 14 days. Opened from the Ask screen's menu.

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.vitanest.app.data.remote.ObservationItem
import com.vitanest.app.data.repository.VitaClawRepository
import com.vitanest.app.ui.theme.VitaNestTheme as T
import kotlinx.coroutines.launch

@Composable
internal fun MenuScreenHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = T.screenPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onBack, contentPadding = PaddingValues(end = 12.dp)) {
            Text("‹ Ask", fontSize = 13.sp, color = T.Ink)
        }
        Text(title, fontFamily = T.Serif, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = T.Ink)
    }
    HorizontalDivider(thickness = T.heavyRule, color = T.Ink)
}

private val groups = listOf("All", "Finance", "Health", "Energy", "Cross")

private fun groupOf(domain: String): String = when (domain) {
    "hrv", "spo2", "strain", "recovery", "rhr", "sleep" -> "Health"
    "finance", "income", "portfolio", "capital", "income_performance",
    "income_signal", "portfolio_health", "portfolio_performance" -> "Finance"
    "energy", "solar", "ev", "eddi", "grid", "summary" -> "Energy"
    else -> "Cross"
}

@Composable
fun BuddieObservationsScreen(navController: NavController, repository: VitaClawRepository) {
    var list by remember { mutableStateOf<List<ObservationItem>?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var group by remember { mutableStateOf("All") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        repository.getUnratedObservations().fold(
            onSuccess = { list = it.observations },
            onFailure = { loadError = it.message ?: "unknown error" }
        )
    }

    fun rate(id: Int, rating: String) {
        scope.launch {
            saveError = null
            repository.postObservationFeedback(id, rating).fold(
                onSuccess = { list = list?.filterNot { it.id == id } },
                onFailure = { saveError = "Not saved: ${it.message}" }
            )
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(T.Paper).statusBarsPadding().navigationBarsPadding()
    ) {
        MenuScreenHeader("Observations") { navController.popBackStack() }
        val all = list
        if (all == null) {
            Text(
                loadError?.let { "Couldn't load observations: $it" } ?: "Loading…",
                style = T.meta, color = T.Muted, modifier = Modifier.padding(T.screenPadding)
            )
        } else {
            val shown = all.filter { group == "All" || groupOf(it.domain) == group }
            LazyRow(
                modifier = Modifier.padding(horizontal = T.screenPadding),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(groups) { g ->
                    FilterChip(selected = g == group, onClick = { group = g },
                        label = { Text(g, fontSize = 12.sp) })
                }
            }
            Text(
                "${all.size} unrated, last 14 days", fontSize = 11.sp, color = T.Muted,
                modifier = Modifier.padding(horizontal = T.screenPadding)
            )
            saveError?.let {
                Text(it, fontSize = 11.sp, color = Color(0xFFC0392B),
                    modifier = Modifier.padding(horizontal = T.screenPadding))
            }
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = T.screenPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                if (shown.isEmpty()) {
                    item { Text("Nothing to review here", style = T.meta, color = T.Muted) }
                }
                items(shown, key = { it.id }) { obs ->
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .border(0.5.dp, T.Rule, RoundedCornerShape(8.dp))
                            .background(Color.White, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("${obs.domain} · ${obs.createdAt.take(10)}", fontSize = 12.sp, color = T.Muted)
                        Text(obs.content, fontFamily = T.Serif, fontSize = 13.sp, lineHeight = 19.sp, color = T.Ink)
                        if (obs.claimId.isNotBlank()) {
                            Text(obs.claimId, fontSize = 10.sp, fontStyle = FontStyle.Italic, color = T.Muted)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("useful" to "👍 Useful", "wrong" to "👎 Wrong", "important" to "⭐ Important")
                                .forEach { (value, label) ->
                                    OutlinedButton(
                                        onClick = { rate(obs.id, value) },
                                        shape = RoundedCornerShape(6.dp),
                                        contentPadding = PaddingValues(horizontal = 4.dp),
                                        modifier = Modifier.weight(1f).height(32.dp)
                                    ) { Text(label, fontSize = 10.sp, color = T.Ink) }
                                }
                        }
                    }
                }
            }
        }
    }
}

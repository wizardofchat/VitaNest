package com.vitanest.app

// © 2026 Sumeet Garg — VitaNest
// Money report download. Reuses the card from the old Reports tab.

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.vitanest.app.data.repository.VitaClawRepository
import com.vitanest.app.ui.theme.VitaNestTheme as T

@Composable
fun BuddieMoneyReportScreen(navController: NavController, repository: VitaClawRepository) {
    Column(
        modifier = Modifier.fillMaxSize().background(T.Paper).statusBarsPadding().navigationBarsPadding()
    ) {
        MenuScreenHeader("Money report") { navController.popBackStack() }
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState())
                .padding(horizontal = T.screenPadding, vertical = 12.dp)
        ) {
            MoneyReportCard(repository)
        }
    }
}

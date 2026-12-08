package com.vitanest.app

// Money Report card (#151): pick a month, save the PDF to Downloads, open it.

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vitanest.app.data.repository.VitaClawRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.vitanest.app.ui.theme.VitaNestTheme as T

private val MoneyErrorRed = Color(0xFFC0392B)

private fun monthLabel(month: String): String = try {
    YearMonth.parse(month).format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.UK))
} catch (e: Exception) {
    month
}

@Composable
fun MoneyReportCard(repository: VitaClawRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var months by remember { mutableStateOf<List<String>>(emptyList()) }
    var selected by remember { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var downloading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableStateOf(0) }

    LaunchedEffect(attempt) {
        loading = true
        error = null
        repository.getMoneyReportMonths().fold(
            onSuccess = {
                months = it
                selected = it.firstOrNull()
            },
            onFailure = { error = "Couldn't load months: ${it.message}" }
        )
        loading = false
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(0.5.dp, T.Rule, RoundedCornerShape(10.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(text = "Money Report", style = T.sectionHead, color = T.Ink)
        Text(text = "Monthly PDF, saved to Downloads", style = T.meta, color = T.Muted)

        error?.let { message ->
            Text(text = message, style = T.meta, color = MoneyErrorRed)
            TextButton(onClick = { attempt++ }) {
                Text("Retry", fontSize = 11.sp, color = T.Ink)
            }
        }

        Box {
            OutlinedButton(
                onClick = { menuOpen = true },
                enabled = months.isNotEmpty() && !downloading,
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val label = selected?.let { monthLabel(it) }
                    ?: if (loading) "Loading…" else "No reports"
                Text(label, fontSize = 12.sp, color = T.Ink)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                months.forEach { month ->
                    DropdownMenuItem(
                        text = { Text(monthLabel(month)) },
                        onClick = {
                            selected = month
                            menuOpen = false
                        }
                    )
                }
            }
        }

        Button(
            onClick = {
                val month = selected ?: return@Button
                downloading = true
                error = null
                scope.launch {
                    repository.downloadMoneyReport(month).fold(
                        onSuccess = { bytes ->
                            val uri = savePdfToDownloads(context, "money_report_$month.pdf", bytes)
                            if (uri != null) openPdf(context, uri)
                            else error = "Couldn't save to Downloads"
                        },
                        onFailure = { error = "Download failed: ${it.message}" }
                    )
                    downloading = false
                }
            },
            enabled = selected != null && !downloading,
            colors = ButtonDefaults.buttonColors(
                containerColor = T.Ink,
                contentColor = T.Paper,
                disabledContainerColor = T.Rule,
                disabledContentColor = T.Muted
            ),
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (downloading) "…" else "Download", fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

private suspend fun savePdfToDownloads(context: Context, name: String, bytes: ByteArray): Uri? =
    withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext null // Android 10+ only
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: return@withContext null
        try {
            val out = resolver.openOutputStream(uri) ?: throw IllegalStateException("No output stream")
            out.use { it.write(bytes) }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            null
        }
    }

private fun openPdf(context: Context, uri: Uri) {
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, "application/pdf")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "Saved to Downloads (no PDF viewer found)", Toast.LENGTH_LONG).show()
    }
}

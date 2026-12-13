package com.lyria.reader.ui.info

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lyria.reader.BuildConfig
import com.lyria.reader.R
import com.lyria.reader.ui.common.LocalContainer

private enum class InfoPage { Menu, About, Contact, Report, Suggestions }

/**
 * Información: Acerca de, Contacto, Reportar problema y Sugerencias (misma estructura que la web).
 * Reportar y Sugerencias usan POST /api/feedback/report y /suggestion (endpoints reales del servidor).
 */
@Composable
fun InfoScreen(onBack: () -> Unit) {
    val container = LocalContainer.current
    val vm: InfoViewModel = viewModel(factory = viewModelFactory {
        initializer { InfoViewModel(container.api) }
    })
    var page by rememberSaveable { mutableStateOf(InfoPage.Menu) }

    // Atrás desde una subpágina vuelve al menú de Información, no sale de la sección.
    BackHandler(enabled = page != InfoPage.Menu) { page = InfoPage.Menu }

    val title = when (page) {
        InfoPage.Menu -> R.string.info_title
        InfoPage.About -> R.string.info_about
        InfoPage.Contact -> R.string.info_contact
        InfoPage.Report -> R.string.info_report
        InfoPage.Suggestions -> R.string.info_suggestions
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { if (page == InfoPage.Menu) onBack() else page = InfoPage.Menu }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Text(
                stringResource(title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 10.dp),
            )
        }
        HorizontalDivider()
        when (page) {
            InfoPage.Menu -> InfoMenu(onSelect = { page = it })
            InfoPage.About -> AboutPage()
            InfoPage.Contact -> ContactPage()
            InfoPage.Report -> ReportPage(vm)
            InfoPage.Suggestions -> SuggestionsPage(vm)
        }
    }
}

@Composable
private fun InfoMenu(onSelect: (InfoPage) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        InfoRow(R.string.info_about) { onSelect(InfoPage.About) }
        InfoRow(R.string.info_contact) { onSelect(InfoPage.Contact) }
        InfoRow(R.string.info_report) { onSelect(InfoPage.Report) }
        InfoRow(R.string.info_suggestions) { onSelect(InfoPage.Suggestions) }
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.info_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InfoRow(label: Int, onClick: () -> Unit) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(label), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AboutPage() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Lyria", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.info_about_text), style = MaterialTheme.typography.bodyLarge)
        Text(
            stringResource(R.string.info_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ContactPage() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val email = stringResource(R.string.info_contact_email)
    val copied = stringResource(R.string.info_contact_copied)
    val noMail = stringResource(R.string.info_contact_no_mail)
    val snackbar = remember { SnackbarHostState() }
    var toast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(toast) {
        toast?.let { snackbar.showSnackbar(it); toast = null }
    }
    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, containerColor = androidx.compose.ui.graphics.Color.Transparent) { inner ->
        Column(
            Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(stringResource(R.string.info_contact_text, email), style = MaterialTheme.typography.bodyLarge)
            Button(
                onClick = {
                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email"))
                    try { context.startActivity(intent) } catch (_: ActivityNotFoundException) { toast = noMail }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.info_contact_write), modifier = Modifier.padding(start = 8.dp))
            }
            OutlinedButton(
                onClick = { clipboard.setText(AnnotatedString(email)); toast = copied },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.info_contact_copy)) }
        }
    }
}

@Composable
private fun ReportPage(vm: InfoViewModel) {
    val state by vm.report.collectAsStateWithLifecycle()
    var text by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(state.success) { if (state.success) text = "" }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.take(3000); if (state.message != null && !state.sending) vm.clearReport() },
            placeholder = { Text(stringResource(R.string.info_report_hint)) },
            minLines = 6,
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.sending,
        )
        SendButton(R.string.info_report_send, state) { vm.sendReport(text) }
        StatusLine(state)
    }
}

@Composable
private fun SuggestionsPage(vm: InfoViewModel) {
    val state by vm.suggestion.collectAsStateWithLifecycle()
    var title by rememberSaveable { mutableStateOf("") }
    var desc by rememberSaveable { mutableStateOf("") }
    var help by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(state.success) {
        if (state.success) { title = ""; desc = ""; help = "" }
    }
    val touched = { if (state.message != null && !state.sending) vm.clearSuggestion() }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        OutlinedTextField(
            value = title, onValueChange = { title = it.take(120); touched() },
            label = { Text(stringResource(R.string.info_sug_title)) },
            placeholder = { Text(stringResource(R.string.info_sug_title_hint)) },
            singleLine = true, modifier = Modifier.fillMaxWidth(), enabled = !state.sending,
        )
        OutlinedTextField(
            value = desc, onValueChange = { desc = it.take(3000); touched() },
            label = { Text(stringResource(R.string.info_sug_desc)) },
            placeholder = { Text(stringResource(R.string.info_sug_desc_hint)) },
            minLines = 4, modifier = Modifier.fillMaxWidth(), enabled = !state.sending,
        )
        OutlinedTextField(
            value = help, onValueChange = { help = it.take(2000); touched() },
            label = { Text(stringResource(R.string.info_sug_help)) },
            placeholder = { Text(stringResource(R.string.info_sug_help_hint)) },
            minLines = 3, modifier = Modifier.fillMaxWidth(), enabled = !state.sending,
        )
        SendButton(R.string.info_sug_send, state) { vm.sendSuggestion(title, desc, help) }
        StatusLine(state)
    }
}

@Composable
private fun SendButton(label: Int, state: SendState, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = !state.sending, modifier = Modifier.fillMaxWidth()) {
        if (state.sending) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp), strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
            )
            Text(stringResource(R.string.info_sending), modifier = Modifier.padding(start = 8.dp))
        } else {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(label), modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun StatusLine(state: SendState) {
    val msg = state.message ?: return
    Text(
        stringResource(msg),
        style = MaterialTheme.typography.bodyMedium,
        color = if (state.success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
    )
}

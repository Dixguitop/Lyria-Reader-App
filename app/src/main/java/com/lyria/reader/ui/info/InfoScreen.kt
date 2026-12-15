package com.lyria.reader.ui.info

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lyria.reader.BuildConfig
import com.lyria.reader.R
import com.lyria.reader.ui.common.FxCard
import com.lyria.reader.ui.common.GlowIcon
import com.lyria.reader.ui.common.LocalContainer
import com.lyria.reader.ui.common.LyriaDialog
import com.lyria.reader.ui.common.SectionLabel
import com.lyria.reader.ui.common.appear

private enum class InfoPage { About, Contact, Report, Suggestions }

// Enlaces oficiales: los mismos que usa la web (LyriaWeb/src/constants/links.js).
private const val LINK_DISCORD = "https://discord.gg/c9TMgFfNGH"
private const val LINK_TIKTOK = "https://www.tiktok.com/@lyria.reader?_r=1&_t=ZS-9CA5PgqvKia"
private const val LINK_KOFI = "https://ko-fi.com/dixguitop"

/**
 * Información: cada opción abre una ventana centrada (LyriaDialog).
 * Reportar y Sugerencias siguen usando POST /feedback/report y /feedback/suggestion (endpoints reales).
 */
@Composable
fun InfoScreen(onBack: () -> Unit) {
    val container = LocalContainer.current
    val vm: InfoViewModel = viewModel(factory = viewModelFactory { initializer { InfoViewModel(container.api) } })
    var page by rememberSaveable { mutableStateOf<InfoPage?>(null) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) }
            Text(stringResource(R.string.info_title), style = MaterialTheme.typography.titleLarge)
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfoCard(Icons.Filled.Info, R.string.info_about, R.string.info_desc_about, 0) { page = InfoPage.About }
            InfoCard(Icons.Filled.Email, R.string.info_contact, R.string.info_desc_contact, 70) { page = InfoPage.Contact }
            InfoCard(Icons.Filled.Warning, R.string.info_report, R.string.info_desc_report, 140) { page = InfoPage.Report }
            InfoCard(Icons.Filled.Star, R.string.info_suggestions, R.string.info_desc_suggestions, 210) { page = InfoPage.Suggestions }
            Text(
                stringResource(R.string.info_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, start = 4.dp),
            )
        }
    }

    when (page) {
        InfoPage.About -> AboutDialog { page = null }
        InfoPage.Contact -> ContactDialog { page = null }
        InfoPage.Report -> ReportDialog(vm) { page = null; vm.clearReport() }
        InfoPage.Suggestions -> SuggestionsDialog(vm) { page = null; vm.clearSuggestion() }
        null -> Unit
    }
}

@Composable
private fun InfoCard(icon: ImageVector, title: Int, desc: Int, delay: Int, onClick: () -> Unit) {
    FxCard(Modifier.fillMaxWidth().appear(delay), onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            GlowIcon(icon)
            Column(Modifier.weight(1f)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ───────────────────────── Acerca de ─────────────────────────

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    val uri = LocalUriHandler.current
    LyriaDialog(
        onDismiss = onDismiss, icon = Icons.Filled.Info, title = stringResource(R.string.info_about),
        subtitle = stringResource(R.string.info_about_app_name),
        actions = { Button(onClick = onDismiss) { Text(stringResource(R.string.info_close)) } },
    ) {
        Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(104.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.size(104.dp))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            Pill(stringResource(R.string.info_version, BuildConfig.VERSION_NAME))
            Pill(stringResource(R.string.info_about_build, BuildConfig.VERSION_CODE))
        }
        FxCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.info_about_text), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
        }
        SectionLabel(stringResource(R.string.info_about_community))
        LinkRow(stringResource(R.string.info_link_discord)) { uri.openUri(LINK_DISCORD) }
        LinkRow(stringResource(R.string.info_link_tiktok)) { uri.openUri(LINK_TIKTOK) }
        LinkRow(stringResource(R.string.info_link_kofi)) { uri.openUri(LINK_KOFI) }
        SectionLabel(stringResource(R.string.info_about_contact))
        LinkRow(stringResource(R.string.info_contact_email)) {
            runCatching { uri.openUri("mailto:" + "lyriaweb.general@gmail.com") }
        }
        SectionLabel(stringResource(R.string.info_about_tech))
        FxCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.info_about_package), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(BuildConfig.APPLICATION_ID, style = MaterialTheme.typography.bodyMedium)
            }
        }
        SectionLabel(stringResource(R.string.info_about_libs))
        Text(
            stringResource(R.string.info_about_libs_text),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp),
        )
    }
}

@Composable
private fun Pill(text: String) {
    Text(
        text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
            .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

@Composable
private fun LinkRow(label: String, onClick: () -> Unit) {
    FxCard(Modifier.fillMaxWidth(), onClick = onClick, corner = 14.dp) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

// ───────────────────────── Contacto ─────────────────────────

@Composable
private fun ContactDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val email = stringResource(R.string.info_contact_email)
    val copied = stringResource(R.string.info_contact_copied)
    val noMail = stringResource(R.string.info_contact_no_mail)
    var note by remember { mutableStateOf<String?>(null) }
    LyriaDialog(
        onDismiss = onDismiss, icon = Icons.Filled.Email, title = stringResource(R.string.info_contact),
        subtitle = stringResource(R.string.info_desc_contact),
        actions = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.info_close)) } },
    ) {
        Text(stringResource(R.string.info_contact_text, email), style = MaterialTheme.typography.bodyMedium)
        Button(
            onClick = {
                try { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email"))) }
                catch (_: ActivityNotFoundException) { note = noMail }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.info_contact_write), modifier = Modifier.padding(start = 8.dp))
        }
        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(email)); note = copied }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.info_contact_copy))
        }
        note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
    }
}

// ───────────────────────── Reportar y sugerir ─────────────────────────

@Composable
private fun ReportDialog(vm: InfoViewModel, onDismiss: () -> Unit) {
    val state by vm.report.collectAsStateWithLifecycle()
    var text by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(state.success) { if (state.success) text = "" }
    LyriaDialog(
        onDismiss = onDismiss, dismissOnOutside = !state.sending,
        icon = if (state.success) Icons.Filled.CheckCircle else Icons.Filled.Warning,
        title = stringResource(R.string.info_report), subtitle = stringResource(R.string.info_desc_report),
        actions = {
            TextButton(onClick = onDismiss, enabled = !state.sending) { Text(stringResource(if (state.success) R.string.info_close else R.string.info_cancel)) }
            if (!state.success) SendButton(R.string.info_report_send, state) { vm.sendReport(text) }
        },
    ) {
        if (state.success) { StatusLine(state); return@LyriaDialog }
        Text(stringResource(R.string.info_report_intro), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = text, onValueChange = { text = it.take(3000); if (state.message != null && !state.sending) vm.clearReport() },
            placeholder = { Text(stringResource(R.string.info_report_hint)) }, minLines = 5, maxLines = 8,
            modifier = Modifier.fillMaxWidth(), enabled = !state.sending, shape = RoundedCornerShape(16.dp),
        )
        Text(stringResource(R.string.info_chars, text.length, 3000), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        StatusLine(state)
    }
}

@Composable
private fun SuggestionsDialog(vm: InfoViewModel, onDismiss: () -> Unit) {
    val state by vm.suggestion.collectAsStateWithLifecycle()
    var title by rememberSaveable { mutableStateOf("") }
    var desc by rememberSaveable { mutableStateOf("") }
    var help by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(state.success) { if (state.success) { title = ""; desc = ""; help = "" } }
    val touched = { if (state.message != null && !state.sending) vm.clearSuggestion() }
    LyriaDialog(
        onDismiss = onDismiss, dismissOnOutside = !state.sending,
        icon = if (state.success) Icons.Filled.CheckCircle else Icons.Filled.Create,
        title = stringResource(R.string.info_suggestions), subtitle = stringResource(R.string.info_desc_suggestions),
        actions = {
            TextButton(onClick = onDismiss, enabled = !state.sending) { Text(stringResource(if (state.success) R.string.info_close else R.string.info_cancel)) }
            if (!state.success) SendButton(R.string.info_sug_send, state) { vm.sendSuggestion(title, desc, help) }
        },
    ) {
        if (state.success) { StatusLine(state); return@LyriaDialog }
        Text(stringResource(R.string.info_sug_intro), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val shape = RoundedCornerShape(16.dp)
        OutlinedTextField(
            value = title, onValueChange = { title = it.take(120); touched() },
            label = { Text(stringResource(R.string.info_sug_title)) }, placeholder = { Text(stringResource(R.string.info_sug_title_hint)) },
            singleLine = true, modifier = Modifier.fillMaxWidth(), enabled = !state.sending, shape = shape,
        )
        OutlinedTextField(
            value = desc, onValueChange = { desc = it.take(3000); touched() },
            label = { Text(stringResource(R.string.info_sug_desc)) }, placeholder = { Text(stringResource(R.string.info_sug_desc_hint)) },
            minLines = 3, maxLines = 6, modifier = Modifier.fillMaxWidth(), enabled = !state.sending, shape = shape,
        )
        OutlinedTextField(
            value = help, onValueChange = { help = it.take(2000); touched() },
            label = { Text(stringResource(R.string.info_sug_help)) }, placeholder = { Text(stringResource(R.string.info_sug_help_hint)) },
            minLines = 2, maxLines = 5, modifier = Modifier.fillMaxWidth(), enabled = !state.sending, shape = shape,
        )
        StatusLine(state)
    }
}

@Composable
private fun SendButton(label: Int, state: SendState, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = !state.sending) {
        if (state.sending) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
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
        stringResource(msg), style = MaterialTheme.typography.bodyMedium,
        color = if (state.success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
    )
}

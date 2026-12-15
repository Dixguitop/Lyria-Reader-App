package com.lyria.reader.ui.downloads

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.lyria.reader.R
import com.lyria.reader.core.download.FolderProblem
import com.lyria.reader.core.download.FolderStatus
import com.lyria.reader.ui.common.LocalContainer
import kotlinx.coroutines.launch

/** Punto único para "necesito una carpeta de descargas válida": comprueba, explica, abre el selector del sistema y continúa. */
@Stable
class FolderGate internal constructor(private val onRequest: (() -> Unit) -> Unit, private val onPick: () -> Unit) {
    /** Ejecuta [onReady] cuando la carpeta es utilizable (pidiéndola antes si hace falta). */
    fun require(onReady: () -> Unit) = onRequest(onReady)
    /** Abre directamente el selector (cambiar carpeta). */
    fun pick() = onPick()
}

@Composable
fun rememberFolderGate(): FolderGate {
    val container = LocalContainer.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var problem by remember { mutableStateOf<FolderProblem?>(null) }
    var pickError by remember { mutableStateOf(false) }
    var askNotif by remember { mutableStateOf(false) }
    var notifAsked by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun finish() { val p = pending; pending = null; p?.invoke() }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { finish() }

    fun afterFolderReady() {
        val needs = Build.VERSION.SDK_INT >= 33 && !notifAsked &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needs) { notifAsked = true; askNotif = true } else finish()
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) scope.launch {
            if (container.downloadFolder.select(uri)) { problem = null; pickError = false; afterFolderReady() } else pickError = true
        }
    }

    val gate = remember {
        FolderGate(
            onRequest = { onReady ->
                scope.launch {
                    when (val st = container.downloadRepository.folderStatus()) {
                        is FolderStatus.Ready -> { pending = onReady; afterFolderReady() }
                        is FolderStatus.Problem -> { pending = onReady; problem = st.problem }
                    }
                }
            },
            onPick = { picker.launch(null) },
        )
    }

    problem?.let { p ->
        val (title, text) = when (p) {
            FolderProblem.NoFolder -> R.string.dl_gate_none_title to R.string.dl_gate_none_text
            FolderProblem.PermissionLost -> R.string.dl_gate_lost_title to R.string.dl_gate_lost_text
            FolderProblem.Unavailable -> R.string.dl_gate_unavailable_title to R.string.dl_gate_unavailable_text
        }
        com.lyria.reader.ui.common.LyriaAlert(
            onDismissRequest = { problem = null; pending = null; pickError = false },
            title = stringResource(title),
            text = { Text(stringResource(text) + if (pickError) "\n\n" + stringResource(R.string.dl_gate_error) else "") },
            confirmButton = { TextButton(onClick = { picker.launch(null) }) { Text(stringResource(R.string.dl_gate_pick)) } },
            dismissButton = { TextButton(onClick = { problem = null; pending = null; pickError = false }) { Text(stringResource(R.string.dl_cancel)) } },
        )
    }
    if (askNotif) {
        com.lyria.reader.ui.common.LyriaAlert(
            onDismissRequest = { askNotif = false; finish() },
            title = stringResource(R.string.dl_notif_perm_title),
            text = { Text(stringResource(R.string.dl_notif_perm_text)) },
            confirmButton = {
                TextButton(onClick = {
                    askNotif = false
                    if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else finish()
                }) { Text(stringResource(R.string.dl_allow)) }
            },
            dismissButton = { TextButton(onClick = { askNotif = false; finish() }) { Text(stringResource(R.string.dl_not_now)) } },
        )
    }
    return gate
}

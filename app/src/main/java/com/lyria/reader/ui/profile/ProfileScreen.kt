package com.lyria.reader.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import com.lyria.reader.R
import com.lyria.reader.core.network.AssetUrls
import com.lyria.reader.core.network.UserDto
import com.lyria.reader.data.SessionState
import com.lyria.reader.ui.common.ErrorState
import com.lyria.reader.ui.common.LocalContainer
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(onOpenSettings: () -> Unit) {
    val container = LocalContainer.current
    val session by container.authRepository.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    when (val s = session) {
        SessionState.Loading -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
        }
        is SessionState.Failed -> ErrorState(s.error, onRetry = { scope.launch { container.authRepository.restore() } })
        SessionState.LoggedOut -> LoginForm(onOpenSettings)
        is SessionState.LoggedIn -> ProfileContent(
            user = s.user,
            onSettings = onOpenSettings,
            onLogout = { scope.launch { container.authRepository.logout() } },
        )
    }
}

@Composable
private fun ProfileContent(user: UserDto, onSettings: () -> Unit, onLogout: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!user.avatar.isNullOrBlank()) {
            AsyncImage(
                model = AssetUrls.resolve(user.avatar),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(96.dp).clip(CircleShape),
            )
        }
        Text(
            user.username ?: stringResource(R.string.profile_no_username),
            style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary,
        )
        Text(user.correo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.profile_level, user.level, user.xp))
        user.activeTitle?.takeIf { it.isNotBlank() }?.let { Text(it, color = MaterialTheme.colorScheme.secondary) }
        if (user.bio.isNotBlank()) Text(user.bio, style = MaterialTheme.typography.bodyMedium)
        Button(onClick = onSettings, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.settings_title)) }
        OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.logout)) }
    }
}

@Composable
private fun LoginForm(onOpenSettings: () -> Unit) {
    val container = LocalContainer.current
    val vm: LoginViewModel = viewModel(factory = viewModelFactory { initializer { LoginViewModel(container.authRepository) } })
    val ui by vm.ui.collectAsStateWithLifecycle()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.login_title), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        if (!ui.codeSent) {
            Text(stringResource(R.string.login_body))
            OutlinedTextField(
                value = ui.email, onValueChange = vm::onEmail, singleLine = true,
                label = { Text(stringResource(R.string.login_email)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = vm::sendCode, enabled = !ui.loading, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.login_send_code))
            }
        } else {
            Text(stringResource(R.string.login_code_sent, ui.email.trim()))
            OutlinedTextField(
                value = ui.code, onValueChange = vm::onCode, singleLine = true,
                label = { Text(stringResource(R.string.login_code)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = vm::verify, enabled = !ui.loading && ui.code.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.login_verify))
            }
            TextButton(onClick = vm::changeEmail) { Text(stringResource(R.string.login_change_email)) }
        }
        if (ui.loading) CircularProgressIndicator()
        (ui.errorRes?.let { stringResource(it) } ?: ui.errorText)?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }
        TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.settings_title)) }
    }
}

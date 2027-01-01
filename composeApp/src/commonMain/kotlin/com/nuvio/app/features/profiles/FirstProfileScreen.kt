package com.nuvio.app.features.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.NuvioInputField
import com.nuvio.app.core.ui.NuvioPrimaryButton
import com.nuvio.app.core.ui.nuvioRemoteStart
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.profile_create_failed
import nuvio.composeapp.generated.resources.profile_create_limit_reached
import nuvio.composeapp.generated.resources.profile_create_sign_in_required
import nuvio.composeapp.generated.resources.profile_saving
import nuvio.composeapp.generated.resources.zfirst_profile_body
import nuvio.composeapp.generated.resources.zfirst_profile_continue
import nuvio.composeapp.generated.resources.zfirst_profile_name
import nuvio.composeapp.generated.resources.zfirst_profile_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Nuvio Z: a new account's first profile, instead of an empty "Who's watching?". Only a name and a
 * picture; the rest of [ProfileEditScreen] is for later, from "Manage Profiles". Creating it is all this
 * does: the gate goes on by itself once there is one profile.
 */
@Composable
internal fun FirstProfileScreen(modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val next = remember { FocusRequester() }
    val avatars by AvatarRepository.avatars.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf("") }
    var avatarId by rememberSaveable { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<StringResource?>(null) }
    val avatar = avatars.firstOrNull { it.id == avatarId } ?: avatars.firstOrNull()

    LaunchedEffect(Unit) { AvatarRepository.refreshAvatars() }

    fun create() {
        if (saving || name.isBlank()) return
        saving = true
        problem = null
        scope.launch {
            val result = try {
                ProfileRepository.createProfile(
                    name = name.trim(),
                    avatarColorHex = avatar?.bgColor ?: PROFILE_COLORS.first(),
                    avatarId = avatar?.id,
                )
            } finally {
                saving = false
            }
            problem = when (result) {
                ProfileCreationResult.Created -> null
                ProfileCreationResult.Failed -> Res.string.profile_create_failed
                ProfileCreationResult.LimitReached -> Res.string.profile_create_limit_reached
                ProfileCreationResult.SignInRequired -> Res.string.profile_create_sign_in_required
            }
        }
    }

    Box(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 28.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = 760.dp).fillMaxSize()) {
            Text(
                stringResource(Res.string.zfirst_profile_title),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(Res.string.zfirst_profile_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))
            NuvioInputField(
                value = name,
                onValueChange = { name = it },
                placeholder = stringResource(Res.string.zfirst_profile_name),
                modifier = Modifier.nuvioRemoteStart(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                // The keyboard's own "done" leads to the button, so a remote never has to cross the pictures.
                keyboardActions = KeyboardActions(
                    onDone = { if (name.isBlank() || !runCatching { next.requestFocus() }.getOrDefault(false)) focusManager.clearFocus() },
                ),
            )
            Spacer(Modifier.height(20.dp))
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                AvatarPicker(
                    avatars = avatars,
                    selectedAvatarId = avatar?.id,
                    onAvatarSelected = { avatarId = it.id },
                    modifier = Modifier.padding(4.dp),
                )
            }
            problem?.let {
                Spacer(Modifier.height(12.dp))
                Text(stringResource(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(16.dp))
            Box(Modifier.focusRequester(next), contentAlignment = Alignment.Center) {
                NuvioPrimaryButton(
                    text = stringResource(if (saving) Res.string.profile_saving else Res.string.zfirst_profile_continue),
                    enabled = name.isNotBlank() && !saving,
                    onClick = ::create,
                )
            }
        }
    }
}

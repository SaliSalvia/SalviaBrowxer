package com.salisalvia.salviabrowxer.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.salisalvia.salviabrowxer.data.local.SavedCredentialEntity
import com.salisalvia.salviabrowxer.engine.PasswordStrengthAndGenerator
import com.salisalvia.salviabrowxer.ui.i18n.LocalAppStrings
import com.salisalvia.salviabrowxer.ui.i18n.UpgradeStrings
import com.salisalvia.salviabrowxer.ui.theme.SalviaTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PasswordVaultSheet(
    credentials: List<SavedCredentialEntity>,
    vaultBiometricEnabled: Boolean,
    initialHost: String,
    decryptPassword: (SavedCredentialEntity) -> String,
    onSaveCredential: (origin: String, username: String, password: String, note: String) -> Unit,
    onDeleteCredential: (Long) -> Unit,
    onImportCsv: () -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val appStrings = LocalAppStrings.current
    val u = remember(appStrings.isPersian) { UpgradeStrings(appStrings.isPersian) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var isUnlocked by remember { mutableStateOf(!vaultBiometricEnabled) }
    val revealedMap = remember { mutableStateMapOf<Long, Boolean>() }

    val deviceAuthLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == android.app.Activity.RESULT_OK) {
                isUnlocked = true
            }
        }

    val filtered =
        remember(credentials, searchQuery) {
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) {
                credentials
            } else {
                credentials.filter {
                    it.host.lowercase().contains(q) ||
                        it.username.lowercase().contains(q) ||
                        it.origin.lowercase().contains(q)
                }
            }
        }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cosmicCardSurfaceColor(elevated = true),
        shape = SalviaTokens.Shapes.Sheet,
        scrimColor = SalviaTokens.Colors.Scrim,
        dragHandle = { SalviaSheetDragHandle() },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Key,
                    contentDescription = u.vaultTitle,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(u.vaultTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        u.vaultSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (!isUnlocked) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cosmicCardSurfaceColor(elevated = false),
                    border = BorderStroke(1.dp, cosmicHairlineColor()),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = u.vaultLockedTitle,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(u.vaultLockedTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Button(
                            onClick = {
                                val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
                                @Suppress("DEPRECATION")
                                val authIntent: Intent? = km?.createConfirmDeviceCredentialIntent(u.vaultTitle, u.vaultSubtitle)
                                if (authIntent != null) {
                                    deviceAuthLauncher.launch(authIntent)
                                } else {
                                    isUnlocked = true
                                    onShowToast(u.vaultNoDeviceAuth)
                                }
                            },
                            modifier = Modifier.testTag("vault_unlock_button"),
                        ) {
                            Text(u.vaultUnlock)
                        }
                    }
                }
            } else {
                // Actions row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { showAddDialog = true },
                        modifier = Modifier.weight(1f).testTag("vault_add_button"),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(u.vaultAdd, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            onShowToast(u.vaultImportWarning)
                            onImportCsv()
                        },
                        modifier = Modifier.weight(1f).testTag("vault_import_csv_button"),
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(u.vaultImportCsv, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                // Biometric toggle
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(cosmicCardSurfaceColor(elevated = false))
                            .border(1.dp, cosmicHairlineColor(), RoundedCornerShape(12.dp))
                            .clickable { onToggleBiometric(!vaultBiometricEnabled) }
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(u.vaultBiometricToggle, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(
                        checked = vaultBiometricEnabled,
                        onCheckedChange = onToggleBiometric,
                        modifier = Modifier.testTag("vault_biometric_switch"),
                    )
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(u.vaultSearchHint) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("vault_search_input"),
                    shape = RoundedCornerShape(14.dp),
                )

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(u.vaultEmpty, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(filtered, key = { it.id }) { item ->
                            val isRevealed = revealedMap[item.id] == true
                            val plainPass =
                                remember(item.id, item.encryptedPassword, isRevealed) {
                                    if (isRevealed) decryptPassword(item) else ""
                                }
                            CredentialRow(
                                entity = item,
                                isRevealed = isRevealed,
                                revealedPassword = plainPass,
                                u = u,
                                onToggleReveal = { revealedMap[item.id] = !isRevealed },
                                onCopy = {
                                    val decrypted = decryptPassword(item)
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("password", decrypted))
                                    onShowToast(u.vaultCopied)
                                },
                                onDelete = { onDeleteCredential(item.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddCredentialDialog(
            initialHost = initialHost,
            u = u,
            onSave = { origin, user, pass, note ->
                onSaveCredential(origin, user, pass, note)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false },
        )
    }
}

@Composable
private fun CredentialRow(
    entity: SavedCredentialEntity,
    isRevealed: Boolean,
    revealedPassword: String,
    u: UpgradeStrings,
    onToggleReveal: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
) {
    val strengthColor =
        when (entity.strengthScore) {
            0, 1 -> MaterialTheme.colorScheme.error
            2 -> Color(0xFFFFB020)
            else -> SalviaTokens.Colors.Green
        }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cosmicCardSurfaceColor(elevated = false),
        border = BorderStroke(1.dp, cosmicHairlineColor()),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = entity.host.ifBlank { entity.origin },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (entity.username.isNotBlank()) {
                        Text(
                            text = entity.username,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = onToggleReveal) {
                    Icon(
                        imageVector = if (isRevealed) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = u.vaultReveal,
                    )
                }
                IconButton(onClick = onCopy) {
                    Icon(Icons.Default.ContentCopy, contentDescription = u.vaultCopy)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = u.vaultDelete, tint = MaterialTheme.colorScheme.error)
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = if (isRevealed) revealedPassword else "••••••••••••",
                        style = MaterialTheme.typography.bodySmall.copy(letterSpacing = 1.sp),
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = u.strengthLabel(entity.strengthScore),
                    style = MaterialTheme.typography.labelSmall,
                    color = strengthColor,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun AddCredentialDialog(
    initialHost: String,
    u: UpgradeStrings,
    onSave: (String, String, String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var site by remember { mutableStateOf(initialHost) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(true) }
    var genLength by remember { mutableFloatStateOf(20f) }
    var useUpper by remember { mutableStateOf(true) }
    var useDigits by remember { mutableStateOf(true) }
    var useSymbols by remember { mutableStateOf(true) }
    val score = remember(password) { PasswordStrengthAndGenerator.score(password) }
    val strengthColor =
        when (score) {
            0, 1 -> MaterialTheme.colorScheme.error
            2 -> Color(0xFFFFB020)
            else -> SalviaTokens.Colors.Green
        }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = cosmicCardSurfaceColor(elevated = true),
        title = { Text(u.vaultAdd) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = site,
                    onValueChange = { site = it },
                    label = { Text(u.vaultSiteLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("vault_site_input"),
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text(u.vaultUserLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("vault_user_input"),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(u.vaultPasswordLabel) },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = u.vaultReveal,
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("vault_password_input"),
                )
                if (password.isNotEmpty()) {
                    LinearProgressIndicator(
                        progress = { ((score + 1) / 5f).coerceIn(0.15f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = strengthColor,
                    )
                    Text(u.strengthLabel(score), style = MaterialTheme.typography.labelSmall, color = strengthColor)
                }
                // Strong password generator controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("${u.vaultLength}: ${genLength.toInt()}", style = MaterialTheme.typography.labelMedium)
                    TextButton(
                        onClick = {
                            password =
                                PasswordStrengthAndGenerator.generate(
                                    length = genLength.toInt(),
                                    includeUpper = useUpper,
                                    includeDigits = useDigits,
                                    includeSymbols = useSymbols,
                                )
                            showPassword = true
                        },
                        modifier = Modifier.testTag("vault_generate_button"),
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(u.vaultGenerate)
                    }
                }
                Slider(value = genLength, onValueChange = { genLength = it }, valueRange = 8f..40f)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = useUpper, onClick = { useUpper = !useUpper }, label = { Text(u.vaultUpper) })
                    FilterChip(selected = useDigits, onClick = { useDigits = !useDigits }, label = { Text(u.vaultDigits) })
                    FilterChip(selected = useSymbols, onClick = { useSymbols = !useSymbols }, label = { Text(u.vaultSymbols) })
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(u.vaultNoteLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(site, username, password, note) },
                enabled = site.isNotBlank() && password.isNotEmpty(),
                modifier = Modifier.testTag("vault_save_button"),
            ) {
                Text(u.vaultSave)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(u.cancel) }
        },
    )
}

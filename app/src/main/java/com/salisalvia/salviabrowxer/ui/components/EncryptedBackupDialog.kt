package com.salisalvia.salviabrowxer.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.salisalvia.salviabrowxer.ui.i18n.LocalAppStrings
import com.salisalvia.salviabrowxer.ui.i18n.UpgradeStrings

@Composable
fun EncryptedBackupDialog(
    startInRestoreMode: Boolean = false,
    onExport: (passphrase: String, includeCredentials: Boolean) -> Unit,
    onRestore: (passphrase: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val appStrings = LocalAppStrings.current
    val u = remember(appStrings.isPersian) { UpgradeStrings(appStrings.isPersian) }
    var isRestore by remember { mutableStateOf(startInRestoreMode) }
    var passphrase by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var includePasswords by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = cosmicCardSurfaceColor(elevated = true),
        title = { Text(u.backupTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isRestore,
                        onClick = {
                            isRestore = false
                            error = null
                        },
                        label = { Text(u.backupExportTab) },
                        modifier = Modifier.testTag("backup_mode_export"),
                    )
                    FilterChip(
                        selected = isRestore,
                        onClick = {
                            isRestore = true
                            error = null
                        },
                        label = { Text(u.backupImportTab) },
                        modifier = Modifier.testTag("backup_mode_import"),
                    )
                }

                OutlinedTextField(
                    value = passphrase,
                    onValueChange = {
                        passphrase = it
                        error = null
                    },
                    label = { Text(u.backupPassphrase) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth().testTag("backup_passphrase_input"),
                )

                if (!isRestore) {
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = {
                            confirm = it
                            error = null
                        },
                        label = { Text(u.backupPassphraseConfirm) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth().testTag("backup_passphrase_confirm_input"),
                    )
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { includePasswords = !includePasswords },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = includePasswords, onCheckedChange = { includePasswords = it })
                        Text(u.backupIncludePasswords, style = MaterialTheme.typography.bodySmall)
                    }
                }

                Text(u.backupNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (passphrase.length < 8) {
                        error = u.backupPassphraseTooShort
                        return@Button
                    }
                    if (!isRestore && passphrase != confirm) {
                        error = u.backupPassphraseMismatch
                        return@Button
                    }
                    if (isRestore) onRestore(passphrase) else onExport(passphrase, includePasswords)
                },
                modifier = Modifier.testTag("backup_confirm_button"),
            ) {
                Text(if (isRestore) u.backupImportButton else u.backupExportButton)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(u.cancel) }
        },
    )
}

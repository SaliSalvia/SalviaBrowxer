package com.salisalvia.salviabrowxer.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.salisalvia.salviabrowxer.data.local.FilterSubscriptionEntity
import com.salisalvia.salviabrowxer.engine.FilterSubscriptionsCatalog
import com.salisalvia.salviabrowxer.ui.i18n.LocalAppStrings
import com.salisalvia.salviabrowxer.ui.i18n.UpgradeStrings

@Composable
fun FilterSubscriptionsDialog(
    subscriptions: List<FilterSubscriptionEntity>,
    onToggleSubscription: (Long, Boolean) -> Unit,
    onRefreshSubscription: (FilterSubscriptionEntity) -> Unit,
    onAddCustomRule: (pattern: String, isWhitelist: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val appStrings = LocalAppStrings.current
    val u = remember(appStrings.isPersian) { UpgradeStrings(appStrings.isPersian) }
    var ruleInput by remember { mutableStateOf("") }
    var ruleError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = cosmicCardSurfaceColor(elevated = true),
        title = { Text(u.filtersTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(u.filtersSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                subscriptions.forEach { sub ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = cosmicCardSurfaceColor(elevated = false),
                        border = BorderStroke(1.dp, cosmicHairlineColor()),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    sub.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = u.rulesCount(sub.ruleCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = { onRefreshSubscription(sub) },
                                modifier = Modifier.testTag("filter_refresh_${sub.id}"),
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = u.filtersRefresh, modifier = Modifier.size(20.dp))
                            }
                            Switch(
                                checked = sub.isEnabled,
                                onCheckedChange = { onToggleSubscription(sub.id, it) },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = ruleInput,
                    onValueChange = {
                        ruleInput = it
                        ruleError = null
                    },
                    placeholder = { Text(u.filtersRuleHint) },
                    singleLine = true,
                    isError = ruleError != null,
                    supportingText = ruleError?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth().testTag("filter_custom_rule_input"),
                )
                Button(
                    onClick = {
                        FilterSubscriptionsCatalog
                            .validateCustomRule(ruleInput)
                            .onSuccess { clean ->
                                onAddCustomRule(clean, clean.startsWith("@@"))
                                ruleInput = ""
                            }.onFailure { err ->
                                ruleError = err.message
                            }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("filter_add_rule_button"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(u.filtersAddRule)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(u.close) }
        },
    )
}

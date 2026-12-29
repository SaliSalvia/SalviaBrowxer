package com.salisalvia.salviabrowxer.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.salisalvia.salviabrowxer.R
import com.salisalvia.salviabrowxer.data.local.AppLanguage
import com.salisalvia.salviabrowxer.data.local.BrowserSettings
import com.salisalvia.salviabrowxer.data.local.SearchEngine
import com.salisalvia.salviabrowxer.data.local.ThemePreference
import com.salisalvia.salviabrowxer.ui.i18n.LocalAppStrings
import com.salisalvia.salviabrowxer.ui.i18n.UpgradeStrings
import com.salisalvia.salviabrowxer.ui.theme.CosmicViolet
import com.salisalvia.salviabrowxer.ui.theme.ElectricCyan
import com.salisalvia.salviabrowxer.ui.theme.SalviaTokens
import com.salisalvia.salviabrowxer.ui.theme.SapphireBlue

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingDialog(
    settings: BrowserSettings,
    onSelectTheme: (ThemePreference) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectSearchEngine: (SearchEngine) -> Unit,
    onImportPasswordsCsv: () -> Unit,
    onRestoreBackup: () -> Unit,
    onComplete: () -> Unit,
) {
    val appStrings = LocalAppStrings.current
    val u = remember(appStrings.isPersian) { UpgradeStrings(appStrings.isPersian) }
    var step by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onComplete,
        shape = RoundedCornerShape(26.dp),
        containerColor = cosmicCardSurfaceColor(elevated = true),
        icon = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(modifier = Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(id = R.drawable.salvia_prism_rings_alpha),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().alpha(0.55f),
                    )
                    Image(
                        painter = painterResource(id = R.drawable.salvia_emblem_transparent),
                        contentDescription = "SalviaBrowxer",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(72.dp),
                    )
                }
                val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f
                if (isDark) {
                    Image(
                        painter = painterResource(id = R.drawable.salvia_signature_wordmark),
                        contentDescription = "SalviaBrowxer",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.height(30.dp),
                    )
                } else {
                    Box(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0A122C).copy(alpha = 0.90f))
                                .border(0.8.dp, ElectricCyan.copy(alpha = 0.30f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.salvia_signature_wordmark),
                            contentDescription = "SalviaBrowxer",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.height(28.dp),
                        )
                    }
                }
            }
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text =
                        when (step) {
                            0 -> u.onboardStep1Title
                            1 -> u.onboardStep2Title
                            else -> u.onboardStep3Title
                        },
                    fontWeight = FontWeight.Bold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    repeat(3) { idx ->
                        val active = idx == step
                        Box(
                            modifier =
                                Modifier
                                    .height(5.dp)
                                    .width(if (active) 24.dp else 10.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) {
                                            ElectricCyan
                                        } else {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.20f)
                                        },
                                    ),
                        )
                    }
                }
            }
        },
        text = {
            AnimatedContent(
                targetState = step,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "onboarding_step",
            ) { currentStep ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (currentStep) {
                        0 -> {
                            Text(u.onboardStep1Body, style = MaterialTheme.typography.bodyMedium)
                        }

                        1 -> {
                            Text(
                                text = if (u.isFa) "زبان، ظاهر و موتور جستجو" else "Language, Theme & Search",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = settings.appLanguage == AppLanguage.PERSIAN,
                                    onClick = { onSelectLanguage(AppLanguage.PERSIAN) },
                                    label = { Text("فارسی") },
                                )
                                FilterChip(
                                    selected = settings.appLanguage == AppLanguage.ENGLISH,
                                    onClick = { onSelectLanguage(AppLanguage.ENGLISH) },
                                    label = { Text("English") },
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = settings.themePreference == ThemePreference.DARK,
                                    onClick = { onSelectTheme(ThemePreference.DARK) },
                                    label = { Text(if (u.isFa) "کیهانی" else "Cosmic") },
                                )
                                FilterChip(
                                    selected = settings.themePreference == ThemePreference.AMOLED,
                                    onClick = { onSelectTheme(ThemePreference.AMOLED) },
                                    label = { Text("AMOLED") },
                                )
                                FilterChip(
                                    selected = settings.themePreference == ThemePreference.MATERIAL_YOU,
                                    onClick = { onSelectTheme(ThemePreference.MATERIAL_YOU) },
                                    label = { Text(if (u.isFa) "پویا" else "You") },
                                )
                                FilterChip(
                                    selected = settings.themePreference == ThemePreference.LIGHT,
                                    onClick = { onSelectTheme(ThemePreference.LIGHT) },
                                    label = { Text(if (u.isFa) "روشن" else "Light") },
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = settings.searchEngine == SearchEngine.DUCKDUCKGO,
                                    onClick = { onSelectSearchEngine(SearchEngine.DUCKDUCKGO) },
                                    label = { Text("DDG") },
                                )
                                FilterChip(
                                    selected = settings.searchEngine == SearchEngine.GOOGLE,
                                    onClick = { onSelectSearchEngine(SearchEngine.GOOGLE) },
                                    label = { Text("Google") },
                                )
                                FilterChip(
                                    selected = settings.searchEngine == SearchEngine.STARTPAGE,
                                    onClick = { onSelectSearchEngine(SearchEngine.STARTPAGE) },
                                    label = { Text("Startpage") },
                                )
                            }
                        }

                        else -> {
                            Text(u.onboardStep3Body, style = MaterialTheme.typography.bodyMedium)
                            OutlinedButton(
                                onClick = onImportPasswordsCsv,
                                modifier = Modifier.fillMaxWidth().testTag("onboarding_import_csv"),
                            ) {
                                Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(u.vaultImportCsv)
                            }
                            OutlinedButton(
                                onClick = onRestoreBackup,
                                modifier = Modifier.fillMaxWidth().testTag("onboarding_restore_backup"),
                            ) {
                                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(u.backupImportButton)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (step < 2) step++ else onComplete()
                },
                modifier = Modifier.testTag("onboarding_next_finish_button"),
            ) {
                Text(if (step < 2) u.onboardNext else u.onboardFinish)
            }
        },
        dismissButton = {
            if (step > 0) {
                TextButton(onClick = { step-- }) { Text(u.onboardBack) }
            }
        },
    )
}

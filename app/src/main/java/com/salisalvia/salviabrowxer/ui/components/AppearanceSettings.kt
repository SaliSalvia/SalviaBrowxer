package com.salisalvia.salviabrowxer.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.salisalvia.salviabrowxer.engine.WebViewConfigurator
import com.salisalvia.salviabrowxer.ui.i18n.LocalAppStrings
import com.salisalvia.salviabrowxer.ui.theme.ElectricCyan
import com.salisalvia.salviabrowxer.ui.theme.JetBrainsMonoFontFamily

private const val TEXT_ZOOM_STEP = 10

/** Homepage editor; the stored value is normalized, so the field follows it after each save. */
@Composable
internal fun HomepageEditor(
    currentUrl: String,
    onSave: (String) -> Unit,
) {
    val s = LocalAppStrings.current
    var draft by remember { mutableStateOf(currentUrl) }
    // Follow the stored value after normalization without clobbering text the user is typing.
    LaunchedEffect(currentUrl) { draft = currentUrl }
    Text(
        s.settingsHomepageTitle,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
    )
    Text(
        s.settingsHomepageSub,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OutlinedTextField(
        value = draft,
        onValueChange = { draft = it },
        label = { Text(s.settingsHomepageHint) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("homepage_input"),
    )
    Button(
        onClick = { onSave(draft) },
        enabled = draft.trim() != currentUrl,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_homepage_button"),
    ) {
        Text(s.settingsSaveHomepage)
    }
}

/** Page text zoom; the value is applied to WebView settings, so it is committed on release. */
@Composable
internal fun TextZoomSetting(
    percent: Int,
    onPercentChange: (Int) -> Unit,
) {
    val s = LocalAppStrings.current
    var draft by remember(percent) { mutableFloatStateOf(percent.toFloat()) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                s.settingsTextZoomTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                s.settingsTextZoomSub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = "${draft.toInt()}%",
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
            color = ElectricCyan,
        )
    }
    val minZoom = WebViewConfigurator.MIN_TEXT_ZOOM_PERCENT
    val maxZoom = WebViewConfigurator.MAX_TEXT_ZOOM_PERCENT
    Slider(
        value = draft,
        onValueChange = { draft = it },
        onValueChangeFinished = { onPercentChange(draft.toInt()) },
        valueRange = minZoom.toFloat()..maxZoom.toFloat(),
        steps = (maxZoom - minZoom) / TEXT_ZOOM_STEP - 1,
        // TalkBack otherwise announces only "50%, slider" with no clue what it controls.
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("text_zoom_slider")
                .semantics { contentDescription = s.settingsTextZoomTitle },
    )
}

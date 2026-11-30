package com.vexel.studio.ui.effects

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vexel.studio.domain.effects.EffectPresets
import com.vexel.studio.domain.model.EffectParameters
import com.vexel.studio.domain.model.EffectPresetId
import com.vexel.studio.ui.theme.VexelColors

@Composable
fun EffectsPanel(
    selectedPresetPreview: EffectPresetId,
    activePresetId: EffectPresetId,
    effectParameters: EffectParameters,
    onSelectPreset: (EffectPresetId) -> Unit,
    onApplyEffect: () -> Unit,
    onIntensityChange: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onToggleBeatSync: (Boolean) -> Unit,
    onReset: () -> Unit
) {
    Surface(
        color = VexelColors.SurfaceCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, VexelColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "ONE-TAP PRESETS",
                    style = MaterialTheme.typography.labelMedium
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onReset) {
                        Text("Reset", color = VexelColors.SecondaryText)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Button(
                        onClick = onApplyEffect,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VexelColors.Accent,
                            contentColor = VexelColors.MainBackground
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "APPLY EFFECT",
                            style = MaterialTheme.typography.labelMedium,
                            color = VexelColors.MainBackground,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(EffectPresets.all, key = { it.id.name }) { preset ->
                    val isSelected = preset.id == selectedPresetPreview
                    val isActive = preset.id == activePresetId
                    Surface(
                        color = if (isSelected) VexelColors.ElevatedSurface else VexelColors.MainBackground,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) VexelColors.Accent else VexelColors.Border
                        ),
                        modifier = Modifier
                            .width(136.dp)
                            .clickable { onSelectPreset(preset.id) }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = preset.id.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected || isActive) VexelColors.PrimaryText else VexelColors.SecondaryText,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (isActive) "Active" else preset.id.description,
                                style = MaterialTheme.typography.labelMedium,
                                color = VexelColors.SecondaryText,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Intensity Slider
            ParameterSliderRow(
                label = "Intensity",
                valueText = "${(effectParameters.intensity * 100).toInt()}%",
                value = effectParameters.intensity,
                valueRange = 0f..1f,
                onValueChange = onIntensityChange
            )

            // Speed Slider
            ParameterSliderRow(
                label = "Speed",
                valueText = String.format("%.2fx", effectParameters.speed),
                value = effectParameters.speed,
                valueRange = 0.25f..2.5f,
                onValueChange = onSpeedChange
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Beat Synchronization",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VexelColors.SecondaryText
                )
                Switch(
                    checked = effectParameters.beatSync,
                    onCheckedChange = onToggleBeatSync,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = VexelColors.MainBackground,
                        checkedTrackColor = VexelColors.Accent,
                        uncheckedThumbColor = VexelColors.SecondaryText,
                        uncheckedTrackColor = VexelColors.ElevatedSurface
                    )
                )
            }
        }
    }
}

@Composable
private fun ParameterSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = VexelColors.SecondaryText
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium,
                color = VexelColors.PrimaryText
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = VexelColors.Accent,
                activeTrackColor = VexelColors.Accent,
                inactiveTrackColor = VexelColors.Border
            )
        )
    }
}

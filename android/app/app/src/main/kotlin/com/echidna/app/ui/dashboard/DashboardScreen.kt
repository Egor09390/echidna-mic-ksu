package com.echidna.app.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.echidna.app.model.EffectModule
import com.echidna.app.ui.components.AudioMetersCard
import com.echidna.app.ui.components.EngineStatusCard
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onOpenInstall: () -> Unit = {},
    onOpenWhitelist: () -> Unit = {},
) {
    val masterEnabled by viewModel.masterEnabled.collectAsStateWithLifecycle()
    val bypass by viewModel.bypass.collectAsStateWithLifecycle()
    val activePreset by viewModel.activePreset.collectAsStateWithLifecycle()
    val engineStatus by viewModel.engineStatus.collectAsStateWithLifecycle()
    val metrics by viewModel.metrics.collectAsStateWithLifecycle()
    val whitelistBindings by viewModel.whitelistBindings.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current

    val enabledAppsCount = whitelistBindings.whitelist.count { it.value }
    val compressor = activePreset.modules.filterIsInstance<EffectModule.Compressor>().firstOrNull()
        ?: EffectModule.Compressor(
            enabled = true,
            mode = EffectModule.CompressorMode.MANUAL,
            thresholdDb = -32f,
            ratio = 3.5f,
            kneeDb = 6f,
            attackMs = 10f,
            releaseMs = 200f,
            makeupGainDb = 10f,
        )
    val gate = activePreset.modules.filterIsInstance<EffectModule.Gate>().firstOrNull()
        ?: EffectModule.Gate(false, -55f, 5f, 150f, 3f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        MasterControlCard(
            enabled = masterEnabled,
            onToggle = { checked ->
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.setMaster(checked)
            }
        )

        EngineStatusCard(
            status = engineStatus,
            masterEnabled = masterEnabled,
            bypass = bypass
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FilledTonalButton(
                onClick = onOpenWhitelist,
                modifier = Modifier.weight(1f)
            ) {
                Icon(imageVector = Icons.Filled.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (enabledAppsCount > 0) "Apps ($enabledAppsCount)" else "Select Apps")
            }
            OutlinedButton(
                onClick = onOpenInstall,
                modifier = Modifier.weight(1f)
            ) {
                Icon(imageVector = Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (engineStatus.nativeInstalled) "Module OK" else "Install Module")
            }
        }

        AudioMetersCard(metrics = metrics, active = engineStatus.active)

        MicBoostCard(
            compressor = compressor,
            onToggle = viewModel::toggleCompressor,
            onChange = viewModel::updateCompressor
        )

        NoiseGateCard(
            gate = gate,
            onToggle = viewModel::toggleGate,
            onChange = viewModel::updateGate
        )

        Button(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.triggerPanic()
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(imageVector = Icons.Filled.Bolt, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = "Panic — Bypass Engine", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun MasterControlCard(enabled: Boolean, onToggle: (Boolean) -> Unit) {
    val container by animateColorAsState(
        targetValue = if (enabled) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        animationSpec = tween(400),
        label = "masterContainer"
    )
    val accent = if (enabled) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = container)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            IconBadge(accent = accent)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Mic Boost",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = accent
                )
                Text(
                    text = if (enabled) "Active for selected apps" else "Disabled — mic untouched",
                    style = MaterialTheme.typography.bodyMedium,
                    color = accent.copy(alpha = 0.8f)
                )
            }
            Switch(checked = enabled, onCheckedChange = onToggle)
        }
    }
}

@Composable
private fun IconBadge(accent: Color) {
    Column(
        modifier = Modifier
            .size(48.dp)
            .background(accent.copy(alpha = 0.15f), CircleShape),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Filled.GraphicEq,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(28.dp)
        )
    }
}

@Composable
private fun MicBoostCard(
    compressor: EffectModule.Compressor,
    onToggle: (Boolean) -> Unit,
    onChange: (EffectModule.CompressorMode, Float, Float, Float, Float, Float, Float) -> Unit,
) {
    var showAdvanced by remember { mutableStateOf(false) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Gain & Compressor (AGC)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Boosts quiet voice and levels loud peaks",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = compressor.enabled, onCheckedChange = onToggle)
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (compressor.mode == EffectModule.CompressorMode.MANUAL) {
                    Button(onClick = {}) { Text("Manual") }
                    OutlinedButton(
                        onClick = {
                            onChange(
                                EffectModule.CompressorMode.AUTO,
                                compressor.thresholdDb,
                                compressor.ratio,
                                compressor.kneeDb,
                                compressor.attackMs,
                                compressor.releaseMs,
                                compressor.makeupGainDb,
                            )
                        }
                    ) { Text("Auto") }
                } else {
                    OutlinedButton(
                        onClick = {
                            onChange(
                                EffectModule.CompressorMode.MANUAL,
                                compressor.thresholdDb,
                                compressor.ratio,
                                compressor.kneeDb,
                                compressor.attackMs,
                                compressor.releaseMs,
                                compressor.makeupGainDb,
                            )
                        }
                    ) { Text("Manual") }
                    Button(onClick = {}) { Text("Auto") }
                }
            }

            MicSliderRow(
                label = "Boost (Makeup Gain)",
                value = compressor.makeupGainDb,
                range = 0f..24f,
                unit = "dB",
                enabled = compressor.enabled && compressor.mode == EffectModule.CompressorMode.MANUAL,
            ) {
                onChange(
                    compressor.mode,
                    compressor.thresholdDb,
                    compressor.ratio,
                    compressor.kneeDb,
                    compressor.attackMs,
                    compressor.releaseMs,
                    it,
                )
            }

            MicSliderRow(
                label = "Threshold",
                value = compressor.thresholdDb,
                range = -60f..-5f,
                unit = "dB",
                enabled = compressor.enabled,
            ) {
                onChange(
                    compressor.mode,
                    it,
                    compressor.ratio,
                    compressor.kneeDb,
                    compressor.attackMs,
                    compressor.releaseMs,
                    compressor.makeupGainDb,
                )
            }

            MicSliderRow(
                label = "Ratio",
                value = compressor.ratio,
                range = 1.2f..6f,
                unit = ":1",
                decimal = true,
                enabled = compressor.enabled,
            ) {
                onChange(
                    compressor.mode,
                    compressor.thresholdDb,
                    it,
                    compressor.kneeDb,
                    compressor.attackMs,
                    compressor.releaseMs,
                    compressor.makeupGainDb,
                )
            }

            TextButton(onClick = { showAdvanced = !showAdvanced }) {
                Text(if (showAdvanced) "Hide advanced" else "Advanced (Knee / Attack / Release)")
            }

            AnimatedVisibility(visible = showAdvanced) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MicSliderRow(
                        label = "Knee",
                        value = compressor.kneeDb,
                        range = 0f..12f,
                        unit = "dB",
                        enabled = compressor.enabled,
                    ) {
                        onChange(
                            compressor.mode,
                            compressor.thresholdDb,
                            compressor.ratio,
                            it,
                            compressor.attackMs,
                            compressor.releaseMs,
                            compressor.makeupGainDb,
                        )
                    }
                    MicSliderRow(
                        label = "Attack",
                        value = compressor.attackMs,
                        range = 1f..50f,
                        unit = "ms",
                        enabled = compressor.enabled,
                    ) {
                        onChange(
                            compressor.mode,
                            compressor.thresholdDb,
                            compressor.ratio,
                            compressor.kneeDb,
                            it,
                            compressor.releaseMs,
                            compressor.makeupGainDb,
                        )
                    }
                    MicSliderRow(
                        label = "Release",
                        value = compressor.releaseMs,
                        range = 20f..500f,
                        unit = "ms",
                        enabled = compressor.enabled,
                    ) {
                        onChange(
                            compressor.mode,
                            compressor.thresholdDb,
                            compressor.ratio,
                            compressor.kneeDb,
                            compressor.attackMs,
                            it,
                            compressor.makeupGainDb,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoiseGateCard(
    gate: EffectModule.Gate,
    onToggle: (Boolean) -> Unit,
    onChange: (Float, Float, Float, Float) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Noise Gate",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Keep OFF for quiet speech; enable only to mute room hum",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = gate.enabled, onCheckedChange = onToggle)
            }
            AnimatedVisibility(visible = gate.enabled) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MicSliderRow(
                        label = "Gate Threshold",
                        value = gate.thresholdDb,
                        range = -80f..-20f,
                        unit = "dB",
                        enabled = gate.enabled,
                    ) {
                        onChange(it, gate.attackMs, gate.releaseMs, gate.hysteresisDb)
                    }
                }
            }
        }
    }
}

@Composable
private fun MicSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    unit: String,
    decimal: Boolean = false,
    enabled: Boolean = true,
    onValueChange: (Float) -> Unit,
) {
    val formatted = if (decimal) {
        String.format("%.1f%s", value, unit)
    } else {
        "${value.roundToInt()} $unit".trim()
    }
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = formatted,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            enabled = enabled
        )
    }
}

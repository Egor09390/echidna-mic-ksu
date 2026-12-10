package com.echidna.app.ui.dashboard

import androidx.lifecycle.ViewModel
import com.echidna.app.data.ControlStateRepository
import com.echidna.app.model.DspMetrics
import com.echidna.app.model.EffectModule
import com.echidna.app.model.EngineStatus
import com.echidna.app.model.LatencyMode
import com.echidna.app.model.Preset
import com.echidna.app.model.WhitelistBindings
import kotlinx.coroutines.flow.StateFlow

class DashboardViewModel : ViewModel() {
    private val repo = ControlStateRepository

    val masterEnabled: StateFlow<Boolean> = repo.masterEnabled
    val bypass: StateFlow<Boolean> = repo.bypass
    val activePreset: StateFlow<Preset> = repo.activePreset
    val latencyMode: StateFlow<LatencyMode> = repo.latencyMode
    val sidetoneEnabled: StateFlow<Boolean> = repo.sidetoneEnabled
    val sidetoneLevel: StateFlow<Float> = repo.sidetoneLevel
    val engineStatus: StateFlow<EngineStatus> = repo.engineStatus
    val metrics: StateFlow<DspMetrics> = repo.metrics
    val presets: StateFlow<List<Preset>> = repo.presets
    val whitelistBindings: StateFlow<WhitelistBindings> = repo.whitelistBindings

    fun toggleMaster() = repo.toggleMaster()

    fun setMaster(enabled: Boolean) = repo.setMasterEnabled(enabled)

    fun selectPreset(presetId: String) = repo.selectPreset(presetId)

    fun cyclePreset() = repo.cyclePreset()

    fun setLatencyMode(mode: LatencyMode) = repo.setLatencyMode(mode)

    fun setSidetoneEnabled(enabled: Boolean) = repo.setSidetoneEnabled(enabled)

    fun setSidetone(levelDb: Float) = repo.updateSidetone(levelDb)

    fun triggerPanic() = repo.triggerPanic()

    fun toggleCompressor(enabled: Boolean) {
        updateOrAddCompressor { it.copy(enabled = enabled) }
    }

    fun updateCompressor(
        mode: EffectModule.CompressorMode,
        threshold: Float,
        ratio: Float,
        knee: Float,
        attack: Float,
        release: Float,
        makeup: Float,
    ) {
        updateOrAddCompressor {
            it.copy(
                mode = mode,
                thresholdDb = threshold,
                ratio = ratio,
                kneeDb = knee,
                attackMs = attack,
                releaseMs = release,
                makeupGainDb = makeup,
            )
        }
    }

    fun toggleGate(enabled: Boolean) {
        updateOrAddGate { it.copy(enabled = enabled) }
    }

    fun updateGate(threshold: Float, attack: Float, release: Float, hysteresis: Float) {
        updateOrAddGate {
            it.copy(
                thresholdDb = threshold,
                attackMs = attack,
                releaseMs = release,
                hysteresisDb = hysteresis,
            )
        }
    }

    private fun updateOrAddCompressor(transform: (EffectModule.Compressor) -> EffectModule.Compressor) {
        val preset = activePreset.value
        val existing = preset.modules.filterIsInstance<EffectModule.Compressor>().firstOrNull()
        val updated = transform(
            existing ?: EffectModule.Compressor(
                enabled = true,
                mode = EffectModule.CompressorMode.MANUAL,
                thresholdDb = -32f,
                ratio = 3.5f,
                kneeDb = 6f,
                attackMs = 10f,
                releaseMs = 200f,
                makeupGainDb = 10f,
            )
        )
        val modules = if (existing != null) {
            preset.modules.map { if (it is EffectModule.Compressor) updated else it }
        } else {
            preset.modules + updated
        }
        repo.updatePreset(preset.copy(modules = modules))
    }

    private fun updateOrAddGate(transform: (EffectModule.Gate) -> EffectModule.Gate) {
        val preset = activePreset.value
        val existing = preset.modules.filterIsInstance<EffectModule.Gate>().firstOrNull()
        val updated = transform(
            existing ?: EffectModule.Gate(
                enabled = false,
                thresholdDb = -55f,
                attackMs = 5f,
                releaseMs = 150f,
                hysteresisDb = 3f,
            )
        )
        val modules = if (existing != null) {
            preset.modules.map { if (it is EffectModule.Gate) updated else it }
        } else {
            listOf(updated) + preset.modules
        }
        repo.updatePreset(preset.copy(modules = modules))
    }
}

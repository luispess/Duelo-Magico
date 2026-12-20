package com.example.game.ui

import android.app.Application
import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.audio.MagicAudioEngine
import com.example.game.engine.MobaSimulation
import com.example.game.model.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MobaGameViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("duelo_magico_stats", Context.MODE_PRIVATE)
    val audio = MagicAudioEngine()
    val simulation = MobaSimulation(audio)

    private val _screen = MutableStateFlow(AppScreen.HOME)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _selectedChampion = MutableStateFlow(ChampionsData.HARRY)
    val selectedChampion: StateFlow<ChampionDef> = _selectedChampion.asStateFlow()

    private val _hud = MutableStateFlow(HudSnapshot())
    val hud: StateFlow<HudSnapshot> = _hud.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _careerStats = MutableStateFlow(loadStats())
    val careerStats: StateFlow<PlayerCareerStats> = _careerStats.asStateFlow()

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<GameSettings> = _settings.asStateFlow()

    private val _showScoreboard = MutableStateFlow(false)
    val showScoreboard: StateFlow<Boolean> = _showScoreboard.asStateFlow()

    private val _showSettings = MutableStateFlow(false)
    val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

    private var rootViewRef: View? = null

    init {
        applySettingsToSimulation(_settings.value)
        simulation.onHaptic = { level ->
            rootViewRef?.post {
                val flag = if (level >= 2) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.KEYBOARD_TAP
                rootViewRef?.performHapticFeedback(flag)
            }
        }
        simulation.onMatchFinished = { won, kills ->
            val current = _careerStats.value
            val updated = PlayerCareerStats(
                matchesPlayed = current.matchesPlayed + 1,
                wins = current.wins + if (won) 1 else 0,
                totalKills = current.totalKills + kills,
                bestKills = maxOf(current.bestKills, kills)
            )
            _careerStats.value = updated
            saveStats(updated)
            _showScoreboard.value = false
            _showSettings.value = false
            _screen.value = AppScreen.MATCH_END
        }

        viewModelScope.launch {
            while (true) {
                if (_screen.value == AppScreen.PLAYING || _screen.value == AppScreen.MATCH_END) {
                    val snap = simulation.buildHudSnapshot()
                    _hud.value = snap
                }
                delay(33L)
            }
        }
    }

    fun attachView(view: View) {
        rootViewRef = view
    }

    fun openChampionSelect() {
        audio.playCast(1.0f)
        simulation.setScreenMode(AppScreen.CHAMPION_SELECT)
        _screen.value = AppScreen.CHAMPION_SELECT
    }

    fun selectChampion(def: ChampionDef) {
        audio.playCast(1.15f)
        _selectedChampion.value = def
        simulation.selectChampion(def.id)
    }

    fun startBattle() {
        _showScoreboard.value = false
        _showSettings.value = false
        simulation.startMatch(_selectedChampion.value.id)
        _hud.value = simulation.buildHudSnapshot()
        _screen.value = AppScreen.PLAYING
    }

    fun backToHome() {
        audio.playCast(0.9f)
        _showScoreboard.value = false
        _showSettings.value = false
        simulation.setScreenMode(AppScreen.HOME)
        _screen.value = AppScreen.HOME
    }

    fun togglePause() {
        if (_screen.value != AppScreen.PLAYING) return
        _showScoreboard.value = false
        _showSettings.value = false
        simulation.isPaused = !simulation.isPaused
        _hud.value = simulation.buildHudSnapshot()
    }

    fun toggleScoreboard() {
        if (_screen.value != AppScreen.PLAYING) return
        _showSettings.value = false
        _showScoreboard.value = !_showScoreboard.value
    }

    fun toggleSettings() {
        _showScoreboard.value = false
        _showSettings.value = !_showSettings.value
    }

    fun toggleHdUltra() {
        val next = _settings.value.copy(hdUltra = !_settings.value.hdUltra)
        updateSettings(next)
    }

    fun toggleShowFps() {
        val next = _settings.value.copy(showFps = !_settings.value.showFps)
        updateSettings(next)
    }

    fun setCameraZoom(zoom: CameraZoomLevel) {
        val next = _settings.value.copy(cameraZoom = zoom)
        updateSettings(next)
    }

    private fun updateSettings(next: GameSettings) {
        _settings.value = next
        applySettingsToSimulation(next)
        saveSettings(next)
    }

    private fun applySettingsToSimulation(s: GameSettings) {
        simulation.hdUltra = s.hdUltra
        simulation.cameraZoom = s.cameraZoom
        simulation.autoTargetMinionFirst = s.autoTargetMinionFirst
    }

    fun toggleMute() {
        val next = !_isMuted.value
        _isMuted.value = next
        audio.isMuted = next
    }

    fun setJoystick(x: Float, y: Float) {
        simulation.joyX = x
        simulation.joyY = y
    }

    fun setBasicAttackHeld(held: Boolean, mode: AttackTargetMode = AttackTargetMode.AUTO) {
        simulation.basicAttackHeld = held
        if (held) simulation.playerTriggerBasicAttack(mode)
    }

    fun triggerTargetedAttack(mode: AttackTargetMode) {
        simulation.playerTriggerBasicAttack(mode)
    }

    fun updateSkillAim(slot: SkillSlot, dragX: Float, dragY: Float, cancelling: Boolean) {
        simulation.updateSkillAim(slot, dragX, dragY, cancelling)
    }

    fun releaseSkillAim(slot: SkillSlot) {
        simulation.releaseSkillAim(slot)
    }

    fun castSkill(slot: SkillSlot) {
        simulation.playerCastSkill(slot)
    }

    fun castFlash() {
        simulation.playerCastFlash()
    }

    fun castHealSpell() {
        simulation.playerCastHealSpell()
    }

    fun recallToBase() {
        simulation.playerRecall()
    }

    fun sendPing(type: PingType) {
        simulation.sendPing(type)
    }

    fun sendMinimapPing(nx: Float, nz: Float) {
        simulation.sendMinimapPing(nx, nz)
    }

    fun buyUpgrade(id: String) {
        simulation.playerBuyUpgrade(id)
    }

    private fun loadStats(): PlayerCareerStats = PlayerCareerStats(
        matchesPlayed = prefs.getInt("matches", 0),
        wins = prefs.getInt("wins", 0),
        totalKills = prefs.getInt("kills", 0),
        bestKills = prefs.getInt("best_kills", 0)
    )

    private fun saveStats(stats: PlayerCareerStats) {
        prefs.edit()
            .putInt("matches", stats.matchesPlayed)
            .putInt("wins", stats.wins)
            .putInt("kills", stats.totalKills)
            .putInt("best_kills", stats.bestKills)
            .apply()
    }

    private fun loadSettings(): GameSettings {
        val zoomName = prefs.getString("camera_zoom", CameraZoomLevel.DEFAULT.name)
        val zoom = CameraZoomLevel.entries.firstOrNull { it.name == zoomName } ?: CameraZoomLevel.DEFAULT
        return GameSettings(
            hdUltra = prefs.getBoolean("hd_ultra", true),
            showFps = prefs.getBoolean("show_fps", true),
            cameraZoom = zoom
        )
    }

    private fun saveSettings(s: GameSettings) {
        prefs.edit()
            .putBoolean("hd_ultra", s.hdUltra)
            .putBoolean("show_fps", s.showFps)
            .putString("camera_zoom", s.cameraZoom.name)
            .apply()
    }

    override fun onCleared() {
        super.onCleared()
        audio.release()
    }
}

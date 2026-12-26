package com.javacombat.app.ui.app

import android.content.Context
import android.view.View
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.javacombat.app.audio.Haptics
import com.javacombat.app.audio.SoundEngine
import com.javacombat.app.data.JavaCombatRepository
import com.javacombat.app.model.ArenaLevel
import com.javacombat.app.model.CurriculumData
import com.javacombat.app.model.ExamPaper
import com.javacombat.app.model.GradeResult
import com.javacombat.app.model.Question
import com.javacombat.app.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
    MAP("地图"),
    MICRO("微课"),
    ARENA("战场"),
    TRIAL("试炼"),
    GRIMOIRE("魔典"),
}

data class TrialLaunchRequest(
    val seq: Int,
    val unitId: Int? = null,
    val type: String? = null,
    val dueOnly: Boolean = false,
    val paper: ExamPaper? = null,
)

class AppViewModel(
    val repository: JavaCombatRepository,
    val sound: SoundEngine,
) : ViewModel() {
    val ready: StateFlow<Boolean> = repository.ready
    val curriculum: StateFlow<CurriculumData> = repository.curriculum
    val arenas: StateFlow<List<ArenaLevel>> = repository.arenas
    val questions: StateFlow<List<Question>> = repository.questions
    val papers: StateFlow<List<ExamPaper>> = repository.papers
    val labs = repository.labs
    val questionProgress = repository.questionProgress
    val levelProgress = repository.levelProgress
    val favoriteCardIds = repository.favoriteCardIds
    val examAttempts = repository.examAttempts
    val radar = repository.radar
    val dueQuestions = repository.dueQuestions
    val favorites = repository.favorites
    val wrongKps = repository.wrongKps

    val profile: StateFlow<UserProfile> = repository.profileFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserProfile())

    private val _currentTab = MutableStateFlow(AppTab.MAP)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _showAssistant = MutableStateFlow(false)
    val showAssistant: StateFlow<Boolean> = _showAssistant.asStateFlow()

    private val _activeMicroUnitId = MutableStateFlow(1)
    val activeMicroUnitId: StateFlow<Int> = _activeMicroUnitId.asStateFlow()

    private val _activeMicroCardId = MutableStateFlow<String?>(null)
    val activeMicroCardId: StateFlow<String?> = _activeMicroCardId.asStateFlow()

    private val _activeArenaId = MutableStateFlow("arena-1-1")
    val activeArenaId: StateFlow<String> = _activeArenaId.asStateFlow()

    private val _trialLaunch = MutableStateFlow<TrialLaunchRequest?>(null)
    val trialLaunch: StateFlow<TrialLaunchRequest?> = _trialLaunch.asStateFlow()

    private val _arenaImeVisible = MutableStateFlow(false)
    val arenaImeVisible: StateFlow<Boolean> = _arenaImeVisible.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private var launchSeq = 0

    init {
        viewModelScope.launch {
            repository.initialize()
        }
        viewModelScope.launch {
            profile.collect { p ->
                sound.enabled = p.soundEnabled
                Haptics.enabled = p.hapticsEnabled
            }
        }
    }

    fun selectTab(tab: AppTab, view: View? = null) {
        if (_currentTab.value == tab) return
        sound.play(SoundEngine.Sfx.TICK)
        view?.let { Haptics.tap(it) }
        _currentTab.value = tab
    }

    fun setAssistantVisible(visible: Boolean, view: View? = null) {
        sound.play(if (visible) SoundEngine.Sfx.MODAL_OPEN else SoundEngine.Sfx.MODAL_CLOSE)
        view?.let { Haptics.tap(it) }
        _showAssistant.value = visible
    }

    fun setArenaImeVisible(visible: Boolean) {
        _arenaImeVisible.value = visible
    }

    fun openMicro(unitId: Int, cardId: String? = null) {
        sound.play(SoundEngine.Sfx.PAGE_TURN)
        _activeMicroUnitId.value = unitId
        _activeMicroCardId.value = cardId
        _currentTab.value = AppTab.MICRO
        viewModelScope.launch { repository.prefs.setLastUnit(unitId) }
    }

    fun openArena(arenaId: String) {
        sound.play(SoundEngine.Sfx.CLICK)
        _activeArenaId.value = arenaId
        _currentTab.value = AppTab.ARENA
        viewModelScope.launch { repository.prefs.setLastArena(arenaId) }
    }

    fun openTrial(unitId: Int? = null, type: String? = null, dueOnly: Boolean = false, paper: ExamPaper? = null) {
        sound.play(SoundEngine.Sfx.ATTACK)
        launchSeq += 1
        _trialLaunch.value = TrialLaunchRequest(
            seq = launchSeq,
            unitId = unitId,
            type = type,
            dueOnly = dueOnly,
            paper = paper,
        )
        _currentTab.value = AppTab.TRIAL
    }

    fun toggleSound() {
        val next = !profile.value.soundEnabled
        sound.enabled = next
        if (next) sound.play(SoundEngine.Sfx.CLICK)
        viewModelScope.launch { repository.prefs.setSoundEnabled(next) }
    }

    fun toggleHaptics() {
        val next = !profile.value.hapticsEnabled
        Haptics.enabled = next
        viewModelScope.launch { repository.prefs.setHapticsEnabled(next) }
    }

    fun toggleFavoriteCard(cardId: String, unitId: Int, view: View? = null) {
        viewModelScope.launch {
            val fav = repository.toggleFavoriteCard(cardId, unitId)
            sound.play(if (fav) SoundEngine.Sfx.GEM else SoundEngine.Sfx.TICK)
            view?.let { Haptics.confirm(it) }
            showToast(if (fav) "已收藏到封印魔典" else "已取消收藏")
        }
    }

    fun setLastCard(cardId: String, unitId: Int) {
        _activeMicroUnitId.value = unitId
        _activeMicroCardId.value = cardId
        viewModelScope.launch { repository.prefs.setLastCard(cardId, unitId) }
    }

    fun clearWrongQueue(view: View? = null) {
        viewModelScope.launch {
            repository.clearWrongQueue()
            sound.play(SoundEngine.Sfx.CLEAR)
            view?.let { Haptics.confirm(it) }
            showToast("错题记录已清空（XP、通关与收藏已保留）")
        }
    }

    suspend fun answerQuestion(
        question: Question,
        userAnswer: String?,
        usedHint: Boolean = false,
        selfRating: String? = null,
        forceCorrect: Boolean? = null,
    ): GradeResult = repository.recordQuestionAnswer(question, userAnswer, usedHint, selfRating, forceCorrect)

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    companion object {
        fun create(context: Context): AppViewModel {
            val repo = JavaCombatRepository(context.applicationContext)
            val sound = SoundEngine(context.applicationContext)
            return AppViewModel(repo, sound)
        }
    }
}

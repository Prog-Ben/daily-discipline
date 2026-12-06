package com.daily.discipline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.daily.discipline.data.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Owns the first-launch flow: the welcome tour and the demo choice.
 *
 * - [completed] is null until the stored values have been read once, so
 *   the UI can wait for them instead of flashing the tour (or the main
 *   screen) before knowing which one to show.
 * - [completeOnboarding] records completion — called when the user
 *   finishes the tour or skips it.
 * - [replayOnboarding] clears completion, for the "Replay
 *   introduction" row in Settings (brief section 13). The Activity
 *   observes [completed] and shows the tour again.
 * - [demoChoiceMade] is null until read once; it becomes true when the
 *   user picks "Explore the demo" or "Start with a clean workspace"
 *   ([markDemoChoiceMade]).
 *
 * Upgrading users never see either screen: both states OR with
 * [SettingsStore.isSeeded], which is true for anyone who already used
 * the app before this step existed. The tour and the demo choice are
 * for a first launch, and an upgrade is not a first launch.
 *
 * The OR is read once, in [init], and then frozen in the StateFlows.
 * That matters: on a fresh install the main ViewModel seeds the 15
 * default habits almost immediately after launch, which flips
 * isSeeded to true — but the read here happens before that write can
 * land (both are queued on the main thread from the same onCreate,
 * and the seed write strictly follows the seed read), so a fresh
 * install still sees false and still gets the tour and the choice.
 */
class OnboardingViewModel(
    private val settings: SettingsStore
) : ViewModel() {

    private val _completed = MutableStateFlow<Boolean?>(null)
    val completed: StateFlow<Boolean?> = _completed.asStateFlow()

    private val _demoChoiceMade = MutableStateFlow<Boolean?>(null)
    val demoChoiceMade: StateFlow<Boolean?> = _demoChoiceMade.asStateFlow()

    init {
        viewModelScope.launch {
            // Read once and freeze: see the class KDoc for why the
            // seeded check must not be re-read later.
            val alreadyAUser = settings.isSeeded()
            _completed.value = settings.isOnboardingCompleted() || alreadyAUser
            _demoChoiceMade.value = settings.isDemoChoiceMade() || alreadyAUser
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            settings.setOnboardingCompleted(true)
            _completed.value = true
        }
    }

    fun replayOnboarding() {
        viewModelScope.launch {
            settings.setOnboardingCompleted(false)
            _completed.value = false
        }
    }

    fun markDemoChoiceMade() {
        viewModelScope.launch {
            settings.setDemoChoiceMade(true)
            _demoChoiceMade.value = true
        }
    }
}

class OnboardingViewModelFactory(
    private val settings: SettingsStore
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(OnboardingViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return OnboardingViewModel(settings) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

package com.artiuillab.tieryourlife.core.settings

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Whether a card with the person's own words has its corner folded, and when they chose it, here or elsewhere. */
data class NoteCornerSetting(val shown: Boolean, val changedAt: Long)

/** This device's choice, kept by the account as [ColourChoice] is. Null until there is one, which is shown. */
@Singleton
class NoteCornerChoice internal constructor(private val preferences: AppPreferences, private val now: () -> Long) {

    @Inject
    constructor(preferences: AppPreferences) : this(preferences, System::currentTimeMillis)

    private val state = MutableStateFlow(preferences.noteCorner())
    val current: StateFlow<NoteCornerSetting?> = state.asStateFlow()

    private val choices = MutableSharedFlow<NoteCornerSetting>(extraBufferCapacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val chosen: Flow<NoteCornerSetting> = choices

    fun choose(shown: Boolean) {
        val setting = NoteCornerSetting(shown, now())
        adopt(setting)
        choices.tryEmit(setting)
    }

    /** The account's choice, when it was made later than this device's. */
    fun adopt(setting: NoteCornerSetting) {
        if (setting == state.value) return
        preferences.setNoteCorner(setting)
        state.value = setting
    }
}

package com.artiuillab.tieryourlife

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.core.settings.NoteCornerChoice
import com.artiuillab.tieryourlife.core.settings.NoteCornerSetting
import com.artiuillab.tieryourlife.core.theme.layout.BoardLayoutMemory

/** The pool's layout as this device last left it: read once, written through, and observed by the board as state. */
internal class PreferencesBoardLayoutMemory(private val preferences: AppPreferences, private val noteCorner: NoteCornerChoice) : BoardLayoutMemory {
    private var collapsed by mutableStateOf(preferences.poolColumnCollapsed())
    private var dockRows by mutableStateOf(preferences.poolDockRows())
    private var oneByOne by mutableStateOf(preferences.oneCardAtATime())
    private var names by mutableStateOf(preferences.namesOnCards())
    private var corner by mutableStateOf(noteCorner.current.value.isShown())

    override var poolColumnCollapsed: Boolean?
        get() = collapsed
        set(value) {
            collapsed = value
            preferences.setPoolColumnCollapsed(value)
        }

    override var poolDockRows: Int
        get() = dockRows
        set(value) {
            dockRows = value
            preferences.setPoolDockRows(value)
        }

    override var oneCardAtATime: Boolean
        get() = oneByOne
        set(value) {
            oneByOne = value
            preferences.setOneCardAtATime(value)
        }

    override var namesOnCards: Boolean
        get() = names
        set(value) {
            names = value
            preferences.setNamesOnCards(value)
        }

    override var cornerOnCards: Boolean
        get() = corner
        set(value) {
            corner = value
            noteCorner.choose(value)
        }

    /** For as long as the app is drawn: the account may bring the choice made on another device. */
    suspend fun followNoteCorner(): Nothing = noteCorner.current.collect { corner = it.isShown() }

    private fun NoteCornerSetting?.isShown() = this?.shown ?: true
}

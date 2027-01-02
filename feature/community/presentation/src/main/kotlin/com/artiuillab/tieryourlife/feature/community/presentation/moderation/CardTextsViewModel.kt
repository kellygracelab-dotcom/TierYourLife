package com.artiuillab.tieryourlife.feature.community.presentation.moderation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.feature.community.domain.model.StaffCardText
import com.artiuillab.tieryourlife.feature.community.domain.repository.StaffCardTexts
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface CardTextsState {
    data object Loading : CardTextsState
    data object Failed : CardTextsState
    data class Ready(val texts: List<StaffCardText>) : CardTextsState
}

/** The words on the cards of new and reported lists, read as each comes on the screen. */
@HiltViewModel
class CardTextsViewModel @Inject constructor(private val texts: StaffCardTexts) : ViewModel() {
    private val mutable = MutableStateFlow<Map<String, CardTextsState>>(emptyMap())
    val state: StateFlow<Map<String, CardTextsState>> = mutable.asStateFlow()

    private val reading = mutableMapOf<String, Job>()

    fun read(listId: String) {
        if (mutable.value[listId].let { it is CardTextsState.Ready || it is CardTextsState.Loading }) return
        mutable.update { it + (listId to CardTextsState.Loading) }
        reading[listId] = viewModelScope.launch {
            val read = texts.of(listId).fold({ CardTextsState.Ready(it) }, { CardTextsState.Failed })
            mutable.update { it + (listId to read) }
        }
    }

    /** The queues are asked again, and the lists in them may have changed. */
    fun forget() {
        reading.values.forEach { it.cancel() }
        reading.clear()
        mutable.value = emptyMap()
    }
}

/** What [CardTextsViewModel] has, handed to the queues. */
class CardTextsQueue(val state: Map<String, CardTextsState> = emptyMap(), val onRead: (String) -> Unit = {})

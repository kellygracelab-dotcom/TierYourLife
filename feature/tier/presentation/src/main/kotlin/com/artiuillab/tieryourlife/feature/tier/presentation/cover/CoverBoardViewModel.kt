package com.artiuillab.tieryourlife.feature.tier.presentation.cover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

/** What reading the board open on the cover came to. */
sealed interface CoverBoardRead {
    data object Reading : CoverBoardRead
    data class Ready(val list: TierList) : CoverBoardRead

    /** Not there any more: deleted on the phone. */
    data class Gone(val id: Long) : CoverBoardRead

    /** The read failed; the board may well be there. */
    data class Failed(val id: Long) : CoverBoardRead
}

/** The one board open on the cover, read whole when it opens: the cover's lists are summaries without cards. */
@HiltViewModel
class CoverBoardViewModel @Inject constructor(private val repository: TierRepository) : ViewModel() {

    private val _board = MutableStateFlow<CoverBoardRead>(CoverBoardRead.Reading)
    val board: StateFlow<CoverBoardRead> = _board.asStateFlow()

    fun load(id: Long) {
        // A failure is not kept on screen while the board is read again.
        if ((_board.value as? CoverBoardRead.Failed)?.id == id) _board.value = CoverBoardRead.Reading
        viewModelScope.launch {
            runSuspendCatching { repository.getTierListById(id) }
                .onSuccess { _board.value = if (it != null) CoverBoardRead.Ready(it) else CoverBoardRead.Gone(id) }
                .onFailure {
                    Timber.w(it, "Reading the board open on the cover failed")
                    _board.value = CoverBoardRead.Failed(id)
                }
        }
    }
}

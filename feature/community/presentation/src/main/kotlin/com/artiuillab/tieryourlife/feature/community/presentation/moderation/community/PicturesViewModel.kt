package com.artiuillab.tieryourlife.feature.community.presentation.moderation.community

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artiuillab.tieryourlife.feature.community.domain.model.PictureLook
import com.artiuillab.tieryourlife.feature.community.domain.model.Section
import com.artiuillab.tieryourlife.feature.community.domain.model.SectionStatus
import com.artiuillab.tieryourlife.feature.community.domain.model.Topic
import com.artiuillab.tieryourlife.feature.community.domain.repository.AdminPictures
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.repository.SectionPictures
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.tier.domain.repository.CatalogueSearchRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The Pictures tab: every approved section, then the topics of the one chosen, each with how its picture looks. */
sealed interface PicturesState {
    data object Loading : PicturesState
    data object Failed : PicturesState
    data class Ready(
        val sections: List<Section>,
        val chosen: String?,
        /** Null while the chosen section's topics are on their way. */
        val topics: List<Topic>?,
        /** By address; null for one the server does not keep or could not read, absent while not yet asked. */
        val looks: Map<String, PictureLook?> = emptyMap(),
    ) : PicturesState
}

@HiltViewModel
class PicturesViewModel @Inject constructor(
    private val community: CommunityRepository,
    private val admin: AdminPictures,
    pictures: SectionPictures,
    search: CatalogueSearchRepository,
) : ViewModel() {
    private val mutable = MutableStateFlow<PicturesState>(PicturesState.Loading)
    val state: StateFlow<PicturesState> = mutable.asStateFlow()

    private val said = Channel<AdminNews>(Channel.BUFFERED)
    val news: Flow<AdminNews> = said.receiveAsFlow()

    internal val window = PictureWindowModel(viewModelScope, pictures, admin, search) {
        said.trySend(AdminNews(R.string.admin_pictures_saved))
        load()
    }

    private var reading: Job? = null

    fun load() {
        reading?.cancel()
        reading = viewModelScope.launch {
            val sections = community.sections().getOrNull()?.filter { it.status == SectionStatus.Approved }
            if (sections == null) {
                if (mutable.value !is PicturesState.Ready) mutable.value = PicturesState.Failed
                return@launch
            }
            val before = mutable.value as? PicturesState.Ready
            val chosen = before?.chosen?.takeIf { id -> sections.any { it.id == id } } ?: sections.firstOrNull()?.id
            mutable.value = PicturesState.Ready(sections, chosen, before?.topics?.takeIf { before.chosen == chosen }, before?.looks.orEmpty())
            look(sections.mapNotNull { it.pictureUrl })
            chosen?.let { readTopics(it) }
        }
    }

    fun choose(section: String) {
        val ready = mutable.value as? PicturesState.Ready ?: return
        if (ready.chosen == section) return
        mutable.value = ready.copy(chosen = section, topics = null)
        viewModelScope.launch { readTopics(section) }
    }

    private suspend fun readTopics(section: String) {
        val topics = admin.topicsOf(section).getOrDefault(emptyList())
        mutable.update { state -> if (state is PicturesState.Ready && state.chosen == section) state.copy(topics = topics) else state }
        look(topics.mapNotNull { it.pictureUrl })
    }

    /** Each picture is looked at once, when it first shows. */
    private suspend fun look(urls: List<String>) {
        val asked = (mutable.value as? PicturesState.Ready)?.looks.orEmpty()
        val fresh = urls.filterNot { it in asked }.distinct().takeIf { it.isNotEmpty() } ?: return
        val looks = admin.lookAt(fresh).getOrNull() ?: return
        mutable.update { state -> if (state is PicturesState.Ready) state.copy(looks = state.looks + looks) else state }
    }
}

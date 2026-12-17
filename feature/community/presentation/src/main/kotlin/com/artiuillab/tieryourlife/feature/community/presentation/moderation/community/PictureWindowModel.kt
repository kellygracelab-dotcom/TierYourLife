package com.artiuillab.tieryourlife.feature.community.presentation.moderation.community

import com.artiuillab.tieryourlife.feature.community.domain.model.PictureChange
import com.artiuillab.tieryourlife.feature.community.domain.model.PictureTooSmall
import com.artiuillab.tieryourlife.feature.community.domain.model.ReadyPicture
import com.artiuillab.tieryourlife.feature.community.domain.model.Section
import com.artiuillab.tieryourlife.feature.community.domain.model.Topic
import com.artiuillab.tieryourlife.feature.community.domain.repository.AdminPictures
import com.artiuillab.tieryourlife.feature.community.domain.repository.PictureSize
import com.artiuillab.tieryourlife.feature.community.domain.repository.SectionPictures
import com.artiuillab.tieryourlife.feature.community.presentation.propose.middleSaid
import com.artiuillab.tieryourlife.feature.tier.domain.model.CatalogueItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import com.artiuillab.tieryourlife.feature.tier.domain.repository.CatalogueSearchRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Whose picture the window changes; [name] as the tab shows it. */
sealed interface PictureTarget {
    val name: String
    val url: String?
    val focus: CoverFocus?
    val places: List<PicturePlace>

    data class OfSection(val section: Section, override val name: String) : PictureTarget {
        override val url: String? get() = section.pictureUrl
        override val focus: CoverFocus? get() = section.pictureFocus
        override val places: List<PicturePlace> get() = SECTION_PLACES
    }

    data class OfTopic(val topic: Topic) : PictureTarget {
        override val name: String get() = topic.name
        override val url: String? get() = topic.pictureUrl
        override val focus: CoverFocus? get() = topic.pictureFocus
        override val places: List<PicturePlace> get() = TOPIC_PLACES
    }
}

/** Why the window says no. */
sealed interface PictureTrouble {
    data class TooSmall(val width: Int, val height: Int) : PictureTrouble
    data object NotAPicture : PictureTrouble
    data object NotSaved : PictureTrouble
    data object SearchFailed : PictureTrouble
}

/** Find a picture: what is typed and what came; [found] null before the first search. */
data class Finding(val query: String, val found: List<CatalogueItem>? = null, val busy: Boolean = false)

/**
 * The picture window (BRIEF v2, section 3; after-2b): the picture kept, or a
 * new one made ready on this phone, with the point that stays in view.
 */
data class PictureWindow(
    val target: PictureTarget,
    val fresh: ReadyPicture? = null,
    /** The page a found picture came from, for a topic's credit. */
    val link: String? = null,
    val focus: CoverFocus? = target.focus,
    val trouble: PictureTrouble? = null,
    val readying: Boolean = false,
    val saving: Boolean = false,
    val finding: Finding? = null,
) {
    val shown: String? get() = fresh?.uri ?: target.url
    val changed: Boolean get() = fresh != null || focus != target.focus
}

/**
 * What the window does: a new picture is made ready at once and uploaded
 * only on Save, like the website's; [saved] then reads the tab again.
 */
internal class PictureWindowModel(
    private val scope: CoroutineScope,
    private val pictures: SectionPictures,
    private val admin: AdminPictures,
    private val search: CatalogueSearchRepository,
    private val saved: () -> Unit,
) {
    private val mutable = MutableStateFlow<PictureWindow?>(null)
    val window: StateFlow<PictureWindow?> = mutable.asStateFlow()

    fun open(target: PictureTarget) {
        mutable.value = PictureWindow(target)
    }

    fun close() {
        if (mutable.value?.saving != true) mutable.value = null
    }

    /** A picked photo or a found picture's address; [link] the page it was found on. */
    fun take(source: String, link: String?) {
        mutable.update { it?.copy(readying = true, trouble = null) }
        scope.launch {
            pictures.ready(source).fold(
                onSuccess = { ready ->
                    val start = PictureSize(ready.width, ready.height).middleSaid()
                    mutable.update { it?.copy(fresh = ready, link = link, focus = start, readying = false, finding = null) }
                },
                onFailure = { failure ->
                    val trouble = (failure as? PictureTooSmall)?.let { PictureTrouble.TooSmall(it.width, it.height) } ?: PictureTrouble.NotAPicture
                    mutable.update { it?.copy(trouble = trouble, readying = false) }
                },
            )
        }
    }

    fun move(focus: CoverFocus) {
        mutable.update { it?.copy(focus = focus) }
    }

    /** Use the old one: the picture and focus the window opened with. */
    fun useOld() {
        mutable.update { it?.let { window -> PictureWindow(window.target) } }
    }

    /** Find a picture opens with the name typed in, and closes again. */
    fun find(query: String?) {
        mutable.update { window ->
            window?.copy(finding = query?.let { typed -> window.finding?.copy(query = typed) ?: Finding(typed) }, trouble = null)
        }
    }

    fun searchNow() {
        val finding = mutable.value?.finding?.takeIf { it.query.trim().length >= MIN_QUERY && !it.busy } ?: return
        mutable.update { it?.copy(finding = finding.copy(busy = true)) }
        scope.launch {
            val found = search.search(finding.query.trim(), languageTag = null, page = 1)
                .map { page -> page.items.filter { it.imageUrl != null } }
            mutable.update { window ->
                window?.copy(
                    finding = window.finding?.copy(found = found.getOrDefault(emptyList()), busy = false),
                    trouble = PictureTrouble.SearchFailed.takeIf { found.isFailure },
                )
            }
        }
    }

    fun save() {
        val window = mutable.value?.takeIf { it.changed && !it.saving } ?: return
        mutable.value = window.copy(saving = true, trouble = null)
        scope.launch {
            val done = runCatching {
                val pictureId = window.fresh?.let { pictures.uploadReady(it.uri).getOrThrow() }
                val change = PictureChange(pictureId, window.link.takeIf { pictureId != null }, window.focus)
                when (val target = window.target) {
                    is PictureTarget.OfSection -> admin.changeSection(target.section.id, change)
                    is PictureTarget.OfTopic -> admin.changeTopic(target.topic.id, change)
                }.getOrThrow()
            }
            if (done.isSuccess) {
                mutable.value = null
                saved()
            } else {
                mutable.update { it?.copy(saving = false, trouble = PictureTrouble.NotSaved) }
            }
        }
    }

    private companion object {
        const val MIN_QUERY = 2
    }
}

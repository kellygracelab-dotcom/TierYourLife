package com.artiuillab.tieryourlife.feature.community.domain.model

import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus

/** What a person sends to propose a section (`POST lists/sections/proposals`). */
data class SectionProposal(
    val name: String,
    /** One of [SectionSymbols.ALL]. */
    val icon: String,
    /** The whole picture, already in this person's own folder. */
    val pictureId: String,
    /** The approved section their lists live in until a moderator decides. */
    val fileUnder: String,
    /** Where the picture was placed in the tile's frame (Proxy #269); null for the middle. */
    val pictureFocus: CoverFocus? = null,
)

/** What the server says of a name before anything is sent (`GET lists/sections/name-check`). */
sealed interface SectionNameCheck {
    data object Free : SectionNameCheck

    /** Another section, or another waiting proposal, already goes by it. */
    data class Taken(val id: String?) : SectionNameCheck

    /** Too short, too long, or without a letter or digit. */
    data object Bad : SectionNameCheck
}

/** Why a proposal was refused, each in terms a screen can explain. */
sealed interface ProposalError {
    data object BadName : ProposalError

    data class NameTaken(val id: String?) : ProposalError

    data object BadIcon : ProposalError

    data object BadFileUnder : ProposalError

    /** The place in the picture is out of the server's range: the picture stays, to be moved and sent again. */
    data object BadFocus : ProposalError

    data class BadPicture(val why: PictureProblem) : ProposalError

    /** Three of this person's proposals already wait for a moderator. */
    data object TooManyPending : ProposalError

    /** Ten proposals in the last day, however they ended. */
    data object TooManyToday : ProposalError

    /** Null for a ban with no end. */
    data class Banned(val untilMillis: Long?) : ProposalError

    data object NotSignedIn : ProposalError

    /** No answer, or one nobody wrote copy for: nothing was lost and it may be tried again. */
    data object Failed : ProposalError
}

enum class PictureProblem(val id: String) {
    Missing("missing"),
    NotImage("not_image"),
    TooSmall("too_small"),
    ;

    companion object {
        fun fromId(id: String?): PictureProblem = entries.firstOrNull { it.id == id } ?: NotImage
    }
}

class ProposalRefused(val error: ProposalError) : Exception(error.toString())

/** How many proposals one person may have waiting at once. */
const val MAX_PENDING_SECTIONS = 3

/** The longest name a section may have, in characters. */
const val MAX_SECTION_NAME = 24

/**
 * The part of a picture a section shows, as fractions of the picture's own
 * width and height: the same numbers whatever size it is decoded at.
 */
data class PictureCrop(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

/**
 * A section's or a topic's picture: at least 960 × 600, any shape since 17.12.2026 (Proxy #268), sent whole
 * at 1600 on its long side; each place shows a part of it by its focus, the home tile at 16:10 ([ASPECT]).
 */
object SectionPictureSize {
    const val ASPECT = 1.6f
    const val MIN_WIDTH = 960
    const val MIN_HEIGHT = 600
    const val LONG_SIDE = 1600
}

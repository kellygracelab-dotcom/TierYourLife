package com.artiuillab.tieryourlife.feature.community.domain.repository

import com.artiuillab.tieryourlife.feature.community.domain.model.AdminCounts
import com.artiuillab.tieryourlife.feature.community.domain.model.BanLength
import com.artiuillab.tieryourlife.feature.community.domain.model.CommunityPage
import com.artiuillab.tieryourlife.feature.community.domain.model.FeedSort
import com.artiuillab.tieryourlife.feature.community.domain.model.FollowState
import com.artiuillab.tieryourlife.feature.community.domain.model.Following
import com.artiuillab.tieryourlife.feature.community.domain.model.ModerationReport
import com.artiuillab.tieryourlife.feature.community.domain.model.Moderator
import com.artiuillab.tieryourlife.feature.community.domain.model.NotesSent
import com.artiuillab.tieryourlife.feature.community.domain.model.NotesToSend
import com.artiuillab.tieryourlife.feature.community.domain.model.OpenedFrom
import com.artiuillab.tieryourlife.feature.community.domain.model.PendingTopic
import com.artiuillab.tieryourlife.feature.community.domain.model.ProposalError
import com.artiuillab.tieryourlife.feature.community.domain.model.PublicationKind
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.RankingsPage
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportReason
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportSubject
import com.artiuillab.tieryourlife.feature.community.domain.model.Section
import com.artiuillab.tieryourlife.feature.community.domain.model.SectionLookup
import com.artiuillab.tieryourlife.feature.community.domain.model.SectionNameCheck
import com.artiuillab.tieryourlife.feature.community.domain.model.SectionProposal
import com.artiuillab.tieryourlife.feature.community.domain.model.ShownRanking
import com.artiuillab.tieryourlife.feature.community.domain.model.SuggestedAuthor
import com.artiuillab.tieryourlife.feature.community.domain.model.Topic
import com.artiuillab.tieryourlife.feature.community.domain.model.Withdrawal
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

interface CommunityRepository {

    /**
     * One page of the published feed. [query] is a prefix match on the title,
     * [author] the uid whose lists to show; both narrow, neither is required.
     * [after] is the cursor the page before handed back.
     */
    suspend fun feed(
        /** A section id. */
        category: String? = null,
        query: String? = null,
        author: String? = null,
        after: String? = null,
        sort: FeedSort = FeedSort.Recent,
        following: Boolean = false,
        /** One topic's lists only. */
        topic: String? = null,
    ): Result<CommunityPage>

    /**
     * New from the community: people's lists out lately that the server found
     * worth a place at the top, a dozen at most, newest first. One answer, no pages.
     */
    suspend fun fresh(): Result<List<PublishedListSummary>>

    /** Fails for a guest: guests are swept away later, and a following list on one would be a promise we delete. */
    suspend fun follow(authorUid: String): Result<Unit>

    suspend fun unfollow(authorUid: String): Result<Unit>

    /** Whether this person follows that author, and how many people do. */
    suspend fun followState(authorUid: String): Result<FollowState>

    /** Whom and what this person follows, with names and faces, for the strip above the feed and the list that unfollows. */
    suspend fun following(): Result<Following>

    /** Approved topics: those starting with [query], or the biggest, within [section] if given. */
    suspend fun topics(query: String? = null, section: String? = null): Result<List<Topic>>

    /** Everything this person proposed, whatever became of it; the waiting ones first. */
    suspend fun myTopics(): Result<List<Topic>>

    suspend fun topic(id: String): Result<Topic>

    /** Every section this person may see, with its counts, in the server's order (§4). Screens read them through [SectionCatalog]. */
    suspend fun sections(): Result<List<Section>>

    /** One section by its id, for a link or a list whose section the kept list does not know. */
    suspend fun section(id: String): Result<SectionLookup>

    suspend fun followSection(id: String): Result<Unit>

    suspend fun unfollowSection(id: String): Result<Unit>

    /** Whether a name is free for a new section, as the server compares names. */
    suspend fun checkSectionName(name: String): Result<SectionNameCheck>

    /**
     * Asked before a proposal's picture goes up: null when one more proposal
     * would be taken now, else the refusal it would meet. Fails as
     * [com.artiuillab.tieryourlife.feature.community.domain.model.ProposalRefused] when the server refuses to say.
     */
    suspend fun proposalRefusal(): Result<ProposalError?>

    /** The new section, waiting. Refusals come as [com.artiuillab.tieryourlife.feature.community.domain.model.ProposalRefused]. */
    suspend fun proposeSection(proposal: SectionProposal): Result<Section>

    /** Withdraws a waiting proposal, or puts away the notice of a declined or merged one. */
    suspend fun withdrawProposal(id: String): Result<Withdrawal>

    /** Fails for a guest, like following an author. */
    suspend fun followTopic(id: String): Result<Unit>

    suspend fun unfollowTopic(id: String): Result<Unit>

    /** Tells the server a search found nothing anywhere: only the words are kept, not who typed them. */
    suspend fun reportSearchMiss(query: String): Result<Unit>

    /** The queue of proposed topics. Fails for everyone but a moderator. */
    suspend fun pendingTopics(): Result<List<PendingTopic>>

    /** Places the topic in a section and moves its lists there. */
    suspend fun approveTopic(id: String, section: String): Result<Topic>

    suspend fun renameTopic(id: String, name: String): Result<Topic>

    /** Folds one topic into another, lists and all. */
    suspend fun mergeTopic(id: String, into: String): Result<Topic>

    /** The label disappears from its lists; the lists stay where they are. */
    suspend fun rejectTopic(id: String): Result<Topic>

    /** A moderator moves a list; with a topic, the section is the topic's. */
    suspend fun moveList(publishedId: String, category: String, topicId: String?): Result<Unit>

    /** Fails for everyone but the owner, which is also how the app learns who that is. */
    suspend fun moderators(): Result<List<Moderator>>

    suspend fun appointModerator(uid: String, name: String?, photoUrl: String?): Result<Unit>

    suspend fun removeModerator(uid: String): Result<Unit>

    /** For somebody who follows nobody yet: drawn from the lists people have taken most, the only standing anybody has here. */
    suspend fun suggestedAuthors(): Result<List<SuggestedAuthor>>

    /** What the popular ordering counts. Once per person; saying it twice changes nothing. */
    suspend fun noteTaken(publishedId: String): Result<Unit>

    /** Readers' own placings of this list's cards: most liked first, newer first among equals, this reader's in its place. */
    suspend fun rankings(listId: String, after: String? = null): Result<RankingsPage>

    /**
     * A saved copy of [listId] as this person's ranking of it, cards they added
     * included (SPEC list-flow К3). Fails with a
     * [com.artiuillab.tieryourlife.feature.community.domain.model.PublishRefused]
     * that names why, in the board's words.
     */
    suspend fun showBoardInRankings(board: TierList, listId: String, expectedOwnerUid: String): Result<ShownRanking> =
        Result.failure(UnsupportedOperationException("showBoardInRankings"))

    /** Likes [uid]'s placing of that list, or takes the like back; answers whether it is liked now. Fails with [com.artiuillab.tieryourlife.feature.community.domain.model.LikeRefused]. */
    suspend fun likeRanking(listId: String, uid: String, like: Boolean): Result<Boolean>

    /** Takes this person's ranking of that list down. */
    suspend fun withdrawRanking(listId: String): Result<Unit>

    /**
     * Shows this person's placing of somebody else's list to others, or
     * changes the one shown. [rows] are the tiers' cards left to right, by
     * position among the list's items; [arrangement] says where each card
     * went, for a server that does not read rows yet. A refusal is a RankingRefused.
     */
    suspend fun showMyRanking(
        listId: String,
        arrangement: List<Int?>,
        rows: List<List<Int>>,
        tierLabels: List<String>,
    ): Result<ShownRanking>

    /** As the server has it, not as this phone remembers: a list survives the phone that published it. */
    suspend fun myPublished(): Result<List<PublishedListSummary>>

    /**
     * Version-bound positional write; old test/alternative implementations
     * retain their original method. The cards this reader added go with it:
     * from [board], their saved copy of the list, or else the ones their
     * ranking already has (SPEC list-flow К3).
     */
    suspend fun showMyRankingVersioned(
        listId: String,
        arrangement: List<Int?>,
        rows: List<List<Int>>,
        tierLabels: List<String>,
        version: Long?,
        expectedOwnerUid: String? = null,
        board: TierList? = null,
    ): Result<ShownRanking> = showMyRanking(listId, arrangement, rows, tierLabels)

    /** A read-only preflight, including guests, without uploading pictures or publishing. */
    suspend fun classifyPublication(list: TierList): Result<PublicationKind> =
        Result.failure(UnsupportedOperationException("Publication preflight is not available"))

    /** A list that is not there any more fails with [com.artiuillab.tieryourlife.feature.community.domain.model.ListGone]. */
    suspend fun open(id: String): Result<PublishedList>

    /** The same, telling the server where the reader opened it from. */
    suspend fun open(id: String, from: OpenedFrom?): Result<PublishedList> = open(id)

    /**
     * Answers with the stored id and a record of what was sent, so the board can
     * tell later whether it moved on. A board with a previous id replaces that snapshot.
     */
    suspend fun publish(list: TierList): Result<Published>

    /** An explicit public action remains bound to the account that confirmed it. */
    suspend fun publishOwned(list: TierList, expectedOwnerUid: String): Result<Published> = publish(list)

    /**
     * [publishOwned] with the press it answers: one [updateKey] per press of
     * Update, the same when that press is sent again, so the server writes it once.
     */
    suspend fun publishOwned(list: TierList, expectedOwnerUid: String, updateKey: String?): Result<Published> =
        publishOwned(list, expectedOwnerUid)

    /** The same with the words of its cards; the answer about them is in [Published.notes]. */
    suspend fun publishOwned(list: TierList, expectedOwnerUid: String, updateKey: String?, notes: NotesToSend?): Result<Published> =
        publishOwned(list, expectedOwnerUid, updateKey)

    /**
     * The base of a list out without one, asked quietly (Proxy 14.12): an
     * Update with no base is answered «unchanged», with the revision to keep,
     * when the board says what the list says, and is never written. Null for
     * anything else, which waits for its author's own Update.
     */
    suspend fun learnBase(list: TierList, expectedOwnerUid: String): Long? = null

    suspend fun unpublish(publishedId: String): Result<Unit>

    /**
     * Copies one of this person's own pictures where the community can see it: a face cannot live in the folder only they may read.
     * [upload]: a photo from the device, which becomes the account's photo; a card's picture never does.
     */
    suspend fun makeFace(pictureId: String, upload: Boolean = false): Result<String>

    /** A snapshot freezes what was ranked, not who ranked it. */
    suspend fun refreshAuthor(): Result<Unit>

    /** Files a complaint for a person to read. Nothing comes down on its own. */
    suspend fun report(publishedId: String, reason: ReportReason, note: String?): Result<Unit>

    /** Files a complaint about a person or their ranking. Nothing comes down on its own either. */
    suspend fun report(subject: ReportSubject, reason: ReportReason, note: String?): Result<Unit>

    /**
     * Complaints waiting to be read. Fails for everyone but the one person
     * allowed to read them, which is also how the app finds out who that is.
     */
    suspend fun reports(): Result<List<ModerationReport>>

    suspend fun pendingLists(staffUid: String): Result<List<PublishedListSummary>>

    suspend fun approveList(id: String, staffUid: String): Result<Unit>

    /** «Approve, not for the home page»: approved, and kept off New, Featured and the general feed in one call. */
    suspend fun approveListOffHome(id: String, staffUid: String): Result<Unit>

    /** One request, not two: no moment in which the list is gone and the author not yet answered for. */
    suspend fun takeDown(publishedId: String, ban: BanLength? = null): Result<Unit>

    /** Closes the complaints about a list and leaves the list alone. */
    suspend fun dismissReports(publishedId: String): Result<Unit>

    /** What waits for staff; null when the server turns this account away, which is how the app learns it is not staff. */
    suspend fun adminCounts(): Result<AdminCounts?> = Result.success(null)
}

/** What came back from publishing: where it lives, what went, and the topic it was filed under once the server named it. */
data class Published(
    val id: String,
    val fingerprint: String,
    val topicId: String? = null,
    /** Named when the list sits in a topic the board did not know of, such as one a moderator moved it into. */
    val topicName: String? = null,
    /** True when the server kept it as this person's ranking of [id] rather than as a list of its own. */
    val ranking: Boolean = false,
    /** True when the list was kept but is held for a moderator: out of the feed, its link closed to others. */
    val underReview: Boolean = false,
    /** Pictures from other sites the server left out: their cards went without art. */
    val droppedPictures: Int = 0,
    /** True when the list waits for approval before the feed; anyone with its link sees it already. */
    val awaitingApproval: Boolean = false,
    /** True when this Update of a list people see waits for staff: they see it as it was meanwhile. */
    val updateUnderReview: Boolean = false,
    /** The list's revision now, the board's next baseRevision; null from a server that does not say. */
    val revision: Long? = null,
    /** The list already said what was sent: nothing was written, and the board is up to date. */
    val unchanged: Boolean = false,
    /** What became of the words sent with it; null when none of this was said. */
    val notes: NotesSent? = null,
)

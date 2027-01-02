package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.core.network.ExpectedUser
import com.artiuillab.tieryourlife.core.network.ExpectedUserMismatch
import com.artiuillab.tieryourlife.feature.community.data.remote.api.CommunityApi
import com.artiuillab.tieryourlife.feature.community.data.remote.api.NotedCardsDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.AppointModeratorRequestDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.ApproveListRequestDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.BasedOnDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.ModerationReportDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.MoveListRequestDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PendingTopicDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedIdDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedItemDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedListDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedListSummaryDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedTierDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.ReportRequestDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.ReportTargetDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.SearchMissDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.SectionProposalDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.ShowRankingRequestDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.SubjectReportRequestDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.TakeDownRequestDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.TopicDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.TopicMergeRequestDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.TopicNameRequestDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.TopicSectionRequestDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.toAdminCounts
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.toDomain
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.toDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.toFocus
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.toJson
import com.artiuillab.tieryourlife.feature.community.data.remote.isPictureUnchecked
import com.artiuillab.tieryourlife.feature.community.data.remote.isPicturesCheckedToday
import com.artiuillab.tieryourlife.feature.community.data.remote.isTurnedAway
import com.artiuillab.tieryourlife.feature.community.data.remote.likeRefusal
import com.artiuillab.tieryourlife.feature.community.data.remote.proposalError
import com.artiuillab.tieryourlife.feature.community.data.remote.proxyCode
import com.artiuillab.tieryourlife.feature.community.data.remote.proxyRevision
import com.artiuillab.tieryourlife.feature.community.data.remote.rankingRefusal
import com.artiuillab.tieryourlife.feature.community.data.remote.refusalError
import com.artiuillab.tieryourlife.feature.community.data.remote.toWithdrawal
import com.artiuillab.tieryourlife.feature.community.domain.model.AdminCounts
import com.artiuillab.tieryourlife.feature.community.domain.model.AdultTopic
import com.artiuillab.tieryourlife.feature.community.domain.model.BanLength
import com.artiuillab.tieryourlife.feature.community.domain.model.BasedOn
import com.artiuillab.tieryourlife.feature.community.domain.model.CommunityPage
import com.artiuillab.tieryourlife.feature.community.domain.model.EditorialAuthors
import com.artiuillab.tieryourlife.feature.community.domain.model.FaceRefused
import com.artiuillab.tieryourlife.feature.community.domain.model.FeedSort
import com.artiuillab.tieryourlife.feature.community.domain.model.FollowState
import com.artiuillab.tieryourlife.feature.community.domain.model.FollowedAuthor
import com.artiuillab.tieryourlife.feature.community.domain.model.FollowedSection
import com.artiuillab.tieryourlife.feature.community.domain.model.Following
import com.artiuillab.tieryourlife.feature.community.domain.model.LikeRefused
import com.artiuillab.tieryourlife.feature.community.domain.model.ListGone
import com.artiuillab.tieryourlife.feature.community.domain.model.ListTranslations
import com.artiuillab.tieryourlife.feature.community.domain.model.ModerationReport
import com.artiuillab.tieryourlife.feature.community.domain.model.Moderator
import com.artiuillab.tieryourlife.feature.community.domain.model.NotedCards
import com.artiuillab.tieryourlife.feature.community.domain.model.NotesToSend
import com.artiuillab.tieryourlife.feature.community.domain.model.OpenedFrom
import com.artiuillab.tieryourlife.feature.community.domain.model.PendingTopic
import com.artiuillab.tieryourlife.feature.community.domain.model.PicturesCheckedToday
import com.artiuillab.tieryourlife.feature.community.domain.model.ProposalError
import com.artiuillab.tieryourlife.feature.community.domain.model.ProposalRefused
import com.artiuillab.tieryourlife.feature.community.domain.model.PublicationKind
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishRefused
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedList
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import com.artiuillab.tieryourlife.feature.community.domain.model.RankingRefused
import com.artiuillab.tieryourlife.feature.community.domain.model.RankingsPage
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportReason
import com.artiuillab.tieryourlife.feature.community.domain.model.ReportSubject
import com.artiuillab.tieryourlife.feature.community.domain.model.Section
import com.artiuillab.tieryourlife.feature.community.domain.model.SectionLookup
import com.artiuillab.tieryourlife.feature.community.domain.model.SectionNameCheck
import com.artiuillab.tieryourlife.feature.community.domain.model.SectionProposal
import com.artiuillab.tieryourlife.feature.community.domain.model.ShownRanking
import com.artiuillab.tieryourlife.feature.community.domain.model.SuggestedAuthor
import com.artiuillab.tieryourlife.feature.community.domain.model.TooManyFollowed
import com.artiuillab.tieryourlife.feature.community.domain.model.Topic
import com.artiuillab.tieryourlife.feature.community.domain.model.TopicStatus
import com.artiuillab.tieryourlife.feature.community.domain.model.UpdateReview
import com.artiuillab.tieryourlife.feature.community.domain.model.Withdrawal
import com.artiuillab.tieryourlife.feature.community.domain.model.isOwnList
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.repository.Published
import com.artiuillab.tieryourlife.feature.community.domain.repository.newUpdateKey
import com.artiuillab.tieryourlife.feature.tier.domain.model.ListCategory
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.cardTitleAsRead
import com.artiuillab.tieryourlife.feature.tier.domain.sync.OwnPictures
import com.google.firebase.auth.FirebaseAuth
import retrofit2.HttpException
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RetrofitCommunityRepository @Inject constructor(
    private val api: CommunityApi,
    private val pictures: OwnPictures,
    private val auth: FirebaseAuth,
) : CommunityRepository {

    /** Whose proposals are whose: the server names the proposer, never "yours". */
    private val me: String? get() = auth.currentUser?.uid

    override suspend fun feed(
        category: String?,
        query: String?,
        author: String?,
        after: String?,
        sort: FeedSort,
        following: Boolean,
        topic: String?,
    ): Result<CommunityPage> = attempt("Reading the community feed") {
        val page = api.feed(
            category = category,
            query = query?.takeIf { it.isNotBlank() },
            author = author,
            after = after,
            sort = sort.id,
            // Sent only when wanted: an ordinary feed carries no parameter
            // the server has to read as false.
            following = "1".takeIf { following },
            topic = topic,
        )
        CommunityPage(
            lists = page.lists.map { it.toSummary(me) },
            nextCursor = page.nextCursor,
            followingNobody = page.followingNobody,
        )
    }

    override suspend fun fresh(): Result<List<PublishedListSummary>> = attempt("Reading what is new from the community") {
        api.fresh().lists.map { it.toSummary(me) }
    }

    override suspend fun follow(authorUid: String): Result<Unit> = attempt("Following an author") {
        refusedOverTheLimit { api.follow(authorUid) }
    }

    override suspend fun unfollow(authorUid: String): Result<Unit> = attempt("Unfollowing an author") {
        api.unfollow(authorUid)
    }

    override suspend fun followState(authorUid: String): Result<FollowState> =
        attempt("Reading whether an author is followed") {
            val state = api.followState(authorUid)
            FollowState(following = state.following)
        }

    override suspend fun following(): Result<Following> =
        attempt("Reading who and what is followed") {
            val answer = api.following()
            Following(
                authors = answer.authors.map { FollowedAuthor(uid = it.uid, name = it.name, photoUrl = it.photoUrl) },
                topics = answer.topics.map { it.toDomain() },
                sections = answer.sections.map { FollowedSection(id = it.id) },
            )
        }

    override suspend fun sections(): Result<List<Section>> = attempt("Reading the sections") {
        sectionsFrom(api.sections().sections, me)
    }

    override suspend fun section(id: String): Result<SectionLookup> {
        // An id that could not be a section is not worth a request.
        if (!SECTION_ID.matches(id)) return Result.success(SectionLookup.Unknown)
        return attempt("Reading one section") {
            try {
                SectionLookup.Found(sectionFrom(api.section(id), me))
            } catch (refused: HttpException) {
                refused.sectionRefusal() ?: throw refused
            }
        }
    }

    override suspend fun followSection(id: String): Result<Unit> = attempt("Following a section") {
        refusedOverTheLimit {
            try {
                api.followSection(id)
            } catch (refused: HttpException) {
                throw refused.mergedAway() ?: refused
            }
        }
    }

    override suspend fun unfollowSection(id: String): Result<Unit> = attempt("Unfollowing a section") {
        api.unfollowSection(id)
    }

    override suspend fun checkSectionName(name: String): Result<SectionNameCheck> = attempt("Checking a section name") {
        val answer = api.checkSectionName(name.trim())
        when {
            answer.free -> SectionNameCheck.Free
            answer.code == BAD_NAME -> SectionNameCheck.Bad
            else -> SectionNameCheck.Taken(answer.id)
        }
    }

    override suspend fun proposalRefusal(): Result<ProposalError?> = runSuspendCatching {
        Result.success(api.proposalAllowance().refusalError())
    }.getOrElse { e ->
        Timber.w(e, "Asking whether a proposal would be taken failed")
        Result.failure(ProposalRefused(e.proposalError()))
    }

    override suspend fun proposeSection(proposal: SectionProposal): Result<Section> = runSuspendCatching {
        val request = SectionProposalDto(
            name = proposal.name.trim(),
            icon = proposal.icon,
            pictureId = proposal.pictureId,
            fileUnder = proposal.fileUnder,
            pictureFocus = proposal.pictureFocus.toDto(),
        )
        Result.success(sectionFrom(api.proposeSection(request), me).copy(mine = true))
    }.getOrElse { e ->
        Timber.w(e, "Proposing a section failed")
        Result.failure(ProposalRefused(e.proposalError()))
    }

    override suspend fun withdrawProposal(id: String): Result<Withdrawal> = attempt("Withdrawing a proposal") {
        api.withdrawProposal(id).toWithdrawal()
    }

    override suspend fun topics(query: String?, section: String?): Result<List<Topic>> =
        attempt("Searching topics") {
            api.topics(query = query?.trim()?.takeIf { it.isNotEmpty() }, section = section).topics.map { it.toDomain() }
        }

    override suspend fun myTopics(): Result<List<Topic>> =
        attempt("Reading this person's topics") { api.myTopics().topics.map { it.toDomain() } }

    override suspend fun topic(id: String): Result<Topic> = attempt("Reading a topic") { api.topic(id).toDomain() }

    override suspend fun followTopic(id: String): Result<Unit> = attempt("Following a topic") {
        refusedOverTheLimit { api.followTopic(id) }
    }

    override suspend fun unfollowTopic(id: String): Result<Unit> = attempt("Unfollowing a topic") { api.unfollowTopic(id) }

    override suspend fun reportSearchMiss(query: String): Result<Unit> =
        attempt("Reporting a search that found nothing") { api.reportSearchMiss(SearchMissDto(query.trim())) }

    override suspend fun pendingTopics(): Result<List<PendingTopic>> =
        attempt("Reading the topic queue") { api.pendingTopics().topics.map { it.toDomain() } }

    override suspend fun approveTopic(id: String, section: String): Result<Topic> =
        attempt("Approving a topic") { api.approveTopic(id, TopicSectionRequestDto(section)).toDomain() }

    override suspend fun renameTopic(id: String, name: String): Result<Topic> =
        attempt("Renaming a topic") { api.renameTopic(id, TopicNameRequestDto(name.trim())).toDomain() }

    override suspend fun mergeTopic(id: String, into: String): Result<Topic> =
        attempt("Merging a topic") { api.mergeTopic(id, TopicMergeRequestDto(into)).toDomain() }

    override suspend fun rejectTopic(id: String): Result<Topic> = attempt("Rejecting a topic") { api.rejectTopic(id).toDomain() }

    override suspend fun moveList(publishedId: String, category: String, topicId: String?): Result<Unit> =
        attempt("Moving a list") { api.moveList(publishedId, MoveListRequestDto(category, topicId)) }

    override suspend fun moderators(): Result<List<Moderator>> = attempt("Reading the moderators") {
        api.moderators().moderators.map { Moderator(uid = it.uid, name = it.name, photoUrl = it.photoUrl, appointedAtMillis = it.appointedAt) }
    }

    override suspend fun appointModerator(uid: String, name: String?, photoUrl: String?): Result<Unit> =
        attempt("Appointing a moderator") { api.appointModerator(uid, AppointModeratorRequestDto(name, photoUrl)) }

    override suspend fun removeModerator(uid: String): Result<Unit> =
        attempt("Removing a moderator") { api.removeModerator(uid) }

    override suspend fun suggestedAuthors(): Result<List<SuggestedAuthor>> =
        attempt("Reading who to follow") {
            api.suggestedAuthors().authors
                // Nobody to follow behind a list that stands without an author.
                .filterNot { EditorialAuthors.isEditorial(it.uid) }
                .map {
                    SuggestedAuthor(uid = it.uid, name = it.name, photoUrl = it.photoUrl)
                }
        }

    override suspend fun noteTaken(publishedId: String): Result<Unit> = attempt("Counting a list as taken") {
        api.noteTaken(publishedId)
    }

    override suspend fun rankings(listId: String, after: String?): Result<RankingsPage> = attempt("Reading a list's rankings") {
        val page = api.rankings(listId, after)
        RankingsPage(rankings = page.rankings.map { it.toDomain() }, nextCursor = page.nextCursor)
    }

    override suspend fun showBoardInRankings(board: TierList, listId: String, expectedOwnerUid: String): Result<ShownRanking> = runSuspendCatching {
        requirePublicationOwner(expectedOwnerUid, me)
        val source = api.open(listId)
        val request = board.rankingRequest(source.items.size, source.tiers.size, board.originVersion ?: source.updatedAt, pictures)
        Result.success(rankingForOwner(listId, request, expectedOwnerUid, { me }, api).toShown())
    }.getOrElse { e ->
        Timber.w(e, "Showing a board in Rankings failed")
        Result.failure(PublishRefused(e.boardRankingError()))
    }

    override suspend fun withdrawRanking(listId: String): Result<Unit> = attempt("Taking a ranking down") {
        api.deleteMyRanking(listId)
    }

    override suspend fun likeRanking(listId: String, uid: String, like: Boolean): Result<Boolean> = runSuspendCatching {
        val answer = if (like) api.likeRanking(listId, uid) else api.unlikeRanking(listId, uid)
        Result.success(answer.likedByMe)
    }.getOrElse { e ->
        Timber.w(e, "Liking a ranking failed")
        Result.failure(LikeRefused(e.likeRefusal()))
    }

    override suspend fun showMyRanking(
        listId: String,
        arrangement: List<Int?>,
        rows: List<List<Int>>,
        tierLabels: List<String>,
    ): Result<ShownRanking> = showMyRankingVersioned(listId, arrangement, rows, tierLabels, null)

    override suspend fun showMyRankingVersioned(
        listId: String,
        arrangement: List<Int?>,
        rows: List<List<Int>>,
        tierLabels: List<String>,
        version: Long?,
        expectedOwnerUid: String?,
        board: TierList?,
    ): Result<ShownRanking> = runSuspendCatching {
        val request = ShowRankingRequestDto(arrangement, rows, tierLabels, version)
            .keepingAdded(board, { api.myRanking(listId) }, pictures)
        val answer = rankingForOwner(listId, request, expectedOwnerUid, { me }, api)
        Result.success(answer.toShown())
    }.getOrElse { e ->
        Timber.w(e, "Showing a ranking failed")
        Result.failure(RankingRefused(e.rankingRefusal()))
    }

    override suspend fun myPublished(): Result<List<PublishedListSummary>> = attempt("Reading what this account has published") {
        api.myPublished().lists.map { it.toSummary(me) }
    }

    override suspend fun open(id: String): Result<PublishedList> = open(id, null)

    override suspend fun open(id: String, from: OpenedFrom?): Result<PublishedList> = attempt("Opening a published list") {
        try {
            api.open(id, from?.wire).toDomain(me)
        } catch (refused: HttpException) {
            throw refused.goneIfMissing()
        }
    }

    override suspend fun classifyPublication(list: TierList): Result<PublicationKind> = runSuspendCatching {
        Result.success(publicationPreflight(list, api, pictures))
    }.getOrElse { e ->
        Result.failure(PublishRefused(e.asPublishError()))
    }

    override suspend fun publish(list: TierList): Result<Published> = publishForOwner(list, me)

    override suspend fun publishOwned(list: TierList, expectedOwnerUid: String): Result<Published> = publishForOwner(list, expectedOwnerUid)

    override suspend fun publishOwned(list: TierList, expectedOwnerUid: String, updateKey: String?): Result<Published> =
        publishForOwner(list, expectedOwnerUid, updateKey)

    override suspend fun publishOwned(list: TierList, expectedOwnerUid: String, updateKey: String?, notes: NotesToSend?): Result<Published> =
        publishForOwner(list, expectedOwnerUid, updateKey, notes)

    override suspend fun learnBase(list: TierList, expectedOwnerUid: String): Long? =
        publishForOwner(list.copy(publishedRevision = null), expectedOwnerUid, newUpdateKey()).getOrNull()?.takeIf { it.unchanged }?.revision

    private suspend fun publishForOwner(
        list: TierList,
        expectedOwnerUid: String?,
        updateKey: String? = null,
        notes: NotesToSend? = null,
    ): Result<Published> = runSuspendCatching {
        // The server copies pictures out of this account's folder, so they
        // must be there first. Sent now rather than by the background trickle:
        // publishing is a button somebody pressed.
        if (expectedOwnerUid == null) throw ExpectedUserMismatch()
        val owned = ownedPublication(list, expectedOwnerUid, { me }, pictures, api, updateKey, notes)
        val answer = owned.answer
        val learned = list.topicToLearn(answer)?.let { id -> nameOfTopic(id) }
        val recorded = if (learned == null) list else list.copy(topicName = learned)
        Result.success(answer.toPublished(owned.fingerprintOf(recorded, pictures::pictureIdOf)).copy(topicName = learned, notes = answer.sentNotes(list, notes)))
    }.getOrElse { e ->
        Timber.w(e, "Publishing failed")
        Result.failure(if (e is PublishRefused) e else PublishRefused(e.asPublishError(), e.proxyRevision(), e.publishedNow(me)))
    }

    /** Null when it cannot be read: the board then holds the id alone, as before. */
    private suspend fun nameOfTopic(id: String): String? = runSuspendCatching { api.topic(id).name }
        .onFailure { Timber.i(it, "Not naming topic %s", id) }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }

    override suspend fun unpublish(publishedId: String): Result<Unit> = attempt("Taking a list back down") {
        api.unpublish(publishedId)
    }

    override suspend fun makeFace(pictureId: String, upload: Boolean): Result<String> = attempt("Making that picture a face") {
        // Sent up first, as for publishing.
        pictures.sendNow(listOf(pictureId))
        refusedAsAFace { api.makeFace(pictureId, upload = if (upload) 1 else null).url }
    }

    override suspend fun refreshAuthor(): Result<Unit> = attempt("Refreshing the author on published lists") { api.refreshAuthor() }

    override suspend fun report(
        publishedId: String,
        reason: ReportReason,
        note: String?,
    ): Result<Unit> = attempt("Filing a report") {
        api.report(publishedId, ReportRequestDto(reason.id, note?.takeIf { it.isNotBlank() }))
    }

    override suspend fun report(subject: ReportSubject, reason: ReportReason, note: String?): Result<Unit> =
        attempt("Filing a report about a person") {
            val target = when (subject) {
                is ReportSubject.RankingOf -> ReportTargetDto(kind = "ranking", uid = subject.uid, listId = subject.listId)
                is ReportSubject.Author -> ReportTargetDto(kind = "author", uid = subject.uid)
                is ReportSubject.Link -> ReportTargetDto(kind = "link", code = subject.code)
            }
            api.reportSubject(SubjectReportRequestDto(target, reason.id, note?.takeIf { it.isNotBlank() }))
        }

    override suspend fun pendingLists(staffUid: String): Result<List<PublishedListSummary>> = attempt("Reading lists awaiting approval") {
        api.pendingLists(ExpectedUser(staffUid)).lists.map { it.toSummary() }
    }

    override suspend fun approveList(id: String, staffUid: String): Result<Unit> = attempt("Approving a list for the feed") {
        api.approveList(id, ExpectedUser(staffUid))
    }

    override suspend fun approveListOffHome(id: String, staffUid: String): Result<Unit> = attempt("Approving a list off the home page") {
        api.approveListOffHome(id, ApproveListRequestDto(offHome = true), ExpectedUser(staffUid))
    }

    override suspend fun reports(): Result<List<ModerationReport>> = attempt("Reading the report queue") {
        api.reports().reports.map { it.toDomain() }
    }

    override suspend fun adminCounts(): Result<AdminCounts?> = runSuspendCatching {
        api.adminCounts().toAdminCounts()
    }.fold(
        onSuccess = { Result.success(it) },
        // Turned away is the answer for everyone who is not staff, not a failure.
        onFailure = { failure -> if (failure.isTurnedAway()) Result.success(null) else attempt("Counting what waits for staff") { throw failure } },
    )

    override suspend fun takeDown(publishedId: String, ban: BanLength?): Result<Unit> =
        attempt("Taking a reported list down") {
            api.takeDown(publishedId, TakeDownRequestDto(ban?.id))
        }

    override suspend fun dismissReports(publishedId: String): Result<Unit> = attempt("Dismissing the reports on a list") {
        api.dismissReports(publishedId)
    }

    private fun ModerationReportDto.toDomain() = ModerationReport(
        listId = listId,
        listTitle = listTitle,
        authorName = authorName,
        authorUid = authorUid,
        authorPhotoUrl = authorPhotoUrl,
        coverImageUrl = coverImageUrl,
        anonymous = anonymous,
        // A reason we do not recognise is still a complaint worth reading.
        reasons = reasons.map { given ->
            ReportReason.entries.firstOrNull { it.id == given } ?: ReportReason.Other
        },
        notes = notes,
        reportCount = reportCount,
        newestAtMillis = newestAtMs,
        hidden = hidden,
        reviewed = reviewed,
        noteCards = noteCards,
    )
}

/**
 * Every Result becomes one sentence on a screen; the log line is the only
 * place that says which of the ten calls failed, and why.
 */
private inline fun <T> attempt(what: String, block: () -> T): Result<T> =
    runSuspendCatching(block).fold(
        onSuccess = { Result.success(it) },
        onFailure = { failure ->
            Timber.w(failure, "%s failed", what)
            // Named here rather than at each screen: every caller of this file
            // gets the same refusal, and none of them can read an HTTP body.
            Result.failure(failure.named())
        },
    )

/** A follow over the limit as its own failure, which a screen names; any other refusal as it came. */
internal suspend fun <T> refusedOverTheLimit(block: suspend () -> T): T = try {
    block()
} catch (refused: HttpException) {
    throw if (refused.code() == HTTP_CONFLICT && refused.proxyCode() == TOO_MANY_FOLLOWING) TooManyFollowed() else refused
}

/** A picture SafeSearch turned down, or could not judge, or a day's checks used up, as its own failure, which a screen names. */
internal suspend fun <T> refusedAsAFace(block: suspend () -> T): T = try {
    block()
} catch (refused: HttpException) {
    throw when {
        refused.code() == HTTP_UNPROCESSABLE_FACE -> FaceRefused(unchecked = refused.isPictureUnchecked())
        refused.isPicturesCheckedToday() -> PicturesCheckedToday()
        else -> refused
    }
}

/** Not found is an answer about the list, not about the network: it is gone. */
internal fun HttpException.goneIfMissing(): Exception = if (code() == HTTP_NOT_FOUND) ListGone() else this

/** A list this board already had out comes back as one just made would: the board takes its id either way. */
internal fun PublishedIdDto.toPublished(fingerprint: String) = Published(
    id = id,
    fingerprint = fingerprint,
    topicId = topicId,
    ranking = ranking,
    underReview = underReview,
    droppedPictures = droppedPictures.coerceAtLeast(0),
    awaitingApproval = awaitingApproval,
    updateUnderReview = updateUnderReview && !ranking,
    revision = revision,
    unchanged = outcome == UNCHANGED,
)

private const val UNCHANGED = "unchanged"
private const val TOO_MANY_FOLLOWING = "TOO_MANY_FOLLOWING"
private const val BAD_NAME = "BAD_NAME"
private const val HTTP_NOT_FOUND = 404
private const val HTTP_UNPROCESSABLE_FACE = 422
internal const val HTTP_CONFLICT = 409

/** The built-ins' ids and the slugs the server makes (`street-food`, `s-k3f9x2ab`). */
private val SECTION_ID = Regex("^[a-z0-9][a-z0-9_-]{1,39}$")

internal fun TopicDto.toDomain() = Topic(
    id = id,
    name = name,
    section = section?.takeIf { it.isNotBlank() },
    status = TopicStatus.fromId(status),
    followerCount = followerCount,
    following = following,
    createdBy = createdBy,
    mergedInto = mergedInto,
    pictureUrl = pictureUrl.webPictureOrNull(),
    pictureFocus = pictureFocus.toDomain(),
    listCount = listCount,
)

private fun PendingTopicDto.toDomain() = PendingTopic(
    topic = Topic(
        id = id,
        name = name,
        section = section?.takeIf { it.isNotBlank() },
        status = TopicStatus.fromId(status),
        followerCount = followerCount,
        following = following,
        createdBy = createdBy,
        mergedInto = mergedInto,
        pictureUrl = pictureUrl.webPictureOrNull(),
        pictureFocus = pictureFocus.toDomain(),
    ),
    proposerName = proposerName,
    requestedSection = requestedSection?.takeIf { it.isNotBlank() },
    similar = similar.map { it.toDomain() },
)

/** [me] is the signed-in uid; a kept page has its owner's lists marked already. */
internal fun PublishedListSummaryDto.toSummary(me: String? = null) = PublishedListSummary(
    id = id,
    title = title,
    authorUid = authorUid,
    authorName = shownAuthorName(authorName, authorNameMissing),
    authorPhotoUrl = authorPhotoUrl,
    category = category.sectionOrOther(),
    itemCount = itemCount,
    coverImageUrl = coverImageUrl.webPictureOrNull(),
    coverFocus = coverFocus.toDomain(),
    previewImages = previewImages.mapNotNull { it.webPictureOrNull() },
    previewFocus = previewFocusOf(previewImages, previewFocus),
    tierColors = tierColors,
    updatedAtMillis = updatedAt,
    anonymous = anonymous,
    topicId = topicId,
    topicName = topicName,
    rankingCount = rankingCount,
    basedOn = basedOn?.toDomain(),
    proposedSection = proposedSection,
    proposedSectionName = proposedSectionName,
    mine = isOwnList(mine, authorUid, me),
    tierCounts = tierCounts,
    viewerFollowsAuthor = viewerFollowsAuthor,
    names = names,
    boardUid = boardUid?.takeIf { it.isNotBlank() },
    collageUrl = collageUrl.webPictureOrNull(),
    awaitingApproval = awaitingApproval,
    updateReview = UpdateReview.of(updateUnderReview, updateRefused?.reason),
    featured = featured,
    staffPick = staffPick,
    adultTopic = AdultTopic.of(hint?.topic),
    noteCards = noteCards,
)

/** Old lists stored the word "null" as a cover; only a web address is a picture. */
internal fun String?.webPictureOrNull(): String? = this?.trim()?.takeIf { it.startsWith("https://", ignoreCase = true) }

internal fun PublishedListDto.toDomain(me: String? = null) = PublishedList(
    summary = PublishedListSummary(
        id = id,
        title = title,
        authorUid = authorUid,
        authorName = shownAuthorName(authorName, authorNameMissing),
        authorPhotoUrl = authorPhotoUrl,
        category = category.sectionOrOther(),
        itemCount = itemCount,
        coverImageUrl = coverImageUrl.webPictureOrNull(),
        coverFocus = coverFocus.toDomain(),
        previewImages = previewImages.mapNotNull { it.webPictureOrNull() },
        tierColors = tierColors,
        updatedAtMillis = updatedAt,
        anonymous = anonymous,
        topicId = topicId,
        topicName = topicName,
        rankingCount = rankingCount,
        basedOn = basedOn?.toDomain(),
        mine = isOwnList(mine, authorUid, me),
        tierCounts = tierCounts,
        viewerFollowsAuthor = viewerFollowsAuthor,
        names = names,
        featured = featured,
        staffPick = staffPick,
    ),
    tiers = tiers.mapIndexed { index, tier ->
        Tier(
            id = index.toLong(),
            label = tier.label,
            caption = tier.caption,
            colorLight = tier.colorLight,
            colorDark = tier.colorDark,
            items = emptyList(),
        )
    },
    items = items.mapIndexed { index, item ->
        TierItem(
            id = index.toLong(), title = cardTitleAsRead(item.title, item.imageUrl != null), imageUrl = item.imageUrl, credit = item.credit,
            attribution = item.attribution?.toDomain(), sourceIndex = index,
            focus = item.pictureFocus.toFocus()?.takeIf { item.imageUrl != null },
        )
    },
    // Null on snapshots published before this was remembered: "arrangement
    // unknown", not "ranked nothing".
    arrangement = items.map { it.tierIndex },
    translations = ListTranslations(translations),
    language = language,
    coverAttribution = coverAttribution?.takeIf { coverImageUrl.webPictureOrNull() != null }?.toDomain(),
    source = listSource?.toDomain(),
    noted = notes?.takeIf { it.cards.isNotEmpty() }?.let { NotedCards(it.version, it.cards.toSet()) },
)

internal fun BasedOnDto.toDomain() = BasedOn(id = id, title = title, authorName = authorName.orEmpty(), authorUid = authorUid)

/** Any id the server sends is a section now; a list it filed nowhere is Other's. */
private fun String?.sectionOrOther(): String = this?.takeIf { it.isNotBlank() } ?: ListCategory.Other.id

/** The way back from a kept summary to what the server would have sent, so one codec reads both. */
internal fun PublishedListSummary.toDto() = PublishedListSummaryDto(
    id = id,
    title = title,
    authorUid = authorUid,
    authorName = authorName,
    authorPhotoUrl = authorPhotoUrl,
    category = category,
    itemCount = itemCount,
    coverImageUrl = coverImageUrl,
    coverFocus = coverFocus.toDto(),
    previewImages = previewImages,
    previewFocus = previewImages.map { previewFocus[it].toDto() }.takeIf { focus -> focus.any { it != null } },
    tierColors = tierColors,
    updatedAt = updatedAtMillis,
    anonymous = anonymous,
    topicId = topicId,
    topicName = topicName,
    rankingCount = rankingCount,
    basedOn = basedOn?.let { BasedOnDto(id = it.id, title = it.title, authorUid = it.authorUid, authorName = it.authorName) },
    proposedSection = proposedSection,
    proposedSectionName = proposedSectionName,
    mine = mine,
    tierCounts = tierCounts,
    viewerFollowsAuthor = viewerFollowsAuthor,
    names = names,
    boardUid = boardUid,
    collageUrl = collageUrl,
    featured = featured,
    staffPick = staffPick,
)

/** An opened list back as the server sent it, so a kept one is read by the same mapping. */
internal fun PublishedList.toDto() = PublishedListDto(
    id = summary.id,
    title = summary.title,
    authorUid = summary.authorUid,
    authorName = summary.authorName,
    authorPhotoUrl = summary.authorPhotoUrl,
    category = summary.category,
    itemCount = summary.itemCount,
    coverImageUrl = summary.coverImageUrl,
    coverFocus = summary.coverFocus.toDto(),
    previewImages = summary.previewImages,
    tierColors = summary.tierColors,
    updatedAt = summary.updatedAtMillis,
    tiers = tiers.map { PublishedTierDto(it.label, it.caption, it.colorLight, it.colorDark) },
    items = items.mapIndexed { index, item ->
        PublishedItemDto(
            title = item.title, imageUrl = item.imageUrl, tierIndex = arrangement.getOrNull(index), credit = item.credit,
            attribution = item.attribution?.toDto(), pictureFocus = item.focus?.toJson(),
        )
    },
    anonymous = summary.anonymous,
    topicId = summary.topicId,
    topicName = summary.topicName,
    rankingCount = summary.rankingCount,
    basedOn = summary.basedOn?.let { BasedOnDto(id = it.id, title = it.title, authorUid = it.authorUid, authorName = it.authorName) },
    mine = summary.mine,
    tierCounts = summary.tierCounts,
    viewerFollowsAuthor = summary.viewerFollowsAuthor,
    names = summary.names,
    translations = translations.byLocale,
    language = language,
    notes = noted?.let { NotedCardsDto(it.version, it.cards.sorted()) },
)

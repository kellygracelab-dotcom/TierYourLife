package com.artiuillab.tieryourlife.feature.community.domain

import com.artiuillab.tieryourlife.feature.community.domain.model.BanLength
import com.artiuillab.tieryourlife.feature.community.domain.model.CommunityPage
import com.artiuillab.tieryourlife.feature.community.domain.model.FeedSort
import com.artiuillab.tieryourlife.feature.community.domain.model.FollowState
import com.artiuillab.tieryourlife.feature.community.domain.model.Following
import com.artiuillab.tieryourlife.feature.community.domain.model.ModerationReport
import com.artiuillab.tieryourlife.feature.community.domain.model.Moderator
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
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.repository.Published
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList

/**
 * A quiet community seen by an ordinary person: empty pages and lists, every
 * write accepted, and the report queue refused because they are no moderator.
 * A test overrides only the calls it is about. Opening or publishing a list
 * fails until a test says what it should find; there is no sensible default.
 */
open class FakeCommunityRepository : CommunityRepository {

    override suspend fun classifyPublication(list: TierList): Result<PublicationKind> = Result.success(PublicationKind.NewList())

    override suspend fun feed(
        category: String?,
        query: String?,
        author: String?,
        after: String?,
        sort: FeedSort,
        following: Boolean,
        topic: String?,
    ): Result<CommunityPage> = Result.success(CommunityPage(emptyList()))

    override suspend fun fresh(): Result<List<PublishedListSummary>> = Result.success(emptyList())

    override suspend fun follow(authorUid: String): Result<Unit> = Result.success(Unit)

    override suspend fun unfollow(authorUid: String): Result<Unit> = Result.success(Unit)

    override suspend fun followState(authorUid: String): Result<FollowState> =
        Result.success(FollowState(following = false))

    override suspend fun following(): Result<Following> = Result.success(Following(emptyList(), emptyList()))

    override suspend fun topics(query: String?, section: String?): Result<List<Topic>> = Result.success(emptyList())

    override suspend fun myTopics(): Result<List<Topic>> = Result.success(emptyList())

    override suspend fun topic(id: String): Result<Topic> = notSetUp("topic")

    override suspend fun sections(): Result<List<Section>> = Result.success(Section.BUILT_IN)

    override suspend fun section(id: String): Result<SectionLookup> = Result.success(SectionLookup.Unknown)

    override suspend fun followSection(id: String): Result<Unit> = Result.success(Unit)

    override suspend fun unfollowSection(id: String): Result<Unit> = Result.success(Unit)

    override suspend fun checkSectionName(name: String): Result<SectionNameCheck> = Result.success(SectionNameCheck.Free)

    override suspend fun proposalRefusal(): Result<ProposalError?> = Result.success(null)

    override suspend fun proposeSection(proposal: SectionProposal): Result<Section> = notSetUp("proposeSection")

    override suspend fun withdrawProposal(id: String): Result<Withdrawal> = Result.success(Withdrawal.Withdrawn)

    override suspend fun followTopic(id: String): Result<Unit> = Result.success(Unit)

    override suspend fun unfollowTopic(id: String): Result<Unit> = Result.success(Unit)

    override suspend fun reportSearchMiss(query: String): Result<Unit> = Result.success(Unit)

    override suspend fun pendingTopics(): Result<List<PendingTopic>> =
        Result.failure(IllegalStateException("Only a moderator reads the topic queue"))

    override suspend fun approveTopic(id: String, section: String): Result<Topic> = notSetUp("approveTopic")

    override suspend fun renameTopic(id: String, name: String): Result<Topic> = notSetUp("renameTopic")

    override suspend fun mergeTopic(id: String, into: String): Result<Topic> = notSetUp("mergeTopic")

    override suspend fun rejectTopic(id: String): Result<Topic> = notSetUp("rejectTopic")

    override suspend fun rankings(listId: String, after: String?): Result<RankingsPage> =
        Result.success(RankingsPage(emptyList(), null))

    override suspend fun withdrawRanking(listId: String): Result<Unit> = Result.success(Unit)

    override suspend fun likeRanking(listId: String, uid: String, like: Boolean): Result<Boolean> = Result.success(like)

    override suspend fun showMyRanking(
        listId: String,
        arrangement: List<Int?>,
        rows: List<List<Int>>,
        tierLabels: List<String>,
    ): Result<ShownRanking> =
        notSetUp("showMyRanking")

    override suspend fun moveList(publishedId: String, category: String, topicId: String?): Result<Unit> =
        Result.success(Unit)

    override suspend fun moderators(): Result<List<Moderator>> =
        Result.failure(IllegalStateException("Only the owner reads the moderators"))

    override suspend fun appointModerator(uid: String, name: String?, photoUrl: String?): Result<Unit> = Result.success(Unit)

    override suspend fun removeModerator(uid: String): Result<Unit> = Result.success(Unit)

    override suspend fun suggestedAuthors(): Result<List<SuggestedAuthor>> = Result.success(emptyList())

    override suspend fun noteTaken(publishedId: String): Result<Unit> = Result.success(Unit)

    override suspend fun myPublished(): Result<List<PublishedListSummary>> = Result.success(emptyList())

    override suspend fun open(id: String): Result<PublishedList> = notSetUp("open")

    override suspend fun publish(list: TierList): Result<Published> = notSetUp("publish")

    override suspend fun unpublish(publishedId: String): Result<Unit> = Result.success(Unit)

    /** Each face made, and whether it went as a device upload. */
    val facesMade = mutableListOf<Pair<String, Boolean>>()

    override suspend fun makeFace(pictureId: String, upload: Boolean): Result<String> {
        facesMade += pictureId to upload
        return Result.success(FACE_URL)
    }

    override suspend fun refreshAuthor(): Result<Unit> = Result.success(Unit)

    override suspend fun report(publishedId: String, reason: ReportReason, note: String?): Result<Unit> =
        Result.success(Unit)

    override suspend fun report(subject: ReportSubject, reason: ReportReason, note: String?): Result<Unit> =
        Result.success(Unit)

    override suspend fun pendingLists(staffUid: String): Result<List<PublishedListSummary>> = Result.success(emptyList())

    override suspend fun approveList(id: String, staffUid: String): Result<Unit> = Result.success(Unit)

    override suspend fun approveListOffHome(id: String, staffUid: String): Result<Unit> = Result.success(Unit)

    override suspend fun reports(): Result<List<ModerationReport>> =
        Result.failure(IllegalStateException("Only a moderator reads the report queue"))

    override suspend fun takeDown(publishedId: String, ban: BanLength?): Result<Unit> = Result.success(Unit)

    override suspend fun dismissReports(publishedId: String): Result<Unit> = Result.success(Unit)

    private fun <T> notSetUp(call: String): Result<T> =
        Result.failure(IllegalStateException("FakeCommunityRepository.$call was not set up by this test"))

    companion object {
        const val FACE_URL = "https://example.test/face.jpg"
    }
}

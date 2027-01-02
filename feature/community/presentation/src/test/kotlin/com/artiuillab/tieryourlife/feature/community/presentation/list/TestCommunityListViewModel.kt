package com.artiuillab.tieryourlife.feature.community.presentation.list

import androidx.lifecycle.SavedStateHandle
import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.core.settings.ReviewMoments
import com.artiuillab.tieryourlife.core.usage.Usage
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.repository.OpenedLists
import com.artiuillab.tieryourlife.feature.community.domain.repository.PublishedNotes
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingDrafts
import com.artiuillab.tieryourlife.feature.community.domain.repository.UnsavedRankings
import com.artiuillab.tieryourlife.feature.community.presentation.follow.FollowAfterSignIn
import com.artiuillab.tieryourlife.feature.push.domain.PushAsks
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BoardSync

/** CommunityListViewModel with fakes for whatever a test leaves out; production passes every dependency. */
internal fun testCommunityListViewModel(
    community: CommunityRepository,
    tiers: TierRepository,
    preferences: AppPreferences,
    savedStateHandle: SavedStateHandle,
    accounts: AccountRepository,
    openedLists: OpenedLists,
    afterSignIn: FollowAfterSignIn,
    drafts: RankingDrafts = RankingDrafts.None,
    unsaved: UnsavedRankings = UnsavedRankings.None,
    boardSync: BoardSync = BoardSync.None,
    reviewMoments: ReviewMoments = ReviewMoments.None,
    usage: Usage = Usage.None,
    pushAsks: PushAsks = PushAsks.None,
    publishedNotes: PublishedNotes = PublishedNotes.None,
) = CommunityListViewModel(community, tiers, preferences, savedStateHandle, accounts, openedLists, afterSignIn, drafts, unsaved, boardSync, reviewMoments, usage, pushAsks, publishedNotes)

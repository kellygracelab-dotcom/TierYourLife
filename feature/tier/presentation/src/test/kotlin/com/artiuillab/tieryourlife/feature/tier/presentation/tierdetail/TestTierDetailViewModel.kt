package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import androidx.lifecycle.SavedStateHandle
import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.core.settings.ReviewMoments
import com.artiuillab.tieryourlife.core.usage.Usage
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.repository.PublishCarrier
import com.artiuillab.tieryourlife.feature.community.domain.repository.PublishedNotes
import com.artiuillab.tieryourlife.feature.push.domain.PushAsks
import com.artiuillab.tieryourlife.feature.tier.domain.repository.CardNotes
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.repository.UploadAllowance
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BoardSync

/** TierDetailViewModel with fakes for whatever a test leaves out; production passes every dependency. */
internal fun testTierDetailViewModel(
    repository: TierRepository,
    community: CommunityRepository,
    accountRepository: AccountRepository,
    savedStateHandle: SavedStateHandle,
    boardSync: BoardSync = BoardSync.None,
    reviewMoments: ReviewMoments = ReviewMoments.None,
    uploads: UploadAllowance = UploadAllowance.None,
    usage: Usage = Usage.None,
    preferences: AppPreferences = FakeAppPreferences(),
    publishCarrier: PublishCarrier? = null,
    pushAsks: PushAsks = PushAsks.None,
    notes: CardNotes = FakeCardNotes(),
    publishedNotes: PublishedNotes = PublishedNotes.None,
) = TierDetailViewModel(repository, community, accountRepository, savedStateHandle, boardSync, reviewMoments, uploads, usage, preferences, publishCarrier, pushAsks, OwnCardWords(notes, usage), publishedNotes)

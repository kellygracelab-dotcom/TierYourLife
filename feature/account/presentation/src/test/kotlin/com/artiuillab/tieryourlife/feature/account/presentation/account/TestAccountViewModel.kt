package com.artiuillab.tieryourlife.feature.account.presentation.account

import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.core.settings.ThePerson
import com.artiuillab.tieryourlife.core.usage.Usage
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountErasure
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.repository.FacePhotoSlot
import com.artiuillab.tieryourlife.feature.account.domain.repository.FacePhotos
import com.artiuillab.tieryourlife.feature.aistudio.domain.credits.GenerationCredits
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.tier.domain.repository.OwnLists
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BoardMerge

/** AccountViewModel with fakes for whatever a test leaves out; production passes every dependency. */
internal fun testAccountViewModel(
    repository: AccountRepository,
    credits: GenerationCredits,
    ownLists: OwnLists,
    community: CommunityRepository,
    merge: BoardMerge,
    erasure: AccountErasure,
    facePhotos: FacePhotos,
    facePhotoSlot: FacePhotoSlot,
    thePerson: ThePerson,
    preferences: AppPreferences,
    usage: Usage = Usage.None,
) = AccountViewModel(repository, credits, ownLists, community, merge, erasure, facePhotos, facePhotoSlot, thePerson, preferences, usage)

package com.artiuillab.tieryourlife.feature.tier.presentation.tierlists

import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.repository.PublishCarrier
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingDrafts
import com.artiuillab.tieryourlife.feature.community.domain.repository.StartedSync
import com.artiuillab.tieryourlife.feature.play.domain.GameKind
import com.artiuillab.tieryourlife.feature.play.domain.SavedGame
import com.artiuillab.tieryourlife.feature.play.domain.SavedGames
import com.artiuillab.tieryourlife.feature.tier.domain.repository.BoardOwner
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BoardSync
import com.artiuillab.tieryourlife.feature.tier.domain.sync.PictureRestore

/** TierListsViewModel with fakes for whatever a test leaves out; production passes every dependency. */
internal fun testTierListsViewModel(
    repository: TierRepository,
    community: CommunityRepository,
    preferences: AppPreferences,
    accounts: AccountRepository,
    boardSync: BoardSync,
    pictures: PictureRestore,
    owner: BoardOwner,
    drafts: RankingDrafts = RankingDrafts.None,
    games: SavedGames = NoSavedGames,
    startedSync: StartedSync = StartedSync.None,
    carrier: PublishCarrier? = null,
) = TierListsViewModel(repository, community, preferences, accounts, boardSync, pictures, owner, drafts, games, startedSync, carrier)

/** For tests that leave games out: none is ever put down. */
internal object NoSavedGames : SavedGames {
    override suspend fun load(key: String): SavedGame? = null
    override suspend fun save(key: String, game: SavedGame) = false
    override suspend fun discard(key: String) = Unit
    override suspend fun keys(): Set<String> = emptySet()
    override suspend fun lastKind(): GameKind? = null
    override suspend fun rememberKind(kind: GameKind) = Unit
}

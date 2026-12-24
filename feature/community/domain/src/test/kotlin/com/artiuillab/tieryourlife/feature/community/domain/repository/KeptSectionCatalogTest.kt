package com.artiuillab.tieryourlife.feature.community.domain.repository

import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityClock
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.FakeFirstScreens
import com.artiuillab.tieryourlife.feature.community.domain.FakeSectionStore
import com.artiuillab.tieryourlife.feature.community.domain.model.CommunityPage
import com.artiuillab.tieryourlife.feature.community.domain.model.Section
import com.artiuillab.tieryourlife.feature.community.domain.model.SectionDirectory
import com.artiuillab.tieryourlife.feature.community.domain.model.SectionLookup
import com.artiuillab.tieryourlife.feature.community.domain.model.SectionWasMerged
import com.artiuillab.tieryourlife.feature.community.domain.sectionCatalogFor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class KeptSectionCatalogTest {

    private val clock = FakeCommunityClock(now = 1_000_000L)
    private val cars = Section(id = "cars", name = "Cars", lists30d = 9)

    private open class Community(
        var answer: Result<List<Section>> = Result.success(Section.BUILT_IN),
        val lookups: Map<String, Result<SectionLookup>> = emptyMap(),
        val followFails: Boolean = false,
    ) : FakeCommunityRepository() {
        var reads = 0
        val asked = mutableListOf<String>()
        val followed = mutableListOf<Pair<String, Boolean>>()

        override suspend fun sections(): Result<List<Section>> {
            reads++
            return answer
        }

        override suspend fun section(id: String): Result<SectionLookup> {
            asked += id
            return lookups[id] ?: Result.success(SectionLookup.Unknown)
        }

        override suspend fun followSection(id: String): Result<Unit> = follow(id, true)

        override suspend fun unfollowSection(id: String): Result<Unit> = follow(id, false)

        private fun follow(id: String, now: Boolean): Result<Unit> {
            followed += id to now
            return if (followFails) Result.failure(IOException("offline")) else Result.success(Unit)
        }
    }

    // What A follows and proposed must not be what B sees, for the ten minutes a copy stays fresh.
    @Test
    fun somebodyElseSigningIn_startsTheSectionsOverAndReadsThemForThem() = runBlocking {
        val person = MutableStateFlow<String?>("uid-a")
        val community = Community(answer = Result.success(listOf(cars.copy(following = true))))
        val catalog = KeptSectionCatalog(community, FakeSectionStore(), clock, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined), person)
        catalog.refresh()
        assertTrue(catalog.directory.value.sections.single().following)

        community.answer = Result.success(listOf(cars))
        person.value = "uid-b"

        assertEquals(2, community.reads)
        assertEquals(listOf(cars), catalog.directory.value.sections)
    }

    @Test
    fun signingOutToNobody_dropsWhatWasTheirs_withoutAsking() = runBlocking {
        val person = MutableStateFlow<String?>("uid-a")
        val community = Community(answer = Result.success(listOf(cars.copy(following = true))))
        val catalog = KeptSectionCatalog(community, FakeSectionStore(), clock, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined), person)
        catalog.refresh()

        person.value = null

        assertEquals(1, community.reads)
        assertEquals(SectionDirectory(), catalog.directory.value)
    }

    // Danylo, 24.12: on a first launch the tiles had no pictures for five seconds.
    @Test
    fun aFirstLaunch_drawsTheFirstScreensSections_andBecomingAGuestTakesNothingAway() = runBlocking {
        val person = MutableStateFlow<String?>(null)
        val first = listOf(cars.copy(pictureUrl = "https://p/cars"))
        val screen = FirstScreen(first, emptyList(), CommunityPage(emptyList()), 1L)
        val gate = CompletableDeferred<Unit>()
        val community = object : Community(answer = Result.success(listOf(cars))) {
            override suspend fun sections(): Result<List<Section>> {
                gate.await()
                return super.sections()
            }
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val catalog = KeptSectionCatalog(community, FakeSectionStore(), clock, scope, person, FakeFirstScreens(screen))
        assertEquals(first, catalog.directory.value.sections)
        assertFalse(catalog.directory.value.counted)

        person.value = "guest"
        assertEquals(first, catalog.directory.value.sections)

        gate.complete(Unit)
        assertEquals(listOf(cars), catalog.directory.value.sections)
    }

    @Test
    fun whatWasKept_isNotReplacedByAFirstScreen() = runBlocking {
        val kept = SectionDirectory(sections = listOf(cars), fetchedAtMillis = 1L)
        var asked = false
        val first = FakeFirstScreens {
            asked = true
            null
        }
        val catalog = sectionCatalogFor(Community(), FakeSectionStore(kept), clock, first = first)

        assertEquals(kept, catalog.directory.value)
        assertFalse(asked)
    }

    @Test
    fun withNothingKept_theNineAreDrawn_untilTheServerAnswers() = runBlocking {
        val community = Community(answer = Result.success(Section.BUILT_IN + cars))
        val catalog = sectionCatalogFor(community, clock = clock)

        assertEquals(Section.BUILT_IN, catalog.directory.value.sections)
        catalog.refresh()

        assertEquals(Section.BUILT_IN + cars, catalog.directory.value.sections)
        assertEquals(clock.now, catalog.directory.value.fetchedAtMillis)
    }

    @Test
    fun whatWasKept_isWhatOpens_andAFreshCopyIsNotAskedForAgain() = runBlocking {
        val kept = SectionDirectory(sections = listOf(cars), fetchedAtMillis = clock.now - 60_000L)
        val community = Community()
        val catalog = sectionCatalogFor(community, FakeSectionStore(kept), clock)

        catalog.refresh()

        assertEquals(listOf(cars), catalog.directory.value.sections)
        assertEquals(0, community.reads)
    }

    @Test
    fun aCopyOlderThanTenMinutes_isReadAgain_andKept() = runBlocking {
        val store = FakeSectionStore(SectionDirectory(sections = listOf(cars), fetchedAtMillis = clock.now - 11 * 60_000L))
        val community = Community()
        val catalog = sectionCatalogFor(community, store, clock)

        catalog.refresh()

        assertEquals(1, community.reads)
        assertEquals(Section.BUILT_IN, store.kept?.sections)
    }

    @Test
    fun aForcedRefresh_asksEvenWhenFresh() = runBlocking {
        val community = Community()
        val catalog = sectionCatalogFor(community, FakeSectionStore(SectionDirectory(fetchedAtMillis = clock.now)), clock)

        catalog.refresh(force = true)

        assertEquals(1, community.reads)
    }

    @Test
    fun aFailedRead_leavesWhatWasThere() = runBlocking {
        val kept = SectionDirectory(sections = listOf(cars), fetchedAtMillis = 1L)
        val catalog = sectionCatalogFor(Community(answer = Result.failure(IOException("offline"))), FakeSectionStore(kept), clock)

        assertTrue(catalog.refresh().isFailure)
        assertEquals(kept, catalog.directory.value)
    }

    @Test
    fun anIdNobodyKnows_isAskedAboutOnce_andDrawnOnceFound() = runBlocking {
        val community = Community(lookups = mapOf("cars" to Result.success(SectionLookup.Found(cars))))
        val catalog = sectionCatalogFor(community, clock = clock)

        catalog.lookUp("cars")
        catalog.lookUp("cars")

        assertEquals(listOf("cars"), community.asked)
        assertEquals(cars, catalog.directory.value.find("cars"))
    }

    @Test
    fun aMergedId_isRemembered_andWhatItBecameIsAskedAboutToo() = runBlocking {
        val community = Community(
            lookups = mapOf(
                "autos" to Result.success(SectionLookup.Merged("cars")),
                "cars" to Result.success(SectionLookup.Found(cars)),
            ),
        )
        val store = FakeSectionStore()
        val catalog = sectionCatalogFor(community, store, clock)

        catalog.lookUp("autos")

        assertEquals(listOf("autos", "cars"), community.asked)
        assertEquals(cars, catalog.directory.value.find("autos"))
        assertEquals(mapOf("autos" to "cars"), catalog.directory.value.merged)
    }

    @Test
    fun anIdMergedIntoATopic_remembersTheTopic() = runBlocking {
        val community = Community(
            lookups = mapOf(
                "bikes" to Result.success(SectionLookup.Merged("cars", topic = "t7")),
                "cars" to Result.success(SectionLookup.Found(cars)),
            ),
        )
        val catalog = sectionCatalogFor(community, FakeSectionStore(), clock)

        catalog.lookUp("bikes")

        assertEquals(mapOf("bikes" to "t7"), catalog.directory.value.mergedTopics)
        assertEquals(cars, catalog.directory.value.find("bikes"))
    }

    @Test
    fun anIdTheServerHasNeverHeardOf_isNotAskedAboutAgain_untilTheNextAnswer() = runBlocking {
        val community = Community()
        val catalog = sectionCatalogFor(community, clock = clock)

        catalog.lookUp("ghost")
        catalog.lookUp("ghost")
        assertEquals(listOf("ghost"), community.asked)

        catalog.refresh(force = true)
        catalog.lookUp("ghost")
        assertEquals(listOf("ghost", "ghost"), community.asked)
    }

    @Test
    fun aLookupThatFails_mayBeTriedAgain() = runBlocking {
        val community = Community(lookups = mapOf("cars" to Result.failure(IOException("offline"))))
        val catalog = sectionCatalogFor(community, clock = clock)

        catalog.lookUp("cars")
        catalog.lookUp("cars")

        assertEquals(listOf("cars", "cars"), community.asked)
        assertNull(catalog.directory.value.find("cars"))
    }

    @Test
    fun aKnownId_isNeverAskedAbout() = runBlocking {
        val community = Community()
        val catalog = sectionCatalogFor(community, clock = clock)

        catalog.lookUp("food")

        assertTrue(community.asked.isEmpty())
    }

    @Test
    fun following_redrawsAtOnce_andIsKept() = runBlocking {
        val community = Community()
        val store = FakeSectionStore(SectionDirectory(sections = listOf(cars, Section(id = "boats")), fetchedAtMillis = clock.now))
        val catalog = sectionCatalogFor(community, store, clock)

        assertTrue(catalog.setFollowing("boats", now = true).isSuccess)

        assertEquals(listOf("boats", "cars"), catalog.directory.value.sections.map { it.id })
        assertEquals(listOf("boats" to true), community.followed)
        assertTrue(store.kept?.find("boats")?.following == true)
    }

    @Test
    fun aRefusedFollow_isPutBack() = runBlocking {
        val catalog = sectionCatalogFor(Community(followFails = true), FakeSectionStore(SectionDirectory(sections = listOf(cars), fetchedAtMillis = 1L)), clock)

        assertTrue(catalog.setFollowing("cars", now = true).isFailure)

        val after = catalog.directory.value.find("cars")
        assertFalse(after?.following == true)
    }

    @Test
    fun aFollowOfAMergedId_goesToTheSectionItLivesOnAs() = runBlocking {
        val community = Community()
        val kept = SectionDirectory(sections = listOf(cars), merged = mapOf("autos" to "cars"), fetchedAtMillis = 1L)
        val catalog = sectionCatalogFor(community, FakeSectionStore(kept), clock)

        catalog.setFollowing("autos", now = true)

        assertEquals(listOf("cars" to true), community.followed)
    }

    // A18: a merge kept before #254 had lost its topic, and the section opened instead of the topic.
    @Test
    fun aMergeKeptWithoutItsTopic_isAskedAboutOnceMore() = runBlocking {
        val community = Community(
            lookups = mapOf(
                "autos" to Result.success(SectionLookup.Merged("cars", topic = "t7")),
                "bikes" to Result.success(SectionLookup.Merged("cars")),
            ),
        )
        val kept = SectionDirectory(sections = listOf(cars), merged = mapOf("autos" to "cars", "bikes" to "cars"), fetchedAtMillis = clock.now)
        val catalog = sectionCatalogFor(community, FakeSectionStore(kept), clock)

        listOf("autos", "bikes").forEach(catalog::lookUp)
        val learnt = withTimeout(5_000) { catalog.directory.first { "autos" in it.mergedTopics && "bikes" in it.mergedNoTopic } }
        listOf("autos", "bikes").forEach(catalog::lookUp)

        assertEquals("t7", learnt.mergedTopics["autos"])
        assertEquals(listOf("autos", "bikes"), community.asked)
    }

    // A18: merged in the meantime, the follow came back as a plain failure.
    @Test
    fun aFollowAnsweredMerged_followsTheSectionItWentInto() = runBlocking {
        val community = object : Community() {
            override suspend fun followSection(id: String): Result<Unit> {
                followed += id to true
                return if (id == "autos") Result.failure(SectionWasMerged(into = "cars", topic = null)) else Result.success(Unit)
            }
        }
        val catalog = sectionCatalogFor(community, FakeSectionStore(SectionDirectory(sections = listOf(cars, Section(id = "autos")), fetchedAtMillis = 1L)), clock)

        assertEquals(Result.success("cars"), catalog.setFollowing("autos", now = true))

        assertEquals(listOf("autos" to true, "cars" to true), community.followed)
        assertEquals("cars", catalog.directory.value.resolve("autos"))
        assertTrue(catalog.directory.value.find("cars")?.following == true)
    }

    @Test
    fun aFollowMergedIntoATopicOrNowhere_failsSayingSo() = runBlocking {
        val answer = SectionWasMerged(into = null, topic = "t7")
        val community = object : Community() {
            override suspend fun followSection(id: String): Result<Unit> = Result.failure(answer)
        }
        val catalog = sectionCatalogFor(community, FakeSectionStore(SectionDirectory(sections = listOf(cars), fetchedAtMillis = 1L)), clock)

        assertEquals(answer, catalog.setFollowing("cars", now = true).exceptionOrNull())
        assertFalse(catalog.directory.value.find("cars")?.following == true)
    }

    @Test
    fun aRefresh_waitsForWhatWasKept_andTheAnswerIsWhatStays() = runBlocking {
        val opened = CompletableDeferred<Unit>()
        val slowStore = object : SectionStore {
            override suspend fun read(): SectionDirectory? {
                opened.await()
                return SectionDirectory(sections = listOf(cars), fetchedAtMillis = 1L)
            }

            override suspend fun write(directory: SectionDirectory) = Unit
        }
        val catalog = sectionCatalogFor(Community(), slowStore, clock)

        val refreshing = launch { catalog.refresh(force = true) }
        yield()
        assertEquals(Section.BUILT_IN, catalog.directory.value.sections)
        opened.complete(Unit)
        refreshing.join()

        assertEquals(Section.BUILT_IN, catalog.directory.value.sections)
        assertEquals(clock.now, catalog.directory.value.fetchedAtMillis)
    }
}

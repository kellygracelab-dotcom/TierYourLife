package com.artiuillab.tieryourlife.feature.community.presentation.moderation.community

import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.feature.community.domain.FakeAdminPictures
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.FakeSectionPictures
import com.artiuillab.tieryourlife.feature.community.domain.model.PictureChange
import com.artiuillab.tieryourlife.feature.community.domain.model.PictureLook
import com.artiuillab.tieryourlife.feature.community.domain.model.PictureTooSmall
import com.artiuillab.tieryourlife.feature.community.domain.model.ReadyPicture
import com.artiuillab.tieryourlife.feature.community.domain.model.Section
import com.artiuillab.tieryourlife.feature.community.domain.model.SectionStatus
import com.artiuillab.tieryourlife.feature.community.domain.model.Topic
import com.artiuillab.tieryourlife.feature.community.domain.model.TopicStatus
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.tier.domain.model.CatalogueItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.CatalogueSearchPage
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import com.artiuillab.tieryourlife.feature.tier.domain.model.ListKind
import com.artiuillab.tieryourlife.feature.tier.domain.model.PictureAttribution
import com.artiuillab.tieryourlife.feature.tier.domain.model.PictureScope
import com.artiuillab.tieryourlife.feature.tier.domain.repository.CatalogueSearchRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PicturesViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val birds = Section(id = "birds", name = "Birds", pictureUrl = "https://tieryourlife.com/img/original/sections/birds/a.webp")
    private val waiting = Section(id = "cars", name = "Cars", status = SectionStatus.Pending)
    private val owl = Topic("owl", "Owls", "birds", TopicStatus.Approved, pictureUrl = "https://tieryourlife.com/img/original/topics/owl/o.webp")
    private val crow = Topic("crow", "Crows", "birds", TopicStatus.Approved)

    private val community = object : FakeCommunityRepository() {
        override suspend fun sections() = Result.success(listOf(birds, waiting) + Section.BUILT_IN.take(1))
    }
    private val admin = FakeAdminPictures(
        topics = mapOf("birds" to listOf(owl, crow)),
        looks = mapOf(birds.pictureUrl!! to PictureLook(dim = true, narrow = false), owl.pictureUrl!! to PictureLook(dim = false, narrow = false)),
    )
    private val pictures = FakeSectionPictures()
    private val search = object : CatalogueSearchRepository {
        var answer: Result<CatalogueSearchPage> = Result.success(
            CatalogueSearchPage(
                items = listOf(
                    CatalogueItem("1", "Owl", null, "https://upload.wikimedia.org/owl.jpg", attribution = PictureAttribution("commons", link = "https://commons.wikimedia.org/wiki/File:Owl.jpg")),
                    CatalogueItem("2", "No picture", null, null),
                ),
                hasMore = false,
            ),
        )
        val asked = mutableListOf<String>()

        override suspend fun search(
            query: String,
            languageTag: String?,
            page: Int,
            scope: PictureScope,
            everywhere: Boolean,
            quick: Boolean,
            kind: ListKind,
        ): Result<CatalogueSearchPage> {
            asked += query
            return answer
        }
    }

    private fun model() = PicturesViewModel(community, admin, pictures, search)

    private suspend fun PicturesViewModel.ready(): PicturesState.Ready {
        until { (state.value as? PicturesState.Ready)?.topics != null }
        return state.value as PicturesState.Ready
    }

    @Test
    fun theTab_showsApprovedSections_theFirstChosen_itsTopics_andHowEachPictureLooks() = runBlocking<Unit> {
        val model = model()
        model.load()

        val ready = model.ready()
        until { (model.state.value as PicturesState.Ready).looks.size == 2 }
        val looks = (model.state.value as PicturesState.Ready).looks

        assertEquals(listOf("birds", Section.BUILT_IN.first().id), ready.sections.map { it.id })
        assertEquals("birds", ready.chosen)
        assertEquals(listOf("owl", "crow"), ready.topics!!.map { it.id })
        assertFalse(looks.getValue(birds.pictureUrl!!)!!.ok)
        assertTrue(looks.getValue(owl.pictureUrl!!)!!.ok)
    }

    @Test
    fun choosingAnotherSection_readsItsTopics_andAPictureIsLookedAtOnce() = runBlocking<Unit> {
        val model = model()
        model.load()
        model.ready()

        model.choose("other")
        until { (model.state.value as PicturesState.Ready).topics?.isEmpty() == true }
        model.choose("birds")
        until { (model.state.value as PicturesState.Ready).topics?.size == 2 }

        assertEquals(1, admin.asked.flatten().count { it == owl.pictureUrl })
    }

    @Test
    fun aFailedRead_saysSo() = runBlocking<Unit> {
        val failing = object : FakeCommunityRepository() {
            override suspend fun sections(): Result<List<Section>> = Result.failure(IllegalStateException("offline"))
        }
        val model = PicturesViewModel(failing, admin, pictures, search)

        model.load()
        until { model.state.value == PicturesState.Failed }
    }

    @Test
    fun movingTheFocus_andSaving_sendsTheFocusAlone_thenSaysSaved_andReadsAgain() = runBlocking<Unit> {
        val model = model()
        model.load()
        model.ready()
        val window = model.window

        window.open(PictureTarget.OfSection(birds, "Birds"))
        assertFalse(window.window.value!!.changed)
        window.move(CoverFocus(0.2f, 0.3f, 1f))
        window.save()
        val news = withTimeout(WAIT) { model.news.first() }

        assertEquals(R.string.admin_pictures_saved, news.text)
        assertEquals(listOf("birds" to PictureChange(null, null, CoverFocus(0.2f, 0.3f, 1f))), admin.sectionChanges)
        assertNull(window.window.value)
        assertTrue(pictures.readyUploads.isEmpty())
    }

    @Test
    fun aFoundPicture_isMadeReady_uploadedWhole_andTheTopicCreditsItsPage() = runBlocking<Unit> {
        val model = model()
        val window = model.window
        window.open(PictureTarget.OfTopic(crow))

        window.find("Crows")
        window.find("Owl")
        window.searchNow()
        until { window.window.value?.finding?.found != null }
        val found = window.window.value!!.finding!!.found!!
        assertEquals(listOf("Owl"), search.asked)
        assertEquals(listOf("1"), found.map { it.id })

        window.take(found.single().imageUrl!!, found.single().attribution?.link)
        until { window.window.value?.fresh != null }
        assertNull(window.window.value!!.finding)
        val ready = window.window.value!!.fresh!!.uri
        window.save()
        until { window.window.value == null }

        assertEquals(listOf(ready), pictures.readyUploads)
        assertEquals(listOf("crow" to PictureChange("picture-1", "https://commons.wikimedia.org/wiki/File:Owl.jpg", null)), admin.topicChanges)
    }

    @Test
    fun aSmallPicture_isRefused_withItsSize_andUseTheOldOneGoesBack() = runBlocking<Unit> {
        pictures.readyAnswer = { Result.failure(PictureTooSmall(900, 700)) }
        val model = model()
        val window = model.window
        window.open(PictureTarget.OfSection(birds, "Birds"))

        window.take("content://media/1", null)
        until { window.window.value?.trouble != null }
        assertEquals(PictureTrouble.TooSmall(900, 700), window.window.value!!.trouble)

        pictures.readyAnswer = { Result.success(ReadyPicture("file:///ready.webp", 1600, 1000)) }
        window.take("content://media/2", null)
        until { window.window.value?.fresh != null }
        assertEquals("file:///ready.webp", window.window.value!!.shown)
        window.useOld()

        assertEquals(birds.pictureUrl, window.window.value!!.shown)
        assertFalse(window.window.value!!.changed)
    }

    @Test
    fun aTallPicture_startsInItsMiddle_saidOutright_andAWideOne_withNoFocus() = runBlocking<Unit> {
        val window = model().window
        window.open(PictureTarget.OfSection(birds, "Birds"))

        pictures.readyAnswer = { Result.success(ReadyPicture("file:///tall.webp", 1000, 1500)) }
        window.take("content://media/1", null)
        until { window.window.value?.fresh != null }
        assertEquals(CoverFocus.CENTRED, window.window.value!!.focus)

        pictures.readyAnswer = { Result.success(ReadyPicture("file:///wide.webp", 1800, 600)) }
        window.take("content://media/2", null)
        until { window.window.value?.fresh?.uri == "file:///wide.webp" }
        assertNull(window.window.value!!.focus)
    }

    @Test
    fun aRefusedSave_keepsTheWindowOpen_andSaysSo() = runBlocking<Unit> {
        admin.changeAnswer = Result.failure(IllegalStateException("409"))
        val model = model()
        val window = model.window
        window.open(PictureTarget.OfTopic(owl))

        window.move(CoverFocus(0.5f, 0.1f, 1f))
        window.save()
        until { window.window.value?.trouble != null }

        assertEquals(PictureTrouble.NotSaved, window.window.value!!.trouble)
        assertFalse(window.window.value!!.saving)
        window.close()
        assertNull(window.window.value)
    }

    @Test
    fun aFailedSearch_saysSo() = runBlocking<Unit> {
        search.answer = Result.failure(IllegalStateException("offline"))
        val window = model().window
        window.open(PictureTarget.OfTopic(owl))

        window.find("Owls")
        window.searchNow()
        until { window.window.value?.trouble != null }

        assertEquals(PictureTrouble.SearchFailed, window.window.value!!.trouble)
        window.find(null)
        assertNull(window.window.value!!.finding)
    }

    private suspend fun until(check: () -> Boolean) = withTimeout(WAIT) {
        while (!check()) delay(10)
    }

    private companion object {
        const val WAIT = 5_000L
    }
}

package com.artiuillab.tieryourlife.feature.community.presentation.navigation

import androidx.lifecycle.SavedStateHandle
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import org.junit.Assert.assertEquals
import org.junit.Test

class ListRoutePicturesTest {

    private val pictures = listOf(
        "https://tieryourlife.com/img/200/published/l1/a.webp",
        "https://firebasestorage.googleapis.com/v0/b/x/o/published%2Fl1%2Fb?alt=media&token=t",
    )
    private val summary = PublishedListSummary(id = "l1", title = "Films", authorUid = "u1", authorName = "Ann", category = "movies", itemCount = 2, updatedAtMillis = 0, previewImages = pictures)

    @Test
    fun theCardsPictures_travelWithTheRoute() {
        assertEquals(pictures, CommunityRoute.CommunityList.of(summary).preview()?.previewImages)
    }

    @Test
    fun theCardsPictures_comeBackFromTheSavedState() {
        val route = CommunityRoute.CommunityList.of(summary)
        val handle = SavedStateHandle(
            mapOf(
                CommunityRoute.CommunityList::publishedId.name to route.publishedId,
                CommunityRoute.CommunityList::title.name to route.title,
                CommunityRoute.CommunityList::previewImages.name to route.previewImages,
            ),
        )
        assertEquals(pictures, handle.communityListRoute().preview()?.previewImages)
    }

    @Test
    fun aCardWithoutPictures_bringsNone() {
        assertEquals(emptyList<String>(), CommunityRoute.CommunityList.of(summary.copy(previewImages = emptyList())).preview()?.previewImages)
    }
}

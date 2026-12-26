package com.artiuillab.tieryourlife.feature.tier.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PictureIdentityTest {

    @Test
    fun aCatalogueAddressAndItsCopy_areOnePicture() {
        val address = "https://upload.wikimedia.org/wikipedia/commons/a/ab/Dune.jpg"
        val name = PictureIdentity.of(address)!!
        assertEquals(name, PictureIdentity.of("https://firebasestorage.googleapis.com/v0/b/b/o/published%2Flist1%2F$name.jpg?alt=media"))
    }

    @Test
    fun aCopyKnowsTheAddressItCameFrom() {
        val copy = TierItem(1, "Dune", "https://example.invalid/published/l/w-0123456789abcdef0123456789abcdef.jpg")
        val withOrigin = copy.copy(attribution = PictureAttribution(source = "tmdb", originalUrl = "https://image.tmdb.org/t/p/w500/x.jpg"))
        assertEquals(PictureIdentity.of("https://image.tmdb.org/t/p/w500/x.jpg"), PictureIdentity.of(withOrigin))
    }

    @Test
    fun aPosterAndTheCopyMadeOfIt_areOne_andOtherPosters_areNot() {
        val poster = "https://image.tmdb.org/t/p/w500/a.jpg"
        assertEquals(PictureIdentity.of(poster), PictureIdentity.of("https://example.invalid/published/l/${PictureIdentity.of(poster)}.jpg"))
        assertNotEquals(PictureIdentity.of("https://image.tmdb.org/t/p/w500/a.jpg"), PictureIdentity.of("https://image.tmdb.org/t/p/w500/b.jpg"))
    }

    @Test
    fun ourOwnPicture_isItsFile_withoutTheAttempt() {
        assertEquals(
            PictureIdentity.of("https://firebasestorage.googleapis.com/v0/b/b/o/published%2Fl%2Fphoto42_p_3f2a9c1e-77aa.jpg?alt=media"),
            PictureIdentity.of("https://tieryourlife.web.app/img/w400/published/l/photo42.webp"),
        )
        assertEquals(PictureIdentity.of("/data/pictures/photo42.jpg"), PictureIdentity.of("https://tieryourlife.com/img/original/published/l/photo42"))
    }
}

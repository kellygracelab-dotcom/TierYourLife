package com.artiuillab.tieryourlife.feature.tier.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PictureKeyTest {

    @Test
    fun everyAddressOfOnePublicPicture_isOneKey() {
        val addresses = listOf(
            "https://firebasestorage.googleapis.com/v0/b/tieryourlife.firebasestorage.app/o/published%2Ffilms%2Fdune_p_1?alt=media",
            "https://firebasestorage.googleapis.com/v0/b/tieryourlife.firebasestorage.app/o/published%2ffilms%2fdune_p_1?alt=media&token=t",
            "https://tieryourlife.com/img/original/published/films/dune_p_1",
            "https://www.tieryourlife.com/img/original/published/films/dune_p_1",
            "https://tieryourlife.web.app/img/original/published/films/dune_p_1",
            "https://tieryourlife.firebaseapp.com/img/original/published/films/dune_p_1",
            "https://tieryourlife-img.web.app/img/400/published/films/dune_p_1",
            "https://tieryourlife-img.web.app/img/400/published/films/dune_p_1?v=3",
            "https://tieryourlife.com/img/w400/published/films/dune_p_1?v=3",
        )
        assertEquals(setOf("published/films/dune_p_1"), addresses.map(::pictureKey).toSet())
        assertNotEquals(pictureKey(addresses[0]), pictureKey("https://tieryourlife.com/img/original/published/films/heat"))
        assertNotEquals("a file of that name in another list", pictureKey(addresses[0]), pictureKey("https://tieryourlife.com/img/original/published/books/dune_p_1"))
    }

    @Test
    fun anyOtherAddress_isItself() {
        listOf(
            "https://image.tmdb.org/t/p/w500/a.jpg?x=1",
            "file:///data/pictures/a",
            "https://firebasestorage.googleapis.com/v0/b/tieryourlife.firebasestorage.app/o/users%2Fann%2Fphoto?alt=media&token=t",
            "https://elsewhere.com/img/original/published/films/dune",
            "https://tieryourlife.com/img/original/published/films/../dune",
        ).forEach { assertEquals(it, pictureKey(it)) }
        assertNull(pictureKey(null))
    }
}

package com.artiuillab.tieryourlife.core.settings

/**
 * Things the app has built and is not offering yet. A switch rather than a
 * deletion: the code and its tests keep compiling and running, so nothing
 * rots while it waits.
 */
object Features {

    /**
     * Card pictures with Gemini. Off for the first release: every generation
     * costs money and nothing charges for one yet. The server is the real
     * switch (`OFFER_GENERATION`); this only decides whether somebody is
     * offered something that would fail.
     */
    const val GENERATION_OFFERED = false

    /**
     * Google's own review card after the first finished list (ReviewMoments). On in the closed test
     * since 12.12 (Danylo: «Да, включай»): the testers' reviews reach Testing feedback privately.
     */
    const val REVIEW_CARD_OFFERED = true

    /**
     * The review card's moment for production (Marketing, 12.12): a finished list on the second day of
     * use, or the third finished list, whichever comes first. Off in the closed test, where the first
     * finished list after ten minutes asks. Turn it on before the production release; see
     * docs/play-internal-delivery.md.
     */
    const val REVIEW_MOMENT_PRODUCTION = false
}

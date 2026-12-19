package com.artiuillab.tieryourlife.feature.tier.board

import android.content.Context
import android.net.ConnectivityManager
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.core.content.getSystemService
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetwork
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

/**
 * QA of 19.12, P1: a community list's board, shown without the person's own board screen around it,
 * asks again for a picture that failed offline once the phone is back online.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BoardNetworkReturnsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val asked = AtomicInteger()

    @OptIn(DelicateCoilApi::class)
    private fun offlinePictures() = SingletonImageLoader.setUnsafe(
        ImageLoader.Builder(context).memoryCache(null).diskCache(null).components {
            add(Interceptor { chain -> asked.incrementAndGet().let { ErrorResult(null, chain.request, IOException("offline")) } })
        }.build(),
    )

    @After
    fun reset() = SingletonImageLoader.reset()

    @Test
    fun theBoardAlone_asksAgainForAPictureThatFailedOffline_whenTheNetworkComesBack() {
        offlinePictures()
        val board = TierList(
            id = 1,
            title = "Films",
            tiers = listOf(
                Tier(1, "S", "#FF7F7F", "#FF7F7F", emptyList()),
                Tier(2, "Pool", "#888888", "#888888", listOf(TierItem(10, "Akira", "https://img.test/akira")), isPool = true),
            ),
        )
        composeRule.setContent { TierYourLifeTheme { TierDetailScreenContent(state = TierDetailUiState.Success(board)) } }
        composeRule.waitUntil(5_000) { asked.get() >= 1 }
        composeRule.waitForIdle()
        val before = asked.get()

        val callbacks = shadowOf(context.getSystemService<ConnectivityManager>()).networkCallbacks
        assertTrue("the board listens for the network", callbacks.isNotEmpty())
        composeRule.runOnIdle { callbacks.forEach { it.onAvailable(ShadowNetwork.newInstance(1)) } }

        composeRule.waitUntil(5_000) { asked.get() > before }
    }
}

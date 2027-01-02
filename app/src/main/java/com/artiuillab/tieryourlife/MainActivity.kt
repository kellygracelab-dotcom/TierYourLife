package com.artiuillab.tieryourlife

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.app.LocaleManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toDrawable
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.core.settings.NoteCornerChoice
import com.artiuillab.tieryourlife.core.settings.ReviewMoments
import com.artiuillab.tieryourlife.core.settings.ThemeChoice
import com.artiuillab.tieryourlife.core.usage.UsageFeature
import com.artiuillab.tieryourlife.feature.account.domain.repository.PublicRulesConsent
import com.artiuillab.tieryourlife.feature.push.domain.PushOpen
import com.artiuillab.tieryourlife.navigation.PublicRulesOverlay
import com.google.android.play.core.review.ReviewManagerFactory
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

// AppCompatActivity provides per-app locale support below API 33.
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private val viewModel: AppViewModel by viewModels()

    @Inject
    lateinit var publicRules: PublicRulesConsent

    @Inject
    lateinit var noteCorner: NoteCornerChoice

    private val appPreferences: AppPreferences by lazy(LazyThreadSafetyMode.NONE) {
        EntryPointAccessors.fromApplication(
            applicationContext,
            AppPreferencesEntryPoint::class.java,
        ).appPreferences()
    }

    private val reviewMoments: ReviewMoments by lazy(LazyThreadSafetyMode.NONE) {
        EntryPointAccessors.fromApplication(applicationContext, AppPreferencesEntryPoint::class.java).reviewMoments()
    }

    /** Where a tapped notification asked to go, until the app has gone there. */
    private var opening by mutableStateOf<PushOpen?>(null)

    override fun onStart() {
        super.onStart()
        // Android 13 and later: the app's page in the system settings has a language of its own.
        languageChosenInAndroid()?.let(viewModel::adoptLanguage)
        val app = application as TierYourLifeApplication
        app.colourSync.backOnScreen()
        app.profileOnReturn.backOnScreen()
        app.usage.sessionStarted()
        // Switches in the system's settings and the language change while the app is away.
        app.push.onForeground()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        opening = intent.pushOpen()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) (application as TierYourLifeApplication).usage.sessionEnded()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        applyStoredLocale()
        super.onCreate(savedInstanceState)
        applyWindowBackground()
        enableEdgeToEdge()
        // Only the first time: made again after a rotation, the activity has already gone there.
        if (savedInstanceState == null) opening = intent.pushOpen()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { reviewMoments.asks.collect { askForReview() } }
        }
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val colour by viewModel.colour.collectAsStateWithLifecycle()

            val boardLayoutMemory = remember { PreferencesBoardLayoutMemory(appPreferences, noteCorner) }
            LaunchedEffect(boardLayoutMemory) { boardLayoutMemory.followNoteCorner() }
            val tipMemory = remember { PreferencesTipMemory(appPreferences) }

            AppRoot(
                state = state,
                usage = (application as TierYourLifeApplication).usage,
                colour = colour,
                boardLayoutMemory = boardLayoutMemory,
                tipMemory = tipMemory,
                onThemeChoiceChange = viewModel::setThemeChoice,
                onLanguageTagChange = { tag ->
                    viewModel.setLanguageTag(tag)
                    applyLocale(tag)
                },
                overlay = { PublicRulesOverlay(publicRules) },
                opening = opening,
                onOpened = { opening = null },
            )
        }
    }

    /** Play decides whether its card shows; nothing waits for it, and nothing is said when it does not. */
    private fun askForReview() {
        (application as TierYourLifeApplication).usage.count(UsageFeature.ReviewAsked)
        val manager = ReviewManagerFactory.create(this)
        manager.requestReviewFlow().addOnCompleteListener { request ->
            if (request.isSuccessful && !isFinishing) {
                manager.launchReviewFlow(this, request.result)
            } else {
                Timber.i(request.exception, "Play's review card was not available")
            }
        }
    }

    // Neither cleared nor overruled: a language selected through Android settings is the later choice.
    private fun applyStoredLocale() {
        if (languageChosenInAndroid() == null) appPreferences.languageTag()?.let(::applyLocale)
    }

    private fun languageChosenInAndroid(): String? = LocaleManagerCompat.getApplicationLocales(this)[0]?.toLanguageTag()

    private fun applyLocale(tag: String?) {
        val locales = tag?.let { LocaleListCompat.forLanguageTags(it) } ?: LocaleListCompat.getEmptyLocaleList()
        AppCompatDelegate.setApplicationLocales(locales)
    }

    // Prevents a flash when the in-app choice differs from the system theme.
    private fun applyWindowBackground() {
        val color = when (appPreferences.themeChoice()) {
            ThemeChoice.LIGHT -> ContextCompat.getColor(this, R.color.window_background_light)
            ThemeChoice.DARK -> ContextCompat.getColor(this, R.color.window_background_dark)
            ThemeChoice.SYSTEM -> ContextCompat.getColor(this, R.color.window_background)
        }
        window.setBackgroundDrawable(color.toDrawable())
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface AppPreferencesEntryPoint {
    fun appPreferences(): AppPreferences

    fun reviewMoments(): ReviewMoments
}

private fun Intent.pushOpen(): PushOpen? = PushOpen.fromExtras { getStringExtra(it) }

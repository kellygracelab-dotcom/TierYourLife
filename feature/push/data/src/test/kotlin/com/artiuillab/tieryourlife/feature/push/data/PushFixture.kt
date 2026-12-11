package com.artiuillab.tieryourlife.feature.push.data

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import androidx.test.core.app.ApplicationProvider
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.community.domain.FakeAdminWaiting
import com.artiuillab.tieryourlife.feature.community.domain.model.AdminCounts
import com.artiuillab.tieryourlife.feature.push.data.remote.ForgetTokenDto
import com.artiuillab.tieryourlife.feature.push.data.remote.PushApi
import com.artiuillab.tieryourlife.feature.push.data.remote.PushRegisteredDto
import com.artiuillab.tieryourlife.feature.push.data.remote.PushTokenDto
import com.artiuillab.tieryourlife.feature.push.data.remote.SearchCancelDto
import com.artiuillab.tieryourlife.feature.push.data.remote.SearchWaitDto
import com.artiuillab.tieryourlife.feature.push.data.remote.SearchWaitsDto
import okhttp3.ResponseBody.Companion.toResponseBody
import org.robolectric.Shadows.shadowOf
import retrofit2.HttpException
import retrofit2.Response

/** The push module put together on Robolectric, with the server and the account played by fakes. */
internal class PushFixture(signedIn: String? = OWNER) {
    val context: Application = ApplicationProvider.getApplicationContext()
    val accounts = FakeAccountRepository(account(signedIn))
    val api = FakePushApi()
    val waiting = FakeAdminWaiting(answer = Result.success(AdminCounts(owner = true)))
    val prefs = PushPreferences(context)
    val channels = NotificationChannels(context)
    val settings = AndroidPushSettings(context, prefs, channels, accounts)
    val notifier = PushNotifier(context, settings, waiting)
    val registrar = PushRegistrar(api, { TOKEN }, accounts, settings, channels, notifier, FakeAppPreferences())

    init {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        // The app's launcher, which a tapped notification opens; a library has none of its own.
        val launcher = ComponentName(context, "com.artiuillab.tieryourlife.MainActivity")
        shadowOf(context.packageManager).apply {
            addActivityIfNotPresent(launcher)
            addIntentFilterForActivity(launcher, IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) })
        }
        channels.ensureShared()
    }

    val shown get() = shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications

    fun signIn(uid: String?) {
        accounts.accounts.value = account(uid)
    }

    companion object {
        const val OWNER = "owner-uid"
        const val TOKEN = "token-1"

        fun account(uid: String?): Account = if (uid == null) Account.Guest else Account.SignedIn(email = "$uid@example.invalid", photoUrl = null, uid = uid)
    }
}

internal class FakePushApi : PushApi {
    /** Which uids the server calls the owner's. */
    var owners = setOf(PushFixture.OWNER)
    var uidNow: () -> String? = { null }
    val registered = mutableListOf<PushTokenDto>()
    val forgotten = mutableListOf<String>()

    override suspend fun register(request: PushTokenDto): PushRegisteredDto {
        registered += request
        return PushRegisteredDto(ok = true, admin = uidNow() in owners)
    }

    override suspend fun forget(request: ForgetTokenDto) {
        forgotten += request.token
    }

    /** What the server answers «Notify me» with: null is yes, a code is that refusal. */
    var waitRefusal: Int? = null
    var cancelRefusal: Int? = null
    val waitedFor = mutableListOf<SearchWaitDto>()
    var alreadyWaiting = listOf<String>()

    override suspend fun waitFor(request: SearchWaitDto) {
        waitRefusal?.let { throw HttpException(Response.error<Unit>(it, "{}".toResponseBody())) }
        waitedFor += request
    }

    override suspend fun stopWaiting(request: SearchCancelDto) {
        cancelRefusal?.let { throw HttpException(Response.error<Unit>(it, "{}".toResponseBody())) }
    }

    override suspend fun waits() = SearchWaitsDto(alreadyWaiting.map { SearchCancelDto(it) })
}

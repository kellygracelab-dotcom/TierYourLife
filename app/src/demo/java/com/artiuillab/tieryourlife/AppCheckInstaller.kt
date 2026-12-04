package com.artiuillab.tieryourlife

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.storage.FirebaseStorage

/**
 * The QA build (docs/qa-demo-build.md): the project `demo-tieryourlife` of its own
 * google-services.json, which exists only in the Firebase emulators on the computer
 * the Android emulator runs on. No App Check provider: the proxy there asks for none.
 */
object AppCheckInstaller {

    /** The computer, as the Android emulator sees it. */
    private const val HOST = "10.0.2.2"
    private const val AUTH_PORT = 9099
    private const val STORAGE_PORT = 9199

    fun install(application: Application) {
        FirebaseApp.initializeApp(application)
        FirebaseAuth.getInstance().useEmulator(HOST, AUTH_PORT)
        FirebaseStorage.getInstance().useEmulator(HOST, STORAGE_PORT)
        DemoAccount.signIn(application)
    }
}

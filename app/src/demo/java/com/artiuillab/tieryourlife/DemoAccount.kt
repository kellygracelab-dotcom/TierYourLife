package com.artiuillab.tieryourlife

import android.app.Application
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.userProfileChangeRequest
import timber.log.Timber
import java.io.File

/**
 * Google sign-in cannot reach the Auth emulator, so an account comes from a file
 * pushed with adb: `demo-account.txt` in the app's external files folder, holding
 * an e-mail, a password and, for a new account, a name, one per line. It is
 * signed into, or made, at launch, and the file is deleted once that worked.
 */
internal object DemoAccount {

    private const val FILE = "demo-account.txt"

    fun signIn(application: Application) {
        val file = File(application.getExternalFilesDir(null) ?: return, FILE)
        val lines = runCatching { file.readLines() }.getOrNull()?.map { it.trim() }?.filter { it.isNotEmpty() } ?: return
        val email = lines.getOrNull(0) ?: return
        val password = lines.getOrNull(1) ?: return
        val name = lines.getOrNull(2) ?: email.substringBefore('@')
        val auth = FirebaseAuth.getInstance()
        auth.signInWithEmailAndPassword(email, password)
            .continueWithTask { signedIn ->
                if (signedIn.isSuccessful) {
                    signedIn
                } else {
                    auth.createUserWithEmailAndPassword(email, password).continueWithTask { made ->
                        val user = checkNotNull(made.result.user)
                        user.updateProfile(userProfileChangeRequest { displayName = name }).continueWith { made.result }
                    }
                }
            }
            .addOnSuccessListener { file.delete() }
            .addOnFailureListener { Timber.w(it, "The demo account could not sign in") }
    }
}

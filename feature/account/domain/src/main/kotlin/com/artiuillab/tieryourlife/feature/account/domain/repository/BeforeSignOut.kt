package com.artiuillab.tieryourlife.feature.account.domain.repository

/**
 * Something a module does while the account is still signed in, as it signs
 * out: the requests still go as that account. Each is given a few seconds and
 * cannot stop the sign-out.
 */
fun interface BeforeSignOut {
    suspend fun run()
}

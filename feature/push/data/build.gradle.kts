plugins {
    alias(libs.plugins.tieryourlife.android.library)
    alias(libs.plugins.tieryourlife.hilt)
    alias(libs.plugins.tieryourlife.network)
}

android {
    namespace = "com.artiuillab.tieryourlife.feature.push.data"

    // The notifications are checked in the words people read.
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(projects.core.network)
    implementation(projects.core.logging)
    implementation(projects.core.settings)
    implementation(projects.feature.push.domain)
    implementation(projects.feature.account.domain)
    // Whether the account signed in now is the owner's, asked again when «Waiting for you» arrives.
    implementation(projects.feature.community.domain)
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    testImplementation(testFixtures(projects.feature.account.domain))
    testImplementation(testFixtures(projects.feature.community.domain))
    testImplementation(testFixtures(projects.core.settings))
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.junit)
}

plugins {
    alias(libs.plugins.tieryourlife.android.library)
    alias(libs.plugins.tieryourlife.android.library.compose)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "com.artiuillab.tieryourlife.feature.tier.board"

    // The board drawn on the JVM by Robolectric, compared with the pictures in
    // src/test/screenshots; resources must be real for it to look like itself.
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(projects.core.logging)
    implementation(projects.core.settings)
    implementation(projects.core.theme)
    implementation(projects.core.usage)
    implementation(projects.feature.tier.domain)
    // A board's settings sheet publishes it, and says why it could not.
    implementation(projects.feature.community.domain)
    implementation(projects.feature.play.domain)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.coil.compose)
    // The real loader of pictures, to see what sharing a board asks the network for.
    testImplementation(projects.feature.tier.data)
    testImplementation(libs.coil.network.okhttp)
    testImplementation(testFixtures(projects.core.usage))
    testImplementation(testFixtures(projects.core.theme))
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
}

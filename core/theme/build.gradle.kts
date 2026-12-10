plugins {
    alias(libs.plugins.tieryourlife.android.library)
    alias(libs.plugins.tieryourlife.android.library.compose)
}

android {
    namespace = "com.artiuillab.tieryourlife.core.theme"

    testFixtures {
        enable = true
    }
}

dependencies {
    implementation(projects.core.logging)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.androidx.lifecycle.runtime.compose)
    // Back closes a tip (TipHost).
    implementation(libs.androidx.activity.compose)
    implementation(libs.material.color.utilities)
    // The proxy's colour vectors, read as they are.
    testImplementation(libs.kotlinx.serialization.json)

    // One poster and one photo with a face at its edge, drawn alike on every run, for the goldens (Codex D13).
    testFixturesImplementation(platform(libs.androidx.compose.bom))
    testFixturesImplementation(libs.androidx.compose.ui)
    testFixturesImplementation(libs.coil.compose)
}

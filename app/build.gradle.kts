plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.tieryourlife.hilt)
    alias(libs.plugins.tieryourlife.navigation)
    alias(libs.plugins.google.services)
    alias(libs.plugins.firebase.crashlytics)
    alias(libs.plugins.baselineprofile)
}

// Play refuses a version code it has already seen. The commit count keeps each
// build from main above the last without anyone remembering to raise it.
val commitCount = providers.exec {
    commandLine("git", "rev-list", "--count", "HEAD")
    isIgnoreExitValue = true
}.standardOutput.asText.map { it.trim().toIntOrNull() ?: 1 }

// The upload key lives outside the repository, and so do these four properties:
// ~/.gradle/gradle.properties. Without them a release build is left unsigned.
val uploadStoreFile = providers.gradleProperty("tieryourlife.upload.storeFile")

android {
    namespace = "com.artiuillab.tieryourlife"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    // Only the app's own eleven: a library's Italian beside the app's English read as two languages at once.
    androidResources {
        localeFilters += listOf("en", "uk", "ru", "es", "pt-rBR", "de", "fr", "pl", "tr", "ja", "ar")
    }

    defaultConfig {
        applicationId = "com.artiuillab.tieryourlife"
        minSdk = 26
        targetSdk = 37
        versionCode = providers.gradleProperty("tieryourlife.versionCode").map(String::toInt).orElse(commitCount).get()
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (uploadStoreFile.isPresent) {
            create("upload") {
                storeFile = file(uploadStoreFile.get())
                storePassword = providers.gradleProperty("tieryourlife.upload.storePassword").get()
                keyAlias = providers.gradleProperty("tieryourlife.upload.keyAlias").get()
                keyPassword = providers.gradleProperty("tieryourlife.upload.keyPassword").get()
            }
        }
    }

    buildTypes {
        debug {
            manifestPlaceholders["crashlyticsCollection"] = "false"
            configure<com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension> {
                mappingFileUploadEnabled = false
            }
        }
        release {
            manifestPlaceholders["crashlyticsCollection"] = "true"
            signingConfig = signingConfigs.findByName("upload")
            isMinifyEnabled = true
            isShrinkResources = true
            // Release stacks arrive obfuscated without it.
            configure<com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension> {
                mappingFileUploadEnabled = true
            }
        }
        // Release as Play ships it, minus Play: debug-signed under the same id, so
        // it installs over the debug build and keeps its data, and with the debug
        // App Check provider, since Play Integrity fails on a sideloaded install.
        create("fast") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
            manifestPlaceholders["crashlyticsCollection"] = "false"
        }
        // For QA against the proxy in the Firebase emulators, project demo-tieryourlife
        // (docs/qa-demo-build.md). Its own application id, which Play and every real
        // Firebase project have never heard of, and its own google-services.json.
        create("demo") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".demo"
            versionNameSuffix = "-demo"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "debug"
            manifestPlaceholders["crashlyticsCollection"] = "false"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // A warning that only warns is read once; every one fails the build.
    lint {
        warningsAsErrors = true
        abortOnError = true
        // "A newer version exists" turns red on the day a library ships, with
        // nothing in the code changed. Dependabot brings the updates instead.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // Play would install only the phone's own languages, and the in-app
    // language picker would then switch to strings that are not on the device.
    bundle {
        language {
            enableSplit = false
        }
    }
}

// Only Play's build sends its mapping file. The copies of release made here, and
// the ones the baseline profile plugin makes, would inherit the upload otherwise.
androidComponents {
    finalizeDsl { android ->
        android.buildTypes.matching { it.name != "release" }.configureEach {
            configure<com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension> {
                mappingFileUploadEnabled = false
            }
        }
    }
}

// Generated by hand on an emulator (see baselineprofile/), never on every build:
// it takes a device and several minutes.
baselineProfile {
    automaticGenerationDuringBuild = false
    mergeIntoMain = true
    dexLayoutOptimization = true
    // Release needs the upload key to install, so the journeys run on fast;
    // the profile they write lands in main and ships with every type.
    variants {
        create("fast") {
            from(project(":baselineprofile"))
        }
    }
}

// The same as every other Compose module (build-logic AndroidComposeConventionPlugin).
val composeStability = rootProject.layout.projectDirectory.file("config/compose/stability.conf")
composeCompiler {
    stabilityConfigurationFiles.add(composeStability)
}
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    inputs.file(composeStability).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("composeStability")
}

dependencies {
    implementation(projects.core.logging)
    implementation(projects.core.settings)
    implementation(projects.core.theme)
    implementation(projects.core.usage)
    implementation(projects.navigation)
    implementation(projects.feature.account.data)
    implementation(projects.feature.account.domain)
    implementation(projects.feature.tier.data)
    implementation(projects.feature.community.data)
    implementation(projects.feature.aistudio.data)
    implementation(projects.feature.play.data)
    implementation(projects.feature.push.data)
    implementation(projects.feature.push.domain)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.coil.core)
    implementation(libs.androidx.profileinstaller)
    // Play's own review card, asked once after the first finished list (ReviewMoments).
    implementation(libs.play.review.ktx)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.appcheck)
    implementation(libs.firebase.crashlytics)
    implementation(libs.firebase.auth)
    implementation(libs.firebase.appcheck.playintegrity)
    debugImplementation(libs.firebase.appcheck.debug)
    "fastImplementation"(libs.firebase.appcheck.debug)
    "demoImplementation"(libs.firebase.storage)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
}

// Debug-signed with the debug App Check provider: Play must never be offered it.
// Checked when the graph is built, so it holds before any task runs, under --dry-run
// and for packageFastBundle on its own, which makes the same AAB.
val fastBundleTasks = setOf("bundleFast", "packageFastBundle", "signFastBundle")
gradle.taskGraph.whenReady {
    if (allTasks.any { it.project == project && it.name in fastBundleTasks }) {
        throw GradleException("The fast build is for sideloading; Play gets bundleRelease.")
    }
}

// The demo build talks only to emulators on the computer it was built for.
val demoBundleTasks = setOf("bundleDemo", "packageDemoBundle", "signDemoBundle")
gradle.taskGraph.whenReady {
    if (allTasks.any { it.project == project && it.name in demoBundleTasks }) {
        throw GradleException("The demo build is for the Firebase emulators; Play gets bundleRelease.")
    }
}

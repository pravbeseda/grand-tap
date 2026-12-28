import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.detekt)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kover)
}

android {
    namespace = "dev.kalugaman.grandtap"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "dev.kalugaman.grandtap"
        minSdk = 26
        targetSdk = 37
        // The release workflow passes the number of commits, so that every release installs over the one before.
        versionCode = providers.gradleProperty("GT_VERSION_CODE").map(String::toInt).getOrElse(1)
        versionName = "0.1.0"
        testInstrumentationRunner = "dev.kalugaman.grandtap.TestRunner"
    }

    // Without the key, as in the checks of a pull request, the release build comes out unsigned.
    val keyStore = providers.gradleProperty("GT_STORE_FILE").orNull
    if (keyStore != null) {
        signingConfigs.create("release") {
            storeFile = file(keyStore)
            storePassword = providers.gradleProperty("GT_STORE_PASSWORD").get()
            keyAlias = "grand-tap"
            keyPassword = providers.gradleProperty("GT_STORE_PASSWORD").get()
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
        }
    }

    // Lets the device tests stand in for the contacts of the phone.
    useLibrary("android.test.mock")

    // The libraries bring texts in many languages. Without this, Android would show English texts on a phone that is set to one
    // of those first and to Russian second.
    androidResources {
        localeFilters += listOf("en", "ru")
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        abortOnError = true
        warningsAsErrors = true
        checkTestSources = true
        // These fire when a new version is released, not when the code is wrong. Renovate handles updates.
        disable += "AndroidGradlePluginVersion"
        informational += listOf("GradleDependency", "NewerVersionAvailable")
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
        allWarningsAsErrors = true
    }
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.file("config/detekt/detekt.yml"))
    parallel = true
}

// The coverage floor is for logic that needs no Android. The rest runs in instrumented tests, which kover does not see.
kover {
    reports {
        filters {
            excludes {
                androidGeneratedClasses()
                classes("*Activity", "*Activity\$*", "*ActivityKt", "*ComposableSingletons*")
                classes("*.HomeScreenKt", "*.HeaderKt", "*.TileGridKt", "*.TileViewKt", "*.BigTextKt", "*.HoldKt*")
                classes("*.HomeActions", "*.CoverScreenKt*", "*.BuzzKt")
                classes("*.GatePageKt*", "*.SettingsPageKt*", "*.MenuPageKt*", "*.MenuActions", "*.TilePageKt*")
                classes("*.AppListKt*", "*.LabelDialogKt*", "*.SetupChecklistKt*", "*.PhoneState*", "*.ReadOnReturnKt*")
                classes("*.GrandTapApp", "*.DeviceStatus", "*.DeviceStatus\$*", "*.TileImages", "*.TileImages\$*")
                classes("*.InstalledApps*", "*.PickedContacts*", "*.Caller", "*.Speaker*", "*.EngineWatch*")
                classes("*.Flashlight", "*.Flashlight\$*")
                classes("*.MissedCalls", "*.MissedCalls\$*", "*.MissedCallsKt\$*")
                annotatedBy("androidx.compose.runtime.Composable")
            }
        }
        verify {
            rule {
                minBound(80)
            }
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.datastore)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)

    debugImplementation(libs.androidx.compose.ui.test.manifest)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}

// The plain `detekt` task runs without type resolution and silently skips rules such as the ban on `!!`.
tasks.named("detekt") { enabled = false }

tasks.named("check") {
    dependsOn("detektDebug", "detektDebugUnitTest", "detektDebugAndroidTest")
}

// A runner that crashes before its first test still ends in success, so an empty run has to fail here.
tasks.matching { it.name.matches(Regex("connected\\w+AndroidTest")) }.configureEach {
    val results = layout.buildDirectory.dir("outputs/androidTest-results/connected")
    doLast {
        val executed =
            results.get().asFileTree.matching { include("**/*.xml") }.sumOf { file ->
                Regex("""<testsuites[^>]*\btests="(\d+)"""").findAll(file.readText()).sumOf { it.groupValues[1].toInt() }
            }
        check(executed > 0) { "The instrumented run finished without executing a single test." }
    }
}

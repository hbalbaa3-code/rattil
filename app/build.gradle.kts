plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// CI passes the build number (the Actions run number plus 100: this repository began after
// build 76 of the private one, and Android installs only a higher versionCode over the last).
val buildNumber = (project.findProperty("buildNumber") as String?)?.toIntOrNull() ?: 1
val mushafData = providers.gradleProperty("rattil.mushafData").get().toInt()
val mushafSha256 = providers.gradleProperty("rattil.mushafSha256").get().trim().lowercase()
require(Regex("[0-9a-f]{64}").matches(mushafSha256)) { "rattil.mushafSha256 must be a SHA-256 in hex" }
val mushafFilesSha256 = providers.gradleProperty("rattil.mushafFilesSha256").orElse("").get().trim().lowercase()
require(mushafFilesSha256.isEmpty() || Regex("[0-9a-f]{64}").matches(mushafFilesSha256)) {
    "rattil.mushafFilesSha256 must be a SHA-256 in hex (or empty for data version 1)"
}
// Phones that already have an older Mushaf reach newer data only through its file manifest: without
// the pin they would keep the old one for ever, quietly.
require(mushafData == 1 || mushafFilesSha256.isNotEmpty()) {
    "rattil.mushafFilesSha256 is required from data version 2 on (the publish run's summary lists it)"
}

android {
    // Every language in every install. Play splits a bundle by language and gives a phone only
    // its own, so on an English phone the in-app choice of Arabic changed nothing (owner's Note 9,
    // build 146, 1 Dec 2026). The strings are a few kilobytes; CI checks this stays off.
    bundle {
        language { enableSplit = false }
    }

    // The Mushaf for Play installs, only in the app bundle (see mushaf/build.gradle.kts).
    assetPacks += listOf(":mushaf")

    // Page fonts and layouts stored uncompressed (in the APK and in the bundle's config): Play's
    // build 143 pack, deflated, came down whole with every update (over 100 MB, owner, Dec 2026);
    // stored as they are, unchanged files are the same bytes in every build.
    androidResources {
        noCompress += listOf("ttf", "json")
    }

    namespace = "dev.rattil"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.rattil.app"
        minSdk = 29
        targetSdk = 36
        versionCode = buildNumber
        versionName = "0.1.$buildNumber"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("int", "MUSHAF_DATA_VERSION", "$mushafData")
        buildConfigField("String", "MUSHAF_DATA_SHA256", "\"$mushafSha256\"")
        buildConfigField("String", "MUSHAF_FILES_SHA256", "\"$mushafFilesSha256\"")
        buildConfigField(
            "String",
            "MUSHAF_DATA_URL",
            "\"https://github.com/hbalbaa3-code/rattil-data/releases/download/mushaf-v$mushafData/\"",
        )
    }

    signingConfigs {
        // The owner's fixed key, so every build installs over the last one and keeps the
        // reader's Khatma. Never change it. It is never in the repository: on Actions it comes
        // from the repository's secrets (RATTIL_KEYSTORE, RATTIL_KEY_PASSWORD; the "Signing key"
        // step), and the owner keeps the file. Without them (a build elsewhere), Android's own
        // debug key signs instead, and such a build cannot update an installed Rattil.
        System.getenv("RATTIL_KEYSTORE_FILE")?.let { path ->
            create("rattil") {
                storeFile = file(path)
                storePassword = System.getenv("RATTIL_KEY_PASSWORD")
                keyAlias = "rattil"
                keyPassword = System.getenv("RATTIL_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.findByName("rattil") ?: signingConfigs.getByName("debug")
        }
        debug {
            signingConfig = signingConfigs.findByName("rattil") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        abortOnError = true
        warningsAsErrors = false
        xmlReport = true
        htmlReport = false
        checkDependencies = false
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.06.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.1")
    implementation("androidx.datastore:datastore:1.1.1")
    implementation("androidx.glance:glance-appwidget:1.1.1")
    // Already inside the app through Glance; used directly for the sitting reminders.
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    // Google Play's own delivery of the Mushaf's pack, fast-follow (owner, 8 Dec 2026): Play fetches
    // it after the install and patches it with updates (data/PlayPack.kt).
    implementation("com.google.android.play:asset-delivery:2.3.0")

    testImplementation("junit:junit:4.13.2")

    // The test bot (app/src/androidTest), run on an emulator in CI.
    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

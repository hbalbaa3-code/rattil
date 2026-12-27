plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// CI passes the build number (the Actions run number plus 100: this repository began after
// build 76 of the private one, and Android installs only a higher versionCode over the last).
val buildNumber = (project.findProperty("buildNumber") as String?)?.toIntOrNull() ?: 1
// The ayah meaning (al-Tafsir al-Muyassar, King Fahd Complex, used with its permission): one
// switch in gradle.properties. Off, the build has no tafsir text, no "hold on an ayah" and no credit.
val meaning = providers.gradleProperty("rattil.meaning").orNull == "true"

android {
    // Every language in every install. Play splits a bundle by language and gives a phone only
    // its own, so on an English phone the in-app choice of Arabic changed nothing (owner's Note 9,
    // build 146, 1 Dec 2026). The strings are a few kilobytes; CI checks this stays off.
    bundle {
        language { enableSplit = false }
    }

    // The tafsir's text, kept in its own folder (meaning/assets/) so turning the switch off leaves
    // nothing of it in the app. See meaning/README.md.
    if (meaning) {
        sourceSets.getByName("main").assets.srcDir(rootProject.file("meaning/assets"))
    }

    // The Mushaf's two files stored as they are (in the APK and in the bundle's config), so an
    // unchanged file is the same bytes in every build and Play's patch has nothing to send for it.
    androidResources {
        noCompress += listOf("ttf", "docx", "json")
    }

    namespace = "dev.rattil"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.rattil.app"
        minSdk = 29
        targetSdk = 36
        versionCode = buildNumber
        versionName = "1.0.$buildNumber"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "MEANING", "$meaning")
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
        // The classes side by side; the Mushaf's are the long ones (every page at every width).
        unitTests.all {
            it.maxParallelForks = 4
            it.testLogging.showStandardStreams = true
        }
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

    testImplementation("junit:junit:4.13.2")

    // The test bot (app/src/androidTest), run on an emulator in CI.
    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    // Android's own accessibility checks on every shot (A11yChecks, checks.txt). Guava named so
    // its newer metadata settles the old listenablefuture stub the test libraries bring.
    androidTestImplementation("com.google.android.apps.common.testing.accessibility.framework:accessibility-test-framework:4.1.1")
    androidTestImplementation("com.google.guava:guava:33.3.1-android")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

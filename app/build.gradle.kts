import com.github.triplet.gradle.androidpublisher.ReleaseStatus
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.play.publisher)
}

// Upload key for Google Play. Path and passwords live in keystore.properties,
// which is not in git (see keystore.properties.example). Without that file the
// release build still works but stays unsigned.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "com.dsadm.eieruhr"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.dsadm.eieruhr"
        minSdk = 33
        targetSdk = 36
        versionCode = 3
        versionName = "0.2.1"
    }

    signingConfigs {
        if (keystoreProperties.containsKey("storeFile")) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

// Upload to Google Play with `./gradlew publishReleaseBundle`. The service account key lives in
// play-service-account.json (not in git); without it the plugin reads the environment variable
// ANDROID_PUBLISHER_CREDENTIALS. Release notes: src/main/play/release-notes/<locale>/default.txt.
// Uploads go to the internal track as a draft, so nothing goes live without a click in the console;
// override with e.g. --track production --release-status completed.
play {
    val credentials = rootProject.file("play-service-account.json")
    if (credentials.exists()) serviceAccountCredentials.set(credentials)
    track.set("internal")
    releaseStatus.set(ReleaseStatus.DRAFT)
    defaultToAppBundles.set(true)
}

// Store listing for `./gradlew publishReleaseListing`. docs/store stays the only source (the
// scripts there build the images); this copies it into the layout the plugin expects. The target
// folder is generated and ignored by git.
val storeLocales = listOf("de-DE", "en-US")
val syncPlayListings = tasks.register<Sync>("syncPlayListings") {
    description = "Copies texts and graphics from docs/store into src/main/play/listings."
    val store = layout.projectDirectory.dir("../docs/store")
    into(layout.projectDirectory.dir("src/main/play/listings"))
    storeLocales.forEach { locale ->
        from(store.dir(locale)) {
            include("title.txt", "short_description.txt", "full_description.txt")
            rename { it.replace('_', '-') }
            into(locale)
        }
        from(store.dir(locale)) {
            include("screenshot-*.png")
            rename { it.removePrefix("screenshot-") }
            into("$locale/graphics/phone-screenshots")
        }
        from(store.dir(locale)) {
            include("feature_graphic.png")
            into("$locale/graphics/feature-graphic")
        }
        from(store) {
            include("icon.png")
            into("$locale/graphics/icon")
        }
    }
}
tasks.matching { it.name.startsWith("generate") && it.name.endsWith("PlayResources") }.configureEach {
    dependsOn(syncPlayListings)
}

// APK file name: Eieruhr-<versionName>-<buildType>.apk
base {
    archivesName = "Eieruhr-${android.defaultConfig.versionName}"
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}

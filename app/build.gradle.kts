// Versions are pinned in settings.gradle.kts. The journal draws a web page now, so the only thing
// this build needs from a library is FileProvider, which core-ktx carries.
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Signing comes from the environment, so no key material is ever in this repository. CI writes
// the keystore out of the KEYSTORE_BASE64 secret and points SIGNING_STORE_FILE at it; a local
// build without those variables still assembles debug, and its release build is simply unsigned.
//
// The names are deliberately not storePassword/keyPassword/keyAlias: inside the
// signingConfigs block those are the DSL's own properties, and a local val of the same name would
// win the lookup on the right of the assignment.
val signingStorePath: String? = System.getenv("SIGNING_STORE_FILE")
val signingStorePass: String? = System.getenv("SIGNING_STORE_PASSWORD")
val signingKeyPass: String? = System.getenv("SIGNING_KEY_PASSWORD") ?: signingStorePass
val signingAlias: String = System.getenv("SIGNING_KEY_ALIAS") ?: "ujournal"

android {
    namespace = "app.ujournal"
    // Google Play rejects an upload that targets less than API 36: since 31 August 2026 an update
    // has to target Android 16, and AGP 8.10 is the oldest plugin that can compile against it.
    compileSdk = 36

    defaultConfig {
        applicationId = "app.ujournal"
        minSdk = 26
        targetSdk = 36
        // The version lives here, not in the run that built it. It used to be the workflow's run
        // number, which meant a build from a later run carried a higher versionCode than the
        // release cut before it - and Android refuses such a release as a downgrade. The code is
        // computed from the name and only ever goes up: 1.6.3 -> 10603.
        // 2.4.1 - the page the APK carries now beats a stored copy by version (PageStore.dropStale),
        // so a phone that was drawing an older over-the-air screen draws the one in the code again.
        // 2.5 - and the shell only ever SERVES a stored page that is newer than its own, so an old
        // copy cannot be drawn in the gap before the next cleanup either.
        // 2.6 - the birthdays card is told how many of FamTM's are not here yet, so new ones can be
        // offered by name and number instead of only after a tap.
        // 2.7 - and the card carries the tap in words: Re-check, or Add while something is waiting.
        // 2.8 - and that Re-check corrects and removes as well as adds, so a change made in FamTM
        // lands here instead of beside an older copy of itself.
        // 2.9 - and the same list can be carried by hand: a birthdays file is saved here and read
        // back, including the backup FamTM writes, for a phone whose copy cannot read FamTM at all.
        // 2.9.1 - and a file's new birthdays all arrive: only the same name corrects a row, and a
        // birthday a file brought is never taken out by a Re-check against a shorter live list.
        // 2.9.2 - and the day being written follows the caret, so a long note is not written
        // underneath the keyboard.
        // 2.9.3 - and that follow moves to a place instead of by an amount, so the page stops
        // bouncing up under the pen.
        // 2.9.4 - and a photo opens in the journal, with a swipe to the next or the one before.
        // 2.9.5 - and writing is smooth again, and a page that runs out of memory no longer takes
        // the app down with it.
        // 2.9.6 - and the screen draws small copies of photos instead of full-size ones, the
        // journal files are written one at a time and never half-way, and a problem is written
        // down so it can be reported.
        // 2.9.7 - and videos open in the same viewer as photos, with the same swipe and the count.
        // 2.9.8 - and a copy installed from Google Play takes tips through Play Billing.
        // 2.9.9 - and events and birthdays remind you, each kind with its own switch.
        versionName = "2.9.9"
        // A version here is major.minor, so a part that is not there counts as zero instead of
        // crashing the build. Three digits of room per part: no two versions can share a code, and
        // a code that does not go up is a release Android refuses to install over the one before it.
        versionCode = versionName!!.split(".").let { p ->
            p[0].toInt() * 1_000_000 +
                p.getOrElse(1) { "0" }.toInt() * 1_000 +
                p.getOrElse(2) { "0" }.toInt()
        }
        // Where the in-app updater looks for new releases (the repo must be public).
        buildConfigField("String", "GITHUB_REPO", "\"AnekTheGreat/Journal\"")
    }

    signingConfigs {
        // Only configured when the key is actually present, so a checkout with no secrets builds.
        if (signingStorePath != null && signingStorePass != null) {
            create("release") {
                storeFile = file(signingStorePath)
                storePassword = signingStorePass
                keyAlias = signingAlias
                keyPassword = signingKeyPass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
        }
    }

    buildFeatures {
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("com.android.billingclient:billing:9.2.1")   // tips in the copy installed from Play
}

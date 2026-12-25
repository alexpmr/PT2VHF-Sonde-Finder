import java.time.LocalDate
import java.time.ZoneId

plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
// Permanent release key (same variables as PT2VHF Speed Alert). Without it, local builds
// fall back to the debug key, which cannot update an APK signed with the release key.
val releaseKeyStore = System.getenv("PT2VHF_SIGNING_STORE_FILE")
android {
    namespace = "com.pt2vhf.sondefinder"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.pt2vhf.sondefinder"
        minSdk = 26
        targetSdk = 36
        versionCode = 28
        versionName = "1.13.8"
        // Day this build was made (Brasília time), shown after the version in the title and in About.
        buildConfigField("String", "BUILD_DATE", "\"${LocalDate.now(ZoneId.of("America/Sao_Paulo"))}\"")
        // Real phones only (ARM); x86 builds exist only for emulators and double the APK size.
        // -Pemulator (screenshot workflow only) keeps the x86_64 libraries for the CI emulator.
        if (!project.hasProperty("emulator")) ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }
    signingConfigs {
        if (!releaseKeyStore.isNullOrBlank()) {
            create("release") {
                storeFile = file(releaseKeyStore)
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = if (!releaseKeyStore.isNullOrBlank()) signingConfigs.getByName("release")
                else signingConfigs.getByName("debug")
        }
    }
    buildFeatures { buildConfig = true }
    // github: APK from www.pt2vhf.com with the site updater (OTA).
    // play:   AAB for Google Play; Play forbids self-updates, so the updater and
    //         REQUEST_INSTALL_PACKAGES are left out (manifest lives in src/github);
    //         it uses Google Play In-App Updates instead (StoreUpdate in src/play).
    flavorDimensions += "store"
    productFlavors {
        create("github") { dimension = "store"; buildConfigField("boolean", "OTA", "true") }
        create("play") { dimension = "store"; buildConfigField("boolean", "OTA", "false") }
    }
    // Compress the native map library inside the APK (smaller download for sideloading).
    packaging { jniLibs { useLegacyPackaging = true } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    lint { checkReleaseBuilds = false; abortOnError = false }
}
dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("org.maplibre.gl:android-sdk:13.8.0")
    // WebSocket of the SondeHub live feed. Same OkHttp the map library already ships (its own
    // dependency, version included): declared here only to be used from our code, the APK does not grow.
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // Play build only: Google Play In-App Updates (the site APK uses UpdateManager).
    "playImplementation"("com.google.android.play:app-update:2.1.0")
    testImplementation("junit:junit:4.13.2")
    // real org.json in unit tests (the Android stub throws), for the SondeHub parsing tests
    testImplementation("org.json:json:20240303")
}

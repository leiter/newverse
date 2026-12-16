import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
    kotlin("android")
    id("org.jetbrains.compose")
    kotlin("plugin.compose")
    id("com.google.gms.google-services")
}

// One version code per flavor: buy and sell are separate Play apps, each with its own
// counter. fastlane's bump_version_code lane raises the flavor's key before each build.
val versionProps = Properties().apply {
    val versionPropsFile = file("version.properties")
    if (versionPropsFile.exists()) versionPropsFile.inputStream().use { load(it) }
}

fun versionCodeFor(flavor: String): Int =
    versionProps.getProperty("VERSION_CODE_${flavor.uppercase()}", "1").toInt()

// Lets a local release build skip R8. See the release build type below.
val skipMinify = providers.gradleProperty("newverse.skipMinify")
    .map { it.toBoolean() }
    .getOrElse(false)

// The brand this build is for, chosen the same way as in shared/build.gradle.kts
// (-Pbrand, else NEWVERSE_BRAND, else bodenschaetze). Its pack supplies the Android
// application id and the resources a store and a launcher see: app name, launcher
// icons, splash, the window colours (brands/<id>/android/{main,buy,sell}/res).
val brand: String = providers.gradleProperty("brand")
    .orElse(providers.environmentVariable("NEWVERSE_BRAND"))
    .getOrElse("bodenschaetze")
val brandDir: File = rootProject.file("brands/$brand")
@Suppress("UNCHECKED_CAST")
val brandManifest: Map<String, Any?> = run {
    val file = brandDir.resolve("brand.json")
    require(file.isFile) { "No brand pack for '$brand': ${file.path} is missing (see brands/README.md)" }
    groovy.json.JsonSlurper().parse(file) as Map<String, Any?>
}
@Suppress("UNCHECKED_CAST")
val brandAndroid: Map<String, Any?> = brandManifest["android"] as? Map<String, Any?>
    ?: error("brands/$brand/brand.json has no \"android\" section")

// The Firebase config: the pack's own (brands/<id>/firebase/android/<buildType>/), or that
// of the pack it names in "firebaseFrom". The Google Services plugin reads
// google-services.json only from the module's source folders, so the pack's file is
// copied to src/<buildType>/ here, at configuration time; those copies are gitignored
// and the pack is the only versioned copy.
val firebasePack: String = brandManifest["firebaseFrom"] as? String ?: brand
for (buildType in listOf("debug", "release")) {
    val source = rootProject.file("brands/$firebasePack/firebase/android/$buildType/google-services.json")
    val target = file("src/$buildType/google-services.json")
    if (source.isFile) {
        if (!target.isFile || target.readText() != source.readText()) {
            target.parentFile.mkdirs()
            source.copyTo(target, overwrite = true)
        }
    } else {
        // Never leave another brand's config behind: the build would talk to its project.
        target.delete()
        logger.warn("brands/$firebasePack has no $buildType google-services.json; $buildType builds will fail")
    }
}

android {
    namespace = "com.together.newverse.android"
    compileSdk = 36

    defaultConfig {
        applicationId = brandAndroid["applicationId"] as String
        minSdk = 23
        targetSdk = 36
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // java.time (used by kotlinx-datetime) needs desugaring on API < 26
        isCoreLibraryDesugaringEnabled = true
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    lint {
        // Exclude generated files from lint checks
        ignoreWarnings = false
        abortOnError = true

        // Exclude generated source directories
        disable += setOf(
            "ObsoleteLintCustomCheck",
            "InvalidPackage"
        )
    }

    // Supplier price lists stay out of git (tmp/ is ignored). LowPriceOfferProductDataTests
    // reads the Terra BNN file from here; see LowPriceArticles.kt for where to put it.
    sourceSets.getByName("androidTest").assets.srcDir(rootProject.file("tmp/androidTest-assets"))

    val releaseSigningPropsFile = File("/home/mandroid/Videos/AA_FILES/bodenkunde_signing")
    val releaseSigningProps = Properties()
    if (releaseSigningPropsFile.exists()) {
        releaseSigningProps.load(FileInputStream(releaseSigningPropsFile))
    }

    signingConfigs {
        getByName("debug") {
            storeFile = file("../debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        create("release") {
            storeFile = File("/home/mandroid/Videos/AA_FILES/boden_kunde.jks")
            storePassword = releaseSigningProps["storePassword"] as String?
            keyAlias = releaseSigningProps["keyAlias"] as String?
            keyPassword = releaseSigningProps["keyPassword"] as String?
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            signingConfig = signingConfigs.getByName("release")
            // Off only when -Pnewverse.skipMinify=true is passed, which the local
            // install scripts do: a sideloaded build is for trying the app out, and
            // R8 costs minutes and turns any stack trace into unmapped line numbers.
            // Anything heading for Play leaves the property alone and is minified.
            isMinifyEnabled = !skipMinify
            isShrinkResources = !skipMinify // Remove unused resources; needs minify on

            // This does NOT turn logging on, and the two are easy to confuse. R8 is
            // about what the APK looks like; the log level is about android:debuggable.
            // `Log.minLevel` is DEBUG only when `isDebugBuild` is true, and on Android
            // that reads ApplicationInfo.FLAG_DEBUGGABLE (see DebugConfig.android.kt),
            // which AGP sets for the debug build type and not for this one. So a
            // sideloaded release is unminified with readable stack traces and still
            // emits nothing below Log.e -- every Log.d in the app is compiled in and
            // dropped at runtime.
            //
            // To watch an unminified release talk, uncomment this for the session:
            //
            //     isDebuggable = skipMinify
            //
            // It applies only to builds that passed -Pnewverse.skipMinify=true, so the
            // Play path is untouched. Leave it commented in the repo: a debuggable APK
            // lets anyone holding the phone attach a debugger and read the app's data,
            // and that must not be what someone else is handed. Dev phone, then back.
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    flavorDimensions += "userType"

    productFlavors {
        create("buy") {
            dimension = "userType"
            applicationIdSuffix = ".buy"
            versionCode = versionCodeFor("buy")
            versionNameSuffix = "-buy"
            matchingFallbacks += "buy"
        }

        create("sell") {
            dimension = "userType"
            applicationIdSuffix = ".sell"
            versionCode = versionCodeFor("sell")
            versionNameSuffix = "-sell"
            matchingFallbacks += "sell"
        }
    }

    // The brand's resources, per source set. Each pack provides the same names
    // (app_name, ic_launcher*, splash, window_background…); brands/README.md lists them.
    for (set in listOf("main", "buy", "sell")) {
        sourceSets.getByName(set).res.srcDir(brandDir.resolve("android/$set/res"))
    }
}

dependencies {
    implementation(project(":shared"))

    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")

    // Android Core
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-compose:1.9.3")

    // Compose
    implementation(compose.ui)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(compose.uiTooling)
    implementation(compose.preview)

    // Koin
    implementation("io.insert-koin:koin-android:4.1.0")
    implementation("io.insert-koin:koin-androidx-compose:4.1.0")
    implementation("io.insert-koin:koin-compose-viewmodel:4.1.0")

    // Firebase
    implementation(platform("com.google.firebase:firebase-bom:33.1.2"))
    implementation("com.google.firebase:firebase-auth-ktx")
    implementation("com.google.firebase:firebase-database-ktx")
    implementation("com.google.firebase:firebase-storage-ktx")
    implementation("com.google.firebase:firebase-analytics-ktx")

    // Coroutines Play Services
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2")

    // WorkManager for background task scheduling
    implementation("androidx.work:work-runtime-ktx:2.9.0")

    // Google Sign-In
    implementation("com.google.android.gms:play-services-auth:21.2.0")

    // QR Code scanning (buyer app only)
    "buyImplementation"("com.google.android.gms:play-services-code-scanner:16.1.0")

    // Material Components (for testing UI)
    implementation("com.google.android.material:material:1.12.0")

    // ConstraintLayout (for test container layout)
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")

    // Testing dependencies
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:rules:1.6.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.test.espresso:espresso-idling-resource:3.6.1")
    androidTestImplementation("junit:junit:4.13.2")
}

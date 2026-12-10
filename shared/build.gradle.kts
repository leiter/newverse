import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import com.codingfeline.buildkonfig.compiler.FieldSpec.Type

plugins {
    kotlin("multiplatform")
    kotlin("native.cocoapods")
    id("com.android.library")
    id("org.jetbrains.compose")
    kotlin("plugin.compose")
    id("com.codingfeline.buildkonfig")
    kotlin("plugin.serialization")
}

// Seller identity per Firebase project. fire-one-58ddc (dev) and bodenschaetze-a988e
// (release) each hold a single seller, under different auth uids.
// The tenant: whose app this build is, and its seller in each Firebase project.
// The single source; Android, iOS and the tests all read these through BuildKonfig
// (TenantConfig) or the Android BuildConfig below. See doc/guides/whitelabel.md.
val TENANT_ID = "bodenschaetze"
val DEV_SELLER_ID = "cPkcZSiF3LMXjWoqW6AqpA9paoO2"   // fire-one-58ddc
val PROD_SELLER_ID = "x64pN9m4wcYlZqB2qMTxpwIm9DD2"  // bodenschaetze-a988e

// The node every database path hangs under; "" is the root. The long-lived `humus`
// branch works in its own copy of the tree, /humus in dev, so it can reshape data
// without touching what main reads. Prod has no /humus and no rules for it, so a
// release built from the branch can read nothing and write nothing there.
val DB_ROOT = "humus"

// Detect the flavor from gradle tasks being executed.
// These must stay ABOVE the kotlin {} block: a build script's top-level properties are
// initialised in declaration order, so a source set that reads isSellFlavor from below
// this point sees the uninitialised default (false) instead of the detected flavor.
val requestedTasks = gradle.startParameter.taskRequests.flatMap { it.args }
val isBuyFlavor = requestedTasks.any { it.contains("Buy", ignoreCase = true) }
val isSellFlavor = requestedTasks.any { it.contains("Sell", ignoreCase = true) }

// Determine current flavor:
// - "buy" for Buy-only builds
// - "sell" for Sell-only builds
// - "combined" for builds with both Buy and Sell features (default for development)
val currentFlavor = when {
    isBuyFlavor && !isSellFlavor -> "buy"
    isSellFlavor && !isBuyFlavor -> "sell"
    else -> "combined" // Default to combined build (both features enabled)
}

// Which flavor's source set the IDE should resolve. Android Studio asks Gradle for the
// model with no flavor task on the command line, so the detection above cannot tell it
// apart; set newverse.ideFlavor=sell in gradle.properties to work on the seller screens
// in the IDE. See the androidMain wiring in the sourceSets block below.
val ideFlavor = providers.gradleProperty("newverse.ideFlavor").getOrElse("buy")

// True only while Android Studio / IntelliJ is syncing the project, never in a build.
val isIdeSync = System.getProperty("idea.sync.active").toBoolean()

kotlin {
    androidTarget {
        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    listOf(
        iosX64(),
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "shared"
            isStatic = true
        }
    }

    js(IR) {
        browser()
    }

    cocoapods {
        noPodspec()
        summary = "Newverse KMP shared library"
        homepage = "https://github.com/together/newverse"
        version = "1.0.0"
        ios.deploymentTarget = "15.0"

        framework {
            baseName = "shared"
            isStatic = true
        }

        xcodeConfigurationToNativeBuildType["Debug-Buy"] = org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType.DEBUG
        xcodeConfigurationToNativeBuildType["Release-Buy"] = org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType.RELEASE
        xcodeConfigurationToNativeBuildType["Debug-Sell"] = org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType.DEBUG
        xcodeConfigurationToNativeBuildType["Release-Sell"] = org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType.RELEASE
    }

    sourceSets {
        // Buy flavor source set - only for Buy builds
        val buyMain by creating {
            dependsOn(commonMain.get())
        }

        // Sell flavor source set - only for Sell builds
        val sellMain by creating {
            dependsOn(commonMain.get())
        }

        // Buy flavor test source set - depends on commonTest and buyMain
        val testBuy by creating {
            dependsOn(commonTest.get())
            dependencies {
                implementation("org.robolectric:robolectric:4.14.1")
                implementation("androidx.compose.ui:ui-test-junit4-android:1.9.0")
                implementation("androidx.compose.ui:ui-test-manifest:1.9.0")
                implementation("androidx.activity:activity-compose:1.9.3")
            }
            dependsOn(buyMain)
        }

        // Sell flavor test source set - depends on commonTest and sellMain
        val testSell by creating {
            dependsOn(commonTest.get())
            // Same as testBuy: the seller's screens get Compose render tests too.
            dependencies {
                implementation("org.robolectric:robolectric:4.14.1")
                implementation("androidx.compose.ui:ui-test-junit4-android:1.9.0")
                implementation("androidx.compose.ui:ui-test-manifest:1.9.0")
                implementation("androidx.activity:activity-compose:1.9.3")
            }
            dependsOn(sellMain)
        }

        // Android flavor-specific source sets that depend on KMP source sets
        // These link the KMP source sets (buyMain/sellMain) to Android flavors
        val androidBuy by creating {
            dependsOn(androidMain.get())
            dependsOn(buyMain)
        }

        val androidSell by creating {
            dependsOn(androidMain.get())
            dependsOn(sellMain)
        }

        // Create and configure shared iOS source set
        val iosMain by creating {
            dependsOn(commonMain.get())
        }

        // Link iOS target source sets to flavor-specific source sets based on build variant
        val flavorMain = if (isSellFlavor) sellMain else buyMain
        
        iosX64Main.get().apply {
            dependsOn(iosMain)
            dependsOn(flavorMain)
        }
        iosArm64Main.get().apply {
            dependsOn(iosMain)
            dependsOn(flavorMain)
        }
        iosSimulatorArm64Main.get().apply {
            dependsOn(iosMain)
            dependsOn(flavorMain)
        }

        // JS target source set: always buy flavor (web v1 is buy-only)
        jsMain.get().apply {
            dependsOn(buyMain)
        }

        // Android Studio models the whole Android target of a KMP module as ONE module
        // ("shared.main") and copies only androidMain's own dependsOn edges into it.
        // buyMain is reached from androidBuy, a flavor source set the importer drops, so
        // the IDE never puts buyMain on the Android classpath: BuyMainActivity in
        // androidApp shows BuyAppViewModel as an unresolved reference even though every
        // Gradle compilation resolves it (android/buyDebug includes buyMain via
        // androidBuy). During sync only, hang the flavor source set off androidMain too,
        // which is the edge the importer does follow.
        // Sync-only on purpose: buyMain and sellMain both declare
        // com.together.newverse.di.AppModule and ui.navigation.NavGraph, so a real build
        // must keep exactly one of them on the path -- which androidBuy/androidSell
        // already arrange per variant.
        if (isIdeSync) {
            androidMain.get().dependsOn(if (ideFlavor == "sell") sellMain else buyMain)
        }

        commonMain.dependencies {
            // Compose Multiplatform
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.materialIconsExtended)
            implementation(compose.ui)
            implementation(compose.components.resources)
            implementation(compose.components.uiToolingPreview)
            implementation(compose.preview)

            // Koin for Dependency Injection
            implementation("io.insert-koin:koin-core:4.1.0")
            implementation("io.insert-koin:koin-compose:4.1.0")
            implementation("io.insert-koin:koin-compose-viewmodel:4.1.0")

            // Coroutines
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")

            // DateTime
            implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.7.1")

            // Serialization for DTOs
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")

            // ViewModel
            implementation("org.jetbrains.androidx.lifecycle:lifecycle-viewmodel:2.9.6")

            // Navigation
            implementation("org.jetbrains.androidx.navigation:navigation-compose:2.9.1")

            // SavedState (for navigation arguments)
            implementation("org.jetbrains.androidx.savedstate:savedstate:1.3.6")

            // Coil3 for image loading (supports Android, iOS, Desktop, Web)
            implementation("io.coil-kt.coil3:coil-compose:3.3.0")
            implementation("io.coil-kt.coil3:coil-network-ktor3:3.3.0")

            // GitLive Firebase SDK for cross-platform support
            // Note: GitLive provides Kotlin Multiplatform support for Firebase
            implementation("dev.gitlive:firebase-auth:2.4.0")
            implementation("dev.gitlive:firebase-common:2.4.0")
            implementation("dev.gitlive:firebase-database:2.4.0")
            implementation("dev.gitlive:firebase-storage:2.4.0")
        }

        androidMain.dependencies {
            // Android specific dependencies
            implementation("androidx.activity:activity-compose:1.9.3")
            implementation("androidx.appcompat:appcompat:1.7.0")
            implementation("androidx.core:core-ktx:1.15.0")
            implementation("androidx.exifinterface:exifinterface:1.3.7")
            // Background scheduling for the buyer's order reminder
            implementation("androidx.work:work-runtime-ktx:2.9.0")

            // Compose UI Tooling for Previews
            implementation(compose.preview)
            implementation(compose.uiTooling)

            // Koin Android
            implementation("io.insert-koin:koin-android:4.1.0")

            // Firebase
            implementation("com.google.firebase:firebase-auth-ktx:23.0.0")
            implementation("com.google.firebase:firebase-database-ktx:21.0.0")
            implementation("com.google.firebase:firebase-storage-ktx:21.0.0")

            // Google Sign-In
            implementation("com.google.android.gms:play-services-auth:21.2.0")

            // QR Code generation (ZXing)
            implementation("com.google.zxing:core:3.5.3")

            // Coroutines Play Services
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2")

            // Ktor HTTP client engine for Coil image loading
            implementation("io.ktor:ktor-client-okhttp:3.3.0")
        }

        iosMain.dependencies {
            // iOS specific dependencies

            // Ktor HTTP client engine for Coil image loading
            implementation("io.ktor:ktor-client-darwin:3.3.0")
        }

        val jsMain by getting {
            dependencies {
                // JS HTTP client engine for Coil image loading
                implementation("io.ktor:ktor-client-js:3.3.0")
            }
        }

        commonTest.dependencies {
            implementation(kotlin("test"))
            @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
            implementation(compose.uiTest)
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
            implementation("app.cash.turbine:turbine:1.2.0")
        }
    }
}

android {
    namespace = "com.together.newverse.shared"
    compileSdk = 36

    defaultConfig {
        minSdk = 23
    }

    buildFeatures {
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true

            // Gradle's own -D properties do not reach the test JVM. The Sortiment
            // generator (SortimentCatalogTest) is configured that way -- which dump
            // to read, whose catalogue it is -- so without this forwarding the
            // documented `-Dsortiment.articles=...` silently does nothing and the
            // generator quietly falls back to the sample fixtures. Named explicitly
            // rather than forwarding everything: the whole environment leaking into
            // a test run is how a test starts passing for a reason nobody can see.
            all { test ->
                for (key in listOf(
                    "sortiment.articles", "sortiment.markets", "sortiment.seller", "sortiment.checkImages",
                    "theme.write",
                )) {
                    System.getProperty(key)?.let { test.systemProperty(key, it) }
                }
                // The source guards (ColorLiteralGuardTest, TenantConfigTest) also read
                // the app modules; without these a change there leaves the tests
                // "up to date" and unrun.
                test.inputs.files(
                    rootProject.fileTree("androidApp/src") { include("**/*.kt") },
                    rootProject.fileTree("iosApp/iosApp") { include("**/*.swift") },
                ).withPropertyName("guardedAppSources")
                    .withPathSensitivity(org.gradle.api.tasks.PathSensitivity.RELATIVE)
            }
        }
    }

    // The marketplace has exactly one seller, and which one depends on the Firebase
    // project the build talks to -- the same debug/release axis that selects
    // androidApp/src/{debug,release}/google-services.json. Keep these two in step:
    // pointing at a seller that does not exist in the active project leaves the buyer
    // app with an empty catalogue. See doc/plans/build-identity-and-firebase-wiring.md.
    buildTypes {
        getByName("debug") {
            buildConfigField("String", "DEFAULT_SELLER_ID", "\"$DEV_SELLER_ID\"")
        }
        getByName("release") {
            buildConfigField("String", "DEFAULT_SELLER_ID", "\"$PROD_SELLER_ID\"")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // java.time (used by kotlinx-datetime) needs desugaring on API < 26
        isCoreLibraryDesugaringEnabled = true
    }

    lint {
        // Exclude generated files from lint checks
        ignoreWarnings = false
        abortOnError = false

        // Exclude generated source directories
        disable += setOf(
            "ObsoleteLintCustomCheck",
            "InvalidPackage"
        )
    }

    // Define product flavors to match the app module
    flavorDimensions += "userType"

    productFlavors {
        create("buy") {
            dimension = "userType"
        }

        create("sell") {
            dimension = "userType"
        }
    }

    // Configure flavor-specific source sets for gradual separation
    sourceSets {
        getByName("buy") {
            kotlin.srcDirs("src/buyMain/kotlin")
        }
        getByName("sell") {
            kotlin.srcDirs("src/sellMain/kotlin")
        }
        // Flavor-specific test source sets
        getByName("testBuy") {
            kotlin.srcDirs("src/testBuy/kotlin")
        }
        getByName("testSell") {
            kotlin.srcDirs("src/testSell/kotlin")
        }
    }
}

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
}

buildkonfig {
    packageName = "com.together.newverse.shared"

    // Default configuration based on detected flavor
    defaultConfigs {
        buildConfigField(Type.STRING, "DB_ROOT", DB_ROOT)
        buildConfigField(Type.STRING, "TENANT_ID", TENANT_ID)
        buildConfigField(Type.STRING, "DEV_SELLER_ID", DEV_SELLER_ID)
        buildConfigField(Type.STRING, "PROD_SELLER_ID", PROD_SELLER_ID)
        when (currentFlavor) {
            "buy" -> {
                buildConfigField(Type.STRING, "APP_NAME", "Newverse Buy")
                buildConfigField(Type.BOOLEAN, "IS_BUY_APP", "true")
                buildConfigField(Type.BOOLEAN, "IS_SELL_APP", "false")
                buildConfigField(Type.STRING, "USER_TYPE", "buy")
            }
            "sell" -> {
                buildConfigField(Type.STRING, "APP_NAME", "Newverse Sell")
                buildConfigField(Type.BOOLEAN, "IS_BUY_APP", "false")
                buildConfigField(Type.BOOLEAN, "IS_SELL_APP", "true")
                buildConfigField(Type.STRING, "USER_TYPE", "sell")
            }
            else -> {
                // Combined build: both Buy and Sell features enabled
                buildConfigField(Type.STRING, "APP_NAME", "Newverse")
                buildConfigField(Type.BOOLEAN, "IS_BUY_APP", "false")
                buildConfigField(Type.BOOLEAN, "IS_SELL_APP", "false")
                buildConfigField(Type.STRING, "USER_TYPE", "combined")
            }
        }
    }
}

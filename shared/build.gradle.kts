import java.util.Base64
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

// The brand this build is for: a brand pack, brands/<id>/ (brands/README.md). Chosen with
// -Pbrand=<id>, or NEWVERSE_BRAND in the environment (how an Xcode configuration passes
// it); Bodenschätze when neither is set. The pack is the single source of the tenant id,
// its seller in each Firebase project, and the bundled identity and theme; Android, iOS
// and the tests read them through BuildKonfig (TenantConfig), the Android BuildConfig
// below, and the generated BundledBrandSource. See doc/guides/whitelabel.md.
val BRAND: String = providers.gradleProperty("brand")
    .orElse(providers.environmentVariable("NEWVERSE_BRAND"))
    .getOrElse("bodenschaetze")
val brandsDir: File = rootProject.file("brands")
val brandDir: File = brandsDir.resolve(BRAND)
@Suppress("UNCHECKED_CAST")
val brandManifest: Map<String, Any?> = run {
    val file = brandDir.resolve("brand.json")
    require(file.isFile) { "No brand pack for '$BRAND': ${file.path} is missing (see brands/README.md)" }
    groovy.json.JsonSlurper().parse(file) as Map<String, Any?>
}
val TENANT_ID: String = (brandManifest["id"] as String).also {
    require(it == BRAND) { "brands/$BRAND/brand.json says id '$it'; the folder and the id must match" }
}
@Suppress("UNCHECKED_CAST")
val brandSellers: Map<String, String> = brandManifest["sellers"] as Map<String, String>
val DEV_SELLER_ID: String = brandSellers.getValue("dev")    // the seller in fire-one-58ddc
val PROD_SELLER_ID: String = brandSellers.getValue("prod")  // the seller in the release project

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

// The bundled brand, generated from the pack: its brand.json and theme.json as string
// constants that BundledBrands (data/brand) decodes. A debug build carries every pack
// under brands/, so the debug brand switcher can swap them in fake mode; any other build
// carries only its own, so a release never ships another tenant's identity.
val includeAllBrands: Boolean = requestedTasks.any { it.contains("Debug") } ||
    providers.gradleProperty("kotlin.native.cocoapods.configuration").orNull?.startsWith("Debug") == true
val brandSourceDir = layout.buildDirectory.dir("generated/brand/commonMain/kotlin")
val generateBrandSource by tasks.registering {
    val packs: List<File> = if (includeAllBrands) {
        brandsDir.listFiles { f -> f.resolve("brand.json").isFile }.orEmpty().sortedBy { it.name }
    } else {
        listOf(brandDir)
    }
    val active = BRAND
    val outDir = brandSourceDir
    inputs.property("brand", active)
    inputs.property("packs", packs.map { it.name })
    inputs.files(packs.flatMap { pack -> listOf("brand.json", "theme.json", "logo.png", "icon.png").map(pack::resolve) })
        .withPathSensitivity(org.gradle.api.tasks.PathSensitivity.RELATIVE)
    outputs.dir(outDir)
    doLast {
        fun literal(text: String): String = buildString {
            append('"')
            for (c in text) when (c) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '$' -> append("\\$")
                '\n' -> append("\\n")
                '\r' -> {}
                else -> append(c)
            }
            append('"')
        }
        // An image as base64 in pieces: a JVM string constant holds at most 64 KB.
        fun image(pack: File, name: String): String {
            val file = pack.resolve(name)
            require(file.isFile) { "${pack.name}: $name is missing" }
            val text = Base64.getEncoder().encodeToString(file.readBytes())
            return text.chunked(60_000).joinToString(", ", "listOf(", ")") { literal(it) }
        }
        val entries = packs.joinToString(",\n") { pack ->
            val theme = pack.resolve("theme.json")
            require(theme.isFile) { "${pack.name}: theme.json is missing" }
            "        ${literal(pack.name)} to BundledBrandText(\n" +
                "            brand = ${literal(pack.resolve("brand.json").readText())},\n" +
                "            theme = ${literal(theme.readText())},\n" +
                "            logo = ${image(pack, "logo.png")},\n" +
                "            icon = ${image(pack, "icon.png")},\n" +
                "        )"
        }
        val file = outDir.get().asFile.resolve("com/together/newverse/data/brand/BundledBrandSource.kt")
        file.parentFile.mkdirs()
        file.writeText(
            """
            |// Generated by :shared:generateBrandSource from brands/. Do not edit.
            |package com.together.newverse.data.brand
            |
            |internal object BundledBrandSource {
            |    /** The pack this build is for (-Pbrand). */
            |    const val ACTIVE: String = ${literal(active)}
            |
            |    /** Every pack this build carries: all of brands/ in a debug build, else only [ACTIVE]. */
            |    val packs: Map<String, BundledBrandText> = mapOf(
            |$entries,
            |    )
            |}
            |""".trimMargin()
        )
    }
}
kotlin.sourceSets.commonMain {
    kotlin.srcDir(generateBrandSource.map { brandSourceDir.get() })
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
    // brands/<id>/firebase/android/{debug,release}/google-services.json. Keep these two in step:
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

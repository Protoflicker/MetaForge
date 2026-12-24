import org.jetbrains.compose.ExperimentalComposeLibrary
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.sqldelight)
    jacoco
}

// The version of the Android and the Windows app
val appVersion = "1.3.0"

// Load local.properties for API keys
val localProperties = Properties().apply {
    val localPropertiesFile = rootProject.file("local.properties")
    if (localPropertiesFile.exists()) {
        load(localPropertiesFile.inputStream())
    }
}

kotlin {
    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    androidTarget {
        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }
    
    // Windows. "./gradlew :composeApp:run" starts it, "./gradlew :composeApp:setup" builds the installer.
    jvm("desktop") {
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
            baseName = "ComposeApp"
            isStatic = true
        }
    }
    
    sourceSets {
        commonMain.dependencies {
            // Compose
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            implementation(compose.components.resources)
            implementation(compose.components.uiToolingPreview)
            
            // Kotlin
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.datetime)
            
            // Ktor
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.json)
            implementation(libs.ktor.client.logging)
            
            // Koin DI
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            
            // SQLDelight
            implementation(libs.sqldelight.runtime)
            implementation(libs.sqldelight.coroutines)
            
            // DataStore + Okio
            implementation(libs.datastore.preferences)
            implementation(libs.okio)
            
            // Lifecycle & ViewModel
            implementation(libs.lifecycle.viewmodel)
            implementation(libs.lifecycle.runtime.compose)
            
            // Navigation
            implementation(libs.navigation.compose)
            
            // Coil
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor)
        }
        
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
            implementation(libs.ktor.client.mock)
        }
        
         androidMain.dependencies {
            implementation(compose.preview)
            implementation(libs.koin.android)
            implementation(libs.ktor.client.okhttp)
            implementation(libs.sqldelight.android.driver)
            implementation(libs.datastore.preferences.android)
        }

        // Compose UI (instrumented) tests — run on device/emulator
        androidInstrumentedTest.dependencies {
            implementation(libs.compose.ui.test.junit4)
            implementation(libs.test.ext.junit)
            implementation(libs.espresso.core)
            implementation(kotlin("test"))
        }
        
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
            implementation(libs.sqldelight.native.driver)
        }

        val desktopMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(libs.kotlinx.coroutines.swing)
                implementation(libs.ktor.client.okhttp)
                implementation(libs.sqldelight.jvm.driver)
            }
        }

        // Compose UI tests that need no phone: "./gradlew :composeApp:desktopTest"
        val desktopTest by getting {
            dependencies {
                @OptIn(ExperimentalComposeLibrary::class)
                implementation(compose.uiTest)
                implementation(compose.desktop.uiTestJUnit4)
            }
        }
    }
}

android {
    namespace = "com.example.metaforge"
    compileSdk = 35
    
    defaultConfig {
        applicationId = "com.example.metaforge"
        minSdk = 24
        targetSdk = 35
        versionCode = 4
        versionName = appVersion
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        
        // Inject API key from local.properties
        buildConfigField(
            "String",
            "GEMINI_API_KEY",
            "\"${localProperties.getProperty("GEMINI_API_KEY", "")}\""
        )
    }
    
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    // ── Release signing ──────────────────────────────────────────────────────
    // Reads keystore from local.properties (or env vars) so credentials stay
    // out of git. If no METAFORGE_STORE_FILE is configured, release builds fall
    // back to the debug signing config — fine for CI/contributors who only run
    // `assembleDebug`. To produce a *real* signed release APK:
    //   1) keytool -genkey -v -keystore metaforge-release.jks -keyalg RSA \
    //        -keysize 2048 -validity 10000 -alias metaforge
    //   2) In local.properties add:
    //        METAFORGE_STORE_FILE=metaforge-release.jks
    //        METAFORGE_STORE_PASSWORD=...
    //        METAFORGE_KEY_ALIAS=metaforge
    //        METAFORGE_KEY_PASSWORD=...
    //   3) ./gradlew :composeApp:assembleRelease
    val releaseStoreFile = localProperties.getProperty("METAFORGE_STORE_FILE")
        ?: System.getenv("METAFORGE_STORE_FILE")
    val releaseStorePassword = localProperties.getProperty("METAFORGE_STORE_PASSWORD")
        ?: System.getenv("METAFORGE_STORE_PASSWORD")
    val releaseKeyAlias = localProperties.getProperty("METAFORGE_KEY_ALIAS")
        ?: System.getenv("METAFORGE_KEY_ALIAS")
    val releaseKeyPassword = localProperties.getProperty("METAFORGE_KEY_PASSWORD")
        ?: System.getenv("METAFORGE_KEY_PASSWORD")
    val hasReleaseKeystore = releaseStoreFile != null &&
            file(releaseStoreFile).exists() &&
            releaseStorePassword != null &&
            releaseKeyAlias != null &&
            releaseKeyPassword != null

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            enableUnitTestCoverage = true
        }
        release {
            signingConfig = signingConfigs.findByName("release")
                ?: signingConfigs.getByName("debug")
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    
    buildFeatures {
        buildConfig = true
    }

    // Compose UI test support: manifest declares the test activity
    dependencies {
        debugImplementation(libs.compose.ui.test.manifest)
    }
    
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

sqldelight {
    databases {
        create("MetaForgeDatabase") {
            packageName.set("com.example.metaforge.data.local")
        }
    }
}

// ── Windows ──────────────────────────────────────────────────────────────────
compose.desktop {
    application {
        mainClass = "com.example.metaforge.MainKt"
        jvmArgs += listOf("-Xmx512m", "-XX:+UseSerialGC")
        // The libraries find parts of themselves by name, which a shrinker can't see.
        buildTypes.release.proguard { isEnabled.set(false) }
        nativeDistributions {
            // SQLite, OkHttp and DataStore ask for these at run time.
            modules("java.sql", "java.naming", "jdk.unsupported", "jdk.crypto.ec")
            packageName = "MetaForge"
            packageVersion = appVersion
            description = "MetaForge"
            vendor = "Protoflicker"
            windows { iconFile.set(project.file("windows/metaforge.ico")) }
        }
    }
}

// Jars are packed files, and those hardly get any smaller in an installer. Stored plainly they
// make it smaller, and the app has less to unpack when it starts.
val windowsProgram = layout.buildDirectory.dir("compose/binaries/main/app/MetaForge")
tasks.matching { it.name == "createDistributable" }.configureEach {
    // The configuration cache can keep a folder, but not this whole script.
    val program = windowsProgram
    doLast {
        program.get().dir("app").asFile.listFiles { file -> file.extension == "jar" }!!.forEach { jar ->
            val plain = File(jar.path + ".plain")
            ZipFile(jar).use { from ->
                ZipOutputStream(plain.outputStream().buffered()).use { to ->
                    to.setMethod(ZipOutputStream.STORED)
                    for (entry in from.entries()) {
                        val bytes = from.getInputStream(entry).use { it.readBytes() }
                        to.putNextEntry(ZipEntry(entry.name).apply {
                            time = entry.time
                            size = bytes.size.toLong()
                            crc = CRC32().apply { update(bytes) }.value
                        })
                        to.write(bytes)
                    }
                }
            }
            jar.delete()
            plain.renameTo(jar)
        }
    }
}

// The installer: build/installer/MetaForge-Setup-<version>.exe. Inno Setup 6 (jrsoftware.org) puts it
// together. It is looked for where it installs itself, or say -Piscc=<path to ISCC.exe>.
tasks.register<Exec>("setup") {
    group = "distribution"
    description = "Builds the Windows installer."
    dependsOn("createDistributable")
    val output = layout.buildDirectory.dir("installer").get().asFile
    val iscc = findProperty("iscc")?.toString() ?: listOf("LOCALAPPDATA" to "Programs/", "ProgramFiles(x86)" to "", "ProgramFiles" to "")
        .mapNotNull { (folder, sub) -> System.getenv(folder)?.let { "$it/${sub}Inno Setup 6/ISCC.exe" } }.firstOrNull { File(it).exists() }
    inputs.dir(windowsProgram)
    inputs.files(fileTree("windows"))
    outputs.dir(output)
    doFirst { if (iscc == null) throw GradleException("Inno Setup 6 is missing. Get it from https://jrsoftware.org/isdl.php or pass -Piscc=<path to ISCC.exe>.") }
    commandLine(iscc ?: "ISCC.exe", "/Qp", "/DVersion=$appVersion", "/DProgram=${windowsProgram.get().asFile}", "/O$output", file("windows/metaforge.iss"))
}

// ── JaCoCo: unit-test coverage report for the Android debug variant ─────────
jacoco { toolVersion = "0.8.11" }

tasks.register<JacocoReport>("jacocoTestReport") {
    group = "verification"
    description = "Generates JaCoCo coverage report for the Android debug unit tests."
    dependsOn("testDebugUnitTest")

    reports {
        html.required.set(true)
        xml.required.set(true)
        csv.required.set(false)
    }

    // Include-only strategy — we count just the packages we actually unit-test.
    // Single-segment `**/foo/**` patterns are honoured reliably by Gradle's
    // Ant glob; multi-segment ones (`**/a/b/c/**`) silently no-op, so we stick
    // to the leaf folder name and prune internal noise via excludes below.
    val includePatterns = listOf(
        "**/draft_arena/**",       // DraftViewModel, DraftUiState (Screen excluded)
        "**/home/**",              // HomeViewModel
        "**/hero_encyclopedia/**", // TierListViewModel
        "**/heroselect/**",        // HeroInfoViewModel
        "**/local/**",             // data.local — HeroMetaRepository, HeroMetaService, DraftPreferences
        "**/repository/**",        // data.repository — DraftRepositoryImpl, HeroStatsRepositoryImpl, HeroSync
        "**/api/**",               // data.remote.api — MLBBApiService
        "**/model/**",             // domain.model — DraftState, DraftPlan etc.
        "**/usecase/**",           // domain.usecase — DraftAdvisor
        "**/util/**"               // core.util — NameSearch, LastFetchFormatter, Numbers, Pictures
    )

    val excludePatterns = listOf(
        // UI inside the included packages
        "**/*Screen*", "**/*ScreenKt*",
        "**/ComposableSingletons*", "**/components/**",
        // util/ noise we don't unit-test
        "**/DatabaseDriverFactory*", "**/Extensions*", "**/Insets*", "**/BackHandler*",
        // Needs a SQL driver, or is written by a compiler plugin
        "**/MetaForgeDatabase*", "**/HeroEntity*", "**/HeroQueries*", "**/*\$serializer*",
        "**/ThemePreferences*", "**/DataStoreFactory*",
        // domain.model trivial data carriers — kept untested by design
        "**/Hero.class", "**/Hero$*",
        "**/HeroRecommendation*", "**/SynergyResult*",
        // Legacy NoteAI scaffolding (lives in the same packages)
        "**/Note*", "**/Gemini*", "**/AIRepository*", "**/SystemPrompts*", "**/UserPreferences*", "**/WritingStyle*",
        "**/*NoteUseCase*", "**/*NotesUseCase*", "**/ImproveWriting*", "**/GenerateIdeas*",
        // Generic build noise
        "**/BuildConfig*", "**/R.class", "**/R$*.class",
        "**/Manifest*.*", "**/*Test*.*"
    )

    val kotlinDebugTree = fileTree("${layout.buildDirectory.get()}/tmp/kotlin-classes/debug") {
        include(includePatterns)
        exclude(excludePatterns)
    }
    val javaDebugTree = fileTree("${layout.buildDirectory.get()}/intermediates/javac/debug/classes") {
        include(includePatterns)
        exclude(excludePatterns)
    }

    sourceDirectories.setFrom(files(
        "src/commonMain/kotlin",
        "src/androidMain/kotlin"
    ))
    // Pass trees directly — wrapping with files(...) discards the per-tree
    // exclude filters and silently includes everything we tried to skip.
    classDirectories.setFrom(kotlinDebugTree, javaDebugTree)
    executionData.setFrom(fileTree(layout.buildDirectory.get()) {
        include(
            "outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec",
            "jacoco/testDebugUnitTest.exec"
        )
    })
}

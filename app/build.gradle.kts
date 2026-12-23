import com.android.build.api.dsl.ApplicationExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import java.io.FileInputStream
import java.util.Date
import java.util.Properties

plugins {
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.application)
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(24))
    }
}

kotlin {
    compilerOptions {
        languageVersion = KotlinVersion.KOTLIN_2_4
    }
}

// NeblixVPN release version. Bump BOTH values on every release: the APK
// versionName must match the GitHub release tag (v1.1.2 -> "1.1.2") so the
// in-app update check compares against the real installed version, and
// versionCode must never go down. Base 1799300200 was v1.1.0.
val neblixVersionName = "1.1.6"
val orbotBaseVersionCode = 1799300206

configure<ApplicationExtension> {
    namespace = "org.torproject.android"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.neblixvpn.app"
        versionCode = orbotBaseVersionCode
        versionName = neblixVersionName
        minSdk = 24
        targetSdk = 37
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        flavorDimensions += listOf("free", "store")
    }

    splits {
        abi {
            isEnable = true
            reset()
            // includes *every* ABI, x86 is only useful when *emulating* API 24 devices
            // include("x86", "armeabi-v7a", "x86_64", "arm64-v8a")
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = true
        }
    }

    buildFeatures {
        buildConfig = true
        viewBinding = true
    }

    testOptions { execution = "ANDROIDX_TEST_ORCHESTRATOR" }

    signingConfigs {
        // NeblixVPN fixed signing: when CI provides the keystore through
        // environment variables (from GitHub secrets), every published APK
        // is signed with the same key and updates install in place. Without
        // them (local builds) the default debug signing is used.
        val neblixKeystoreFile = System.getenv("NEBLIX_KEYSTORE_FILE")
        if (!neblixKeystoreFile.isNullOrBlank() && file(neblixKeystoreFile).exists()) {
            create("neblixRelease") {
                storeFile = file(neblixKeystoreFile)
                storeType = "PKCS12"
                storePassword = System.getenv("NEBLIX_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("NEBLIX_KEY_ALIAS")
                keyPassword = System.getenv("NEBLIX_KEY_PASSWORD")
            }
        }
        create("release") {
            val keystorePropertiesFile = rootProject.file("keystore.properties")
            val keystoreProperties = Properties()
            if (keystorePropertiesFile.canRead()) {
                keystoreProperties.load(FileInputStream(keystorePropertiesFile))
            }
            if (keystoreProperties.stringPropertyNames().isNotEmpty()) {
                keyAlias = keystoreProperties["keyAlias"] as String
                keyPassword = keystoreProperties["keyPassword"] as String
                storeFile = file(keystoreProperties["storeFile"] as String)
                storePassword = keystoreProperties["storePassword"] as String
            }
        }
    }

    buildTypes {
        getByName("release") {
            isShrinkResources = true
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.txt"
            )
            signingConfig = signingConfigs.findByName("neblixRelease")
                ?: signingConfigs.getByName("release")
        }
        getByName("debug") {
            isDebuggable = true
            applicationIdSuffix = ".debug"
            signingConfigs.findByName("neblixRelease")?.let { signingConfig = it }
        }
    }

    ndkVersion = "30.0.16248370"
    externalNativeBuild {
        ndkBuild {
            path = file("src/main/jni/Android.mk")
        }
    }

    productFlavors {
        create("fullperm") {
            dimension = "free"
        }
        create("nightly") {
            dimension = "free"
            applicationId = "com.neblixvpn.app.nightly"
            versionCode = (Date().time / 1000).toInt()
        }
        // Google Play builds: includes the proprietary Play Billing library for the Orbot Tip Jar
        create("play") {
            dimension = "store"
        }
        // F-Droid and other non-Play builds: no proprietary dependencies, Tip Jar is hidden
        // shrunk and optimized like Play builds, but not obfuscated
        create("foss") {
            dimension = "store"
            proguardFile("proguard-foss.txt")
        }
    }

    packaging {
        jniLibs {
            // Needed for shadowsocks-rust client to be available to execute.
            useLegacyPackaging = true
            // removes 3rd party 32bit intel abis, add back if needed, but you probably don't need them
            // unless you are emulating an API 24 device on an Intel host
            excludes += "lib/x86/**"
        }
    }

    // run with ./gradlew lint
    lint {
        abortOnError = false
        checkTestSources = false
        checkReleaseBuilds = false
        lintConfig = file("../lint.xml")
    }

}


// NeblixVPN ad blocking: apply the versioned patch to the hev submodule
// before the native build. Idempotent; fails if the patch no longer applies.
val applyHevBlocklistPatch = tasks.register("applyHevBlocklistPatch") {
    description = "Apply patches/hev-blocklist.patch to the hev-socks5-tunnel submodule"
    val patchFile = rootProject.file("patches/hev-blocklist.patch")
    val submoduleDir = layout.projectDirectory.dir("src/main/jni/hev-socks5-tunnel").asFile
    inputs.file(patchFile)
    doLast {
        fun gitApply(vararg args: String): Int {
            val cmd = listOf("git", "-C", submoduleDir.absolutePath, "apply") +
                args.toList() + patchFile.absolutePath
            return ProcessBuilder(cmd).inheritIO().start().waitFor()
        }
        when {
            gitApply("--reverse", "--check") == 0 ->
                logger.lifecycle("hev blocklist patch already applied")
            gitApply("--check") == 0 -> {
                check(gitApply() == 0) { "Failed to apply hev blocklist patch" }
                logger.lifecycle("Applied hev blocklist patch")
            }
            else -> error(
                "patches/hev-blocklist.patch does not apply to the " +
                    "hev-socks5-tunnel submodule; update the patch"
            )
        }
    }
}

tasks.matching { it.name.startsWith("externalNativeBuild") }.configureEach {
    dependsOn(applyHevBlocklistPatch)
}

val updateBuiltinBridges = tasks.register<UpdateBridgeConfig>("updateBuiltinBridges") {
    description =
        "Update built in bridge JSON from torproject and guardian project DNSTT endpoints, run before making release builds"
    onlyIf { enabledForVariant.getOrElse(false) }

    assetsDir.set(layout.projectDirectory.dir("src/main/assets"))

    val dateStr: String = providers.exec {
        commandLine("git", "log", "-n", "1", "--date=unix", assetsDir.get().asFile.path)
    }.standardOutput.asText.get().trim().split("\n").filter { it.contains("Date:") }[0]
    gitLogUnixTimestamp.set(dateStr.substring("Date:".length).trim().split(" ")[0])

    gitStatusOutput.set(providers.exec {
        commandLine("git", "status", "--porcelain")
    }.standardOutput.asText.map { it.trim() }.orElse(""))

}

androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            if (output.versionCode.get() == orbotBaseVersionCode) {
                val incrementMap =
                    mapOf("armeabi-v7a" to 1, "arm64-v8a" to 2, "x86_64" to 5)
                val increment =
                    incrementMap[output.filters.find { it.filterType.name == "ABI" }?.identifier]
                        ?: 0
                output.versionCode = (orbotBaseVersionCode) + increment
            }
        }
        base {
            archivesName.set("Orbot-${android.defaultConfig.versionName}")
        }
        if (variant.buildType == "release") {
            updateBuiltinBridges.configure {
                enabledForVariant.set(true)
            }
            variant.sources.assets?.addGeneratedSourceDirectory(
                updateBuiltinBridges,
                UpdateBridgeConfig::assetsDir
            )
        }
    }
}

dependencies {
    implementation(libs.androidx.core)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.datastore.tink)
    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.androidx.navigation.ui.ktx)
    implementation(libs.androidx.preference)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.localbroadcast)
    implementation(libs.androidx.window)
    implementation(libs.retrofit.converter)
    implementation(libs.rootbeer.lib)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.upnp)
    implementation(libs.quickie)
    implementation(libs.material3)

    // Google Play Billing (Orbot Tip Jar), only in the "play" store flavor
    "playImplementation"(libs.play.billing)

    // IPtProxy (for Snowflake, obfs4, dnstt and all other pluggable transports)
    implementation(libs.iptproxy)
    // uncomment to use a local build of IPtProxy:
    // implementation(files("../../IPtProxy/IPtProxy.aar"))


    // Tor
    api(libs.tor.android)
    // uncomment to use a local build of tor-android:
    // api(files("../../tor-android/tor-android-binary/build/outputs/aar/tor-android-binary-debug.aar"))

    testImplementation(kotlin("test-junit"))

    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso)
    androidTestImplementation(libs.androidx.rules)
    androidTestImplementation(libs.androidx.runner)
    androidTestImplementation(libs.screengrab)
    androidTestImplementation(libs.androidx.espresso.contrib)
    androidTestUtil(libs.androidx.orchestrator)
}

afterEvaluate {
    tasks.named("preBuild") {
        dependsOn(copyLicenseToAssets)
    }
    tasks.named { it.matches(Regex("merge(Nightly|Fullperm)(Play|Foss)DebugAssets")) }
        .configureEach {
            mustRunAfter(updateBuiltinBridges)
        }
}

val copyLicenseToAssets = tasks.register<Copy>("copyLicenseToAssets") {
    description =
        "Copies LICENSE file from repo root to assets folder so it can be displayed in the About dialog"
    from(rootProject.file("LICENSE"))
    into(layout.projectDirectory.dir("src/main/assets"))
}

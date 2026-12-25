import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

fun commandOutput(vararg command: String): String {
    return providers.exec {
        commandLine(*command)
    }.standardOutput.asText.get().trim()
}

// The version comes from the commit messages; build/Get-Version.ps1 holds the rules.
val projectRoot: String = rootProject.projectDir.absolutePath
val powerShell = if (System.getProperty("os.name").startsWith("Windows")) "powershell" else "pwsh"
val productVersionName = commandOutput(
    powerShell, "-NoProfile", "-ExecutionPolicy", "Bypass", "-File", "$projectRoot/build/Get-Version.ps1",
)
check(Regex("""\d+(\.\d+){3}""").matches(productVersionName)) { "Cannot calculate the product version: $productVersionName" }
val productVersionCode = commandOutput("git", "-C", projectRoot, "rev-list", "--count", "--first-parent", "HEAD").toInt()
check(productVersionCode in 1..2_100_000_000) {
    "First-parent commit count $productVersionCode is outside Android's supported versionCode range."
}

val releaseSigningPropertiesFile = rootProject.file("keystore.properties")
val releaseSigningProperties = Properties().apply {
    if (releaseSigningPropertiesFile.isFile) {
        releaseSigningPropertiesFile.inputStream().use { load(it) }
    }
}
val releaseSigningValues = listOf(
    "storeFile",
    "storePassword",
    "keyAlias",
    "keyPassword",
).map { releaseSigningProperties.getProperty(it)?.takeIf(String::isNotBlank) }
val hasReleaseSigning = releaseSigningValues.all { it != null }
val eventFirebaseProperties = Properties().apply {
    val config = rootProject.file("firebase-events.properties")
    if (config.isFile) config.inputStream().use { load(it) }
}

android {
    namespace = "com.mina.agpeya"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.mina.agpeya"
        minSdk = 24
        targetSdk = 37
        versionCode = productVersionCode
        versionName = productVersionName

        // The website that opens invitation links; see "Invitation links" in docs/prayer-events.md.
        val invitationHost = "agpeya1988.web.app"
        manifestPlaceholders["invitationHost"] = invitationHost
        resValue("string", "invitation_host", invitationHost)

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        listOf("project_id", "application_id", "api_key", "backend_url").forEach { key ->
            val value = eventFirebaseProperties.getProperty(key, "")
            if (key == "backend_url") {
                require(value.isBlank() || value.matches(Regex("https://[A-Za-z0-9.-]+(:[0-9]+)?/?"))) {
                    "Firebase Events backend_url must be an HTTPS origin without a path, query, or fragment"
                }
                resValue("string", "events_backend_url", value)
            } else {
                require(value.matches(Regex("[A-Za-z0-9_:.-]*"))) { "Invalid Firebase $key" }
                resValue("string", "events_firebase_$key", value)
            }
        }
    }

    buildFeatures {
        compose = true
        resValues = true
    }

    bundle {
        language {
            enableSplit = false
        }
    }

    buildTypes {
        release {
            ndk {
                debugSymbolLevel = "FULL"
            }
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.create("localRelease").apply {
                    storeFile = file(checkNotNull(releaseSigningValues[0]))
                    storePassword = checkNotNull(releaseSigningValues[1])
                    keyAlias = checkNotNull(releaseSigningValues[2])
                    keyPassword = checkNotNull(releaseSigningValues[3])
                }
            }
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

val signedReleaseApk = layout.buildDirectory.file("outputs/apk/release/app-release.apk")
val adbExecutable = androidComponents.sdkComponents.adb

tasks.register("installSignedRelease") {
    group = "installation"
    description = "Build, install, and launch the signed release APK."

    dependsOn("assembleRelease")
    val apk = signedReleaseApk
    val adb = adbExecutable
    doLast {
        val apkFile = apk.get().asFile
        check(apkFile.isFile) {
            "Signed release APK not found at ${apkFile.absolutePath}"
        }

        val adbFile = adb.get().asFile

        listOf(
            listOf("install", "-r", apkFile.absolutePath),
            listOf("shell", "monkey", "-p", "com.mina.agpeya", "1"),
        ).forEach { arguments ->
            val process = ProcessBuilder(listOf(adbFile.absolutePath) + arguments)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            check(process.waitFor() == 0) {
                "ADB ${arguments.first()} failed: $output"
            }
            println(output.trim())
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.material)
    // Review access must be configured in Play Console; see docs/google-drive-setup.txt.
    // Kept here because the catalog does not honor the policy-reminder suppression.
    //noinspection AndroidLintLoginCredentials,AndroidLintUseTomlInstead
    implementation(libs.play.services.auth)
    implementation(libs.androidx.work)
    implementation(libs.play.app.update)
    implementation(libs.play.review)
    implementation(libs.glance.appwidget)
    implementation(libs.zxing.core)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.config)
    implementation(libs.kotlinx.coroutines.play.services)
    ksp(libs.androidx.room.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.json)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

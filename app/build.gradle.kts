import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

fun gitOutput(vararg arguments: String): String {
    return providers.exec {
        commandLine(listOf("git", "-C", rootProject.projectDir.absolutePath) + arguments)
    }.standardOutput.asText.get()
}

val versionRecords = gitOutput(
    "log", "--first-parent", "--reverse", "--format=%s%x1f%b%x1e", "HEAD",
).split('\u001e').filter { it.isNotBlank() }
check(versionRecords.isNotEmpty()) { "Cannot calculate the product version: Git history is empty." }

var productMajor = 2
var productMinor = 0
var productPatch = 0
var productBuild = 0
versionRecords.forEachIndexed { index, record ->
    val fields = record.trim('\n', '\r').split('\u001f', limit = 2)
    val subject = fields.firstOrNull().orEmpty().trim()
    val body = fields.getOrNull(1).orEmpty()

    if (index == 0) return@forEachIndexed

    val declaredVersion = Regex("(?im)^\\s*Version:\\s*(\\d+)\\.(\\d+)\\.(\\d+)\\s*$")
        .find(body)
    when {
        declaredVersion != null -> {
            productMajor = declaredVersion.groupValues[1].toInt()
            productMinor = declaredVersion.groupValues[2].toInt()
            productPatch = declaredVersion.groupValues[3].toInt()
            productBuild = 0
        }
        Regex("^[A-Za-z]+(\\([^)]*\\))?!:").containsMatchIn(subject) ||
            subject.startsWith("BREAKING") ||
            Regex("BREAKING CHANGE").containsMatchIn("$subject\n$body") -> {
            productMajor++
            productMinor = 0
            productPatch = 0
            productBuild = 0
        }
        Regex("(?i)^feat(ure)?(\\([^)]*\\))?:").containsMatchIn(subject) ||
            Regex("^Add\\b").containsMatchIn(subject) -> {
            productMinor++
            productPatch = 0
            productBuild = 0
        }
        Regex("(?i)^(chore|ci|build|test|tests|style)(\\([^)]*\\))?:").containsMatchIn(subject) -> {
            productBuild++
        }
        else -> {
            productPatch++
            productBuild = 0
        }
    }
}

listOf(productMajor, productMinor, productPatch, productBuild).forEach { part ->
    check(part in 0..65534) {
        "Product version $productMajor.$productMinor.$productPatch.$productBuild exceeds the supported component range."
    }
}
val productVersionName = "$productMajor.$productMinor.$productPatch.$productBuild"
val productVersionCode = versionRecords.size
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

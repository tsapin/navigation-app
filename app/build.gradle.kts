import com.android.build.api.artifact.SingleArtifact
import java.io.File
import java.time.LocalDate
import javax.xml.parsers.DocumentBuilderFactory

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Version shown in the app: 1.0, the git commit it was built from, and the build date,
// so a phone can be matched to a commit. Falls back to "no git" outside a git checkout.
val buildCommit: String = try {
    val process = ProcessBuilder("git", "rev-parse", "--short", "HEAD")
        .directory(rootDir)
        .redirectErrorStream(true)
        .start()
    process.inputStream.bufferedReader().readText().trim().ifEmpty { "no git" }
} catch (_: Exception) {
    "no git"
}
val buildDate: String = LocalDate.now().toString()
// Number of commits on the branch. It goes up with every commit, so each build has a
// higher version. Falls back to 1 outside a git checkout.
val commitCount: Int = try {
    val process = ProcessBuilder("git", "rev-list", "--count", "HEAD")
        .directory(rootDir)
        .redirectErrorStream(true)
        .start()
    process.inputStream.bufferedReader().readText().trim().toIntOrNull() ?: 1
} catch (_: Exception) {
    1
}

android {
    namespace = "com.example.speedo"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.speedo"
        // Galaxy S22 series ships with Android 12 (API 31) or newer.
        minSdk = 31
        targetSdk = 35
        versionCode = commitCount
        versionName = "1.0.$commitCount ($buildCommit, $buildDate)"
    }

    buildFeatures {
        compose = true
    }

    lint {
        // Precise location only, by design. Coarse location is not requested, so the
        // "request both fine and coarse" rule does not apply here.
        disable += "CoarseFineLocation"
        abortOnError = true
        warningsAsErrors = false
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildTypes {
        release {
            // R8: shrinks unused code and obfuscates names in the release build.
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")

    testImplementation("junit:junit:4.13.2")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
    // Declares the activity that Compose UI tests need. It is kept non-exported by the
    // debug manifest overlay (src/debug/AndroidManifest.xml), so other apps cannot reach it.
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// The Compose UI tests need the debug-only test activity, so they run only for debug.
// Release unit tests would have nothing extra to check (the same code is tested in debug).
tasks.matching { it.name == "testReleaseUnitTest" }.configureEach { enabled = false }

// ---------------------------------------------------------------------------
// Security gate: fails the build if the merged manifest asks for anything new.
// Runs as part of `check`, so a dependency that adds a permission or an
// exported component is caught before an APK is shipped.
// ---------------------------------------------------------------------------

/** Permissions the app is allowed to request, after library manifests are merged. */
val allowedPermissions = setOf(
    "android.permission.ACCESS_FINE_LOCATION",
    // Lets the location service keep running while the screen is locked. These are normal
    // (install-time) permissions. Background location is still forbidden below.
    "android.permission.FOREGROUND_SERVICE",
    "android.permission.FOREGROUND_SERVICE_LOCATION",
    // Added automatically by AGP to protect the app's own dynamic receivers.
    "com.example.speedo.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
)

/** Components allowed to be exported (reachable by other apps). Only the launcher. */
val allowedExportedComponents = setOf("com.example.speedo.MainActivity")

/** Permissions that must never appear, even if a library tries to add them. */
val forbiddenPermissions = setOf(
    "android.permission.INTERNET",
    "android.permission.ACCESS_COARSE_LOCATION",
    "android.permission.ACCESS_BACKGROUND_LOCATION",
    "android.permission.READ_CONTACTS",
    "android.permission.READ_EXTERNAL_STORAGE",
    "android.permission.WRITE_EXTERNAL_STORAGE",
    "android.permission.CAMERA",
    "android.permission.RECORD_AUDIO",
)

fun verifyManifest(manifestFile: File) {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val doc = factory.newDocumentBuilder().parse(manifestFile)
        val android = "http://schemas.android.com/apk/res/android"
        val problems = mutableListOf<String>()

        val requested = doc.getElementsByTagName("uses-permission")
        for (i in 0 until requested.length) {
            val name = (requested.item(i) as org.w3c.dom.Element).getAttributeNS(android, "name")
            if (name in forbiddenPermissions) problems += "forbidden permission: $name"
            if (name !in allowedPermissions) problems += "unexpected permission: $name"
        }

        val components = listOf("activity", "receiver", "service", "provider")
        for (tag in components) {
            val nodes = doc.getElementsByTagName(tag)
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as org.w3c.dom.Element
                val name = el.getAttributeNS(android, "name")
                val exported = el.getAttributeNS(android, "exported") == "true"
                if (exported && name !in allowedExportedComponents) {
                    problems += "exported $tag: $name"
                }
            }
        }

        if (problems.isNotEmpty()) {
            throw GradleException("Manifest security check failed:\n  " + problems.joinToString("\n  "))
        }
        println("Manifest security check passed (${requested.length} permission(s)).")
}

androidComponents {
    onVariants(selector().all()) { variant ->
        val manifest = variant.artifacts.get(SingleArtifact.MERGED_MANIFEST)
        val taskName = "verify${variant.name.replaceFirstChar { it.uppercase() }}ManifestPermissions"
        val verifyTask = tasks.register(taskName) {
            inputs.file(manifest)
            doLast { verifyManifest(manifest.get().asFile) }
        }
        tasks.named("check") { dependsOn(verifyTask) }
    }
}

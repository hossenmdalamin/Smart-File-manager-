import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Load optional untracked keystore.properties (never commit real credentials or keystores).
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.isFile) {
        keystorePropsFile.inputStream().use { load(it) }
    }
}

fun signingProp(name: String): String? {
    val fromFile = keystoreProps.getProperty(name)?.trim()?.takeIf { it.isNotEmpty() }
    val fromGradle = (project.findProperty(name) as? String)?.trim()?.takeIf { it.isNotEmpty() }
    val fromEnv = System.getenv(name)?.trim()?.takeIf { it.isNotEmpty() }
    return fromFile ?: fromGradle ?: fromEnv
}

val releaseStoreFilePath = signingProp("RELEASE_STORE_FILE")
val releaseStorePassword = signingProp("RELEASE_STORE_PASSWORD")
val releaseKeyAlias = signingProp("RELEASE_KEY_ALIAS")
val releaseKeyPassword = signingProp("RELEASE_KEY_PASSWORD")

val missingSigningVars = buildList {
    if (releaseStoreFilePath.isNullOrBlank()) add("RELEASE_STORE_FILE")
    if (releaseStorePassword.isNullOrBlank()) add("RELEASE_STORE_PASSWORD")
    if (releaseKeyAlias.isNullOrBlank()) add("RELEASE_KEY_ALIAS")
    if (releaseKeyPassword.isNullOrBlank()) add("RELEASE_KEY_PASSWORD")
}
val resolvedReleaseStoreFile = releaseStoreFilePath?.let { path ->
    val direct = file(path)
    if (direct.isAbsolute) direct else rootProject.file(path)
}
val hasCompleteReleaseSigning = missingSigningVars.isEmpty() && resolvedReleaseStoreFile?.isFile == true

android {
    namespace = "com.alamin.smartmediapicker"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.alamin.smartmediapicker"
        minSdk = 24
        targetSdk = 37
        versionCode = 10
        versionName = "1.6.3"
    }

    // Produce one APK per supported ABI plus a universal fallback APK.
    splits {
        abi {
            isEnable = true
            reset()
            include("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
            isUniversalApk = true
        }
    }

    signingConfigs {
        if (hasCompleteReleaseSigning) {
            create("release") {
                storeFile = resolvedReleaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Never silently fall back to the debug key for release builds.
            signingConfig = if (hasCompleteReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                null
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

gradle.taskGraph.whenReady {
    val releaseBuildPattern = Regex(
        "(?i).*(assemble|bundle|package|install|validateSigning|sign).*Release(Bundle|Apk)?$"
    )
    val requestsReleasePackaging = allTasks.any { task ->
        task.project == project && releaseBuildPattern.matches(task.name)
    }
    if (requestsReleasePackaging) {
        if (missingSigningVars.isNotEmpty()) {
            throw GradleException(
                "Release signing is not configured. Missing: ${missingSigningVars.joinToString(", ")}. " +
                    "Copy keystore.properties.example to keystore.properties (untracked) or set these " +
                    "values as Gradle properties or environment variables. " +
                    "Do NOT use the debug key for production updates. See RELEASING.md."
            )
        }
        if (resolvedReleaseStoreFile == null || !resolvedReleaseStoreFile.isFile) {
            throw GradleException(
                "RELEASE_STORE_FILE does not point to an existing keystore file. " +
                    "Verify the path in keystore.properties, ~/.gradle/gradle.properties, or environment variables. " +
                    "See RELEASING.md."
            )
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.biometric)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)

    // Tesseract (OCR engine) for image text recognition (Bangla + English).
    implementation("cz.adaptech.tesseract4android:tesseract4android:4.9.0")
}

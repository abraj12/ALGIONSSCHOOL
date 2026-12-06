import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.TaskAction
import java.io.File

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val hasGoogleServicesConfig = file("google-services.json").exists()
if (hasGoogleServicesConfig) {
    apply(plugin = libs.plugins.google.services.get().pluginId)
}

val releaseKeystorePath = providers.environmentVariable("ANDROID_KEYSTORE_PATH").orNull?.trim().orEmpty()
val releaseKeystorePassword = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").orNull?.trim().orEmpty()
val releaseKeyAlias = providers.environmentVariable("ANDROID_KEY_ALIAS").orNull?.trim().orEmpty()
val releaseKeyPassword = providers.environmentVariable("ANDROID_KEY_PASSWORD").orNull?.trim().orEmpty()

val releaseSigningEnvMap = linkedMapOf(
    "ANDROID_KEYSTORE_PATH" to releaseKeystorePath,
    "ANDROID_KEYSTORE_PASSWORD" to releaseKeystorePassword,
    "ANDROID_KEY_ALIAS" to releaseKeyAlias,
    "ANDROID_KEY_PASSWORD" to releaseKeyPassword
)
val missingReleaseSigningVars = releaseSigningEnvMap.filterValues { it.isEmpty() }.keys.toList()
val hasCompleteReleaseSigningVars = missingReleaseSigningVars.isEmpty()

android {
    namespace = "com.algions.schoolmanagement"

    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.algions.schoolmanagement"
        minSdk = 26
        targetSdk = 37
        versionCode = 5
        versionName = "1.0.4"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "FCM_CONFIGURED", hasGoogleServicesConfig.toString())
    }

    signingConfigs {
        if (hasCompleteReleaseSigningVars) {
            create("release") {
                storeFile = file(releaseKeystorePath)
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }

    buildTypes {
        debug {
            val devApiBaseUrl = (project.findProperty("devApiBaseUrl") as? String) ?: "http://10.0.2.2:8080/"
            buildConfigField("String", "API_BASE_URL", "\"$devApiBaseUrl\"")
        }
        release {
            buildConfigField("String", "API_BASE_URL", "\"https://algions-school-backend.onrender.com/\"")
            if (hasCompleteReleaseSigningVars) {
                signingConfig = signingConfigs.getByName("release")
            }
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.retrofit.core)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.security.crypto)
    implementation(libs.androidx.datastore.preferences)

    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.mlkit.barcode.scanning)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.androidx.work.runtime.ktx)

    testImplementation(libs.junit)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

abstract class VerifyReleaseSigningTask : DefaultTask() {
    @get:Input
    abstract val missingEnvVars: ListProperty<String>

    @get:Input
    abstract val keystorePath: Property<String>

    @TaskAction
    fun verify() {
        val missing = missingEnvVars.get()
        if (missing.isNotEmpty()) {
            throw GradleException(
                "Release build aborted: release signing is not configured. Missing environment variable(s): " +
                    missing.joinToString(", ") +
                    ". Unsigned release APKs are disallowed. " +
                    "Set ANDROID_KEYSTORE_PATH, ANDROID_KEYSTORE_PASSWORD, ANDROID_KEY_ALIAS, and ANDROID_KEY_PASSWORD " +
                    "(see docs/ANDROID_RELEASE_SIGNING.md), or run assembleDebug / testDebugUnitTest / lintDebug."
            )
        }
        val pathValue = keystorePath.get()
        val ksFile = File(pathValue)
        if (!ksFile.exists() || !ksFile.isFile) {
            throw GradleException(
                "Release build aborted: ANDROID_KEYSTORE_PATH does not point to an existing file ($pathValue)."
            )
        }
    }
}

val verifyReleaseSigning = tasks.register<VerifyReleaseSigningTask>("verifyReleaseSigning") {
    group = "verification"
    description = "Fails release builds unless all release signing environment variables and keystore file are present."
    missingEnvVars.set(missingReleaseSigningVars)
    keystorePath.set(releaseKeystorePath)
    outputs.upToDateWhen { false }
}

val releaseSigningGuardedTaskNames = setOf(
    "preReleaseBuild",
    "validateSigningRelease",
    "packageRelease",
    "assembleRelease",
    "bundleRelease",
    "packageReleaseBundle",
    "signReleaseBundle"
)

tasks.configureEach {
    if (name in releaseSigningGuardedTaskNames) {
        dependsOn(verifyReleaseSigning)
    }
}

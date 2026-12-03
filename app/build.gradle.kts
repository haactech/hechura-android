import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("io.sentry.android.gradle")
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun debugApiBaseUrl(): String {
    val raw = (project.findProperty("apiBaseUrl") as String?)
        ?: localProperties.getProperty("apiBaseUrl")
        ?: "https://api.hechura.org"
    return raw.trim().trimEnd('/')
}

/** Empty unless CI or local.properties supplies it. Never commit a DSN. */
fun sentryDsn(): String {
    val raw = System.getenv("SENTRY_DSN")
        ?: (project.findProperty("sentryDsn") as String?)
        ?: localProperties.getProperty("sentryDsn")
        ?: ""
    return raw.trim()
}

fun asBuildConfigString(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

val sentryAuthToken = System.getenv("SENTRY_AUTH_TOKEN").orEmpty()
val sentryOrg = System.getenv("SENTRY_ORG").orEmpty()
val sentryProject = System.getenv("SENTRY_PROJECT").orEmpty()
val uploadSentryMapping = sentryAuthToken.isNotBlank() && sentryOrg.isNotBlank() && sentryProject.isNotBlank()

if (sentryAuthToken.isNotBlank() && !uploadSentryMapping) {
    logger.lifecycle("Sentry mapping upload is off: SENTRY_ORG and SENTRY_PROJECT are required with the auth token.")
}

sentry {
    org.set(sentryOrg.takeIf { it.isNotBlank() })
    projectName.set(sentryProject.takeIf { it.isNotBlank() })
    autoUploadProguardMapping.set(uploadSentryMapping)
    uploadNativeSymbols.set(false)
    autoUploadNativeSymbols.set(false)
    includeSourceContext.set(false)
    autoUploadSourceContext.set(false)
    telemetry.set(false)
    ignoredBuildTypes.set(setOf("debug"))
    tracingInstrumentation {
        enabled.set(false)
    }
    autoInstallation {
        enabled.set(false)
    }
}

android {
    namespace = "org.hechura.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "org.hechura.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        debug {
            buildConfigField("String", "API_BASE_URL", "\"${debugApiBaseUrl()}\"")
            buildConfigField("String", "SENTRY_DSN", asBuildConfigString(sentryDsn()))
        }
        release {
            isMinifyEnabled = false
            buildConfigField("String", "API_BASE_URL", "\"https://api.hechura.org\"")
            buildConfigField("String", "SENTRY_DSN", asBuildConfigString(sentryDsn()))
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")

    implementation("androidx.camera:camera-core:1.4.1")
    implementation("androidx.camera:camera-camera2:1.4.1")
    implementation("androidx.camera:camera-lifecycle:1.4.1")
    implementation("androidx.camera:camera-view:1.4.1")
    implementation("com.google.mlkit:pose-detection:18.0.0-beta5")

    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("com.jakewharton.retrofit:retrofit2-kotlinx-serialization-converter:1.0.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("io.sentry:sentry-android:8.67.0")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
}

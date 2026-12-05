import java.io.File
import java.util.Base64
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

/**
 * Play App Signing uses an upload key. The four HECHURA_UPLOAD_* values come
 * from the environment (GitHub Actions secrets in CI). A missing or unreadable
 * keystore leaves the release unsigned instead of failing the build.
 */
fun uploadKeystoreFile(): File? {
    val explicit = System.getenv("HECHURA_UPLOAD_KEYSTORE_FILE").orEmpty().trim()
    if (explicit.isNotEmpty()) {
        val file = File(explicit)
        if (file.isFile) return file
        logger.lifecycle("HECHURA_UPLOAD_KEYSTORE_FILE is not a file; the release will be unsigned.")
        return null
    }
    val encoded = System.getenv("HECHURA_UPLOAD_KEYSTORE_BASE64").orEmpty().trim()
    if (encoded.isEmpty()) return null
    val bytes = try {
        Base64.getDecoder().decode(encoded)
    } catch (_: IllegalArgumentException) {
        logger.lifecycle("HECHURA_UPLOAD_KEYSTORE_BASE64 is not valid base64; the release will be unsigned.")
        return null
    }
    val file = layout.buildDirectory.file("tmp/hechura-upload.keystore").get().asFile
    file.parentFile?.mkdirs()
    file.writeBytes(bytes)
    return file
}

val uploadKeystore = uploadKeystoreFile()
val uploadStorePassword = System.getenv("HECHURA_UPLOAD_KEYSTORE_PASSWORD").orEmpty()
val uploadKeyAlias = System.getenv("HECHURA_UPLOAD_KEY_ALIAS").orEmpty()
val uploadKeyPassword = System.getenv("HECHURA_UPLOAD_KEY_PASSWORD").orEmpty()
val signRelease = uploadKeystore != null &&
    uploadStorePassword.isNotBlank() &&
    uploadKeyAlias.isNotBlank() &&
    uploadKeyPassword.isNotBlank()

if (!signRelease) {
    logger.lifecycle("Upload signing secrets are incomplete; the release bundle will be unsigned.")
}

/**
 * Local builds and ordinary CI stay on versionCode 1 / versionName 0.1.0.
 * A Play publish sets HECHURA_VERSION_CODE (github.run_number + 1, so at
 * least 2) and HECHURA_VERSION_NAME. -PhechuraVersionCode / -PhechuraVersionName
 * do the same thing for a local bundle and still do not upload it.
 */
fun firstNonBlank(vararg values: String?): String? =
    values.firstOrNull { !it.isNullOrBlank() }?.trim()

fun playVersionCode(): Int {
    val raw = firstNonBlank(
        System.getenv("HECHURA_VERSION_CODE"),
        project.findProperty("hechuraVersionCode") as String?,
    ) ?: return 1
    val code = raw.toIntOrNull()
    require(code != null && code >= 1) {
        "versionCode must be a positive integer, got '$raw'."
    }
    return code
}

fun playVersionName(): String {
    val raw = firstNonBlank(
        System.getenv("HECHURA_VERSION_NAME"),
        project.findProperty("hechuraVersionName") as String?,
    ) ?: return "0.1.0"
    require(!raw.contains('\n') && !raw.contains('\r') && raw.length <= 50) {
        "versionName must be a single line of at most 50 characters."
    }
    return raw
}

val hechuraVersionCode = playVersionCode()
val hechuraVersionName = playVersionName()
val publishNativeSymbols = System.getenv("HECHURA_NATIVE_DEBUG_SYMBOLS") == "true"
val hechuraNdkVersion = (project.findProperty("hechuraNdkVersion") as String?)?.trim().orEmpty()

if (publishNativeSymbols && hechuraVersionCode <= 1) {
    error(
        "A Play publish needs versionCode above 1 because versionCode 1 is already on the internal track. " +
            "Got $hechuraVersionCode.",
    )
}
if (publishNativeSymbols && hechuraNdkVersion.isEmpty()) {
    error("gradle.properties must set hechuraNdkVersion when HECHURA_NATIVE_DEBUG_SYMBOLS=true.")
}

logger.lifecycle(
    "Hechura versionCode=$hechuraVersionCode versionName=$hechuraVersionName nativeDebugSymbols=$publishNativeSymbols",
)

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
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    if (publishNativeSymbols) {
        ndkVersion = hechuraNdkVersion
    }

    defaultConfig {
        applicationId = "org.hechura.app"
        minSdk = 26
        targetSdk = 36
        versionCode = hechuraVersionCode
        versionName = hechuraVersionName
    }

    signingConfigs {
        if (signRelease) {
            create("upload") {
                storeFile = uploadKeystore
                storePassword = uploadStorePassword
                keyAlias = uploadKeyAlias
                keyPassword = uploadKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            buildConfigField("String", "API_BASE_URL", "\"${debugApiBaseUrl()}\"")
            buildConfigField("String", "SENTRY_DSN", asBuildConfigString(sentryDsn()))
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (signRelease) {
                signingConfig = signingConfigs.getByName("upload")
            }
            buildConfigField("String", "API_BASE_URL", "\"https://api.hechura.org\"")
            buildConfigField("String", "SENTRY_DSN", asBuildConfigString(sentryDsn()))
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // SYMBOL_TABLE is what Play can apply to native tombstones. The
            // .so files ship inside dependencies and are usually already
            // stripped of file and line info, so FULL would not add it.
            // Omitted unless this is a Play publish: the task needs the NDK.
            if (publishNativeSymbols) {
                ndk {
                    debugSymbolLevel = "SYMBOL_TABLE"
                }
            }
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
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("com.google.mlkit:pose-detection:18.0.0-beta5")

    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("com.jakewharton.retrofit:retrofit2-kotlinx-serialization-converter:1.0.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("androidx.browser:browser:1.8.0")
    implementation("io.sentry:sentry-android:8.67.0")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
}

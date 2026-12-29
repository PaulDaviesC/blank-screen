import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

fun envOrGradleProperty(envName: String, propertyName: String): String? {
    val fromEnv = System.getenv(envName)?.trim().orEmpty()
    if (fromEnv.isNotEmpty()) return fromEnv
    val fromProperty = (findProperty(propertyName) as String?)?.trim().orEmpty()
    return fromProperty.ifEmpty { null }
}

fun resolveKeystoreFile(path: String): File {
    val candidate = File(path)
    return if (candidate.isAbsolute) candidate else rootProject.file(path)
}

val explicitKeystoreProperties =
    providers.gradleProperty("keystoreProperties").orNull?.takeIf { it.isNotBlank() }
        ?: System.getenv("ANDROID_KEYSTORE_PROPERTIES")?.takeIf { it.isNotBlank() }

val localKeystoreProps = Properties().apply {
    val file = rootProject.file(explicitKeystoreProperties ?: "keystore.properties")
    if (explicitKeystoreProperties != null && !file.isFile) {
        throw GradleException("The specified signing properties file does not exist.")
    }
    if (file.isFile) file.inputStream().use { load(it) }
}

fun signingValue(
    envName: String,
    propertyName: String,
    fileName: String,
    preserveWhitespace: Boolean = false,
): String? {
    envOrGradleProperty(envName, propertyName)?.let { return it }
    val fromFile = localKeystoreProps.getProperty(fileName)
        ?: localKeystoreProps.getProperty(propertyName)
    if (fromFile.isNullOrBlank()) return null
    return if (preserveWhitespace) fromFile else fromFile.trim()
}

fun releaseVersionCodeOverride(): Int {
    val override = envOrGradleProperty("RELEASE_VERSION_CODE", "RELEASE_VERSION_CODE") ?: return 1
    return override.toIntOrNull()?.takeIf { it in 1..2100000000 }
        ?: throw GradleException("RELEASE_VERSION_CODE must be an integer between 1 and 2100000000.")
}

val releaseVersionName =
    envOrGradleProperty("RELEASE_VERSION_NAME", "RELEASE_VERSION_NAME") ?: "1.0.0"
val releaseVersionCode = releaseVersionCodeOverride()

val releaseKeystorePath =
    signingValue("ANDROID_KEYSTORE_PATH", "blankscreen.keystorePath", "storeFile")
val releaseKeystorePassword =
    signingValue("ANDROID_KEYSTORE_PASSWORD", "blankscreen.keystorePassword", "storePassword", true)
val releaseKeyAlias =
    signingValue("ANDROID_KEY_ALIAS", "blankscreen.keyAlias", "keyAlias")
val releaseKeyPassword =
    signingValue("ANDROID_KEY_PASSWORD", "blankscreen.keyPassword", "keyPassword", true)
val releaseKeystoreFile = releaseKeystorePath?.let(::resolveKeystoreFile)
val hasReleaseSigning =
    !releaseKeystorePath.isNullOrBlank() &&
        !releaseKeystorePassword.isNullOrBlank() &&
        !releaseKeyAlias.isNullOrBlank() &&
        !releaseKeyPassword.isNullOrBlank() &&
        releaseKeystoreFile?.isFile == true

android {
    namespace = "com.blankscreen"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.blankscreen"
        minSdk = 26
        targetSdk = 35
        versionCode = releaseVersionCode
        versionName = releaseVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseKeystoreFile
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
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
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
}

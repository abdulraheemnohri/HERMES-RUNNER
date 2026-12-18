plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val runtimeManifestUrl = providers.gradleProperty("HERMES_RUNTIME_MANIFEST_URL")
    .orElse(providers.environmentVariable("HERMES_RUNTIME_MANIFEST_URL")).getOrElse("")
val runtimeSignatureUrl = providers.gradleProperty("HERMES_RUNTIME_SIGNATURE_URL")
    .orElse(providers.environmentVariable("HERMES_RUNTIME_SIGNATURE_URL")).getOrElse("")
val runtimePublicKeyPem = providers.gradleProperty("HERMES_RUNTIME_PUBLIC_KEY_PEM")
    .orElse(providers.environmentVariable("HERMES_RUNTIME_PUBLIC_KEY_PEM")).getOrElse("")
val debianManifestUrl = providers.gradleProperty("HERMES_DEBIAN_MANIFEST_URL")
    .orElse(providers.environmentVariable("HERMES_DEBIAN_MANIFEST_URL")).getOrElse("")
val debianSignatureUrl = providers.gradleProperty("HERMES_DEBIAN_SIGNATURE_URL")
    .orElse(providers.environmentVariable("HERMES_DEBIAN_SIGNATURE_URL")).getOrElse("")
val debianPublicKeyPem = providers.gradleProperty("HERMES_DEBIAN_PUBLIC_KEY_PEM")
    .orElse(providers.environmentVariable("HERMES_DEBIAN_PUBLIC_KEY_PEM")).getOrElse("")
val escapedDebianPublicKey = debianPublicKeyPem
    .replace("\\", "\\\\")
    .replace("\\\"", "\\\\\"")
    .replace("\\n", "\\\\n")
val escapedPublicKey = runtimePublicKeyPem
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")
    .replace("\n", "\\n")

android {
    namespace = "com.abdulraheem.hermesrunner"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.abdulraheem.hermesrunner"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "RUNTIME_MANIFEST_URL", "\"$runtimeManifestUrl\"")
        buildConfigField("String", "RUNTIME_SIGNATURE_URL", "\"$runtimeSignatureUrl\"")
        buildConfigField("String", "RUNTIME_PUBLIC_KEY_PEM", "\"$escapedPublicKey\"")
        buildConfigField("String", "DEBIAN_MANIFEST_URL", "\"$debianManifestUrl\"")
        buildConfigField("String", "DEBIAN_SIGNATURE_URL", "\"$debianSignatureUrl\"")
        buildConfigField("String", "DEBIAN_PUBLIC_KEY_PEM", "\"$escapedDebianPublicKey\"")
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.02.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("org.apache.commons:commons-compress:1.27.1")
    implementation("org.tukaani:xz:1.10")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

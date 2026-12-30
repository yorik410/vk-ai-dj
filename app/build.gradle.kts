plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val vkidClientId = providers.gradleProperty("VKIDClientID")
    .orElse(providers.environmentVariable("VKID_CLIENT_ID"))
    .orElse("0")
    .get()
val vkidClientSecret = providers.gradleProperty("VKIDClientSecret")
    .orElse(providers.environmentVariable("VKID_CLIENT_SECRET"))
    .orElse("NOT_CONFIGURED")
    .get()

android {
    namespace = "ru.vkai.dj"
    compileSdk = 35
    defaultConfig {
        applicationId = "ru.vkai.dj"
        minSdk = 26
        targetSdk = 35
        versionCode = 4
        versionName = "0.4.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        manifestPlaceholders["VKIDClientID"] = vkidClientId
        manifestPlaceholders["VKIDClientSecret"] = vkidClientSecret
        manifestPlaceholders["VKIDRedirectHost"] = "vk.ru"
        manifestPlaceholders["VKIDRedirectScheme"] = "vk$vkidClientId"
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("com.vk.id:vkid:2.7.3")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
}

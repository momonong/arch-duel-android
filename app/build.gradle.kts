plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "me.momonong.archduel"
    compileSdk = 37
    defaultConfig {
        applicationId = "me.momonong.archduel"
        minSdk = 28
        targetSdk = 37
        versionCode = 15
        versionName = "0.12.0"
        resValue("string", "archduel_update_feed", providers.gradleProperty("archduelUpdateFeed").orElse("").get())
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; resValues = true }
}
dependencies {
    implementation(project(":engine"))
    implementation(project(":updater"))
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.window:window:1.5.0")
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    constraints {
        implementation("androidx.tracing:tracing:1.2.0")
        implementation("androidx.annotation:annotation-experimental:1.5.1")
    }
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    testImplementation("junit:junit:4.13.2")
}

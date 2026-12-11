plugins { id("com.android.library") }
android {
    namespace = "me.momonong.archduel.updater"
    compileSdk = 37
    defaultConfig { minSdk = 28 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
dependencies {
    implementation("androidx.core:core:1.19.1")
    constraints {
        implementation("androidx.collection:collection:1.5.0")
        implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
        implementation("androidx.lifecycle:lifecycle-runtime:2.11.0")
        implementation("androidx.annotation:annotation-experimental:1.5.1")
    }
    testImplementation("junit:junit:4.13.2")
}

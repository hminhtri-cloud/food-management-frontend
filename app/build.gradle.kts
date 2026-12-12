plugins { id("com.android.application") }
if (file("google-services.json").exists() || file("src/debug/google-services.json").exists() || file("src/release/google-services.json").exists()) { apply(plugin = "com.google.gms.google-services") }

fun endpoint(key: String, fallback: String): String {
    val value = providers.gradleProperty(key).orElse(fallback).get().trim().trimEnd('/') + "/"
    require(value.startsWith("https://") || value.startsWith("http://")) { "$key must be an HTTP(S) URL" }
    return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
}
android {
    namespace = "vn.foodmanagement.app"
    compileSdk { version = release(37) }
    defaultConfig {
        applicationId = "vn.foodmanagement.app"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "USER_URL", endpoint("USER_API_URL", "https://api.hminhtri.cloud/"))
        buildConfigField("String", "ADMIN_URL", endpoint("ADMIN_API_URL", "https://admin-api.hminhtri.cloud/"))
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
        isCoreLibraryDesugaringEnabled = true
    }
    buildTypes {
        debug { applicationIdSuffix = ".debug"; versionNameSuffix = "-debug" }
        release { isMinifyEnabled = true; isShrinkResources = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro") }
    }
    testOptions { unitTests.isReturnDefaultValues = true }
    lint { checkReleaseBuilds = true; abortOnError = true }
}
dependencies {
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.activity:activity:1.10.1")
    implementation("androidx.fragment:fragment:1.8.6")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel:2.8.7")
    implementation("androidx.lifecycle:lifecycle-livedata:2.8.7")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation("com.github.bumptech.glide:glide:4.16.0")
    implementation(platform("com.google.firebase:firebase-bom:34.0.0"))
    implementation("com.google.firebase:firebase-messaging")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("androidx.arch.core:core-testing:2.2.0")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:rules:1.6.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
}

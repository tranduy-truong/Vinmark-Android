import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.project.muse_android"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = providers.gradleProperty("vinmarkApplicationId")
            .orElse("com.project.muse_android").get()
        minSdk = 24
        targetSdk = 36
        versionCode = 21
        versionName = "1.0.20"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Load Gemini API Key from local.properties
        val properties = Properties()
        val localPropertiesFile = project.rootProject.file("local.properties")
        if (localPropertiesFile.exists()) {
            val stream = localPropertiesFile.inputStream()
            properties.load(stream)
            stream.close()
        }
        val geminiKey = properties.getProperty("gemini.api.key") ?: ""
        buildConfigField("String", "GEMINI_API_KEY", "\"$geminiKey\"")
        val googleClientId = providers.gradleProperty("vinmarkGoogleClientId")
            .orElse("75797694851-i0ivijr33i2l4j12ommsugeh34cqpik1.apps.googleusercontent.com").get()
        require(googleClientId.isEmpty() || googleClientId.matches(Regex("[A-Za-z0-9-]+[.]apps[.]googleusercontent[.]com")))
        buildConfigField("String", "VINMARK_GOOGLE_CLIENT_ID", "\"$googleClientId\"")
        val catalogUrl = providers.gradleProperty("vinmarkCatalogUrl").get().trimEnd('/')
        buildConfigField("String", "CATALOG_BASE_URL", "\"$catalogUrl/\"")
    }

    val sharedDebugKeystore = file("debug.keystore").takeIf { it.isFile }

    signingConfigs {
        if (sharedDebugKeystore != null) create("debugShared") {
            // Chỉ đường dẫn tới file debug.keystore trong thư mục app
            storeFile = sharedDebugKeystore
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        getByName("debug") {
            signingConfigs.findByName("debugShared")?.let { signingConfig = it }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
}

dependencies {
    implementation("com.google.zxing:core:3.5.3")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    implementation(libs.navigation.runtime)
    implementation(libs.retrofit)
    implementation(libs.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.logging.interceptor)

    implementation(libs.play.services.auth)
    implementation("androidx.credentials:credentials:1.5.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.5.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("com.github.bumptech.glide:glide:4.16.0")
    annotationProcessor("com.github.bumptech.glide:compiler:4.16.0")
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)

    implementation("com.google.android.material:material:1.12.0")

    implementation("androidx.navigation:navigation-fragment:2.9.0")
    implementation("androidx.navigation:navigation-ui:2.9.0")

    // Room
    implementation(libs.room.runtime)
    annotationProcessor(libs.room.compiler)
}

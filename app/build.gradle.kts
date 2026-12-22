import java.util.Properties

val localPropsFile = rootProject.file("local.properties")
val localProps = Properties()
if( localPropsFile.exists() ) {
    localProps.load( localPropsFile.inputStream() )
}
val telegramToken: String = localProps.getProperty("TELEGRAM_BOT_TOKEN", "")
val telegramChat: String = localProps.getProperty("TELEGRAM_CHAT_ID", "")

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
}

android {
    namespace = "ir.lifeplus.gamenethelper"
    compileSdk = 35

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    defaultConfig {
        applicationId = "ir.lifeplus.gamenethelper"
        minSdk = 23
        targetSdk = 35
        versionCode = 3
        versionName = "1.1.0"

        buildConfigField("String", "TELEGRAM_BOT_TOKEN", "\"$telegramToken\"")
        buildConfigField("String", "TELEGRAM_CHAT_ID", "\"$telegramChat\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {

        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }

    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }
}

dependencies {
    implementation("androidx.activity:activity-ktx:1.8.0")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("com.google.android.material:material:1.13.0")
    implementation("androidx.constraintlayout:constraintlayout:2.2.1")
    implementation("androidx.fragment:fragment-ktx:1.8.9")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")

    // OkHttp
    implementation("com.squareup.okhttp3:okhttp:4.11.0")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

    // Lottie for animations
    implementation("com.airbnb.android:lottie:5.2.0")

    //===> Room
    implementation("androidx.room:room-runtime:2.7.1")
    implementation("androidx.room:room-ktx:2.7.1")
    ksp("androidx.room:room-compiler:2.7.1")
    //===> MPChart
    implementation("com.github.PhilJay:MPAndroidChart:v3.1.0")
}

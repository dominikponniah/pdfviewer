plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "de.example.pdfviewer"
    compileSdk = 36
    compileSdkExtension = 19

    defaultConfig {
        applicationId = providers.gradleProperty("appId").get()
        minSdk = 28
        targetSdk = 36
        versionCode = 2
        versionName = "1.1"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.fragment:fragment-ktx:1.8.9")
    implementation("androidx.pdf:pdf-viewer-fragment:1.0.0-beta01")
}

// Datenschutz: Die optionale OCR-Komponente zieht Google Play Services (ML Kit) nach sich
// und wird nicht benötigt. PdfViewerFragment nutzt OCR nur, wenn onInitOcrProvider() einen
// Provider liefert (Standard: null).
configurations.all {
    exclude(group = "androidx.pdf", module = "pdf-ocr-play-services")
}

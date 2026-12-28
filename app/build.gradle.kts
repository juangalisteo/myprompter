plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Versión que ve el usuario. Se sube a mano, junto con CHANGELOG.md.
val versionApp = "2.0.0-beta"

// Número interno: GitHub lo aumenta en cada APK; en un ordenador normal vale 1.
val numero = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

android {
    namespace = "io.github.juangalisteo.myprompter"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.juangalisteo.myprompter"
        minSdk = 26
        targetSdk = 34
        versionCode = numero
        versionName = versionApp
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Firma de pruebas fija: permite actualizar la app sin perder los guiones.
    signingConfigs {
        getByName("debug") {
            storeFile = rootProject.file("firma/pruebas.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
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
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.viewpager2:viewpager2:1.1.0")

    val camerax = "1.4.1"
    implementation("androidx.camera:camera-core:$camerax")
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.camera:camera-video:$camerax")
    implementation("androidx.camera:camera-view:$camerax")

    // Pruebas unitarias de la lógica, sin móvil.
    testImplementation("junit:junit:4.13.2")

    // Pruebas automáticas en un móvil virtual.
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:rules:1.6.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
}

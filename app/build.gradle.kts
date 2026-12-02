import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kover)
    alias(libs.plugins.google.services)
}

val propiedadesLocales = Properties().apply {
    val archivo = rootProject.file("local.properties")
    if (archivo.exists()) archivo.inputStream().use { load(it) }
}
val urlApi: String = propiedadesLocales.getProperty("api.url") ?: "http://10.0.2.2:8080/"
val urlApiNube: String = propiedadesLocales.getProperty("api.url.release") ?: urlApi
val claveApi: String = propiedadesLocales.getProperty("api.key")?.trim() ?: ""
val archivoFirma: String? = propiedadesLocales.getProperty("release.storeFile")

android {
    namespace = "com.acuimuestra.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.acuimuestra.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 2
        versionName = "2.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "API_URL", "\"$urlApi\"")
        buildConfigField("String", "API_KEY", "\"\"")
    }

    signingConfigs {
        create("release") {
            if (archivoFirma != null) {
                storeFile = file(archivoFirma)
                storePassword = propiedadesLocales.getProperty("release.storePassword")
                keyAlias = propiedadesLocales.getProperty("release.keyAlias")
                keyPassword = propiedadesLocales.getProperty("release.keyPassword")
            }
        }
    }

    buildTypes {
        release {
            if (archivoFirma != null) signingConfig = signingConfigs.getByName("release")
            buildConfigField("String", "API_URL", "\"$urlApiNube\"")
            buildConfigField("String", "API_KEY", "\"$claveApi\"")
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_11) }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp.logging)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.coil.compose)
    implementation(libs.telephoto.coil)
    implementation(libs.androidx.datastore.preferences)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.onnxruntime.android)

    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

kover {
    reports {
        filters {
            includes {
                packages("com.acuimuestra.app.viewmodel", "com.acuimuestra.app.data.repository")
            }
            excludes {
                classes("com.acuimuestra.app.viewmodel.ViewModelExtKt", "*\$Companion*")
            }
        }
        verify {
            rule {
                minBound(90)
            }
        }
    }
}
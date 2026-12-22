plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "id.my.f1zz.ruangkatha.core.ui"
    compileSdk {
        version = release(37)
    }
    defaultConfig {
        minSdk = 33

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(project(":core:domain"))
    api(platform(libs.androidx.compose.bom))
    api(libs.androidx.compose.material3)
    api(libs.androidx.compose.ui)
    api(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)

    // The only module that is allowed to know PrismalAGSL exists: everything else consumes
    // the glassmorphism wrappers below. Consequently its androidTest source set is the one
    // place that may assert on Prismal's runtime tier — `implementation` keeps Prismal off
    // every other module's compile classpath.
    implementation(libs.prismal.agsl)

    // The glass wrappers only exist to be rendered on a device, so this is where the Phase 0
    // evidence lives: Prismal runs on the Liquid tier, and the components actually draw.
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

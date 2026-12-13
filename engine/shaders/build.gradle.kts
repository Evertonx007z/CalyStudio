plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.caly.studio.engine.shaders"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        minSdk = 29
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

dependencies {
    api(project(":core:model"))
    api(libs.androidx.media3.common)
    api(libs.androidx.media3.effect)
}

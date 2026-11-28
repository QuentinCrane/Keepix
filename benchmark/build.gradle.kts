plugins {
    id("com.android.test")
    id("androidx.baselineprofile")
}

android {
    namespace = "com.futureape.kanleme.benchmark"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        minSdk = 30
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    targetProjectPath = ":app"

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.benchmark:benchmark-macro-junit4:1.5.0")
    implementation("androidx.test.ext:junit:1.3.0")
}

val baselineProfileUseConnectedDevices = providers.gradleProperty("kanleme.baselineProfile.useConnectedDevices")
    .map { it.toBoolean() }
    .getOrElse(false)

baselineProfile {
    useConnectedDevices = baselineProfileUseConnectedDevices
}

plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.hello"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.hello"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

// 由 Gradle 缓存 Android 测试运行库，避免 Robolectric 在测试进程中联网。
val robolectricSdk = configurations.create("robolectricSdk") {
    isTransitive = false
}
val sdkDir = layout.buildDirectory.dir("robolectric")
val prepareRobolectricSdk = tasks.register<Sync>("prepareRobolectricSdk") {
    from(robolectricSdk)
    into(sdkDir)
}
tasks.withType<Test>().configureEach {
    dependsOn(prepareRobolectricSdk)
    systemProperty("robolectric.dependency.dir", sdkDir.get().asFile.absolutePath)
}

dependencies {
    implementation("com.garmin:fit:21.223.0")
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    implementation(libs.room.runtime)
    annotationProcessor(libs.room.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric.runner)
    robolectricSdk(libs.robolectric.android)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}

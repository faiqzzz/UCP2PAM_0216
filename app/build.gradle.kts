plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.example.ternakku"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.ternakku"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            buildConfigField("String", "BASE_URL", "\"http://127.0.0.1:3000/api/v1/\"")
        }
        release {
            // Placeholder: URL production belum dikonfigurasi
            buildConfigField("String", "BASE_URL", "\"https://UNCONFIGURED_PRODUCTION_BASE_URL/api/v1/\"")
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.androidx.datastore.preferences)

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

abstract class AdbReverseDebugTask : DefaultTask() {
    @get:Internal
    abstract val adbExecutable: RegularFileProperty

    @get:Input
    abstract val port: Property<Int>

    @TaskAction
    fun configureReverse() {
        val adbFile = adbExecutable.orNull?.asFile
        if (adbFile == null || !adbFile.exists()) {
            logger.warn("[adbReverseDebug] adb executable not found; skipping adb reverse.")
            return
        }

        val devicesProcess = ProcessBuilder(adbFile.absolutePath, "devices")
            .redirectErrorStream(true)
            .start()
        val devicesOutput = devicesProcess.inputStream.bufferedReader().use { it.readText() }
        val devicesExit = devicesProcess.waitFor()
        if (devicesExit != 0) {
            logger.warn("[adbReverseDebug] Failed to query adb devices (exit=$devicesExit); skipping.")
            return
        }

        val onlineSerials = devicesOutput
            .lineSequence()
            .drop(1)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { line ->
                val parts = line.split(Regex("\\s+"))
                if (parts.size >= 2 && parts[1] == "device") parts[0] else null
            }
            .toList()

        if (onlineSerials.isEmpty()) {
            logger.lifecycle("[adbReverseDebug] No online Android device/emulator detected; skipping adb reverse.")
            return
        }

        val reverseSpec = "tcp:${port.get()}"
        for (serial in onlineSerials) {
            val reverseProcess = ProcessBuilder(
                adbFile.absolutePath,
                "-s",
                serial,
                "reverse",
                reverseSpec,
                reverseSpec
            )
                .redirectErrorStream(true)
                .start()
            val reverseOutput = reverseProcess.inputStream.bufferedReader().use { it.readText().trim() }
            val reverseExit = reverseProcess.waitFor()
            if (reverseExit == 0) {
                logger.lifecycle("[adbReverseDebug] Applied 'adb -s $serial reverse $reverseSpec $reverseSpec'")
            } else {
                logger.warn("[adbReverseDebug] Failed for $serial (exit=$reverseExit): $reverseOutput")
            }
        }
    }
}

val adbReverseDebug = tasks.register<AdbReverseDebugTask>("adbReverseDebug") {
    group = "TernakKU"
    description = "Applies 'adb reverse tcp:3000 tcp:3000' on connected devices/emulators for debug builds."
    adbExecutable.set(androidComponents.sdkComponents.adb)
    port.set(3000)
    outputs.upToDateWhen { false }
}

tasks.configureEach {
    if (name == "assembleDebug" || name == "installDebug") {
        dependsOn(adbReverseDebug)
    }
}

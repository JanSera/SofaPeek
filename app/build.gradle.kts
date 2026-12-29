import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

fun devProp(key: String): String =
    localProps.getProperty(key, "").replace("\\", "\\\\").replace("\"", "\\\"")

android {
    namespace = "app.sofapeek"
    compileSdk = 37

    defaultConfig {
        applicationId = "app.sofapeek"
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("play") { dimension = "distribution" }
        create("foss") { dimension = "distribution" }
    }

    buildTypes {
        debug {
            buildConfigField("String", "DEV_CAMERA_URL_SUB", "\"${devProp("dev.camera.url.sub")}\"")
            buildConfigField("String", "DEV_CAMERA_URL_MAIN", "\"${devProp("dev.camera.url.main")}\"")
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            buildConfigField("String", "DEV_CAMERA_URL_SUB", "\"\"")
            buildConfigField("String", "DEV_CAMERA_URL_MAIN", "\"\"")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    lint {
        // A higher targetSdk changes how the system treats the app and needs its own test round.
        disable += "OldTargetApi"
        // The TV banner needs one density only.
        disable += "IconMissingDensityFolder"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    androidResources {
        // Writes the LocaleConfig (en-US from res/resources.properties, cs from values-cs) and the manifest entry.
        generateLocaleConfig = true
    }
    // Only the play flavor ships a bundle. No language splits: values-cs always ships, so the in-app
    // language switch works without Play downloading the Czech split.
    bundle {
        language {
            enableSplit = false
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.tv.material)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.rtsp)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.datastore)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
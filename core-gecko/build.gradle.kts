plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "org.rufox.next.core.gecko"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        minSdk = 29
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":core-model"))
    val customGeckoProps = rootProject.file("local-gecko-maven/rufox-gecko.properties")
    val customGeckoCoord = if (customGeckoProps.isFile) {
        customGeckoProps.readLines()
            .firstOrNull { it.startsWith("coordinate=") }
            ?.substringAfter("=")
            ?.trim()
            .orEmpty()
    } else {
        ""
    }
    if (customGeckoCoord.isNotEmpty()) {
        api(customGeckoCoord)
    } else {
        api(libs.mozilla.geckoview)
    }
    implementation(libs.kotlinx.coroutines.android)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
}

#!/bin/bash
# Düz yüklənmiş faylları Android layihə qovluqlarına yerləşdirir.
set -e
P=app/src/main/java/app/focuswallet
mkdir -p $P app/src/main/res/xml app/src/main/res/values app/src/main/res/layout app/src/main/res/drawable
mv *.kt $P/
mv AndroidManifest.xml app/src/main/
mv accessibility_config* app/src/main/res/xml/
mv strings.xml app/src/main/res/values/
mv widget_info.xml app/src/main/res/xml/
mv widget_layout.xml app/src/main/res/layout/
mv widget_bg.xml app/src/main/res/drawable/

cat > build.gradle.kts <<'EOT'
plugins {
    id("com.android.application") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
}
EOT

cat > app/build.gradle.kts <<'EOT'
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "app.focuswallet"
    compileSdk = 34
    defaultConfig {
        applicationId = "app.focuswallet"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "0.1"
    }
    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.core:core-ktx:1.13.1")
}
EOT

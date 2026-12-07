plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.apollo)
}

android {
    namespace = "com.example.pikaroo"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }
    testBuildType = "qa"

    defaultConfig {
        applicationId = "com.example.pikaroo"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        // PIC-137 validates the shared customer identity against the deployed API from Android.
        buildConfigField("boolean", "USE_MOCK_API", "false")
        buildConfigField("String", "API_URL", "\"https://pickaroo-api.onrender.com/\"")

        testInstrumentationRunner = "com.example.pikaroo.PikarooTestRunner"
    }

    buildTypes {
        // Manual debug uses the shared identity and live catalog, with other APIs mocked.
        debug {
            buildConfigField("boolean", "USE_MOCK_API", "true")
            buildConfigField("boolean", "USE_REMOTE_AUTH", "true")
        }

        // Instrumentation tests use isolated local fixtures, never production accounts.
        create("qa") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".qa"
            buildConfigField("boolean", "USE_MOCK_API", "true")
            buildConfigField("boolean", "USE_REMOTE_AUTH", "false")
            matchingFallbacks += listOf("debug")
        }

        // Only explicitly installed release builds use the deployed API.
        release {
            buildConfigField("boolean", "USE_MOCK_API", "false")
            buildConfigField("boolean", "USE_REMOTE_AUTH", "true")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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

    // Only the languages the app is translated into (matches res/xml/locales_config.xml).
    androidResources {
        localeFilters += listOf("en", "es")
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    sourceSets {
        getByName("debug") {
            assets.directories.add(file("../docs/mock").path)
        }
        getByName("qa") {
            assets.directories.add(file("../docs/mock").path)
        }
    }
}

dependencies {
    implementation("androidx.biometric:biometric:1.4.0")
    implementation(libs.apollo.runtime)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.material.icons.extended)
    
    // Retrofit & Gson
    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    
    // QR del pedido y lector integrado (sin servicios externos).
    implementation(libs.zxing.core)
    implementation(libs.zxing.embedded)

    // Coil
    implementation(libs.coil.compose)

    // OpenStreetMap
    implementation(libs.osmdroid.android)

    // GPS del repartidor
    implementation(libs.play.services.location)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    add("qaImplementation", libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.work.testing)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.compose.ui.test.manifest)

    implementation(libs.androidx.lifecycle.viewmodel.compose)
}

apollo {
    service("pickaroo") {
        packageName.set("com.example.pikaroo.graphql.generated")
        schemaFile.set(file("src/main/graphql/schema.graphqls"))
    }
}

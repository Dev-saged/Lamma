plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.devsaged.lamma"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.devsaged.lamma"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }
        resourceConfigurations += setOf("ar", "en")
    }

    signingConfigs {
        create("release") {
            // Populated from CI environment / local gradle properties, never committed.
            val ksFile = (providers.gradleProperty("LAMMA_KEYSTORE_FILE").orNull
                ?: System.getenv("LAMMA_KEYSTORE_FILE"))?.takeIf { it.isNotBlank() }
            if (ksFile != null) {
                storeFile = file(ksFile)
                storePassword = providers.gradleProperty("LAMMA_KEYSTORE_PASSWORD").orNull
                    ?: System.getenv("LAMMA_KEYSTORE_PASSWORD")
                keyAlias = providers.gradleProperty("LAMMA_KEY_ALIAS").orNull
                    ?: System.getenv("LAMMA_KEY_ALIAS")
                keyPassword = providers.gradleProperty("LAMMA_KEY_PASSWORD").orNull
                    ?: System.getenv("LAMMA_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // CI builds minified; low-memory local builds can skip with -PlammaMinify=false
            isMinifyEnabled = providers.gradleProperty("lammaMinify").orNull != "false"
            isShrinkResources = providers.gradleProperty("lammaMinify").orNull != "false"
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (signingConfigs.findByName("release")?.storeFile != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            // Debug exists only for local development; it is never a deliverable.
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    if (providers.gradleProperty("lammaRuntimeTests").orNull == "true") {
        sourceSets.getByName("test").java.srcDir("src/runtimeTest/java")
        testOptions.unitTests.isIncludeAndroidResources = true
        testOptions.unitTests.all {
            it.maxHeapSize = "512m"
            providers.gradleProperty("lammaProofDir").orNull?.let { dir -> it.systemProperty("lamma.proof", dir) }
            providers.gradleProperty("lammaPrivatePack").orNull?.let { pack -> it.systemProperty("lamma.privatePack", pack) }
            it.jvmArgs("-XX:ActiveProcessorCount=2")
            it.systemProperty("robolectric.dependency.repo.url", "https://repo.maven.apache.org/maven2")
        }
    }
    packaging {
        resources { excludes += setOf("META-INF/DEPENDENCIES", "META-INF/LICENSE*", "META-INF/license*", "META-INF/NOTICE*", "META-INF/notice*") }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    if (providers.gradleProperty("lammaRuntimeTests").orNull == "true") {
        testImplementation("org.robolectric:robolectric:4.14.1")
    }
}

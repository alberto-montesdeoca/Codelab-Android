plugins {
  id("jacoco")
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.ksp)
  alias(libs.plugins.hilt)
  alias(libs.plugins.room3)
}

android {
  namespace = "com.example.cookbook"
  compileSdk = 37
  defaultConfig {
    applicationId = "com.example.cookbook"
    minSdk = 24
    targetSdk = 37
    versionCode = 1
    versionName = "1.0"
    testInstrumentationRunner = "com.example.cookbook.HiltTestRunner"
    buildConfigField("String", "API_BASE_URL", "\"https://dummyjson.com/\"")
  }

  buildTypes {
    debug {
      enableUnitTestCoverage = true
    }
    release {
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures {
    compose = true
    aidl = false
    buildConfig = true
    shaders = false
  }

  testOptions {
    // Compose Preview rendering needs compiled Android resources in unit tests.
    unitTests.isIncludeAndroidResources = true
    screenshotTests.create("screenshotTest") {
      engineVersion = libs.versions.composeScreenshot.get()
      targetVariants.add("debug")

      dependencies {
        implementation(libs.androidx.compose.ui.tooling)
        implementation(libs.compose.screenshot.validation.api)
      }
    }
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

kotlin {
  jvmToolchain(17)
}

// The in-memory fakes live in src/sharedTest and compile into both test source sets, so unit tests
// and androidTest reuse one copy. Keep that folder to fakes with no JUnit or coroutines-test code.
android.sourceSets.named("test") { kotlin.directories += "src/sharedTest/kotlin" }

android.sourceSets.named("androidTest") { kotlin.directories += "src/sharedTest/kotlin" }

room3 {
  schemaDirectory("$projectDir/schemas")
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.lifecycle.viewmodel.savedstate)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.core)
  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)
  // Instrumented tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Local tests: JUnit, coroutines, Android runner
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)

  // Instrumented tests: JUnit rules and runners
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)

  // Navigation
  implementation(libs.androidx.navigation3.ui)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.androidx.lifecycle.viewmodel.navigation3)
  implementation(libs.androidx.compose.material3.adaptive.navigation3)

  // Hilt
  implementation(libs.hilt.android)
  ksp(libs.hilt.compiler)
  androidTestImplementation(libs.hilt.android.testing)
  kspAndroidTest(libs.hilt.compiler)
  implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

  // Room 3
  implementation(libs.androidx.room3.runtime)
  ksp(libs.androidx.room3.compiler)
  implementation(libs.androidx.sqlite.bundled)
  androidTestImplementation(libs.androidx.room3.testing)

  // DataStore
  implementation(libs.androidx.datastore.preferences)

  // Network
  implementation(libs.retrofit)
  implementation(libs.retrofit.converter.kotlinx.serialization)
  implementation(libs.okhttp)
  implementation(libs.okhttp.logging.interceptor)
  implementation(libs.kotlinx.serialization.json)
}

// The Compose screenshot engine needs unit tests enabled for every variant it checks, including
// release, where AGP disables them by default.
androidComponents {
  beforeVariants { variant ->
    (variant as com.android.build.api.variant.HasUnitTestBuilder).enableUnitTest = true
  }
}

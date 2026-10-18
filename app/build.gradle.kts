import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.roborazzi)
  alias(libs.plugins.google.services)
}

android {
  namespace = "app.dapter.finance"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "app.dapter.finance"
    minSdk = 24
    targetSdk = 36
    versionCode = 2
    versionName = "1.1.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      signingConfig = if (file(keystorePath).exists()) {
        signingConfigs.getByName("release")
      } else {
        signingConfigs.getByName("debugConfig")
      }
    }
    debug { signingConfig = signingConfigs.getByName("debugConfig") }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { 
    unitTests { 
      isIncludeAndroidResources = true
      isReturnDefaultValues = true 
    } 
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

val syncKotlinClasses = tasks.register<Copy>("syncKotlinClasses") {
  dependsOn("compileDebugKotlin")
  from(layout.buildDirectory.dir("intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes"))
  into(layout.buildDirectory.dir("tmp/kotlin-classes/debug"))
}
tasks.matching { it.name == "compileDebugUnitTestKotlin" }.configureEach {
  dependsOn(syncKotlinClasses)
}

val syncUnitTestKotlinClasses = tasks.register<Copy>("syncUnitTestKotlinClasses") {
  dependsOn("compileDebugUnitTestKotlin")
  from(layout.buildDirectory.dir("intermediates/built_in_kotlinc/debugUnitTest/compileDebugUnitTestKotlin/classes"))
  into(layout.buildDirectory.dir("tmp/kotlin-classes/debugUnitTest"))
}

tasks.withType<Test>().configureEach {
  doNotTrackState("Google Drive file sync lock")
  jvmArgs("-Dfile.encoding=UTF-8", "-Dsun.jnu.encoding=UTF-8")
  dependsOn(syncUnitTestKotlinClasses)
  val unitTestDir = layout.buildDirectory.dir("intermediates/built_in_kotlinc/debugUnitTest/compileDebugUnitTestKotlin/classes")
  val mainClassesDir = layout.buildDirectory.dir("intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes")
  testClassesDirs = testClassesDirs + files(unitTestDir)
  classpath = classpath + files(unitTestDir, mainClassesDir)
  val localTmpDir = file("${System.getProperty("java.io.tmpdir")}/dapter-test-results/${name}")
  doFirst {
    File(localTmpDir, "binary").mkdirs()
    File(localTmpDir, "xml").mkdirs()
    File(localTmpDir, "html").mkdirs()
  }
  binaryResultsDirectory.set(File(localTmpDir, "binary"))
  reports.junitXml.outputLocation.set(File(localTmpDir, "xml"))
  reports.html.outputLocation.set(File(localTmpDir, "html"))
}

tasks.register<JavaExec>("runBankTest") {
  dependsOn("compileDebugUnitTestKotlin", "bundleDebugClassesToRuntimeJar")
  val unitTestJars = configurations.getByName("debugUnitTestRuntimeClasspath").incoming.artifactView {
    attributes { attribute(Attribute.of("artifactType", String::class.java), "jar") }
  }.files
  val debugJars = configurations.getByName("debugRuntimeClasspath").incoming.artifactView {
    attributes { attribute(Attribute.of("artifactType", String::class.java), "jar") }
  }.files
  classpath = files(
    layout.buildDirectory.dir("intermediates/built_in_kotlinc/debugUnitTest/compileDebugUnitTestKotlin/classes"),
    layout.buildDirectory.file("intermediates/runtime_app_classes_jar/debug/bundleDebugClassesToRuntimeJar/classes.jar"),
    unitTestJars,
    debugJars
  )
  mainClass.set("org.junit.runner.JUnitCore")
  args("app.dapter.finance.BankParserAndNotificationTest")
}

tasks.register<JavaExec>("runCategoryTest") {
  dependsOn("compileDebugUnitTestKotlin", "bundleDebugClassesToRuntimeJar")
  val unitTestJars = configurations.getByName("debugUnitTestRuntimeClasspath").incoming.artifactView {
    attributes { attribute(Attribute.of("artifactType", String::class.java), "jar") }
  }.files
  val debugJars = configurations.getByName("debugRuntimeClasspath").incoming.artifactView {
    attributes { attribute(Attribute.of("artifactType", String::class.java), "jar") }
  }.files
  classpath = files(
    layout.buildDirectory.dir("intermediates/built_in_kotlinc/debugUnitTest/compileDebugUnitTestKotlin/classes"),
    layout.buildDirectory.file("intermediates/runtime_app_classes_jar/debug/bundleDebugClassesToRuntimeJar/classes.jar"),
    unitTestJars,
    debugJars
  )
  mainClass.set("org.junit.runner.JUnitCore")
  args("app.dapter.finance.CategoryClassifierTest")
}

tasks.register<JavaExec>("runSecurityTest") {
  dependsOn("compileDebugUnitTestKotlin", "bundleDebugClassesToRuntimeJar")
  val unitTestJars = configurations.getByName("debugUnitTestRuntimeClasspath").incoming.artifactView {
    attributes { attribute(Attribute.of("artifactType", String::class.java), "jar") }
  }.files
  val debugJars = configurations.getByName("debugRuntimeClasspath").incoming.artifactView {
    attributes { attribute(Attribute.of("artifactType", String::class.java), "jar") }
  }.files
  classpath = files(
    layout.buildDirectory.dir("intermediates/built_in_kotlinc/debugUnitTest/compileDebugUnitTestKotlin/classes"),
    layout.buildDirectory.file("intermediates/runtime_app_classes_jar/debug/bundleDebugClassesToRuntimeJar/classes.jar"),
    unitTestJars,
    debugJars
  )
  mainClass.set("org.junit.runner.JUnitCore")
  args("app.dapter.finance.SecurityAndBackupTest")
}

tasks.register<JavaExec>("runCoreFeaturesTest") {
  dependsOn("compileDebugUnitTestKotlin", "bundleDebugClassesToRuntimeJar")
  val unitTestJars = configurations.getByName("debugUnitTestRuntimeClasspath").incoming.artifactView {
    attributes { attribute(Attribute.of("artifactType", String::class.java), "jar") }
  }.files
  val debugJars = configurations.getByName("debugRuntimeClasspath").incoming.artifactView {
    attributes { attribute(Attribute.of("artifactType", String::class.java), "jar") }
  }.files
  classpath = files(
    layout.buildDirectory.dir("intermediates/built_in_kotlinc/debugUnitTest/compileDebugUnitTestKotlin/classes"),
    layout.buildDirectory.file("intermediates/runtime_app_classes_jar/debug/bundleDebugClassesToRuntimeJar/classes.jar"),
    unitTestJars,
    debugJars
  )
  mainClass.set("org.junit.runner.JUnitCore")
  args(
    "app.dapter.finance.SecurityAndBackupTest",
    "app.dapter.finance.BankParserAndNotificationTest",
    "app.dapter.finance.CashflowForecasterTest",
    "app.dapter.finance.TransactionGroupingTest"
  )
}




googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  implementation(libs.koin.android)
  implementation(libs.koin.androidx.compose)
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.biometric)
  implementation(libs.androidx.work.runtime.ktx)
  implementation(libs.androidx.documentfile)
  implementation(libs.androidx.glance.appwidget)
  implementation(libs.androidx.glance.material3)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui.text.google.fonts)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.appcompat)
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  implementation(libs.converter.moshi)
  implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  implementation(libs.firebase.appcheck.recaptcha)
  implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.logging.interceptor)
  implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  implementation("com.tom-roush:pdfbox-android:2.0.27.0")
  // implementation(libs.play.services.location)
  implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation("org.json:json:20240303")
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  testImplementation(libs.roborazzi)
  testImplementation(libs.roborazzi.compose)
  testImplementation(libs.roborazzi.junit.rule)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  "ksp"(libs.moshi.kotlin.codegen)
}

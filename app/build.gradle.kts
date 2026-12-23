plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.roborazzi)
}

android {
  namespace = "app.dapter.finance"
  compileSdk { version = release(37) }

  defaultConfig {
    applicationId = "app.dapter.finance"
    minSdk = 24
    targetSdk = 36
    versionCode = 4
    versionName = "2.0.0"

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
      isCrunchPngs = true
      isMinifyEnabled = true
      isShrinkResources = true
      ndk {
        // Real Android devices run ARM; strip x86/x86_64 emulator native libs (~48 MB) from release builds
        abiFilters += listOf("arm64-v8a", "armeabi-v7a")
      }
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      val hasReleaseCreds = file(keystorePath).exists() &&
        !System.getenv("STORE_PASSWORD").isNullOrBlank() &&
        !System.getenv("KEY_PASSWORD").isNullOrBlank()
      // Never silently sign release builds with the public debug.keystore
      if (hasReleaseCreds) {
        signingConfig = signingConfigs.getByName("release")
      }
    }
    debug { signingConfig = signingConfigs.getByName("debugConfig") }
  }
  bundle {
    abi { enableSplit = true }
    density { enableSplit = true }
    language { enableSplit = true }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  androidResources {
    localeFilters += listOf("kk", "ru", "en")
    noCompress += listOf("litertlm", "bin")
  }
  packaging {
    resources {
      excludes += listOf(
        // BouncyCastle post-quantum crypto lookup tables (~8 MB uncompressed, unused by PDF statement reader)
        "org/bouncycastle/pqc/**",
        // Unused CJK PDFBox CMap tables (Kazakhstan statements use Latin/Cyrillic)
        "com/tom_roush/fontbox/resources/cmap/UniCNS*",
        "com/tom_roush/fontbox/resources/cmap/UniGB*",
        "com/tom_roush/fontbox/resources/cmap/UniJIS*",
        "com/tom_roush/fontbox/resources/cmap/UniKS*",
        "com/tom_roush/fontbox/resources/cmap/CNS*",
        "com/tom_roush/fontbox/resources/cmap/GB*",
        "com/tom_roush/fontbox/resources/cmap/ETen*",
        "com/tom_roush/fontbox/resources/cmap/KSC*",
        "com/tom_roush/fontbox/resources/cmap/B5*",
        "com/tom_roush/fontbox/resources/cmap/90ms*",
        "com/tom_roush/fontbox/resources/cmap/90pv*",
        "com/tom_roush/fontbox/resources/cmap/Adobe-CNS*",
        "com/tom_roush/fontbox/resources/cmap/Adobe-GB*",
        "com/tom_roush/fontbox/resources/cmap/Adobe-Japan*",
        "com/tom_roush/fontbox/resources/cmap/Adobe-Korea*",
        // Build & debug metadata
        "DebugProbesKt.bin",
        "META-INF/DEPENDENCIES",
        "META-INF/LICENSE*",
        "META-INF/NOTICE*",
        "META-INF/*.kotlin_module",
        "META-INF/AL2.0",
        "META-INF/LGPL2.1"
      )
    }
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

ksp {
  arg("room.schemaLocation", "$projectDir/schemas")
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
  compilerOptions {
    freeCompilerArgs.add("-Xskip-metadata-version-check")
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
  maxHeapSize = "2048m"
  jvmArgs(
    "-Dfile.encoding=UTF-8",
    "-Dsun.jnu.encoding=UTF-8",
    "-XX:MaxMetaspaceSize=1024m",
    "-XX:+UseG1GC"
  )
  setForkEvery(50L)
  maxParallelForks = 1

  dependsOn(syncUnitTestKotlinClasses)
  val unitTestDir = layout.buildDirectory.dir("intermediates/built_in_kotlinc/debugUnitTest/compileDebugUnitTestKotlin/classes")
  val mainClassesDir = layout.buildDirectory.dir("intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes")
  testClassesDirs = testClassesDirs + files(unitTestDir)
  classpath = classpath + files(unitTestDir, mainClassesDir)
  val localTmpDir = file("${System.getProperty("java.io.tmpdir")}/dapter-test-results/${name}")
  doFirst {
    localTmpDir.deleteRecursively()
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





dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.koin.android)
  implementation(libs.koin.androidx.compose)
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
  implementation(libs.androidx.graphics.shapes)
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
  implementation(libs.zxing.core)
  implementation(libs.mlkit.text.recognition)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.litertlm.android)
  implementation("com.tom-roush:pdfbox-android:2.0.27.0")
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
}

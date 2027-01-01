// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.kotlin.compose) apply false
  alias(libs.plugins.google.devtools.ksp) apply false
  alias(libs.plugins.secrets) apply false
  alias(libs.plugins.google.services) apply false
}

val sharedConstants = gradle.extensions.extraProperties["sharedModulesConstants"] as java.io.File
apply(from = sharedConstants)
extra["javaVersion"] = JavaVersion.VERSION_17

val okhttpVersion = extra["okhttpVersion"] as String
val kotlinVersion = extra["kotlinVersion"] as String
val kotlinxVersion = extra["kotlinxVersion"] as String
val cronetApiVersion = extra["cronetApiVersion"] as String

allprojects {
  configurations.all {
    resolutionStrategy.force(
      "com.squareup.okhttp3:okhttp:$okhttpVersion",
      "org.jetbrains.kotlin:kotlin-stdlib-jdk8:$kotlinVersion",
      "org.jetbrains.kotlin:kotlin-stdlib-jdk7:$kotlinVersion",
      "org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion",
      "org.jetbrains.kotlinx:kotlinx-coroutines-android:$kotlinxVersion",
      "org.chromium.net:cronet-api:$cronetApiVersion",
    )
  }
}

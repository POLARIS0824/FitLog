import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.isFile) {
        file.inputStream().use(::load)
    }
}

fun signingProp(envKey: String, propKey: String): String? =
    System.getenv(envKey)?.takeIf { it.isNotBlank() }
        ?: keystoreProps.getProperty(propKey)?.takeIf { it.isNotBlank() }

val releaseStoreFilePath = signingProp("FITLOG_RELEASE_STORE_FILE", "storeFile")
val releaseStorePassword = signingProp("FITLOG_RELEASE_STORE_PASSWORD", "storePassword")
val releaseKeyAlias = signingProp("FITLOG_RELEASE_KEY_ALIAS", "keyAlias")
val releaseKeyPassword = signingProp("FITLOG_RELEASE_KEY_PASSWORD", "keyPassword")
val releaseStoreFile = releaseStoreFilePath?.let { path ->
    val direct = file(path)
    if (direct.isAbsolute) direct else rootProject.file(path)
}
val hasReleaseSigning = releaseStoreFile != null &&
    releaseStoreFile.isFile &&
    releaseStorePassword != null &&
    releaseKeyAlias != null &&
    releaseKeyPassword != null
val requireReleaseSigning = providers.gradleProperty("requireReleaseSigning")
    .map { it.equals("true", ignoreCase = true) }
    .getOrElse(false)

if (requireReleaseSigning && !hasReleaseSigning) {
    throw GradleException(
        "Release signing is required (-PrequireReleaseSigning=true) but FITLOG_RELEASE_* credentials or keystore file are missing.",
    )
}

android {
    namespace = "com.example.fitlog"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "io.github.polaris0824.fitlog"
        minSdk = 28
        targetSdk = 37
        versionCode = 1
        versionName = "2.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    androidResources {
        localeFilters += listOf("en", "zh", "zh-rCN")
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            optimization {
                enable = true
            }
            proguardFiles("proguard-rules.pro")
            ndk {
                abiFilters += "arm64-v8a"
                debugSymbolLevel = "SYMBOL_TABLE"
            }
        }
        create("devRelease") {
            initWith(getByName("release"))
            matchingFallbacks += listOf("release")
            signingConfig = signingConfigs.getByName("debug")
            optimization {
                enable = false
            }
            ndk {
                abiFilters.clear()
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
        dex {
            useLegacyPackaging = false
        }
        resources {
            excludes += setOf(
                "DebugProbesKt.bin",
                "META-INF/*.version",
                "META-INF/androidx/**/LICENSE.txt",
            )
        }
    }
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.navigationevent.compose)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.androidx.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

tasks.matching {
    it.name.contains("DevRelease") && it.name.contains("LintVital", ignoreCase = true)
}.configureEach {
    enabled = false
}

val verifyFeatureBoundaries = tasks.register("verifyFeatureBoundaries") {
    group = "verification"
    description = "Fails when core/feature dependency boundaries are violated."
    val sourceDir = file("src/main/java/com/example/fitlog")
    inputs.dir(sourceDir)
    doLast {
        val featureImport = Regex("""^import com\.example\.fitlog\.feature\.(\w+)\.(\w+)""")
        val legacyImport = Regex("""^import com\.example\.fitlog\.(data|domain)\.""")
        val indexImport = Regex("""^import com\.example\.fitlog\.core\.index\.""")
        val androidImport = Regex("""^import (android|androidx)\.""")
        val offenders = mutableListOf<String>()
        sourceDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val relative = file.relativeTo(sourceDir).invariantSeparatorsPath
                val owner = when {
                    relative.startsWith("core/") -> "core"
                    relative.startsWith("feature/") -> relative.split('/')[1]
                    else -> return@forEach
                }
                val forbidIndex = relative.startsWith("core/model/") || relative.startsWith("core/vault/") || relative.startsWith("core/parser/") || relative.startsWith("core/markdown/")
                val forbidAndroid = relative.startsWith("core/model/") || relative.startsWith("core/parser/") || relative.startsWith("core/markdown/")
                file.readLines().forEachIndexed { index, line ->
                    val trimmed = line.trim()
                    if (legacyImport.containsMatchIn(trimmed)) {
                        offenders += "$relative:${index + 1}  $trimmed"
                    }
                    if (forbidIndex && indexImport.containsMatchIn(trimmed)) {
                        offenders += "$relative:${index + 1}  $trimmed"
                    }
                    if (forbidAndroid && androidImport.containsMatchIn(trimmed)) {
                        offenders += "$relative:${index + 1}  $trimmed"
                    }
                    val match = featureImport.find(trimmed) ?: return@forEachIndexed
                    val (feature, layer) = match.destructured
                    val allowed = owner != "core" && (feature == owner || layer == "api")
                    if (!allowed) offenders += "$relative:${index + 1}  $trimmed"
                }
            }
        if (offenders.isNotEmpty()) {
            throw GradleException("Feature boundary violations:\n" + offenders.joinToString("\n"))
        }
    }
}

tasks.matching { it.name == "check" }.configureEach { dependsOn(verifyFeatureBoundaries) }

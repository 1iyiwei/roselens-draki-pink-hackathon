import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

// AI settings come from local.properties (never committed), falling back to the
// environment. Any OpenAI-compatible endpoint works, e.g. OpenAI or NYTE TrustedRouter.
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun aiSetting(key: String, env: String, default: String) =
    localProps.getProperty(key) ?: System.getenv(env) ?: default
fun quoted(s: String) = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

// Upload key for Google Play, described by keystore.properties (never committed; see
// docs/publishing.md). Without that file, release builds still work but are unsigned.
val keystoreProps = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun keystoreSetting(key: String): String =
    requireNotNull(keystoreProps.getProperty(key)?.takeIf { it.isNotBlank() }) { "keystore.properties has no $key" }

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.roselens.app"
    compileSdk = 36

    defaultConfig {
        // The public ID on Google Play, permanent once published. The code's own package
        // (namespace above) is internal and does not need to match.
        applicationId = "com.dragoniac.roselens"
        // RuntimeShader (AGSL) and View.setRenderEffect need Android 13 / 12.
        minSdk = 33
        targetSdk = 36
        versionCode = 2
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "AI_BASE_URL", quoted(aiSetting("ai.baseUrl", "AI_BASE_URL", "https://api.openai.com/v1")))
        buildConfigField("String", "AI_API_KEY", quoted(aiSetting("ai.apiKey", "OPENAI_API_KEY", "")))
        buildConfigField("String", "AI_MODEL", quoted(aiSetting("ai.model", "AI_MODEL", "gpt-4.1-mini")))
    }

    signingConfigs {
        if (!keystoreProps.isEmpty) {
            create("upload") {
                storeFile = file(keystoreSetting("storeFile"))
                storePassword = keystoreSetting("storePassword")
                keyAlias = keystoreSetting("keyAlias")
                // keytool's default PKCS12 format uses one password for both.
                keyPassword = keystoreProps.getProperty("keyPassword") ?: storePassword
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("upload")
            // Anything compiled into a published app can be extracted from it, so release
            // builds never carry a key, whatever local.properties or the shell contains.
            buildConfigField("String", "AI_API_KEY", quoted(""))
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

/** Copies the published privacy policy into the app's assets, so there is one text to maintain. */
abstract class BundlePrivacyPolicy : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val policy: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun copy() {
        val html = policy.get().asFile.readText()
        // Left in the page as a reminder until a real address is filled in.
        check("CONTACT_EMAIL" !in html) { "Replace CONTACT_EMAIL in ${policy.get().asFile}" }
        outputDir.get().file("privacy.html").asFile.writeText(html)
    }
}

androidComponents.onVariants { variant ->
    val task = tasks.register<BundlePrivacyPolicy>("bundle${variant.name.replaceFirstChar(Char::uppercase)}PrivacyPolicy") {
        policy.set(rootProject.layout.projectDirectory.file("docs/play-store/roselens-privacy.html"))
    }
    variant.sources.assets?.addGeneratedSourceDirectory(task, BundlePrivacyPolicy::outputDir)
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)

    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}

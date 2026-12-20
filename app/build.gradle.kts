import java.io.StringReader
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.google.services)
    alias(libs.plugins.secrets)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}
dependencies {
    implementation(project(":shared"))

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.ai)
    implementation(libs.firebase.appcheck.recaptcha)
    implementation(libs.firebase.appcheck.debug)
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)

    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)
}

android {
    namespace = "com.mpi.klass"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.klass.mpi"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        val versionProps = Properties().apply {
            val f = rootProject.file("version.properties")
            if (f.exists()) f.inputStream().use { load(it) }
        }
        versionCode = providers.gradleProperty("VERSION_CODE").orNull?.toIntOrNull()
            ?: versionProps.getProperty("VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = providers.gradleProperty("VERSION_NAME").orNull
            ?: versionProps.getProperty("VERSION_NAME") ?: "1.0"

        val parsedEnvProps = Properties()
        listOf(".env.example", ".env").forEach { fileName ->
            val text = providers.fileContents(rootProject.layout.projectDirectory.file(fileName)).asText.orNull
            if (!text.isNullOrBlank()) {
                StringReader(text).use { reader -> parsedEnvProps.load(reader) }
            }
        }
        // No GEMINI_API_KEY: AI uses Firebase AI Logic + App Check only,
        // so no direct API key is baked into the APK.
        listOf("RECAPTCHA_SITE_KEY", "FIRESTORE_DATABASE_ID", "APP_UPDATE_URL").forEach { secretKey ->
            val fromEnv = providers.environmentVariable(secretKey).orNull?.trim().orEmpty()
            val fromFile = parsedEnvProps.getProperty(secretKey)?.trim()?.trim('"')?.trim().orEmpty()
            val resolved = fromEnv.ifEmpty { fromFile }
            val escaped = resolved
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "")
            buildConfigField("String", secretKey, "\"$escaped\"")
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    val releaseKeystore = providers.environmentVariable("ANDROID_KEYSTORE_FILE").orNull
    val releaseStorePassword = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").orNull
    val releaseKeyAlias = providers.environmentVariable("ANDROID_KEY_ALIAS").orNull
    val releaseKeyPassword = providers.environmentVariable("ANDROID_KEY_PASSWORD").orNull
    val hasReleaseSigning = !releaseKeystore.isNullOrBlank() &&
        !releaseStorePassword.isNullOrBlank() &&
        !releaseKeyAlias.isNullOrBlank() &&
        !releaseKeyPassword.isNullOrBlank()
    signingConfigs {
        create("release") {
            if (hasReleaseSigning) {
                storeFile = file(releaseKeystore!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }
    buildTypes {
        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

secrets {
    propertiesFileName = ".env"
    defaultPropertiesFileName = ".env.example"
    // GEMINI_API_KEY stays ignored so the secrets plugin can never expose
    // a direct Gemini key into BuildConfig/APK if one lingers in .env.
    ignoreList.addAll(listOf("GEMINI_API_KEY", "RECAPTCHA_SITE_KEY", "FIRESTORE_DATABASE_ID", "APP_UPDATE_URL"))
}

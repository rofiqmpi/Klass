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
        // Fallbacks only: each product flavor below overrides the app
        // name and APP_ROLE. (app_name lives in resValue, not
        // strings.xml, so flavors can rename the app.)
        resValue("string", "app_name", "Klass")
        buildConfigField("String", "APP_ROLE", "\"\"")
        manifestPlaceholders["authScheme"] = "klass"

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
    // Three separate apps from one codebase, one per role. Each flavor
    // is its own installable app (own applicationId + launcher name)
    // and pins its role via BuildConfig.APP_ROLE, which MainActivity
    // copies into KlassAppRole.fixedRole before App() runs.
    flavorDimensions += "role"
    productFlavors {
        create("admin") {
            dimension = "role"
            applicationIdSuffix = ".admin"
            resValue("string", "app_name", "Klass Admin")
            buildConfigField("String", "APP_ROLE", "\"ADMIN\"")
            manifestPlaceholders["authScheme"] = "klass-admin"
        }
        create("teacher") {
            dimension = "role"
            applicationIdSuffix = ".teacher"
            resValue("string", "app_name", "Klass Teacher")
            buildConfigField("String", "APP_ROLE", "\"TEACHER\"")
            manifestPlaceholders["authScheme"] = "klass-teacher"
        }
        create("student") {
            dimension = "role"
            applicationIdSuffix = ".student"
            resValue("string", "app_name", "Klass Student")
            buildConfigField("String", "APP_ROLE", "\"STUDENT\"")
            manifestPlaceholders["authScheme"] = "klass-student"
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
        resValues = true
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

// ─── google-services.json vs flavor packages ─────────────────────────────
// The google-services plugin fails process<Flavor>GoogleServices (debug
// included) when google-services.json has no client whose package_name
// matches the flavor applicationId. The injected GOOGLE_SERVICES_JSON
// historically contains only the base package com.klass.mpi, so until
// the three flavor Android apps are registered in the Firebase console
// (com.klass.mpi.admin / .teacher / .student, each with the release
// SHA-1) and a fresh google-services.json is downloaded, clone the base
// client into src/<flavor>/google-services.json with only package_name
// changed. That keeps every flavor building and Firebase Auth/Firestore
// pointed at the same project; the cloned mobilesdk_app_id still belongs
// to the base app, so Google Sign-In and App Check for a flavor may not
// work until its real console app replaces the clone. A real
// src/<flavor>/google-services.json, or a base file that already lists
// the flavor package, is never overwritten.
val klassFlavorPackages = mapOf(
    "admin" to "com.klass.mpi.admin",
    "teacher" to "com.klass.mpi.teacher",
    "student" to "com.klass.mpi.student",
)
val baseGoogleServicesFile = file("google-services.json")
if (baseGoogleServicesFile.exists()) {
    val baseGoogleServicesText = baseGoogleServicesFile.readText()
    klassFlavorPackages.forEach { (flavor, flavorPackage) ->
        val flavorGoogleServicesFile = file("src/$flavor/google-services.json")
        val baseListsFlavor = Regex(
            """"package_name"\s*:\s*"""" + Regex.escape(flavorPackage) + """""""
        ).containsMatchIn(baseGoogleServicesText)
        if (!baseListsFlavor && !flavorGoogleServicesFile.exists()) {
            flavorGoogleServicesFile.parentFile.mkdirs()
            flavorGoogleServicesFile.writeText(
                Regex(""""package_name"\s*:\s*"com\.klass\.mpi"""")
                    .replace(baseGoogleServicesText, """"package_name": "$flavorPackage"""")
            )
            logger.warn(
                "Klass: google-services.json has no client for $flavorPackage; " +
                    "generated a placeholder src/$flavor/google-services.json cloned " +
                    "from com.klass.mpi. Register the $flavorPackage Android app in " +
                    "the Firebase console and replace it with the real file."
            )
        }
    }
} else {
    logger.warn(
        "Klass: app/google-services.json is missing (CI injects it from the " +
            "GOOGLE_SERVICES_JSON secret); process*GoogleServices tasks will fail " +
            "until it is present, for every flavor."
    )
}

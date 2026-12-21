import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
    id("kotlin-android")
    id("dev.flutter.flutter-gradle-plugin")
    id("com.google.gms.google-services")
}

val keystoreProperties = Properties()
val keystorePropertiesFile = rootProject.file("key.properties")
if (keystorePropertiesFile.exists()) {
    keystoreProperties.load(FileInputStream(keystorePropertiesFile))
}

android {
    namespace = "com.klass.mpi"
    compileSdk = flutter.compileSdkVersion
    ndkVersion = flutter.ndkVersion

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    defaultConfig {
        applicationId = "com.klass.mpi"
        minSdk = flutter.minSdkVersion
        targetSdk = flutter.targetSdkVersion
        versionCode = flutter.versionCode
        versionName = flutter.versionName
    }

    signingConfigs {
        create("release") {
            if (keystorePropertiesFile.exists()) {
                keyAlias = keystoreProperties["keyAlias"] as String
                keyPassword = keystoreProperties["keyPassword"] as String
                storeFile = file(keystoreProperties["storeFile"] as String)
                storePassword = keystoreProperties["storePassword"] as String
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = if (keystorePropertiesFile.exists()) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

flutter {
    source = "../.."
}


// Restore original Klass launcher icons (stored base64 for text-only pushes)
val launcherResDir = layout.buildDirectory.dir("generated/launcherRes")
val restoreLauncherIcons by tasks.registering {
    outputs.dir(launcherResDir)
    doLast {
        val srcFile = rootProject.file("../assets/launcher_icons.txt")
        val outRoot = launcherResDir.get().asFile
        srcFile.readLines().filter { it.isNotBlank() }.forEach { line ->
            val parts = line.split(":", limit = 3)
            val out = File(outRoot, "mipmap-${parts[0]}/${parts[1]}")
            out.parentFile.mkdirs()
            out.writeBytes(java.util.Base64.getDecoder().decode(parts[2]))
        }
    }
}
android.sourceSets.getByName("main").res.srcDir(files(launcherResDir).builtBy(restoreLauncherIcons))

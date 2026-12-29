plugins {
    id("com.android.application")
}

// المعماريات المستهدفة: الافتراضي كلها، ويمكن تقييدها عند الحاجة عبر
// ./gradlew assembleDebug -PharbAbis=arm64-v8a
val harbAbis = (project.findProperty("harbAbis") as? String)
    ?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }
    ?: listOf("armeabi-v7a", "arm64-v8a", "x86_64")

android {
    namespace = "com.harbelfarakh.game"
    compileSdk = 34
    ndkVersion = "26.3.11579264"
    defaultConfig {
        applicationId = "com.harbelfarakh.game"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"

        // ABI المستهدفة: تغطية واسعة للهواتف + محاكيات x86_64
        ndk {
            abiFilters += harbAbis
        }

        externalNativeBuild {
            cmake {
                arguments += "-DANDROID_STL=c++_static"
                cppFlags += "-std=c++17"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    packaging {
        jniLibs {
            // استخراج الـ .so عند التثبيت يضمن عمل System.loadLibrary
            // على كل إصدارات Android المدعومة (minSdk 24)
            useLegacyPackaging = true
        }
    }
}

dependencies {
    // بدون أي مكتبات خارجية: Java خالص + Android Framework فقط.
    // هذا مقصود لتقليل حجم الـ APK وسطح الأعطال.
}

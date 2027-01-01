import java.io.File
import java.io.FileOutputStream
import java.util.Properties
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun signingProperty(vararg names: String): String? =
    names.asSequence()
        .mapNotNull { name -> System.getenv(name) ?: (findProperty(name) as String?) ?: localProperties.getProperty(name) }
        .firstOrNull { it.isNotBlank() }

// Release 签名统一使用 Hoshikuze 的 V2 签名（仅启用 v2，关闭 v1/v3/v4）
val releaseStoreFile = rootProject.file(
    signingProperty("SIGNING_KEYSTORE_PATH", "KEYSTORE_PATH") ?: "signing/hoshikuze-release.jks"
)
val releaseStorePassword = signingProperty("SIGNING_STORE_PASSWORD", "KEYSTORE_PASS")
val releaseKeyAlias = signingProperty("SIGNING_KEY_ALIAS", "KEY_ALIAS")
val releaseKeyPassword = signingProperty("SIGNING_KEY_PASSWORD", "KEY_PASSWORD")
val hasReleaseSigning = releaseStoreFile.isFile &&
    !releaseStorePassword.isNullOrBlank() &&
    !releaseKeyAlias.isNullOrBlank() &&
    !releaseKeyPassword.isNullOrBlank()

android {
    namespace = "moe.hoshikuze.reader"
    compileSdk = 37
    // Miuix 的 AAR 元数据要求 37.2。CI 三条工作流安装同一平台。
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "moe.hoshikuze.reader.jmtest"
        minSdk = 33
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = false
                enableV2Signing = true
                enableV3Signing = false
                enableV4Signing = false
            }
        }
    }

    buildTypes {
        release {
            // 不往包里塞 AGP 的 VCS 元数据（META-INF/version-control-info.textproto）
            vcsInfo { include = false }
            optimization {
                enable = true
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // 缺少签名时不在这里报错：debug、测试等任务不依赖 Release 签名，
            // 只有真正要产出 Release 包的任务才在 releaseSigningRequiredTasks 中失败。
            signingConfig = if (hasReleaseSigning) signingConfigs.getByName("release") else null
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    androidResources {
        // 界面文案固定中文，去掉依赖库附带的其它语言 values
        localeFilters += "zh-rCN"
    }

    packaging {
        dex {
            useLegacyPackaging = false
        }
        jniLibs {
            useLegacyPackaging = false
        }
        resources.excludes += "META-INF/{AL2.0,LGPL2.1}"
        resources.excludes += "DebugProbesKt.bin"
        resources.excludes += "**/*.kotlin_builtins"
        resources.excludes += "META-INF/com.android.tools/**"
        resources.excludes += "META-INF/com/android/build/**"
        resources.excludes += "META-INF/version-control-info.textproto"
        resources.excludes += "META-INF/*.version"
        resources.excludes += "META-INF/**/LICENSE*"
    }
}

kotlin {
    jvmToolchain(21)
}

// Compose 编译器指标：哪些 composable 不可跳过（non-skippable）、哪些入参类型不稳定。
// 默认关闭 —— 开着会给每次编译多写一批报告文件，平时不需要。要看时：
//   ./gradlew :app:assembleRelease -PcomposeMetrics
// 产物在 app/build/compose_metrics/，*-composables.txt 是逐函数的 skippable/restartable 结论。
composeCompiler {
    if (project.hasProperty("composeMetrics")) {
        reportsDestination = layout.buildDirectory.dir("compose_metrics")
        metricsDestination = layout.buildDirectory.dir("compose_metrics")
    }
}

// 留存数据库结构，升级测试将历史迁移结果与 Room 当前生成的结构逐表核对。
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

tasks.withType<Test>().configureEach {
    inputs.dir(layout.projectDirectory.dir("schemas")).withPropertyName("roomSchemas")
}

// 只有产出 Release 包（或安装 Release）的任务才强制要求签名；debug、test、lintDebug 等
// 在没有 keystore / SIGNING_* 的机器与 CI 上必须能正常执行。
val releaseSigningRequiredTasks = setOf(
    "assembleRelease",
    "bundleRelease",
    "packageRelease",
    "packageReleaseBundle",
    "installRelease",
    "validateSigningRelease",
)
tasks.matching { it.name in releaseSigningRequiredTasks }.configureEach {
    // 先落到局部变量再进 doFirst：直接引用脚本顶层属性会让配置缓存序列化整个脚本对象。
    val signingConfigured = hasReleaseSigning
    doFirst {
        check(signingConfigured) {
            "Release 构建缺少 Hoshikuze 签名配置（signing/hoshikuze-release.jks 与 local.properties / SIGNING_* 环境变量）"
        }
    }
}

dependencies {
    // 界面全由 Miuix + Compose 绘制，不使用 AppCompat 控件。koin-android 仅为 ScopeActivity
    // 传递依赖它，全局排除可一并清掉 80 余个 abc_* 图片/样式与数百个用不到的类。
    configurations.configureEach {
        exclude(group = "androidx.appcompat")
    }

    // Miuix 负责界面。仅禁止 Material 控件和图标包，保留双栏导航和窗口尺寸计算。
    // 使用约束让意外引入的传递依赖在解析时明确报错，避免静默排除后运行时缺类。
    constraints {
        listOf(
            "androidx.compose.material3:material3",
            "androidx.compose.material:material",
            "androidx.compose.material:material-icons-core",
            "androidx.compose.material:material-icons-extended",
        ).forEach { module ->
            for (suffix in listOf("", "-android")) {
                add("implementation", module + suffix) {
                    version { rejectAll() }
                    because("Hoshikuze 使用 Miuix 控件和 Miuix Symbol 图标")
                }
            }
        }
    }
    implementation(project(":core"))
    implementation(project(":reader"))

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    val composeBom = platform(libs.compose.bom)
    implementation(composeBom)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.miuix.ui)
    implementation(libs.miuix.preference)
    implementation(libs.miuix.icons.symbol)
    implementation(libs.miuix.blur)
    implementation(libs.miuix.material)
    implementation(libs.miuix.glass)
    implementation(libs.miuix.nav)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.biometric) {
        // biometric 1.4.0 只有 API 28 及以下的旧版指纹对话框（FingerprintDialogFragment → AlertDialog）
        // 用到 appcompat；本应用 minSdk 33，isUsingFingerprintDialog() 在 33+ 恒为 false（其另外两个分支
        // 都要求 SDK_INT == 28），AppCompat 类不会在运行时加载。
        exclude(group = "androidx.appcompat", module = "appcompat")
    }
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(libs.room.runtime)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)

    implementation(libs.koin.android)
    implementation(libs.koin.compose.viewmodel)

    implementation(libs.okhttp)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
    // 迁移 SQL 在电脑上跑真 SQLite
    testImplementation(libs.sqlite.bundled.jvm)

    // WebView 渲染只能在真机/模拟器上验证，JVM 单测覆盖不到
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}

// AGP 无条件写入 META-INF/com/android/build/gradle/app-metadata.properties，packaging.resources.excludes
// 管不到这条渠道。打完包剥掉这类纯构建元数据并用同一把 V2 密钥重签；META-INF/services/* 是运行期
// ServiceLoader 入口，必须保留。
tasks.register("stripReleaseMetaInf") {
    group = "build"
    description = "删除 Release APK 中 AGP 生成的 META-INF 元数据文件并重新做 V2 签名"
    val apk = layout.buildDirectory.file("outputs/apk/release/app-release.apk")
    val stripped = layout.buildDirectory.file("outputs/apk/release/app-release-stripped-unsigned.apk")
    val sdkRoot = localProperties.getProperty("sdk.dir")
        ?: System.getenv("ANDROID_HOME")
        ?: System.getenv("ANDROID_SDK_ROOT")
    val ksPath = releaseStoreFile.absolutePath
    val ksPass = releaseStorePassword
    val keyAlias = releaseKeyAlias
    val keyPass = releaseKeyPassword
    val signingConfigured = hasReleaseSigning
    doLast {
        // 缺签名时 assembleRelease 已在打包前失败，finalizer 仍会执行到这里；
        // 此时不能用空口令去重签旧 APK，直接跳过。
        if (!signingConfigured) return@doLast
        val apkFile = apk.get().asFile
        if (!apkFile.isFile) return@doLast
        val tmp = stripped.get().asFile
        val drop = setOf(
            "META-INF/com/android/build/gradle/app-metadata.properties",
            "META-INF/version-control-info.textproto",
        )
        var dropped = 0
        ZipFile(apkFile).use { zin ->
            ZipOutputStream(FileOutputStream(tmp)).use { zout ->
                val entries = zin.entries().toList()
                for (e in entries) {
                    if (e.name in drop) {
                        dropped++
                        continue
                    }
                    val copy = ZipEntry(e.name).apply {
                        method = e.method
                        time = e.time
                        extra = e.extra
                        comment = e.comment
                        if (method == ZipEntry.STORED) {
                            size = e.size
                            compressedSize = e.compressedSize
                            crc = e.crc
                        }
                    }
                    zout.putNextEntry(copy)
                    zin.getInputStream(e).use { it.copyTo(zout) }
                    zout.closeEntry()
                }
            }
        }
        if (dropped == 0) {
            tmp.delete()
            return@doLast
        }
        val exe = if (System.getProperty("os.name").contains("Windows", ignoreCase = true)) "apksigner.bat" else "apksigner"
        val sdk = sdkRoot ?: error("未找到 Android SDK 路径")
        val buildTools = File(sdk).resolve("build-tools").listFiles()
            ?.filter { it.resolve(exe).isFile }
            ?.maxByOrNull { it.name }
            ?: error("未找到 apksigner")
        val cmd = listOf(
            buildTools.resolve(exe).absolutePath, "sign",
            "--ks", ksPath,
            "--ks-pass", "pass:$ksPass",
            "--ks-key-alias", keyAlias,
            "--key-pass", "pass:$keyPass",
            "--v1-signing-enabled", "false",
            "--v2-signing-enabled", "true",
            "--v3-signing-enabled", "false",
            "--v4-signing-enabled", "false",
            "--out", apkFile.absolutePath,
            tmp.absolutePath,
        )
        val code = ProcessBuilder(cmd).inheritIO().start().waitFor()
        check(code == 0) { "apksigner 重新签名失败（退出码 $code）" }
        tmp.delete()
        logger.lifecycle("已从 Release APK 剥离 $dropped 个 META-INF 元数据文件并重新 V2 签名")
    }
}

tasks.matching { it.name == "assembleRelease" }.configureEach { finalizedBy("stripReleaseMetaInf") }

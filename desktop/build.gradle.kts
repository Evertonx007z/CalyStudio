import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.io.File

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

kotlin {
    jvmToolchain(21)
}

val nativeSrcFile = rootProject.file("engine/native/src/main/cpp/caly_native.cpp")
val nativeOutDir = layout.buildDirectory.dir("generated/nativeLibs")

val buildDesktopNative = tasks.register("buildDesktopNative") {
    inputs.file(nativeSrcFile)
    outputs.dir(nativeOutDir)
    doLast {
        val outDir = nativeOutDir.get().asFile.apply { mkdirs() }
        val osName = System.getProperty("os.name").lowercase()
        val javaHome = System.getProperty("java.home")
        val jniInclude = File(javaHome, "include")
        val (platformDir, libName) = when {
            osName.contains("win") -> "win32" to "caly_native.dll"
            osName.contains("mac") -> "darwin" to "libcaly_native.dylib"
            else -> "linux" to "libcaly_native.so"
        }
        val jniPlatformInclude = File(jniInclude, platformDir)
        val outFile = File(outDir, libName)
        if (!jniInclude.exists() || !jniPlatformInclude.exists()) {
            logger.warn("JNI headers not found in $javaHome; desktop will run with JVM fallback.")
            return@doLast
        }
        val compilerCandidates = mutableListOf("clang++", "g++")
        if (osName.contains("win")) {
            compilerCandidates += listOf(
                "C:\\msys64\\clang64\\bin\\clang++.exe",
                "C:\\msys64\\ucrt64\\bin\\clang++.exe",
                "C:\\msys64\\mingw64\\bin\\g++.exe",
                "C:\\Program Files\\LLVM\\bin\\clang++.exe"
            )
        }
        val compiler = compilerCandidates.firstOrNull { candidate ->
            runCatching {
                val p = ProcessBuilder(candidate, "--version").redirectErrorStream(true).start()
                p.waitFor() == 0
            }.getOrDefault(false)
        }
        if (compiler == null) {
            logger.warn("No C++ compiler found on PATH; desktop will run with JVM fallback.")
            return@doLast
        }
        val cmd = mutableListOf(
            compiler,
            "-std=c++20",
            "-O3",
            "-ffast-math",
            "-shared",
            "-I${jniInclude.absolutePath}",
            "-I${jniPlatformInclude.absolutePath}",
            nativeSrcFile.absolutePath,
            "-o",
            outFile.absolutePath
        )
        if (osName.contains("win")) {
            cmd += listOf("-static-libstdc++", "-static-libgcc", "-Wl,--kill-at", "-lole32", "-luuid", "-lshell32")
        } else {
            cmd += "-fPIC"
        }
        val proc = ProcessBuilder(cmd).redirectErrorStream(true).start()
        val output = proc.inputStream.bufferedReader().readText()
        val code = proc.waitFor()
        if (code != 0) {
            logger.warn("Native desktop compile failed ($code):\n$output")
        } else {
            logger.lifecycle("Built native desktop library: ${outFile.absolutePath} (${outFile.length()} bytes)")
        }
    }
}

sourceSets {
    main {
        resources.srcDir(nativeOutDir)
    }
}

tasks.named("processResources") {
    dependsOn(buildDesktopNative)
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:timeline"))

    implementation(compose.desktop.currentOs)
    implementation(compose.runtime)
    implementation(compose.foundation)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(compose.ui)
    implementation(compose.animation)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.onnxruntime.jvm)

    testImplementation(libs.junit)
}

compose.desktop {
    application {
        mainClass = "com.caly.studio.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            packageName = "CalyStudio"
            packageVersion = "1.0.0"
            description = "CalyStudio Desktop - Hardware-accelerated Video Editor"
            vendor = "BruxinCore"
            modules("java.desktop", "java.management", "java.logging", "java.naming", "jdk.unsupported")
            windows {
                menuGroup = "CalyStudio"
                shortcut = true
                dirChooser = true
                iconFile.set(project.file("installer/assets/caly_icon.ico"))
            }
        }
    }
}

val patchBundledMsvcRuntime = tasks.register("patchBundledMsvcRuntime") {
    dependsOn("createDistributable")
    doLast {
        if (!System.getProperty("os.name").lowercase().contains("win")) return@doLast
        val runtimeBin = layout.buildDirectory.dir("compose/binaries/main/app/CalyStudio/runtime/bin").get().asFile
        if (!runtimeBin.exists()) return@doLast
        val sys32 = File(System.getenv("SystemRoot") ?: "C:\\Windows", "System32")
        val dlls = listOf("msvcp140.dll", "msvcp140_1.dll", "vcruntime140.dll", "vcruntime140_1.dll")
        for (dllName in dlls) {
            val src = File(sys32, dllName)
            val dst = File(runtimeBin, dllName)
            if (src.exists()) {
                src.copyTo(dst, overwrite = true)
                logger.lifecycle("Updated bundled MSVC runtime DLL: ${dst.absolutePath}")
            }
        }
    }
}

tasks.register("buildWindowsInstaller") {
    dependsOn(patchBundledMsvcRuntime)
    doLast {
        val candidates = listOf(
            File(System.getenv("LOCALAPPDATA") ?: "", "Programs/Inno Setup 6/ISCC.exe"),
            File(System.getenv("ProgramFiles(x86)") ?: "", "Inno Setup 6/ISCC.exe"),
            File(System.getenv("ProgramFiles") ?: "", "Inno Setup 6/ISCC.exe")
        )
        val iscc = candidates.firstOrNull { it.exists() }
            ?: error("Inno Setup 6 (ISCC.exe) not found. Install JRSoftware.InnoSetup.")
        val issFile = project.file("installer/CalyStudio.iss")
        val proc = ProcessBuilder(iscc.absolutePath, issFile.absolutePath)
            .redirectErrorStream(true)
            .start()
        val output = proc.inputStream.bufferedReader().readText()
        val code = proc.waitFor()
        if (code != 0) {
            error("Inno Setup failed ($code):\n$output")
        }
        logger.lifecycle(output)
    }
}

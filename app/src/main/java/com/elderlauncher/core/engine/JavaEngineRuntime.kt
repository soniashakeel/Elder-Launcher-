package com.elderlauncher.core.engine

import android.content.Context
import android.os.Build
import android.system.Os
import android.view.Surface
import com.elderlauncher.core.runtime.JreRuntimeInstaller
import com.elderlauncher.core.runtime.LaunchLogSanitizer
import com.movtery.zalithlauncher.bridge.LoggerBridge
import com.movtery.zalithlauncher.bridge.NativeLibraryLoader
import com.movtery.zalithlauncher.bridge.ZLBridge
import com.oracle.dalvik.VMLauncher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.lwjgl.glfw.CallbackBridge
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import kotlin.coroutines.resume

/**
 * Production runtime contract for the Java Edition execution engine.
 * Only [CubiqEngineRuntime] ships in the production APK (`src/main/`);
 * test stubs live strictly under `src/test/`.
 */
interface JavaEngineRuntime {
    suspend fun probeEngine(context: Context): CubiqEngineStatus
    suspend fun inspectPreflight(spec: JavaLaunchSpec, nativeLibraryDir: String): JavaPreflightReport
    fun prepareNativeProcess(context: Context, nativeLibraryDir: String, gameDirectoryPath: String): Boolean
    suspend fun launchJavaVm(
        context: Context,
        spec: JavaLaunchSpec,
        nativeLibraryDir: String,
        onLog: (String) -> Unit
    ): JavaLaunchResult

    fun attachBridgeSurface(surface: Surface): Boolean
    fun releaseBridgeSurface()
    fun sendScreenSize(width: Int, height: Int)
    fun sendCursorPos(x: Float, y: Float)
    fun sendMouseButton(button: Int, pressed: Boolean)
    fun sendKey(glfwKeyCode: Int, pressed: Boolean)
    fun setLogListener(listener: ((String) -> Unit)?)
    fun formatStatusLines(status: CubiqEngineStatus): String
}

/**
 * Production Java engine powered directly by Cubiq's NDK-compiled native libraries
 * (`libpojavexec.so`, `libexithook.so`, `libdriver_helper.so`, `libpojavexec_awt.so`,
 * `libvulkan_check.so`) and `com.oracle.dalvik.VMLauncher.launchJVM(...)`.
 */
class CubiqEngineRuntime : JavaEngineRuntime {

    override suspend fun probeEngine(context: Context): CubiqEngineStatus =
        CubiqEngineBridge.probeEngine(context)

    override suspend fun inspectPreflight(
        spec: JavaLaunchSpec,
        nativeLibraryDir: String
    ): JavaPreflightReport = withContext(Dispatchers.IO) {
        val bridgeLoaded = runCatching {
            if (!ZLBridge.isLoaded()) NativeLibraryLoader.tryLoadAll()
            ZLBridge.isLoaded()
        }.getOrDefault(false)
        val runtimesRoot = File(spec.runtimesRootPath)
        val gameDir = File(spec.gameDirPath).apply { mkdirs() }
        val versionDir = File(File(gameDir, "versions"), spec.version)
        val versionJar = File(versionDir, "${spec.version}.jar").takeIf(File::isFile)
        val versionJson = File(versionDir, "${spec.version}.json").takeIf(File::isFile)

        val meta = if (versionJson != null) {
            runCatching { CubiqJvmCommandBuilder.parseVersionJson(versionJson.readText()) }
                .getOrDefault(CubiqJvmCommandBuilder.ParsedVersionMeta())
        } else {
            CubiqJvmCommandBuilder.ParsedVersionMeta()
        }
        val neededMajor = JreRuntimeInstaller.recommendedJavaMajor(spec.version, meta.javaMajorVersion ?: spec.requiredJavaMajor)
        val searchDirs = JreRuntimeInstaller.cubiqRuntimeSearchDirs(
            filesDir = runtimesRoot.parentFile?.parentFile ?: runtimesRoot,
            gameDir = gameDir,
            nativeLibraryDir = nativeLibraryDir,
            extraPaths = listOf(runtimesRoot.absolutePath) + spec.extraRuntimeSearchPaths
        )
        val runtimeDir = resolveRuntimeDir(searchDirs, spec.selectedRuntimeName, neededMajor)

        val releaseFile = runtimeDir?.let { File(it, "release").takeIf(File::isFile) }
        val nativeDirFile = nativeLibraryDir.takeIf { it.isNotBlank() }?.let(::File)
        val libJvm = runtimeDir?.let {
            findRuntimeBinary(it, JVM_LIB_SUBPATHS) ?: findFileRecursive(it, "libjvm.so", maxDepth = 5)
        } ?: nativeDirFile?.let { findFileRecursive(it, "libjvm.so", maxDepth = 2) }
        val libJli = runtimeDir?.let {
            findRuntimeBinary(it, JLI_LIB_SUBPATHS) ?: findFileRecursive(it, "libjli.so", maxDepth = 5)
        } ?: nativeDirFile?.let { findFileRecursive(it, "libjli.so", maxDepth = 2) }
        val javaBin = runtimeDir?.let {
            findRuntimeBinary(it, listOf("bin/java", "jre/bin/java"))
        }

        val librariesDir = File(gameDir, "libraries")
        val libCount = countJarFiles(librariesDir, maxDepth = 8)
        val assetsDir = File(gameDir, "assets")
        val assetsReady = File(assetsDir, "indexes").isDirectory && File(assetsDir, "objects").isDirectory

        val missing = buildList {
            if (!bridgeLoaded && javaBin == null) add("Cubiq native bridge (libpojavexec.so)")
            if (libJli == null && libJvm == null && javaBin == null) {
                add("OpenJDK $neededMajor runtime binary (libjli.so, libjvm.so, or bin/java)")
            } else if (libJvm != null && libJli == null && javaBin == null) {
                add("OpenJDK $neededMajor launcher library (libjli.so) required alongside libjvm.so")
            }
            if (versionJar == null) add("Version JAR (versions/${spec.version}/${spec.version}.jar)")
            if (versionJson == null) add("Version JSON (versions/${spec.version}/${spec.version}.json)")
            if (libCount == 0) add("Game libraries/ JARs (required for full Minecraft boot)")
            if (!assetsReady) add("Game assets/indexes & objects (sound/resource files)")
        }

        JavaPreflightReport(
            nativeBridgeLoaded = bridgeLoaded,
            runtimeDir = runtimeDir,
            runtimeReleaseFile = releaseFile,
            libJvmFile = libJvm,
            libJliFile = libJli,
            javaBinFile = javaBin,
            versionDir = versionDir,
            versionJarFile = versionJar,
            versionJsonFile = versionJson,
            parsedMainClass = meta.mainClass,
            parsedAssetIndex = meta.assetIndex,
            librariesDir = librariesDir,
            libraryJarCount = libCount,
            assetsDir = assetsDir,
            assetsReady = assetsReady,
            missingItems = missing
        )
    }

    override fun prepareNativeProcess(
        context: Context,
        nativeLibraryDir: String,
        gameDirectoryPath: String
    ): Boolean {
        if (!ZLBridge.isLoaded()) {
            runCatching { NativeLibraryLoader.tryLoadAll() }
        }
        if (!ZLBridge.isLoaded()) return false
        return runCatching {
            ZLBridge.initializeGameExitHook()
            ZLBridge.setupExitMethod(context.applicationContext)
            ZLBridge.setLdLibraryPath(nativeLibraryDir)
            ZLBridge.chdir(gameDirectoryPath)
            true
        }.getOrDefault(false)
    }

    override suspend fun launchJavaVm(
        context: Context,
        spec: JavaLaunchSpec,
        nativeLibraryDir: String,
        onLog: (String) -> Unit
    ): JavaLaunchResult = withContext(Dispatchers.IO) {
        val report = inspectPreflight(spec, nativeLibraryDir)
        if (!report.isReadyToLaunch) {
            return@withContext JavaLaunchResult.PreflightFailed(report)
        }

        val gameDir = File(spec.gameDirPath).apply { mkdirs() }
        val tempDir = File(context.cacheDir, "cubiq_tmp").apply { mkdirs() }
        report.runtimeDir?.let { JreRuntimeInstaller.ensureRuntimePermissions(it) }

        val meta = report.versionJsonFile?.let { file ->
            runCatching { CubiqJvmCommandBuilder.parseVersionJson(file.readText()) }
                .getOrDefault(CubiqJvmCommandBuilder.ParsedVersionMeta())
        } ?: CubiqJvmCommandBuilder.ParsedVersionMeta()

        val discoveredLibs = collectJarFiles(report.librariesDir, maxDepth = 8)
        val classpath = CubiqJvmCommandBuilder.buildClasspath(
            gameDir = gameDir,
            versionJar = report.versionJarFile,
            meta = meta,
            discoveredLibraryJars = discoveredLibs
        )
        val envMap = CubiqJvmCommandBuilder.buildEnvMap(
            spec = spec,
            runtimeDir = report.runtimeDir,
            nativeLibraryDir = nativeLibraryDir,
            tempDirPath = tempDir.absolutePath,
            libJliFile = report.libJliFile,
            libJvmFile = report.libJvmFile
        )
        val fullLdPath = envMap["LD_LIBRARY_PATH"].orEmpty().ifBlank { nativeLibraryDir }

        envMap.forEach { (key, value) ->
            if (value.isNotEmpty()) {
                runCatching { Os.setenv(key, value, true) }
            }
        }

        val logLine: (String) -> Unit = { line ->
            val safeLine = LaunchLogSanitizer.redactSensitiveLine(line)
            if (LoggerBridge.isLoaded()) {
                runCatching { LoggerBridge.append(safeLine) }
            }
            onLog(safeLine)
        }

        val supportedAbis = Build.SUPPORTED_ABIS ?: emptyArray()
        val jliInfo = report.libJliFile?.let { JreRuntimeInstaller.inspectElfBinary(it) }
        val jvmInfo = report.libJvmFile?.let { JreRuntimeInstaller.inspectElfBinary(it) }

        logLine("[Cubiq] Bridges: LoggerBridge=${LoggerBridge.isLoaded()} • ZLBridge=${ZLBridge.isLoaded()} • VMLauncher=ready")
        logLine("[Cubiq] Renderer: ${spec.renderer.label} (${spec.renderer.glLibName})")
        logLine("[Cubiq] Runtime: ${report.runtimeDir?.absolutePath ?: "Bundled/Unknown"} • Device ABIs=${supportedAbis.joinToString()}")
        logLine("[Cubiq] JAVA_HOME=${envMap["JAVA_HOME"].orEmpty()}")
        logLine("[Cubiq] LD_LIBRARY_PATH=$fullLdPath")
        logLine("[Cubiq] cwd=${gameDir.absolutePath}")
        logLine("[Cubiq] ${describeBinary("libjli.so", report.libJliFile, jliInfo)}")
        logLine("[Cubiq] ${describeBinary("libjvm.so", report.libJvmFile, jvmInfo)}")
        logLine("[Cubiq] ${describeFile("version.jar", report.versionJarFile)}")
        logLine("[Cubiq] MainClass: ${meta.mainClass}")
        logLine("[Cubiq] Classpath JARs: ${classpath.split(File.pathSeparator).count { it.isNotBlank() }}")
        logLine("[Cubiq] Player: ${spec.playerName} (Offline=${spec.offlineMode}, Cape=${spec.equippedCapeId})")
        if (!spec.equippedSkinPath.isNullOrBlank()) {
            logLine("[Cubiq] Equipped Skin: ${spec.equippedSkinPath}")
        }

        // Fail early with a crystal-clear diagnostic on ABI mismatch or desktop glibc builds
        val mismatchCheck = checkBinaryCompatibility(report.libJliFile, jliInfo, report.libJvmFile, jvmInfo, supportedAbis)
        if (mismatchCheck != null) {
            logLine("[Error] $mismatchCheck")
            return@withContext JavaLaunchResult.Failed(mismatchCheck)
        }

        // Primary path: in-process OpenJDK JVM boot via Cubiq's compiled VMLauncher.launchJVM()
        val canUseInProcessJli = report.nativeBridgeLoaded && report.libJliFile != null
        if (canUseInProcessJli) {
            val args = CubiqJvmCommandBuilder.buildJvmArgs(
                spec = spec,
                meta = meta,
                classpath = classpath,
                nativeLibraryDir = nativeLibraryDir,
                tempDirPath = tempDir.absolutePath,
                includeProgramName = true
            )
            logArgsSummary(args, logLine)

            val prepared = prepareNativeProcess(context, fullLdPath, gameDir.absolutePath)
            logLine("[Cubiq] Native hooks prepared=$prepared • Starting VMLauncher.launchJVM()")
            return@withContext runCatching {
                val exitCode = invokeVmLauncherOnDedicatedThread(args)
                val nativeError = if (exitCode != 0) {
                    runCatching { VMLauncher.getLastError() }.getOrNull()?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
                if (nativeError != null) {
                    logLine("[Error] $nativeError")
                }
                logLine("[Cubiq] VMLauncher exited with code $exitCode")
                JavaLaunchResult.Exited(exitCode, "VMLauncher (in-process JLI)", detailMessage = nativeError)
            }.getOrElse { err ->
                logLine("[Error] VMLauncher failed: ${err.localizedMessage ?: err::class.java.simpleName}")
                JavaLaunchResult.Failed(err.localizedMessage ?: "VMLauncher execution error", err)
            }
        }

        // Secondary path: ProcessBuilder invocation when an executable bin/java is present
        val javaBin = report.javaBinFile
        if (javaBin != null) {
            runCatching { Os.chmod(javaBin.absolutePath, 493 /* 0755 */) }
            val args = CubiqJvmCommandBuilder.buildJvmArgs(
                spec = spec,
                meta = meta,
                classpath = classpath,
                nativeLibraryDir = nativeLibraryDir,
                tempDirPath = tempDir.absolutePath,
                includeProgramName = false
            )
            val command = buildList {
                add(javaBin.absolutePath)
                addAll(args)
            }
            logArgsSummary(command.toTypedArray(), logLine)
            logLine("[Cubiq] Spawning ProcessBuilder: ${javaBin.absolutePath}")
            return@withContext runCatching {
                val pb = ProcessBuilder(command)
                    .directory(gameDir)
                    .redirectErrorStream(true)
                pb.environment().putAll(envMap)
                val process = pb.start()
                val tailLines = ArrayDeque<String>()
                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                    var line = reader.readLine()
                    while (line != null) {
                        logLine(line)
                        if (tailLines.size >= 4) tailLines.removeFirst()
                        tailLines.addLast(line)
                        line = reader.readLine()
                    }
                }
                val code = process.waitFor()
                val detail = if (code != 0 && tailLines.isNotEmpty()) tailLines.joinToString(" | ") else null
                logLine("[Cubiq] JVM process exited with code $code")
                JavaLaunchResult.Exited(code, "ProcessBuilder (bin/java)", detailMessage = detail)
            }.getOrElse { err ->
                logLine("[Error] ProcessBuilder failed: ${err.localizedMessage ?: err::class.java.simpleName}")
                JavaLaunchResult.Failed(err.localizedMessage ?: "Failed to spawn Java process", err)
            }
        }

        JavaLaunchResult.Failed(
            "Found JRE 'release' file, but neither libjli.so (for VMLauncher) nor executable bin/java was found in ${report.runtimeDir?.absolutePath}."
        )
    }

    private suspend fun invokeVmLauncherOnDedicatedThread(args: Array<String>): Int =
        suspendCancellableCoroutine { cont ->
            val thread = Thread(
                null,
                {
                    try {
                        val code = VMLauncher.launchJVM(args)
                        if (cont.isActive) cont.resume(code)
                    } catch (t: Throwable) {
                        if (cont.isActive) cont.resumeWith(Result.failure(t))
                    }
                },
                "CubiqJVMThread",
                8L * 1024 * 1024
            )
            thread.start()
        }

    override fun attachBridgeSurface(surface: Surface): Boolean {
        if (!ZLBridge.isLoaded()) return false
        return runCatching {
            ZLBridge.setupBridgeWindow(surface)
            true
        }.getOrDefault(false)
    }

    override fun releaseBridgeSurface() {
        if (!ZLBridge.isLoaded()) return
        runCatching { ZLBridge.releaseBridgeWindow() }
    }

    override fun sendScreenSize(width: Int, height: Int) {
        if (!ZLBridge.isLoaded() || width <= 0 || height <= 0) return
        runCatching { CallbackBridge.nativeSendScreenSize(width, height) }
    }

    override fun sendCursorPos(x: Float, y: Float) {
        if (!ZLBridge.isLoaded()) return
        runCatching {
            CallbackBridge.nativeSendCursorPos(x, y)
            ZLBridge.sendMousePos(x.toInt(), y.toInt())
        }
    }

    override fun sendMouseButton(button: Int, pressed: Boolean) {
        if (!ZLBridge.isLoaded()) return
        runCatching {
            CallbackBridge.nativeSendMouseButton(button, if (pressed) 1 else 0, 0)
            ZLBridge.sendMousePress(button, pressed)
        }
    }

    override fun sendKey(glfwKeyCode: Int, pressed: Boolean) {
        if (!ZLBridge.isLoaded()) return
        runCatching {
            CallbackBridge.nativeSendKey(glfwKeyCode, 0, if (pressed) 1 else 0, 0)
            ZLBridge.sendKey(0.toChar(), glfwKeyCode, if (pressed) 1 else 0)
        }
    }

    override fun setLogListener(listener: ((String) -> Unit)?) {
        if (!LoggerBridge.isLoaded()) return
        runCatching {
            if (listener == null) {
                LoggerBridge.setListener(null)
            } else {
                LoggerBridge.setListener(
                    LoggerBridge.EventLogListener { text ->
                        listener(LaunchLogSanitizer.redactSensitiveLine(text))
                    }
                )
            }
        }
    }

    override fun formatStatusLines(status: CubiqEngineStatus): String =
        CubiqEngineBridge.formatStatusLines(status)

    private fun resolveRuntimeDir(
        searchDirs: List<File>,
        selectedName: String,
        requiredMajor: Int
    ): File? = JreRuntimeInstaller.findLocalCubiqRuntime(
        searchDirs = searchDirs,
        requiredMajor = requiredMajor,
        selectedRuntimeName = selectedName
    )

    private fun findRuntimeBinary(runtimeDir: File, relativePaths: List<String>): File? =
        relativePaths.map { File(runtimeDir, it) }.firstOrNull(File::isFile)

    private fun findFileRecursive(dir: File, targetName: String, maxDepth: Int): File? {
        if (!dir.isDirectory || maxDepth < 0) return null
        val files = dir.listFiles() ?: return null
        files.firstOrNull { it.isFile && it.name == targetName }?.let { return it }
        files.filter(File::isDirectory).forEach { sub ->
            findFileRecursive(sub, targetName, maxDepth - 1)?.let { return it }
        }
        return null
    }

    private fun describeFile(label: String, file: File?): String {
        if (file == null || !file.exists()) return "$label: MISSING"
        return "$label: ${file.absolutePath} (exists=${file.isFile}, r=${file.canRead()}, x=${file.canExecute()}, size=${file.length()} B)"
    }

    private fun describeBinary(
        label: String,
        file: File?,
        info: JreRuntimeInstaller.ElfBinaryInfo?
    ): String {
        if (file == null || !file.exists()) return "$label: MISSING"
        val elf = if (info?.isElf == true) {
            "ELF${info.bitness} ${info.abi}${if (info.isGlibcLinux) " [GLIBC-LINUX!]" else " [Android/Bionic OK]"}"
        } else {
            "not-ELF"
        }
        return "$label: ${file.absolutePath} (r=${file.canRead()}, x=${file.canExecute()}, size=${file.length()} B, $elf)"
    }

    private fun checkBinaryCompatibility(
        libJli: File?,
        jliInfo: JreRuntimeInstaller.ElfBinaryInfo?,
        libJvm: File?,
        jvmInfo: JreRuntimeInstaller.ElfBinaryInfo?,
        supportedAbis: Array<String>
    ): String? {
        listOf(
            "libjli.so" to (libJli to jliInfo),
            "libjvm.so" to (libJvm to jvmInfo)
        ).forEach { (name, pair) ->
            val file = pair.first
            val info = pair.second
            if (file != null && info != null && info.isElf) {
                if (!JreRuntimeInstaller.isAbiCompatible(info.abi, supportedAbis)) {
                    return "ABI mismatch for $name: runtime is ${info.abi}, but this device only supports ${supportedAbis.joinToString()}. " +
                        "Install an OpenJDK build matching ${supportedAbis.firstOrNull() ?: "your device ABI"}."
                }
                if (info.isGlibcLinux) {
                    return "Incompatible JRE ($name requires desktop Linux glibc/libc.so.6, not Android Bionic). " +
                        "Import an Android-compiled OpenJDK runtime .zip (Pojav/Zalith/Cubiq multiarch) in Java Advanced Settings."
                }
            }
        }
        return null
    }

    private fun logArgsSummary(args: Array<String>, logLine: (String) -> Unit) {
        val safeArgs = CubiqJvmCommandBuilder.redactArgsForLog(args)
        logLine("[Cubiq] args[${safeArgs.size}]:")
        var i = 0
        while (i < safeArgs.size) {
            val token = safeArgs[i]
            if (token == "-cp" && i + 1 < safeArgs.size) {
                val cpEntries = safeArgs[i + 1].split(File.pathSeparator).filter { it.isNotBlank() }
                val preview = if (cpEntries.size <= 3) {
                    cpEntries.joinToString(File.pathSeparator)
                } else {
                    "${cpEntries.first()} ... (${cpEntries.size} JARs) ... ${cpEntries.last()}"
                }
                logLine("  [$i] -cp $preview")
                i += 2
            } else {
                logLine("  [$i] $token")
                i++
            }
        }
    }

    private fun countJarFiles(dir: File, maxDepth: Int): Int {
        if (!dir.isDirectory || maxDepth < 0) return 0
        var count = 0
        dir.listFiles()?.forEach { child ->
            count += if (child.isDirectory) countJarFiles(child, maxDepth - 1)
            else if (child.isFile && child.extension.equals("jar", ignoreCase = true)) 1 else 0
        }
        return count
    }

    private fun collectJarFiles(dir: File, maxDepth: Int): List<File> {
        if (!dir.isDirectory || maxDepth < 0) return emptyList()
        val results = mutableListOf<File>()
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) results.addAll(collectJarFiles(child, maxDepth - 1))
            else if (child.isFile && child.extension.equals("jar", ignoreCase = true)) results.add(child)
        }
        return results
    }

    private companion object {
        val JVM_LIB_SUBPATHS = listOf(
            "lib/server/libjvm.so",
            "lib/aarch64/server/libjvm.so",
            "lib/arm/server/libjvm.so",
            "lib/aarch32/server/libjvm.so",
            "lib/x86_64/server/libjvm.so",
            "lib/amd64/server/libjvm.so",
            "lib/i386/server/libjvm.so",
            "jre/lib/aarch64/server/libjvm.so",
            "jre/lib/amd64/server/libjvm.so",
            "jre/lib/server/libjvm.so"
        )
        val JLI_LIB_SUBPATHS = listOf(
            "lib/jli/libjli.so",
            "lib/libjli.so",
            "lib/aarch64/jli/libjli.so",
            "lib/arm/jli/libjli.so",
            "lib/aarch32/jli/libjli.so",
            "lib/x86_64/jli/libjli.so",
            "lib/amd64/jli/libjli.so",
            "lib/i386/jli/libjli.so",
            "jre/lib/aarch64/jli/libjli.so",
            "jre/lib/amd64/jli/libjli.so",
            "jre/lib/jli/libjli.so",
            "jre/lib/libjli.so"
        )
    }
}

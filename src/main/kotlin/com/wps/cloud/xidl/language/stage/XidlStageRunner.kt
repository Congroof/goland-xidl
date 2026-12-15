package com.wps.cloud.xidl.language.stage

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.configurations.PathEnvironmentVariableUtil
import com.intellij.execution.executors.DefaultRunExecutor
import com.intellij.execution.filters.TextConsoleBuilderFactory
import com.intellij.execution.process.OSProcessHandler
import com.intellij.execution.process.ProcessAdapter
import com.intellij.execution.process.ProcessEvent
import com.intellij.execution.ui.ConsoleViewContentType
import com.intellij.execution.ui.RunContentDescriptor
import com.intellij.execution.ui.RunContentManager
import com.intellij.notification.NotificationAction
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.testFramework.LightVirtualFile
import com.intellij.util.execution.ParametersListUtil
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

/**
 * `stage` CLI 执行引擎：
 * - 自动定位 `stage` 二进制（自定义设置 -> PATH -> GOBIN / GOPATH/bin -> ~/go/bin -> Homebrew / /usr/local/bin）；
 * - 自动推断服务根目录（包含 `spec/<name>.xidl` 的目录）；
 * - 异步执行 `stage check / gen / genmodule / gensingle / gendao / gensdk / gencomm / i18n extract`
 *   并在 Run 窗口展示带可点击 `.xidl:line:col` 错误链接的输出；
 * - 执行 `stage play` 并将生成的 OpenAPI YAML 实时在只读编辑器标签页中打开预览。
 */
object XidlStageRunner {

    private const val NOTIFICATION_GROUP_ID = "Xidl Stage"

    fun findStageBinary(
        configuredPath: String = XidlStageSettings.getInstance().stageBinaryPath,
    ): String? {
        val trimmed = configuredPath.trim()
        if (trimmed.isNotEmpty()) {
            val file = File(trimmed)
            if (file.isFile && file.canExecute()) return file.absolutePath
            // 支持用户直接填命令名（通过 PATH 解析）
            PathEnvironmentVariableUtil.findInPath(trimmed)?.let { return it.absolutePath }
            return null
        }

        PathEnvironmentVariableUtil.findInPath("stage")?.let { return it.absolutePath }

        val candidates = mutableListOf<File>()
        System.getenv("GOBIN")?.takeIf { it.isNotBlank() }?.let {
            candidates.add(File(it, "stage"))
        }
        System.getenv("GOPATH")?.takeIf { it.isNotBlank() }?.let { gopath ->
            for (entry in gopath.split(File.pathSeparatorChar)) {
                if (entry.isNotBlank()) {
                    candidates.add(File(File(entry, "bin"), "stage"))
                }
            }
        }
        val home = System.getProperty("user.home")
        if (!home.isNullOrBlank()) {
            candidates.add(File(home, "go/bin/stage"))
        }
        candidates.add(File("/opt/homebrew/bin/stage"))
        candidates.add(File("/usr/local/bin/stage"))

        return candidates.firstOrNull { it.isFile && it.canExecute() }?.absolutePath
    }

    /**
     * 推断 `stage` 命令的工作目录（包含 `spec/` 子目录的服务/模块根目录）。
     */
    fun resolveStageRootDir(project: Project, contextFile: VirtualFile?): VirtualFile? {
        var dir = when {
            contextFile == null -> project.guessProjectDir()
            contextFile.isDirectory -> contextFile
            else -> contextFile.parent
        }

        // 1. 向上查找名为 `spec` 的目录，其父目录即为 stage 项目根
        var cur = dir
        var steps = 0
        while (cur != null && steps < 12) {
            if (cur.name == "spec" && cur.parent != null) {
                return cur.parent
            }
            cur = cur.parent
            steps++
        }

        // 2. 向上查找包含 `spec/` 子目录且其中存在 `.xidl` 文件的目录
        cur = dir
        steps = 0
        while (cur != null && steps < 12) {
            val specDir = cur.findChild("spec")
            if (specDir != null && specDir.isDirectory &&
                specDir.children.any { !it.isDirectory && it.extension.equals("xidl", ignoreCase = true) }
            ) {
                return cur
            }
            cur = cur.parent
            steps++
        }

        return project.guessProjectDir() ?: dir
    }

    fun buildCommandLine(
        binary: String,
        subcommand: List<String>,
        workDirPath: String,
        extraArgs: List<String> = emptyList(),
    ): GeneralCommandLine {
        val cmd = GeneralCommandLine()
            .withExePath(binary)
            .withParameters(subcommand)
            .withWorkDirectory(workDirPath)
            .withCharset(StandardCharsets.UTF_8)
            .withParentEnvironmentType(GeneralCommandLine.ParentEnvironmentType.CONSOLE)
        if (extraArgs.isNotEmpty()) {
            cmd.addParameters(extraArgs)
        }
        return cmd
    }

    fun runCommand(
        project: Project,
        title: String,
        subcommand: List<String>,
        contextFile: VirtualFile?,
        appendExtraArgs: Boolean = false,
    ) {
        ApplicationManager.getApplication().invokeAndWait {
            FileDocumentManager.getInstance().saveAllDocuments()
        }

        val settings = XidlStageSettings.getInstance()
        val binary = findStageBinary(settings.stageBinaryPath)
        if (binary == null) {
            notifyMissingStageBinary(project)
            return
        }

        val workDir = resolveStageRootDir(project, contextFile)
        val workDirPath = workDir?.path ?: project.basePath
        if (workDirPath.isNullOrBlank()) {
            notify(project, title, "无法确定工作目录，请先打开包含 spec/*.xidl 的项目。", NotificationType.ERROR)
            return
        }

        val extraArgs = if (appendExtraArgs && settings.extraArgs.isNotBlank()) {
            ParametersListUtil.parse(settings.extraArgs)
        } else {
            emptyList()
        }

        val cmdLine = buildCommandLine(binary, subcommand, workDirPath, extraArgs)
        val consoleBuilder = TextConsoleBuilderFactory.getInstance().createBuilder(project)
        val consoleView = consoleBuilder.console
        consoleView.addMessageFilter(XidlConsoleFilter(project, workDir))

        val processHandler = try {
            OSProcessHandler(cmdLine)
        } catch (e: Exception) {
            consoleView.dispose()
            notify(project, title, "启动 stage 失败: ${e.message}", NotificationType.ERROR)
            return
        }

        consoleView.attachToProcess(processHandler)
        consoleView.print("$ ${cmdLine.commandLineString}\n", ConsoleViewContentType.SYSTEM_OUTPUT)

        val descriptor = RunContentDescriptor(consoleView, processHandler, consoleView.component, title)
        val executor = DefaultRunExecutor.getRunExecutorInstance()
        RunContentManager.getInstance(project).showRunContent(executor, descriptor)

        processHandler.addProcessListener(object : ProcessAdapter() {
            override fun processTerminated(event: ProcessEvent) {
                if (settings.autoRefreshAfterGen) {
                    VirtualFileManager.getInstance().asyncRefresh(null)
                }
            }
        })
        processHandler.startNotify()
    }

    /**
     * 执行 `stage play --xidl 2.0`，将当前 `.xidl` 内容通过 stdin 传入，
     * 捕获 OpenAPI YAML 输出并在只读编辑器标签页中打开实时预览。
     */
    fun runPlayPreview(project: Project, xidlFile: VirtualFile) {
        ApplicationManager.getApplication().invokeAndWait {
            FileDocumentManager.getInstance().saveAllDocuments()
        }

        val settings = XidlStageSettings.getInstance()
        val binary = findStageBinary(settings.stageBinaryPath)
        if (binary == null) {
            notifyMissingStageBinary(project)
            return
        }

        val xidlText = try {
            String(xidlFile.contentsToByteArray(), StandardCharsets.UTF_8)
        } catch (e: Exception) {
            notify(project, "Stage Play OpenAPI 预览", "读取文件失败: ${e.message}", NotificationType.ERROR)
            return
        }

        val workDirPath = resolveStageRootDir(project, xidlFile)?.path
            ?: xidlFile.parent?.path
            ?: project.basePath
            ?: "."

        ProgressManager.getInstance().run(object : Task.Backgroundable(project, "运行 stage play 生成 OpenAPI 预览...", true) {
            override fun run(indicator: ProgressIndicator) {
                indicator.isIndeterminate = true
                val cmdLine = buildCommandLine(binary, listOf("play", "--xidl", "2.0"), workDirPath)
                val result = executeWithStdin(cmdLine, xidlText, timeoutSeconds = 30)
                if (result.exitCode != 0) {
                    val detail = (result.stderr.ifBlank { result.stdout }).trim()
                    notify(
                        project,
                        "Stage Play 预览失败 (exit ${result.exitCode})",
                        detail.ifBlank { "未知错误" },
                        NotificationType.ERROR,
                    )
                    return
                }

                // stage/core/stage.go:857 将 OpenAPI YAML 输出到 stderr，兼容 stdout 兜底
                val yaml = extractOpenApiYaml(result.stderr, result.stdout)
                if (yaml.isBlank()) {
                    notify(
                        project,
                        "Stage Play OpenAPI 预览",
                        "stage play 未生成任何 OpenAPI 内容（请确认文件包含 endpoints 或 schema 定义）。",
                        NotificationType.WARNING,
                    )
                    return
                }

                val previewFileName = "${xidlFile.nameWithoutExtension}.openapi.yaml"
                ApplicationManager.getApplication().invokeLater {
                    if (project.isDisposed) return@invokeLater
                    val virtualFile = LightVirtualFile(previewFileName, yaml).apply {
                        isWritable = false
                    }
                    FileEditorManager.getInstance(project).openFile(virtualFile, true)
                }
            }
        })
    }

    internal data class ProcessOutput(val exitCode: Int, val stdout: String, val stderr: String)

    internal fun executeWithStdin(
        cmdLine: GeneralCommandLine,
        stdinContent: String,
        timeoutSeconds: Long = 30,
    ): ProcessOutput {
        val process = cmdLine.createProcess()
        val stdoutBuf = StringBuilder()
        val stderrBuf = StringBuilder()

        val stdoutThread = Thread {
            process.inputStream.bufferedReader(StandardCharsets.UTF_8).use {
                stdoutBuf.append(it.readText())
            }
        }
        val stderrThread = Thread {
            process.errorStream.bufferedReader(StandardCharsets.UTF_8).use {
                stderrBuf.append(it.readText())
            }
        }
        stdoutThread.start()
        stderrThread.start()

        try {
            process.outputStream.bufferedWriter(StandardCharsets.UTF_8).use { writer ->
                writer.write(stdinContent)
                writer.flush()
            }
        } catch (_: Exception) {
            // 若子进程提前退出导致 broken pipe，继续收集 stderr 报错信息
        }

        val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
        if (!finished) {
            process.destroyForcibly()
            stdoutThread.join(1000)
            stderrThread.join(1000)
            return ProcessOutput(-1, stdoutBuf.toString(), "执行超时 (${timeoutSeconds}s)")
        }

        stdoutThread.join(2000)
        stderrThread.join(2000)
        return ProcessOutput(process.exitValue(), stdoutBuf.toString(), stderrBuf.toString())
    }

    internal fun extractOpenApiYaml(stderr: String, stdout: String): String {
        val primary = stderr.ifBlank { stdout }.trim()
        // 兼容 stage v1 `openapi:\n\n...` 前缀与 v2 直接输出的 YAML
        val marker = "openapi:\n\n"
        val idx = primary.indexOf(marker)
        return if (idx >= 0) primary.substring(idx + marker.length).trim() else primary
    }

    private fun notifyMissingStageBinary(project: Project) {
        val notification = NotificationGroupManager.getInstance()
            .getNotificationGroup(NOTIFICATION_GROUP_ID)
            .createNotification(
                "未找到 stage CLI",
                "未能从 PATH 或 GOPATH/bin 找到 stage 可执行文件，请在 Settings -> Tools -> Xidl Stage 中配置路径。",
                NotificationType.WARNING,
            )
        notification.addAction(
            NotificationAction.createSimple("打开 Xidl Stage 设置") {
                ShowSettingsUtil.getInstance().showSettingsDialog(project, XidlStageSettingsConfigurable::class.java)
                notification.expire()
            }
        )
        notification.notify(project)
    }

    private fun notify(project: Project, title: String, content: String, type: NotificationType) {
        NotificationGroupManager.getInstance()
            .getNotificationGroup(NOTIFICATION_GROUP_ID)
            .createNotification(title, content, type)
            .notify(project)
    }
}

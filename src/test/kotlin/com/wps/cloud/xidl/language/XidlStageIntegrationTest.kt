package com.wps.cloud.xidl.language

import com.intellij.execution.filters.OpenFileHyperlinkInfo
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.actionSystem.impl.SimpleDataContext
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.wps.cloud.xidl.language.stage.XidlConsoleFilter
import com.wps.cloud.xidl.language.stage.XidlStageActionGroup
import com.wps.cloud.xidl.language.stage.XidlStagePlayPreviewAction
import com.wps.cloud.xidl.language.stage.XidlStageRunner
import com.wps.cloud.xidl.language.stage.XidlStageSettings

/**
 * 支柱 4 全面测试：
 * - XidlConsoleFilter 解析 `<file>.xidl:<line>[:<col>]` 报错链接
 * - XidlStageSettings 持久化读写
 * - XidlStageRunner 根目录推断、命令行构造、OpenAPI YAML 提取与 stdin/stderr 管道执行
 * - Stage Action Group 与 Play Preview Action 的可见性控制
 */
class XidlStageIntegrationTest : BasePlatformTestCase() {

    fun testConsoleFilterParsesXidlErrorLinesWithAndWithoutColumn() {
        val specFile = myFixture.addFileToProject(
            "svc/spec/order.xidl",
            "version \"2.0\"\nschema Order {\n  id: int64\n}\n",
        )
        val svcRoot = specFile.virtualFile.parent.parent
        val filter = XidlConsoleFilter(project, svcRoot)

        val doc = com.intellij.openapi.fileEditor.FileDocumentManager.getInstance().getDocument(specFile.virtualFile)!!

        // 1. 带列号格式 `spec/order.xidl:3:5: syntax error`
        val line1 = "Error: spec/order.xidl:3:5: unexpected token\n"
        val res1 = filter.applyFilter(line1, line1.length)
        assertNotNull("Expected hyperlink result for line with col", res1)
        assertEquals(1, res1!!.resultItems.size)
        val item1 = res1.resultItems[0]
        assertEquals("spec/order.xidl:3:5", line1.substring(item1.highlightStartOffset, item1.highlightEndOffset))
        val link1 = item1.hyperlinkInfo as OpenFileHyperlinkInfo
        val desc1 = link1.descriptor!!
        assertEquals(specFile.virtualFile, desc1.file)
        assertEquals(doc.getLineStartOffset(2) + 4, desc1.offset) // line 3 (0-based 2), col 5 (0-based 4)

        // 2. 不带列号格式 `./spec/order.xidl:2: duplicate schema`
        val line2 = "./spec/order.xidl:2: duplicate schema\n"
        val res2 = filter.applyFilter(line2, 100 + line2.length)
        assertNotNull("Expected hyperlink result for line without col", res2)
        val item2 = res2!!.resultItems[0]
        assertEquals(100, item2.highlightStartOffset)
        val link2 = item2.hyperlinkInfo as OpenFileHyperlinkInfo
        val desc2 = link2.descriptor!!
        assertEquals(specFile.virtualFile, desc2.file)
        assertEquals(doc.getLineStartOffset(1), desc2.offset) // line 2 (0-based 1), col 1 (0-based 0)

        // 3. 普通无关输出不产生链接
        assertNull(filter.applyFilter("xidl syntax check passed\n", 25))
    }

    fun testStageSettingsPersistenceAndRunnerHelpers() {
        val settings = XidlStageSettings.getInstance()
        val oldBin = settings.stageBinaryPath
        val oldArgs = settings.extraArgs
        val oldRefresh = settings.autoRefreshAfterGen
        try {
            settings.stageBinaryPath = " /usr/local/bin/stage "
            settings.extraArgs = " --strict=false "
            settings.autoRefreshAfterGen = false

            assertEquals("/usr/local/bin/stage", settings.stageBinaryPath)
            assertEquals("--strict=false", settings.extraArgs)
            assertFalse(settings.autoRefreshAfterGen)

            val reloaded = XidlStageSettings()
            reloaded.loadState(settings.state.copy())
            assertEquals("/usr/local/bin/stage", reloaded.stageBinaryPath)
            assertEquals("--strict=false", reloaded.extraArgs)
            assertFalse(reloaded.autoRefreshAfterGen)
        } finally {
            settings.stageBinaryPath = oldBin
            settings.extraArgs = oldArgs
            settings.autoRefreshAfterGen = oldRefresh
        }

        // 根目录推断：从 svc/spec/sub/api.xidl 应向上定位到 svc/
        val nested = myFixture.addFileToProject("svc/spec/sub/api.xidl", "schema A {}\n")
        val root = XidlStageRunner.resolveStageRootDir(project, nested.virtualFile)
        assertEquals("svc", root?.name)

        // 命令行构造
        val cmd = XidlStageRunner.buildCommandLine(
            binary = "/usr/local/bin/stage",
            subcommand = listOf("genmodule"),
            workDirPath = "/tmp/svc",
            extraArgs = listOf("--strict=false", "--good-case-type"),
        )
        assertEquals("/usr/local/bin/stage", cmd.exePath)
        assertEquals(listOf("genmodule", "--strict=false", "--good-case-type"), cmd.parametersList.parameters)

        // OpenAPI YAML 提取（兼容 v2 直接 stderr 与 v1 `openapi:\n\n` 前缀）
        assertEquals(
            "swagger: \"2.0\"\ninfo:\n  title: demo",
            XidlStageRunner.extractOpenApiYaml("swagger: \"2.0\"\ninfo:\n  title: demo\n", ""),
        )
        assertEquals(
            "openapi: 3.0.0",
            XidlStageRunner.extractOpenApiYaml("xidl:\n\nschema A {}\nopenapi:\n\nopenapi: 3.0.0\n", ""),
        )

        // stdin -> stderr 管道执行验证（用跨平台 /bin/sh 模拟 `stage play` 读 stdin 写 stderr）
        val shCmd = XidlStageRunner.buildCommandLine(
            binary = "/bin/sh",
            subcommand = listOf("-c", "cat >&2"),
            workDirPath = System.getProperty("java.io.tmpdir"),
        )
        val out = XidlStageRunner.executeWithStdin(shCmd, "swagger: \"2.0\"\n", timeoutSeconds = 10)
        assertEquals(0, out.exitCode)
        assertEquals("swagger: \"2.0\"\n", out.stderr)
    }

    fun testStageActionVisibility() {
        val xidlFile = myFixture.addFileToProject("app/spec/app.xidl", "version \"2.0\"\n")
        val txtFile = myFixture.addFileToProject("app/notes.txt", "hello")

        val group = XidlStageActionGroup()
        val playAction = XidlStagePlayPreviewAction()

        val xidlEvent = createActionEvent(xidlFile.virtualFile, "EditorPopupMenu")
        group.update(xidlEvent)
        assertTrue("Stage menu should be visible on .xidl file", xidlEvent.presentation.isEnabledAndVisible)
        playAction.update(xidlEvent)
        assertTrue("Stage Play preview should be enabled on .xidl file", xidlEvent.presentation.isEnabledAndVisible)

        val txtEvent = createActionEvent(txtFile.virtualFile, "EditorPopupMenu")
        group.update(txtEvent)
        assertFalse("Stage menu should be hidden on unrelated .txt file in editor popup", txtEvent.presentation.isEnabledAndVisible)
        playAction.update(txtEvent)
        assertFalse("Stage Play preview should be hidden on .txt file", txtEvent.presentation.isEnabledAndVisible)

        val toolsEvent = createActionEvent(txtFile.virtualFile, "ToolsMenu")
        group.update(toolsEvent)
        assertTrue("Stage menu should always be visible in ToolsMenu", toolsEvent.presentation.isEnabledAndVisible)
    }

    private fun createActionEvent(file: com.intellij.openapi.vfs.VirtualFile, place: String): AnActionEvent {
        val dataContext: DataContext = SimpleDataContext.builder()
            .add(CommonDataKeys.PROJECT, project)
            .add(CommonDataKeys.VIRTUAL_FILE, file)
            .build()
        return AnActionEvent.createFromDataContext(place, null, dataContext)
    }
}

package com.wps.cloud.xidl.language.stage

import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.vfs.VirtualFile
import javax.swing.Icon

/**
 * 编辑器右键菜单、项目视图右键菜单与 Tools 菜单中的 `Xidl Stage` 子菜单组。
 */
class XidlStageActionGroup : DefaultActionGroup() {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        val project = e.project
        if (project == null) {
            e.presentation.isEnabledAndVisible = false
            return
        }
        val file = e.getData(CommonDataKeys.VIRTUAL_FILE)
        val isToolsMenu = e.place == "MainMenu" || e.place == "ToolsMenu"
        val isXidlContext = file == null ||
            file.extension.equals("xidl", ignoreCase = true) ||
            file.isDirectory && (file.name == "spec" || file.findChild("spec") != null)
        e.presentation.isEnabledAndVisible = isToolsMenu || isXidlContext
    }
}

abstract class BaseXidlStageCommandAction(
    text: String,
    description: String,
    icon: Icon,
    private val title: String,
    private val subcommand: List<String>,
    private val appendExtraArgs: Boolean = false,
) : AnAction(text, description, icon) {

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        e.presentation.isEnabledAndVisible = e.project != null
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val file = e.getData(CommonDataKeys.VIRTUAL_FILE)
        XidlStageRunner.runCommand(
            project = project,
            title = title,
            subcommand = subcommand,
            contextFile = file,
            appendExtraArgs = appendExtraArgs,
        )
    }
}

class XidlStageCheckAction : BaseXidlStageCommandAction(
    text = "Stage Check (语法与语义校验)",
    description = "运行 stage check 校验当前项目的 XIDL 语法",
    icon = AllIcons.Actions.Compile,
    title = "stage check",
    subcommand = listOf("check"),
)

class XidlStageGenAction : BaseXidlStageCommandAction(
    text = "Stage Gen (生成服务代码)",
    description = "运行 stage gen 生成服务端 Go 代码",
    icon = AllIcons.Actions.Execute,
    title = "stage gen",
    subcommand = listOf("gen"),
    appendExtraArgs = true,
)

class XidlStageGenModuleAction : BaseXidlStageCommandAction(
    text = "Stage GenModule (生成模块代码)",
    description = "运行 stage genmodule 生成模块架构代码",
    icon = AllIcons.Actions.Execute,
    title = "stage genmodule",
    subcommand = listOf("genmodule"),
    appendExtraArgs = true,
)

class XidlStageGenSingleAction : BaseXidlStageCommandAction(
    text = "Stage GenSingle (生成单服务代码)",
    description = "运行 stage gensingle 生成单服务架构代码",
    icon = AllIcons.Actions.Execute,
    title = "stage gensingle",
    subcommand = listOf("gensingle"),
    appendExtraArgs = true,
)

class XidlStageGenDaoAction : BaseXidlStageCommandAction(
    text = "Stage GenDao (生成 DAO 代码)",
    description = "运行 stage gendao 生成数据库表与 DAO 代码",
    icon = AllIcons.Nodes.DataTables,
    title = "stage gendao",
    subcommand = listOf("gendao"),
    appendExtraArgs = true,
)

class XidlStageGenSdkAction : BaseXidlStageCommandAction(
    text = "Stage GenSDK (生成客户端 SDK)",
    description = "运行 stage gensdk 生成客户端 SDK 代码",
    icon = AllIcons.Nodes.PpLib,
    title = "stage gensdk",
    subcommand = listOf("gensdk"),
    appendExtraArgs = true,
)

class XidlStageGenCommAction : BaseXidlStageCommandAction(
    text = "Stage GenComm (生成公共层代码)",
    description = "运行 stage gencomm 生成公共模块代码",
    icon = AllIcons.Nodes.Module,
    title = "stage gencomm",
    subcommand = listOf("gencomm"),
    appendExtraArgs = true,
)

class XidlStageI18nExtractAction : BaseXidlStageCommandAction(
    text = "Stage i18n Extract (提取国际化文案)",
    description = "运行 stage i18n extract . 提取项目国际化文案",
    icon = AllIcons.Nodes.ResourceBundle,
    title = "stage i18n extract",
    subcommand = listOf("i18n", "extract", "."),
)

class XidlStagePlayPreviewAction : AnAction(
    "Stage Play (预览 OpenAPI YAML)",
    "运行 stage play 实时转换当前 .xidl 文件并在编辑器中预览 OpenAPI YAML",
    AllIcons.Actions.Preview,
) {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        val project = e.project
        val file = findCurrentXidlFile(e)
        e.presentation.isEnabledAndVisible = project != null && file != null
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val file = findCurrentXidlFile(e) ?: return
        XidlStageRunner.runPlayPreview(project, file)
    }

    private fun findCurrentXidlFile(e: AnActionEvent): VirtualFile? {
        val file = e.getData(CommonDataKeys.VIRTUAL_FILE) ?: return null
        return if (!file.isDirectory && file.extension.equals("xidl", ignoreCase = true)) file else null
    }
}

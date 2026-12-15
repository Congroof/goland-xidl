package com.wps.cloud.xidl.language.stage

import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.options.Configurable
import com.intellij.openapi.ui.TextFieldWithBrowseButton
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBTextField
import com.intellij.util.ui.FormBuilder
import java.awt.BorderLayout
import javax.swing.JComponent
import javax.swing.JPanel

/**
 * IDE 设置面板：`Settings -> Tools -> Xidl Stage`。
 */
class XidlStageSettingsConfigurable : Configurable {

    private var binaryField: TextFieldWithBrowseButton? = null
    private var extraArgsField: JBTextField? = null
    private var autoRefreshCheckBox: JBCheckBox? = null
    private var detectedLabel: JBLabel? = null

    override fun getDisplayName(): String = "Xidl Stage"

    override fun createComponent(): JComponent {
        val bin = TextFieldWithBrowseButton().apply {
            addBrowseFolderListener(
                "选择 stage 可执行文件",
                "留空将自动从 PATH / GOPATH / ~/go/bin 中查找 stage",
                null,
                FileChooserDescriptorFactory.createSingleFileNoJarsDescriptor(),
            )
        }
        val args = JBTextField()
        val refresh = JBCheckBox("代码生成完成后自动刷新项目文件树 (VFS)")
        val detected = JBLabel()

        binaryField = bin
        extraArgsField = args
        autoRefreshCheckBox = refresh
        detectedLabel = detected

        reset()

        val form = FormBuilder.createFormBuilder()
            .addLabeledComponent("stage 可执行文件路径:", bin, 1, false)
            .addComponentToRightColumn(detected, 1)
            .addLabeledComponent("生成命令附加参数:", args, 1, false)
            .addComponentToRightColumn(JBLabel("示例: --strict=false 或 --good-case-type"), 1)
            .addComponent(refresh, 1)
            .addComponentFillVertically(JPanel(), 0)
            .panel

        return JPanel(BorderLayout()).apply {
            add(form, BorderLayout.NORTH)
        }
    }

    override fun isModified(): Boolean {
        val settings = XidlStageSettings.getInstance()
        return (binaryField?.text?.trim().orEmpty() != settings.stageBinaryPath) ||
            (extraArgsField?.text?.trim().orEmpty() != settings.extraArgs) ||
            (autoRefreshCheckBox?.isSelected != settings.autoRefreshAfterGen)
    }

    override fun apply() {
        val settings = XidlStageSettings.getInstance()
        settings.stageBinaryPath = binaryField?.text?.trim().orEmpty()
        settings.extraArgs = extraArgsField?.text?.trim().orEmpty()
        settings.autoRefreshAfterGen = autoRefreshCheckBox?.isSelected ?: true
        updateDetectedLabel()
    }

    override fun reset() {
        val settings = XidlStageSettings.getInstance()
        binaryField?.text = settings.stageBinaryPath
        extraArgsField?.text = settings.extraArgs
        autoRefreshCheckBox?.isSelected = settings.autoRefreshAfterGen
        updateDetectedLabel()
    }

    override fun disposeUIResources() {
        binaryField = null
        extraArgsField = null
        autoRefreshCheckBox = null
        detectedLabel = null
    }

    private fun updateDetectedLabel() {
        val configured = binaryField?.text?.trim().orEmpty()
        val resolved = XidlStageRunner.findStageBinary(configured)
        detectedLabel?.text = if (resolved != null) {
            "当前生效路径: $resolved"
        } else {
            "未自动检测到 stage，请安装到 PATH 或手动指定路径"
        }
    }
}

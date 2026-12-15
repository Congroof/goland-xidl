package com.wps.cloud.xidl.language.marker

import com.intellij.codeInsight.daemon.RelatedItemLineMarkerInfo
import com.intellij.codeInsight.daemon.RelatedItemLineMarkerProvider
import com.intellij.codeInsight.navigation.NavigationGutterIconBuilder
import com.intellij.icons.AllIcons
import com.intellij.openapi.editor.markup.GutterIconRenderer
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.wps.cloud.xidl.language.XidlFileType
import com.wps.cloud.xidl.language.navigation.XidlGoCodeNavigator
import com.wps.cloud.xidl.language.navigation.XidlPresentationUtil

/**
 * Go → XIDL 反向 Gutter 导航（零 Go 插件编译期依赖，通过 `xidl-go.xml` optional dependency 在 GoLand 中自动激活）：
 *  1. 在 `modules/impl/http/`、`services/`、`endpoints/`、`schemas/`、`dao/`、`external/`、`middlewares/`、`cmds/`、
 *     `interceptors/` 下的 Go 文件 `package` 关键字处显示图标，一键跳回 `.xidl` 定义；
 *  2. 在带 `// @x-hookable` 注释的方法处显示图标，一键跳转到生成的 `js_extension_4_<snake>_autogen.go`。
 */
class XidlGoReverseLineMarkerProvider : RelatedItemLineMarkerProvider() {

    override fun collectNavigationMarkers(
        element: PsiElement,
        result: MutableCollection<in RelatedItemLineMarkerInfo<*>>,
    ) {
        val file = element.containingFile ?: return
        val vFile = file.originalFile.virtualFile ?: file.virtualFile ?: return
        if (vFile.extension != "go") return

        // 1. // @x-hookable 注释 → 跳转至 js_extension_4_<snake>_autogen.go
        if (element is PsiComment && element.text.contains("@x-hookable")) {
            val funcName = extractFollowingGoFuncName(file.text, element.textRange.endOffset) ?: return
            val hookFile = XidlGoCodeNavigator.findHookAutogenFile(element.project, vFile, funcName) ?: return
            val relPath = XidlPresentationUtil.relativePath(element.project, hookFile.virtualFile)
            result.add(
                NavigationGutterIconBuilder
                    .create(AllIcons.Gutter.ImplementedMethod)
                    .setTarget(hookFile)
                    .setTooltipText("跳转到 hook 生成文件: $relPath")
                    .setAlignment(GutterIconRenderer.Alignment.RIGHT)
                    .setPopupTitle("@x-hookable 生成代码")
                    .createLineMarkerInfo(element)
            )
            return
        }

        // 2. 文件首处的 `package` 关键字 leaf（每文件仅触发一次，开销极低）→ 跳回 .xidl 定义
        if (element.firstChild == null && element.text == "package") {
            val xidlTargets = XidlGoCodeNavigator.findXidlTargetsForGoFile(element.project, vFile)
            if (xidlTargets.isEmpty()) return
            val tooltip = if (xidlTargets.size == 1) {
                val targetFile = xidlTargets[0].containingFile?.virtualFile
                val rel = targetFile?.let { XidlPresentationUtil.relativePath(element.project, it) } ?: ""
                "跳转到 XIDL 定义: $rel"
            } else {
                "跳转到 XIDL 定义 (${xidlTargets.size} 处)"
            }
            result.add(
                NavigationGutterIconBuilder
                    .create(XidlFileType.INSTANCE.icon)
                    .setTargets(xidlTargets)
                    .setTooltipText(tooltip)
                    .setAlignment(GutterIconRenderer.Alignment.RIGHT)
                    .setPopupTitle("跳转到 XIDL 定义")
                    .createLineMarkerInfo(element)
            )
        }
    }

    companion object {
        private val GO_FUNC_DECL_REGEX = Regex("""^\s*(?://[^\n]*\n\s*)*func\s+(?:\([^)]*\)\s*)?([A-Za-z_][A-Za-z0-9_]*)\s*\(""")

        fun extractFollowingGoFuncName(fileText: String, fromOffset: Int): String? {
            if (fromOffset < 0 || fromOffset >= fileText.length) return null
            val tail = fileText.substring(fromOffset, minOf(fileText.length, fromOffset + 512))
            return GO_FUNC_DECL_REGEX.find(tail)?.groupValues?.get(1)
        }
    }
}

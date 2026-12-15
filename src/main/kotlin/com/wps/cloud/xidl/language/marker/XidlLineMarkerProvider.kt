package com.wps.cloud.xidl.language.marker

import com.intellij.codeInsight.daemon.RelatedItemLineMarkerInfo
import com.intellij.codeInsight.daemon.RelatedItemLineMarkerProvider
import com.intellij.codeInsight.navigation.NavigationGutterIconBuilder
import com.intellij.icons.AllIcons
import com.intellij.openapi.editor.markup.GutterIconRenderer
import com.intellij.psi.PsiElement
import com.wps.cloud.xidl.language.navigation.XidlGoCodeNavigator
import com.wps.cloud.xidl.language.navigation.XidlPresentationUtil
import com.wps.cloud.xidl.language.psi.XidlAnnoString
import com.wps.cloud.xidl.language.psi.XidlCmdName
import com.wps.cloud.xidl.language.psi.XidlCmdObject
import com.wps.cloud.xidl.language.psi.XidlFuncDeclaration
import com.wps.cloud.xidl.language.psi.XidlFuncName
import com.wps.cloud.xidl.language.psi.XidlInterceptorItem
import com.wps.cloud.xidl.language.psi.XidlMiddlewareName
import com.wps.cloud.xidl.language.psi.XidlMiddlewareObject
import com.wps.cloud.xidl.language.psi.XidlOperation
import com.wps.cloud.xidl.language.psi.XidlSchemaName
import com.wps.cloud.xidl.language.psi.XidlTypes
import com.wps.cloud.xidl.language.psi.impl.XidlPsiImplUtil

/**
 * XIDL → Go 多目标 Gutter 图标导航提供者（后台慢通道执行，所有图标严格挂在 leaf token 上）：
 *  - operation `@name "xxx"` → `modules/impl/http/`、`services/`、`endpoints/`、`httpdef/`、单测等 Go 文件
 *  - `func` / `xapi` → `modules/impl/core/` 实现、`core_api.go`、`external/`、单测
 *  - `schema` → `schemas/`、`dao/`、`db/` Go 文件
 *  - `middleware` → `middlewares/<name>.go`
 *  - `cmd` → `cmds/<name>_handler.go` / `cmds/<name>.go`
 *  - `interceptors` → `interceptors/<name>_inter_impl.go` / `_inter_schema.go`
 */
class XidlLineMarkerProvider : RelatedItemLineMarkerProvider() {

    override fun collectNavigationMarkers(
        element: PsiElement,
        result: MutableCollection<in RelatedItemLineMarkerInfo<*>>,
    ) {
        val elementType = element.node?.elementType ?: return
        if (elementType != XidlTypes.STRING_LITERAL && elementType != XidlTypes.IDENTIFIER) return

        val currentFile = element.containingFile?.originalFile?.virtualFile
            ?: element.containingFile?.virtualFile
            ?: return

        when (val parent = element.parent) {
            is XidlAnnoString -> {
                if (parent.parent !is XidlOperation) return
                val prev = XidlPsiImplUtil.prevNonTriviaSibling(parent) ?: return
                if (prev.node?.elementType != XidlTypes.SINGLE_PARAM_ANNOTATION || prev.text != "@name") return
                val opName = XidlPsiImplUtil.unquote(parent.text)
                val targets = XidlGoCodeNavigator.findOperationTargets(element.project, currentFile, opName)
                addMarker(element, targets, "@name \"$opName\" 对应的 Go 文件", result)
            }
            is XidlFuncName -> {
                val funcDecl = parent.parent as? XidlFuncDeclaration ?: return
                val targets = XidlGoCodeNavigator.findFuncTargets(element.project, currentFile, funcDecl)
                addMarker(element, targets, "${parent.name} 对应的 Go 实现与接口", result)
            }
            is XidlSchemaName -> {
                val schemaName = parent.name.orEmpty()
                if (schemaName.isBlank()) return
                val targets = XidlGoCodeNavigator.findSchemaTargets(element.project, currentFile, schemaName)
                addMarker(element, targets, "schema $schemaName 对应的 Go 代码", result)
            }
            is XidlMiddlewareName -> {
                val mwObj = parent.parent as? XidlMiddlewareObject ?: return
                val targets = XidlGoCodeNavigator.findMiddlewareTargets(element.project, currentFile, mwObj)
                addMarker(element, targets, "middleware ${parent.name} 对应的 Go 实现", result)
            }
            is XidlCmdName -> {
                val cmdObj = parent.parent as? XidlCmdObject ?: return
                val targets = XidlGoCodeNavigator.findCmdTargets(element.project, currentFile, cmdObj)
                addMarker(element, targets, "cmd ${parent.name} 对应的 Go 代码", result)
            }
            is XidlInterceptorItem -> {
                val spec = XidlPsiImplUtil.unquote(parent.text)
                val targets = XidlGoCodeNavigator.findInterceptorTargets(element.project, currentFile, spec)
                addMarker(element, targets, "interceptor $spec 对应的 Go 实现", result)
            }
        }
    }

    private fun addMarker(
        leaf: PsiElement,
        targets: List<PsiElement>,
        popupTitle: String,
        result: MutableCollection<in RelatedItemLineMarkerInfo<*>>,
    ) {
        if (targets.isEmpty()) return
        val tooltip = if (targets.size == 1) {
            val vFile = targets[0].containingFile?.virtualFile
            val path = if (vFile != null) XidlPresentationUtil.relativePath(leaf.project, vFile) else targets[0].toString()
            "跳转到实现: $path"
        } else {
            "跳转到实现 (${targets.size} 个目标)"
        }
        val info = NavigationGutterIconBuilder
            .create(AllIcons.Gutter.ImplementedMethod)
            .setTargets(targets)
            .setTooltipText(tooltip)
            .setAlignment(GutterIconRenderer.Alignment.RIGHT)
            .setPopupTitle(popupTitle)
            .createLineMarkerInfo(leaf)
        result.add(info)
    }
}

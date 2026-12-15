package com.wps.cloud.xidl.language.navigation

import com.intellij.icons.AllIcons
import com.intellij.navigation.ChooseByNameContributorEx
import com.intellij.navigation.ItemPresentation
import com.intellij.navigation.NavigationItem
import com.intellij.psi.NavigatablePsiElement
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.util.Processor
import com.intellij.util.indexing.FindSymbolParameters
import com.intellij.util.indexing.IdFilter
import com.wps.cloud.xidl.language.psi.XidlCmdObject
import com.wps.cloud.xidl.language.psi.XidlFuncDeclaration
import com.wps.cloud.xidl.language.psi.XidlOperation
import com.wps.cloud.xidl.language.psi.XidlTypes
import com.wps.cloud.xidl.language.psi.impl.XidlPsiImplUtil
import com.wps.cloud.xidl.language.reference.XidlUtil
import javax.swing.Icon

/**
 * 全局符号搜索（`Cmd+Opt+O` / `Ctrl+Alt+Shift+N`）：
 * 支持跨文件秒搜所有 `schema`、HTTP `operation`（按 `@name`、URL 路径、甚至 `@summary`）、
 * `func` / `xapi`、`middleware`、`tag` 与 `cmd`。
 */
class XidlChooseByNameContributor : ChooseByNameContributorEx {

    override fun processNames(
        processor: Processor<in String>,
        scope: GlobalSearchScope,
        filter: IdFilter?,
    ) {
        val project = scope.project ?: return
        val index = XidlUtil.getProjectIndex(project)
        val emitted = HashSet<String>()

        fun emit(name: String?) {
            if (!name.isNullOrBlank() && emitted.add(name)) {
                processor.process(name)
            }
        }

        index.schemas.keys.forEach(::emit)
        index.funcs.keys.forEach(::emit)
        index.middlewares.keys.forEach(::emit)
        index.tags.keys.forEach(::emit)
        index.cmds.forEach { emit(it.cmdName?.name) }
        for (op in index.operations) {
            emit(XidlPsiImplUtil.findSingleParamAnnoValue(op.annoStringList, "@name"))
            emit(XidlPsiImplUtil.extractOperationPath(op))
            emit(XidlPsiImplUtil.findSingleParamAnnoValue(op.annoStringList, "@summary"))
        }
    }

    override fun processElementsWithName(
        name: String,
        processor: Processor<in NavigationItem>,
        parameters: FindSymbolParameters,
    ) {
        val project = parameters.project
        val scope = parameters.searchScope
        val index = XidlUtil.getProjectIndex(project)

        fun inScope(el: com.intellij.psi.PsiElement): Boolean {
            val vFile = el.containingFile?.virtualFile ?: return true
            return scope.contains(vFile)
        }

        index.schemas[name]?.forEach { if (inScope(it) && !processor.process(it)) return }
        index.middlewares[name]?.forEach { if (inScope(it) && !processor.process(it)) return }
        index.tags[name]?.forEach { if (inScope(it) && !processor.process(it)) return }
        index.funcs[name]?.forEach { decl ->
            if (inScope(decl) && !processor.process(XidlFuncNavigationItem(decl))) return
        }
        index.cmds.forEach { cmd ->
            if (cmd.cmdName?.name == name && inScope(cmd)) {
                val cmdNameEl = cmd.cmdName ?: return@forEach
                if (!processor.process(cmdNameEl)) return
            }
        }
        for (op in index.operations) {
            if (!inScope(op)) continue
            val opName = XidlPsiImplUtil.findSingleParamAnnoValue(op.annoStringList, "@name")
            val opPath = XidlPsiImplUtil.extractOperationPath(op)
            val opSummary = XidlPsiImplUtil.findSingleParamAnnoValue(op.annoStringList, "@summary")
            if (name == opName || name == opPath || name == opSummary) {
                if (!processor.process(XidlOperationNavigationItem(op, name))) return
            }
        }
    }
}

private class XidlOperationNavigationItem(
    private val op: XidlOperation,
    private val matchedKey: String,
) : NavigationItem {
    override fun getName(): String = matchedKey

    override fun getPresentation(): ItemPresentation = object : ItemPresentation {
        override fun getPresentableText(): String {
            val method = op.httpMethod.text.uppercase()
            val path = XidlPsiImplUtil.extractOperationPath(op)
            val opName = XidlPsiImplUtil.findSingleParamAnnoValue(op.annoStringList, "@name")
            val summary = XidlPsiImplUtil.findSingleParamAnnoValue(op.annoStringList, "@summary")
            return buildString {
                append(method).append(' ').append(path)
                if (!opName.isNullOrBlank()) append(" [").append(opName).append(']')
                if (!summary.isNullOrBlank()) append(" — ").append(summary)
            }
        }

        override fun getLocationString(): String? {
            val vFile = op.containingFile?.virtualFile ?: return null
            return "(${XidlPresentationUtil.relativePath(op.project, vFile)})"
        }

        override fun getIcon(unused: Boolean): Icon = AllIcons.Nodes.Method
    }

    override fun navigate(requestFocus: Boolean) {
        (op as? NavigatablePsiElement)?.navigate(requestFocus)
    }

    override fun canNavigate(): Boolean = (op as? NavigatablePsiElement)?.canNavigate() == true

    override fun canNavigateToSource(): Boolean = (op as? NavigatablePsiElement)?.canNavigateToSource() == true
}

private class XidlFuncNavigationItem(
    private val decl: XidlFuncDeclaration,
) : NavigationItem {
    override fun getName(): String = decl.funcName?.name.orEmpty()

    override fun getPresentation(): ItemPresentation = object : ItemPresentation {
        override fun getPresentableText(): String {
            val kind = decl.node.findChildByType(XidlTypes.KEYWORD)?.text ?: "func"
            return "$kind ${decl.funcName?.name.orEmpty()}"
        }

        override fun getLocationString(): String? {
            val vFile = decl.containingFile?.virtualFile ?: return null
            return "(${XidlPresentationUtil.relativePath(decl.project, vFile)})"
        }

        override fun getIcon(unused: Boolean): Icon = AllIcons.Nodes.Function
    }

    override fun navigate(requestFocus: Boolean) {
        (decl as? NavigatablePsiElement)?.navigate(requestFocus)
    }

    override fun canNavigate(): Boolean = (decl as? NavigatablePsiElement)?.canNavigate() == true

    override fun canNavigateToSource(): Boolean = (decl as? NavigatablePsiElement)?.canNavigateToSource() == true
}

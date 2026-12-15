package com.wps.cloud.xidl.language.structure

import com.intellij.icons.AllIcons
import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.ide.util.treeView.smartTree.SortableTreeElement
import com.intellij.ide.util.treeView.smartTree.TreeElement
import com.intellij.navigation.ItemPresentation
import com.intellij.psi.NavigatablePsiElement
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import com.wps.cloud.xidl.language.XidlFileType
import com.wps.cloud.xidl.language.psi.XidlFile
import com.wps.cloud.xidl.language.psi.XidlFuncDeclaration
import com.wps.cloud.xidl.language.psi.XidlOperation
import com.wps.cloud.xidl.language.psi.XidlSchemaObject
import com.wps.cloud.xidl.language.psi.XidlTypes
import com.wps.cloud.xidl.language.psi.impl.XidlPsiImplUtil
import javax.swing.Icon

/**
 * Structure View 里的一个节点。
 *
 * - 文件根节点：展示文件名，子项为文件里所有 schema / operation / func / xapi；
 * - [XidlSchemaObject]：展示 `schema <Name>`；
 * - [XidlOperation]：展示 `METHOD <@summary> [<@name>]`，位置文本为规范化后的路径（多行路径参数折叠为 `{param}`）；
 * - [XidlFuncDeclaration]：按真实关键字展示 `func <name>` 或 `xapi <name>`。
 */
class XidlStructureViewElement(
    private val element: NavigatablePsiElement,
) : StructureViewTreeElement, SortableTreeElement {

    override fun getValue(): Any = element

    override fun navigate(requestFocus: Boolean) {
        if (element.canNavigate()) element.navigate(requestFocus)
    }

    override fun canNavigate(): Boolean = element.canNavigate()

    override fun canNavigateToSource(): Boolean = element.canNavigateToSource()

    override fun getAlphaSortKey(): String = presentation.presentableText.orEmpty()

    override fun getPresentation(): ItemPresentation = XidlStructurePresentation(element)

    override fun getChildren(): Array<TreeElement> {
        if (element !is XidlFile) return TreeElement.EMPTY_ARRAY
        val result = mutableListOf<TreeElement>()
        PsiTreeUtil.processElements(element) { child ->
            when (child) {
                is XidlSchemaObject, is XidlOperation, is XidlFuncDeclaration -> {
                    if (child is NavigatablePsiElement) {
                        result.add(XidlStructureViewElement(child))
                    }
                }
            }
            true
        }
        return result.toTypedArray()
    }
}

private class XidlStructurePresentation(private val element: PsiElement) : ItemPresentation {

    override fun getPresentableText(): String = when (element) {
        is XidlFile -> element.name
        is XidlSchemaObject -> schemaText(element)
        is XidlOperation -> operationText(element)
        is XidlFuncDeclaration -> funcText(element)
        else -> element.text ?: ""
    }

    override fun getLocationString(): String? = when (element) {
        is XidlOperation -> XidlPsiImplUtil.extractOperationPath(element).ifBlank { null }
        else -> null
    }

    override fun getIcon(unused: Boolean): Icon = when (element) {
        is XidlFile -> XidlFileType.INSTANCE.icon
        is XidlSchemaObject -> AllIcons.Nodes.Class
        is XidlOperation -> AllIcons.Nodes.Method
        is XidlFuncDeclaration -> AllIcons.Nodes.Function
        else -> AllIcons.Nodes.Unknown
    }

    private fun schemaText(schema: XidlSchemaObject): String {
        val name = schema.schemaName?.name ?: "<anonymous>"
        return "schema $name"
    }

    private fun funcText(func: XidlFuncDeclaration): String {
        val kind = func.node.findChildByType(XidlTypes.KEYWORD)?.text ?: "func"
        val name = func.funcName?.text?.let(XidlPsiImplUtil::unquote) ?: "<anonymous>"
        return "$kind $name"
    }

    private fun operationText(op: XidlOperation): String {
        val method = op.httpMethod.text.uppercase()
        val summary = XidlPsiImplUtil.findSingleParamAnnoValue(op.annoStringList, "@summary")
        val name = XidlPsiImplUtil.findSingleParamAnnoValue(op.annoStringList, "@name")

        val head = if (!summary.isNullOrBlank()) {
            "$method $summary"
        } else {
            val path = XidlPsiImplUtil.extractOperationPath(op)
            if (path.isBlank()) method else "$method $path"
        }
        return if (!name.isNullOrBlank()) "$head [$name]" else head
    }
}

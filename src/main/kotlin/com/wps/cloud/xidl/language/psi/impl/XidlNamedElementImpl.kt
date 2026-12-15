package com.wps.cloud.xidl.language.psi.impl

import com.intellij.extapi.psi.ASTWrapperPsiElement
import com.intellij.lang.ASTNode
import com.intellij.navigation.ItemPresentation
import com.intellij.navigation.NavigationItem
import com.intellij.psi.PsiElement
import com.intellij.util.IncorrectOperationException
import com.wps.cloud.xidl.language.navigation.XidlSchemaPresentation
import com.wps.cloud.xidl.language.psi.XidlMiddlewareName
import com.wps.cloud.xidl.language.psi.XidlNamedElement
import com.wps.cloud.xidl.language.psi.XidlTagName

/**
 * XIDL 命名元素基础实现
 * - 实现 PsiNameIdentifierOwner 契约 (getName / setName / getNameIdentifier)
 * - 自动去除引号（如 `schema "server"` 的逻辑名为 `server`）
 * - 复用 [XidlSchemaPresentation] 展示带项目相对路径的导航信息
 */
abstract class XidlNamedElementImpl(node: ASTNode) : ASTWrapperPsiElement(node), XidlNamedElement, NavigationItem {

    override fun getName(): String = XidlPsiImplUtil.unquote(node.text)

    override fun setName(newName: String): PsiElement {
        val oldLeaf = firstChild
        val replacement = if (oldLeaf != null &&
            XidlPsiImplUtil.isQuoted(oldLeaf.text) &&
            (this is XidlTagName || this is XidlMiddlewareName)
        ) {
            XidlPsiImplUtil.createAnnoStringLiteral(project, XidlPsiImplUtil.unquote(newName), oldLeaf.text.first())
        } else {
            XidlPsiImplUtil.createSchemaNameElement(project, newName)
        } ?: throw IncorrectOperationException("Invalid Xidl identifier: $newName")
        if (oldLeaf != null) {
            node.replaceChild(oldLeaf.node, replacement.node)
        }
        return this
    }

    override fun getNameIdentifier(): PsiElement = firstChild ?: this

    override fun getPresentation(): ItemPresentation = XidlSchemaPresentation(this)

    override fun getNavigationElement(): PsiElement = this

    override fun canNavigate(): Boolean = true

    override fun canNavigateToSource(): Boolean = true
}

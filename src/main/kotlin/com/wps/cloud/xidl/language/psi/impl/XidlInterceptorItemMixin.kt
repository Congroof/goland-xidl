package com.wps.cloud.xidl.language.psi.impl

import com.intellij.extapi.psi.ASTWrapperPsiElement
import com.intellij.lang.ASTNode
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiReference
import com.wps.cloud.xidl.language.reference.XidlInterceptorReference

/** `interceptors { "dc/drive:CreateFile" }` 项的 mixin，支持 Ctrl+Click 跳转到对应的拦截器实现文件。 */
abstract class XidlInterceptorItemMixin(node: ASTNode) : ASTWrapperPsiElement(node) {
    override fun getReference(): PsiReference? {
        val text = text
        if (text.length < 3 || !XidlPsiImplUtil.isQuoted(text)) return null
        return XidlInterceptorReference(this, TextRange(1, text.length - 1))
    }
}

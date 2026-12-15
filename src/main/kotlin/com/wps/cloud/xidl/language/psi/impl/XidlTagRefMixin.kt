package com.wps.cloud.xidl.language.psi.impl

import com.intellij.extapi.psi.ASTWrapperPsiElement
import com.intellij.lang.ASTNode
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiReference
import com.wps.cloud.xidl.language.reference.XidlTagReference

/** `tag "group" { "file", "user" }` 内标签项的 mixin，支持跳转、补全与 Rename。 */
abstract class XidlTagRefMixin(node: ASTNode) : ASTWrapperPsiElement(node) {
    override fun getReference(): PsiReference? {
        val text = text
        if (text.length < 3 || !XidlPsiImplUtil.isQuoted(text)) return null
        return XidlTagReference(this, TextRange(1, text.length - 1))
    }
}

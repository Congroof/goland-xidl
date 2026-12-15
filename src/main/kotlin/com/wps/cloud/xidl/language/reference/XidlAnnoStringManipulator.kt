package com.wps.cloud.xidl.language.reference

import com.intellij.openapi.util.TextRange
import com.intellij.psi.AbstractElementManipulator
import com.intellij.util.IncorrectOperationException
import com.wps.cloud.xidl.language.psi.impl.XidlAnnoStringImpl
import com.wps.cloud.xidl.language.psi.impl.XidlPsiImplUtil

/**
 * 为 [XidlAnnoStringImpl] 提供 ElementManipulator，使 Rename 重构在更新
 * `@allof / @oneof / @anyof { "SchemaName" }` 引用时不会抛出找不到 manipulator 的异常。
 */
class XidlAnnoStringManipulator : AbstractElementManipulator<XidlAnnoStringImpl>() {

    @Throws(IncorrectOperationException::class)
    override fun handleContentChange(
        element: XidlAnnoStringImpl,
        range: TextRange,
        newContent: String,
    ): XidlAnnoStringImpl {
        val oldText = element.text
        if (!XidlPsiImplUtil.isQuoted(oldText)) {
            throw IncorrectOperationException("Expected quoted annotation string: $oldText")
        }
        val quoteChar = oldText.first()
        val updatedFull = oldText.substring(0, range.startOffset) + newContent + oldText.substring(range.endOffset)
        val inner = XidlPsiImplUtil.unquote(updatedFull)
        val replacement = XidlPsiImplUtil.createAnnoStringLiteral(element.project, inner, quoteChar)
            ?: throw IncorrectOperationException("Invalid annotation string content: $inner")
        val oldLeaf = element.firstChild
            ?: throw IncorrectOperationException("Empty annotation string element")
        element.node.replaceChild(oldLeaf.node, replacement.node)
        return element
    }

    override fun getRangeInElement(element: XidlAnnoStringImpl): TextRange {
        val text = element.text
        return if (XidlPsiImplUtil.isQuoted(text) && text.length >= 2) {
            TextRange(1, text.length - 1)
        } else {
            TextRange(0, text.length)
        }
    }
}

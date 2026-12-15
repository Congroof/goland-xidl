package com.wps.cloud.xidl.language.reference

import com.intellij.openapi.util.TextRange
import com.intellij.psi.AbstractElementManipulator
import com.intellij.util.IncorrectOperationException
import com.wps.cloud.xidl.language.psi.impl.XidlPsiImplUtil
import com.wps.cloud.xidl.language.psi.impl.XidlTagRefImpl

class XidlTagRefManipulator : AbstractElementManipulator<XidlTagRefImpl>() {
    @Throws(IncorrectOperationException::class)
    override fun handleContentChange(
        element: XidlTagRefImpl,
        range: TextRange,
        newContent: String,
    ): XidlTagRefImpl {
        val oldText = element.text
        if (!XidlPsiImplUtil.isQuoted(oldText)) {
            throw IncorrectOperationException("Expected quoted tag reference: $oldText")
        }
        val quoteChar = oldText.first()
        val updated = oldText.substring(0, range.startOffset) + newContent + oldText.substring(range.endOffset)
        val inner = XidlPsiImplUtil.unquote(updated)
        val replacement = XidlPsiImplUtil.createAnnoStringLiteral(element.project, inner, quoteChar)
            ?: throw IncorrectOperationException("Invalid tag reference content: $inner")
        val oldLeaf = element.firstChild ?: throw IncorrectOperationException("Empty tag_ref element")
        element.node.replaceChild(oldLeaf.node, replacement.node)
        return element
    }

    override fun getRangeInElement(element: XidlTagRefImpl): TextRange {
        val text = element.text
        return if (XidlPsiImplUtil.isQuoted(text) && text.length >= 2) {
            TextRange(1, text.length - 1)
        } else {
            TextRange(0, text.length)
        }
    }
}

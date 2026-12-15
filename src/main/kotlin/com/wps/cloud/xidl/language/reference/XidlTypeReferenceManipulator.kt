package com.wps.cloud.xidl.language.reference

import com.intellij.openapi.util.TextRange
import com.intellij.psi.AbstractElementManipulator
import com.intellij.util.IncorrectOperationException
import com.wps.cloud.xidl.language.psi.impl.XidlPsiImplUtil
import com.wps.cloud.xidl.language.psi.impl.XidlTypeReferenceImpl

class XidlTypeReferenceManipulator : AbstractElementManipulator<XidlTypeReferenceImpl>() {
    @Throws(IncorrectOperationException::class)
    override fun handleContentChange(
        element: XidlTypeReferenceImpl,
        range: TextRange,
        newContent: String,
    ): XidlTypeReferenceImpl {
        val oldText = element.text
        val replaced = oldText.substring(0, range.startOffset) + newContent + oldText.substring(range.endOffset)
        val logicalName = XidlPsiImplUtil.unquote(replaced)

        val replacement = XidlPsiImplUtil.createSchemaNameElement(element.project, logicalName)
            ?: throw IncorrectOperationException("Invalid Xidl type reference: $logicalName")

        val oldLeaf = element.identifier ?: element.stringLiteral ?: element.firstChild
            ?: throw IncorrectOperationException("Empty type reference element")
        element.node.replaceChild(oldLeaf.node, replacement.node)
        return element
    }

    override fun getRangeInElement(element: XidlTypeReferenceImpl): TextRange {
        val text = element.text
        return if (XidlPsiImplUtil.isQuoted(text) && text.length >= 3) {
            TextRange(1, text.length - 1)
        } else {
            TextRange(0, text.length)
        }
    }
}

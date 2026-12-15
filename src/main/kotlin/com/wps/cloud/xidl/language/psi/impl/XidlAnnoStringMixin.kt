package com.wps.cloud.xidl.language.psi.impl

import com.intellij.extapi.psi.ASTWrapperPsiElement
import com.intellij.lang.ASTNode
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiReference
import com.wps.cloud.xidl.language.psi.XidlBlockMeta
import com.wps.cloud.xidl.language.psi.XidlOperation
import com.wps.cloud.xidl.language.psi.XidlTypes
import com.wps.cloud.xidl.language.reference.XidlMiddlewareReference
import com.wps.cloud.xidl.language.reference.XidlModuleImplReference
import com.wps.cloud.xidl.language.reference.XidlSchemaStringReference
import com.wps.cloud.xidl.language.reference.XidlTagReference

private val SCHEMA_REF_ANNOTATIONS = setOf("@allof", "@anyof", "@oneof")

/**
 * `anno_string` 规则的 mixin 基类，按所处注解语义挂载对应的 [PsiReference]：
 *  1. `@allof / @anyof / @oneof { "Foo" }` → schema 引用 ([XidlSchemaStringReference])
 *  2. `@middlewares { "auth" }` → middleware 引用 ([XidlMiddlewareReference])
 *  3. `@middleware_replace_map { "src:dst" }` → `src` 与 `dst` 两段 middleware 引用
 *  4. `@tags { "file" }` → tag 引用 ([XidlTagReference])
 *  5. `@template "create;user"` → `user` 段 schema 引用 ([XidlSchemaStringReference])
 *  6. operation 上的 `@name "xxx"` → Go 实现文件引用 ([XidlModuleImplReference])
 */
abstract class XidlAnnoStringMixin(node: ASTNode) : ASTWrapperPsiElement(node) {

    override fun getReferences(): Array<PsiReference> {
        val text = text
        if (text.length < 3 || !XidlPsiImplUtil.isQuoted(text)) return PsiReference.EMPTY_ARRAY
        val innerRange = TextRange(1, text.length - 1)
        val inner = innerRange.substring(text)

        val parent = parent
        if (parent is XidlBlockMeta) {
            val annoText = prevAnnotationText(parent, XidlTypes.MULTI_PARAM_ANNOTATION) ?: return PsiReference.EMPTY_ARRAY
            if (LOG.isDebugEnabled) {
                LOG.debug("[xidl anno_string] text=$text multiAnno=$annoText")
            }
            return when (annoText) {
                in SCHEMA_REF_ANNOTATIONS -> arrayOf(XidlSchemaStringReference(this, innerRange))
                "@middlewares" -> arrayOf(XidlMiddlewareReference(this, innerRange))
                "@tags" -> arrayOf(XidlTagReference(this, innerRange))
                "@middleware_replace_map" -> buildMiddlewareReplaceRefs(inner)
                else -> PsiReference.EMPTY_ARRAY
            }
        }

        val annoText = prevAnnotationText(this, XidlTypes.SINGLE_PARAM_ANNOTATION) ?: return PsiReference.EMPTY_ARRAY
        if (LOG.isDebugEnabled) {
            LOG.debug("[xidl anno_string] text=$text singleAnno=$annoText parent=${parent?.javaClass?.simpleName}")
        }
        return when (annoText) {
            "@name" -> if (parent is XidlOperation) arrayOf(XidlModuleImplReference(this, innerRange)) else PsiReference.EMPTY_ARRAY
            "@template" -> buildTemplateSchemaRef(inner)
            else -> PsiReference.EMPTY_ARRAY
        }
    }

    override fun getReference(): PsiReference? = references.firstOrNull()

    private fun buildMiddlewareReplaceRefs(inner: String): Array<PsiReference> {
        val colonIdx = inner.indexOf(':')
        if (colonIdx <= 0 || colonIdx >= inner.length - 1 || inner.indexOf(':', colonIdx + 1) >= 0) {
            return PsiReference.EMPTY_ARRAY
        }
        val refs = mutableListOf<PsiReference>()
        val srcRange = TextRange(1, 1 + colonIdx)
        val dstRange = TextRange(1 + colonIdx + 1, 1 + inner.length)
        if (!srcRange.isEmpty) refs.add(XidlMiddlewareReference(this, srcRange))
        if (!dstRange.isEmpty) refs.add(XidlMiddlewareReference(this, dstRange))
        return refs.toTypedArray()
    }

    private fun buildTemplateSchemaRef(inner: String): Array<PsiReference> {
        val firstSemi = inner.indexOf(';')
        if (firstSemi < 0 || firstSemi + 1 >= inner.length) return PsiReference.EMPTY_ARRAY
        val secondSemi = inner.indexOf(';', firstSemi + 1)
        val schemaEnd = if (secondSemi >= 0) secondSemi else inner.length
        if (schemaEnd <= firstSemi + 1) return PsiReference.EMPTY_ARRAY
        val range = TextRange(1 + firstSemi + 1, 1 + schemaEnd)
        return arrayOf(XidlSchemaStringReference(this, range))
    }

    private fun prevAnnotationText(
        from: PsiElement,
        expected: com.intellij.psi.tree.IElementType,
    ): String? {
        val prev = XidlPsiImplUtil.prevNonTriviaSibling(from) ?: return null
        val node = prev.node ?: return null
        if (node.elementType != expected) return null
        return prev.text
    }

    companion object {
        private val LOG = logger<XidlAnnoStringMixin>()
    }
}

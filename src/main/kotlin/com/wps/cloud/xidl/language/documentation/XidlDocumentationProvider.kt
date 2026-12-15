package com.wps.cloud.xidl.language.documentation

import com.intellij.lang.documentation.AbstractDocumentationProvider
import com.intellij.lang.documentation.DocumentationMarkup
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.util.text.StringUtil
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.util.PsiTreeUtil
import com.wps.cloud.xidl.language.psi.XidlSchemaName
import com.wps.cloud.xidl.language.psi.XidlSchemaObject
import com.wps.cloud.xidl.language.psi.impl.XidlPsiImplUtil

/**
 * 在 `.xidl` 里给 schema 提供悬浮文档 / Ctrl+Q 快速文档。
 *
 * 触发场景:
 *  - 鼠标悬浮在类型引用（`user: LoginRequest`）上 → resolve 到 [XidlSchemaName]；
 *  - 鼠标悬浮在 `@allof / @anyof / @oneof { "Foo" }` 上 → resolve 到 [XidlSchemaName]；
 *  - 光标停在 schema 定义名本身 → 通过 [getCustomDocumentationElement] 归约到 [XidlSchemaName]。
 */
class XidlDocumentationProvider : AbstractDocumentationProvider() {

    override fun getQuickNavigateInfo(element: PsiElement?, originalElement: PsiElement?): String? {
        val schema = resolveSchema(element) ?: return null
        val name = schema.schemaName?.name ?: return null
        val desc = XidlPsiImplUtil.findSingleParamAnnoValue(schema.annoStringList, "@desc")
            ?: XidlPsiImplUtil.findSingleParamAnnoValue(schema.annoStringList, "@title")
        val location = locationOf(schema)
        return buildString {
            append("schema ").append(name)
            if (!desc.isNullOrBlank()) append("  \u2014  ").append(desc)
            if (location != null) append("  [").append(location).append("]")
        }
    }

    override fun generateDoc(element: PsiElement?, originalElement: PsiElement?): String? {
        val schema = resolveSchema(element) ?: return null
        val name = schema.schemaName?.name ?: return null

        val docComments = collectLeadingDocComments(schema)
        // schema_object ::= annotation* "schema" schema_name ... 本身已完整包含该 schema 的前置注解与定义体
        val definitionSource = schema.text
        val location = locationOf(schema)

        return buildString {
            append(DocumentationMarkup.DEFINITION_START)
            append("schema <b>").append(StringUtil.escapeXmlEntities(name)).append("</b>")
            if (location != null) {
                append("<br><span style=\"color:#888;font-size:smaller\">")
                append(StringUtil.escapeXmlEntities(location))
                append("</span>")
            }
            append(DocumentationMarkup.DEFINITION_END)

            if (docComments.isNotBlank()) {
                append(DocumentationMarkup.CONTENT_START)
                append(StringUtil.escapeXmlEntities(docComments).replace("\n", "<br>"))
                append(DocumentationMarkup.CONTENT_END)
            }

            append("<pre style=\"font-family:monospace;white-space:pre-wrap;margin:0\">")
            append(StringUtil.escapeXmlEntities(definitionSource))
            append("</pre>")
        }
    }

    override fun getCustomDocumentationElement(
        editor: Editor,
        file: PsiFile,
        contextElement: PsiElement?,
        targetOffset: Int,
    ): PsiElement? {
        if (contextElement == null) return null
        return PsiTreeUtil.getParentOfType(contextElement, XidlSchemaName::class.java, false)
    }

    /**
     * 仅接受 [XidlSchemaObject] 或 [XidlSchemaName]，避免悬浮在 schema 内部基础类型（如 `int64`）时误弹出外层 schema 文档。
     */
    private fun resolveSchema(element: PsiElement?): XidlSchemaObject? = when (element) {
        is XidlSchemaObject -> element
        is XidlSchemaName -> PsiTreeUtil.getParentOfType(element, XidlSchemaObject::class.java)
        else -> null
    }

    /**
     * 仅采集紧邻 [schema] 上方的连续注释块（遇到空行或任何非注释/非空白节点立即停止），
     * 避免向前越过前一条 `def { ... }` / `endpoints { ... }` 的代码块误吞无关内容。
     */
    private fun collectLeadingDocComments(schema: XidlSchemaObject): String {
        val lines = mutableListOf<String>()
        var node: PsiElement? = schema.prevSibling
        while (node != null && (node is PsiWhiteSpace || node is PsiComment)) {
            if (node is PsiComment) {
                lines.add(0, stripCommentMarkers(node.text))
            } else if (node is PsiWhiteSpace) {
                if (node.text.count { it == '\n' } >= 2) break
            }
            node = node.prevSibling
        }
        return lines.joinToString("\n").trim()
    }

    private fun locationOf(schema: XidlSchemaObject): String? {
        val file = schema.containingFile?.virtualFile ?: return null
        val doc = PsiDocumentManager.getInstance(schema.project).getDocument(schema.containingFile)
            ?: return file.name
        val line = doc.getLineNumber(schema.textRange.startOffset) + 1
        return "${file.name}:$line"
    }

    private fun stripCommentMarkers(raw: String): String {
        val trimmed = raw.trim()
        return when {
            trimmed.startsWith("//") -> trimmed.removePrefix("//").trim()
            trimmed.startsWith("/*") && trimmed.endsWith("*/") ->
                trimmed.removePrefix("/*").removeSuffix("*/").trim()
            else -> trimmed
        }
    }
}

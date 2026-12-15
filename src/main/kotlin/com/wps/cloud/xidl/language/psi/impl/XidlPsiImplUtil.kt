package com.wps.cloud.xidl.language.psi.impl

import com.intellij.openapi.project.Project
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFileFactory
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.util.PsiTreeUtil
import com.wps.cloud.xidl.language.XidlFileType
import com.wps.cloud.xidl.language.psi.XidlAnnoString
import com.wps.cloud.xidl.language.psi.XidlBlockMeta
import com.wps.cloud.xidl.language.psi.XidlFile
import com.wps.cloud.xidl.language.psi.XidlHttpCookie
import com.wps.cloud.xidl.language.psi.XidlHttpHeader
import com.wps.cloud.xidl.language.psi.XidlHttpQuery
import com.wps.cloud.xidl.language.psi.XidlHttpRequestBody
import com.wps.cloud.xidl.language.psi.XidlHttpResponse
import com.wps.cloud.xidl.language.psi.XidlKeyType
import com.wps.cloud.xidl.language.psi.XidlKeyValue
import com.wps.cloud.xidl.language.psi.XidlOperation
import com.wps.cloud.xidl.language.psi.XidlSchemaName
import com.wps.cloud.xidl.language.psi.XidlTypes

/**
 * PSI 公共工具方法集合（供 Mixin / Reference / Manipulator / Annotator / Inspection / UI 组件复用）。
 */
object XidlPsiImplUtil {

    private val IDENTIFIER_REGEX = Regex("^[a-zA-Z_][a-zA-Z0-9_]*$")

    val RESERVED_WORDS: Set<String> = setOf(
        "true", "false",
        "byte", "int", "int8", "int16", "int32", "int64",
        "uint", "uint8", "uint16", "uint32", "uint64",
        "float32", "float64", "bool", "string", "datetime",
        "any", "map", "chan", "interface", "RawMessage",
        "app", "tag", "def", "cmd", "url", "version", "include", "module",
        "server", "schema", "endpoints", "middleware", "mcode", "mname",
        "mbasepath", "mdepends", "func", "xapi", "interceptors",
        "get", "post", "put", "patch", "delete", "options", "head",
    )

    val BUILTIN_TYPES: Set<String> = setOf(
        "byte", "int", "int8", "int16", "int32", "int64",
        "uint", "uint8", "uint16", "uint32", "uint64",
        "float32", "float64", "bool", "string", "datetime",
        "any", "map", "chan", "interface", "RawMessage",
    )

    val INTEGER_TYPES: Set<String> = setOf(
        "byte", "int", "int8", "int16", "int32", "int64",
        "uint", "uint8", "uint16", "uint32", "uint64",
    )

    val FLOAT_TYPES: Set<String> = setOf("float32", "float64")

    fun isQuoted(text: String): Boolean {
        if (text.length < 2) return false
        val first = text.first()
        val last = text.last()
        return (first == '"' && last == '"') || (first == '`' && last == '`')
    }

    fun unquote(text: String): String {
        return if (isQuoted(text)) text.substring(1, text.length - 1) else text
    }

    fun isReservedWord(name: String): Boolean = name in RESERVED_WORDS

    fun isValidUnquotedIdentifier(name: String): Boolean =
        IDENTIFIER_REGEX.matches(name) && name !in RESERVED_WORDS

    /** 与 stage/misc/misc.go 的 `SnakeCase` 保持完全一致。 */
    fun toSnakeCase(s: String): String {
        val replaced = s.replace('-', '_')
        val sb = StringBuilder(replaced.length * 2)
        var seenNonUnderscore = false
        for (i in replaced.indices) {
            val ch = replaced[i]
            if (i > 0 && ch in 'A'..'Z' && seenNonUnderscore) {
                sb.append('_')
            }
            if (ch != '_') {
                seenNonUnderscore = true
            }
            sb.append(ch.lowercaseChar())
        }
        return sb.toString()
    }

    /** 与 stage/misc/misc.go 的 `PascalCase` 保持完全一致。 */
    fun toPascalCase(s: String): String {
        val replaced = s.replace('-', '_')
        val sb = StringBuilder(replaced.length)
        var upperNext = false
        var started = false
        val lastIdx = replaced.length - 1
        for (i in replaced.indices) {
            var ch = replaced[i]
            if (!started && ch in 'A'..'Z') {
                started = true
            }
            if (ch in 'a'..'z' && (upperNext || !started)) {
                ch = ch.uppercaseChar()
                upperNext = false
                started = true
            }
            if (started && ch == '_' && i < lastIdx && replaced[i + 1] in 'a'..'z') {
                upperNext = true
                continue
            }
            sb.append(ch)
        }
        return sb.toString()
    }

    fun createSchemaNameElement(project: Project, newName: String): PsiElement? {
        val logicalName = unquote(newName)
        if (logicalName.isEmpty() || logicalName.contains('\n') || logicalName.contains('\r')) {
            return null
        }
        val tokenText = if (isValidUnquotedIdentifier(logicalName)) {
            logicalName
        } else {
            "\"${escapeDoubleQuoted(logicalName)}\""
        }
        val file = PsiFileFactory.getInstance(project)
            .createFileFromText(
                "_dummy.xidl",
                XidlFileType.INSTANCE,
                "schema $tokenText {}",
            ) as? XidlFile ?: return null
        val schemaName = PsiTreeUtil.findChildOfType(file, XidlSchemaName::class.java) ?: return null
        return schemaName.firstChild
    }

    fun createSchemaNameIdentifier(project: Project, newName: String): PsiElement? =
        createSchemaNameElement(project, newName)

    fun createAnnoStringLiteral(project: Project, innerContent: String, quoteChar: Char = '"'): PsiElement? {
        val literalText = when (quoteChar) {
            '`' -> {
                if (innerContent.contains('`')) return null
                "`$innerContent`"
            }
            else -> {
                if (innerContent.contains('\n') || innerContent.contains('\r')) return null
                "\"${escapeDoubleQuoted(innerContent)}\""
            }
        }
        val file = PsiFileFactory.getInstance(project)
            .createFileFromText(
                "_dummy.xidl",
                XidlFileType.INSTANCE,
                "@desc $literalText\nschema _dummy {}",
            ) as? XidlFile ?: return null
        val annoString = PsiTreeUtil.findChildOfType(file, XidlAnnoString::class.java) ?: return null
        return annoString.firstChild
    }

    fun extractOperationPath(op: XidlOperation): String = buildString {
        var node: PsiElement? = op.httpMethod.nextSibling
        while (node != null) {
            if (isOperationPathBoundary(node)) break
            when (node) {
                is PsiWhiteSpace, is PsiComment -> Unit
                is XidlBlockMeta -> {
                    val paramName = extractPathParamName(node)
                    if (paramName != null) {
                        append('{').append(paramName).append('}')
                    } else {
                        append("{...}")
                    }
                }
                else -> append(node.text)
            }
            node = node.nextSibling
        }
    }.trim()

    private fun isOperationPathBoundary(node: PsiElement): Boolean {
        if (node is XidlHttpQuery || node is XidlHttpHeader ||
            node is XidlHttpCookie || node is XidlHttpRequestBody ||
            node is XidlHttpResponse
        ) return true
        return node.node?.elementType == XidlTypes.SEMICOLON
    }

    private fun extractPathParamName(block: XidlBlockMeta): String? {
        val keyType = PsiTreeUtil.findChildOfType(block, XidlKeyType::class.java) ?: return null
        return extractKeyTypeName(keyType)
    }

    /** 提取 `key_type` 的字段名（位于 `:` 或 `?:` 之前的 `IDENTIFIER` 或 `STRING_LITERAL`，已去引号）。 */
    fun extractKeyTypeName(keyType: XidlKeyType): String? =
        extractKeyTypeNameElement(keyType)?.text?.let(::unquote)

    fun extractKeyTypeNameElement(keyType: XidlKeyType): PsiElement? {
        val colon = keyType.node.findChildByType(XidlTypes.COLON)?.psi ?: return null
        var prev: PsiElement? = colon.prevSibling
        while (prev != null && (prev is PsiWhiteSpace || prev is PsiComment || prev.node?.elementType == XidlTypes.QUESTION)) {
            prev = prev.prevSibling
        }
        val type = prev?.node?.elementType
        return if (prev != null && (type == XidlTypes.IDENTIFIER || type == XidlTypes.STRING_LITERAL)) prev else null
    }

    fun isOptionalKeyType(keyType: XidlKeyType): Boolean =
        keyType.node.findChildByType(XidlTypes.QUESTION) != null

    /** 返回 `key_type` 中 `=` 后面的默认值字面量节点，无默认值时返回 `null`。 */
    fun extractKeyTypeDefaultLiteral(keyType: XidlKeyType): PsiElement? {
        val assign = keyType.node.findChildByType(XidlTypes.ASSIGN)?.psi ?: return null
        var next: PsiElement? = assign.nextSibling
        while (next is PsiWhiteSpace || next is PsiComment) {
            next = next.nextSibling
        }
        return next
    }

    /** 提取 `key_value` 中 `=` 左侧的常量名与右侧的字面量节点（裸字面量返回 null）。 */
    fun extractKeyValuePair(kv: XidlKeyValue): Pair<PsiElement, PsiElement>? {
        val assign = kv.node.findChildByType(XidlTypes.ASSIGN)?.psi ?: return null
        val key = prevNonTriviaSibling(assign) ?: return null
        var value: PsiElement? = assign.nextSibling
        while (value is PsiWhiteSpace || value is PsiComment) {
            value = value.nextSibling
        }
        return if (value != null) key to value else null
    }

    fun findSingleParamAnnoValue(annoStrings: List<XidlAnnoString>, annoName: String): String? {
        for (annoStr in annoStrings) {
            val prevAnno = prevNonTriviaSibling(annoStr) ?: continue
            if (prevAnno.node?.elementType == XidlTypes.SINGLE_PARAM_ANNOTATION && prevAnno.text == annoName) {
                return unquote(annoStr.text)
            }
        }
        return null
    }

    fun hasZeroParamAnno(container: PsiElement, annoName: String): Boolean {
        var child: PsiElement? = container.firstChild
        while (child != null) {
            if (child.node?.elementType == XidlTypes.ZERO_PARAM_ANNOTATION && child.text == annoName) {
                return true
            }
            child = child.nextSibling
        }
        return false
    }

    fun prevNonTriviaSibling(element: PsiElement): PsiElement? {
        var prev: PsiElement? = element.prevSibling
        while (prev is PsiWhiteSpace || prev is PsiComment) {
            prev = prev.prevSibling
        }
        return prev
    }

    private fun escapeDoubleQuoted(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"")
}

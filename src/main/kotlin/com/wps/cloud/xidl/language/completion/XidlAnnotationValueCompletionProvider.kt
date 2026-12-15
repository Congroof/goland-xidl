package com.wps.cloud.xidl.language.completion

import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.completion.CompletionProvider
import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.codeInsight.completion.PrioritizedLookupElement
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.util.PlatformIcons
import com.intellij.util.ProcessingContext
import com.wps.cloud.xidl.language.psi.XidlAnnoString
import com.wps.cloud.xidl.language.psi.XidlBlockMeta
import com.wps.cloud.xidl.language.psi.XidlHttpRequestBody
import com.wps.cloud.xidl.language.psi.XidlHttpStatusAndResponseBody
import com.wps.cloud.xidl.language.psi.XidlKeyType
import com.wps.cloud.xidl.language.psi.XidlOperation
import com.wps.cloud.xidl.language.psi.XidlSchemaObject
import com.wps.cloud.xidl.language.psi.XidlTypes
import com.wps.cloud.xidl.language.psi.XidlVersionObject
import com.wps.cloud.xidl.language.psi.impl.XidlPsiImplUtil
import com.wps.cloud.xidl.language.reference.XidlUtil

/**
 * 注解字符串值、HTTP Content-Type 与 `version` 值补全提供者。
 *
 * 覆盖：
 * - `@format`: `email`, `url`, `uri`, `domain`, `phone`, `date-time`, `binary`, `datauri`
 * - `@etype`: `admin`, `policy`
 * - `@server`: `public`, `private`
 * - `@timeout`: 常用毫秒值 (`1000`, `3000`, `5000`, `10000`, `30000`)
 * - `@level`: `0`, `1`, `2`, `3`
 * - `@template`: `<op>;<schema>[;DO NOT EDIT]`（第 1 段补全 CRUD 操作，第 3 段补全 `DO NOT EDIT`；第 2 段由 `XidlSchemaStringReference` 补全）
 * - `@column`: 分号串联多标签补全 (`PK`, `AI`, `CT`, `UT`, `DT`, `NOT NULL`, `VARCHAR(255)`, ...)
 * - `@table`: 分号串联多标签补全 (`ORM(TORM)`, `ORM(XDB)`, `EDIT`, `INDEX ...`) 及 `INDEX (col)` 内当前 schema 字段名补全
 * - `@x`: `x-tags`, `mix:`, `ex:`
 * - `@prefix_server`: `public:/api`, `private:/api`
 * - `@middleware_replace_map`: 尚未输入 `:` 时补全 `<middleware>:`
 * - `version "..."`: `"2.0"`
 * - HTTP 请求体 / 响应体 Content-Type（`. "..."` / `200 "..."`）
 */
class XidlAnnotationValueCompletionProvider : CompletionProvider<CompletionParameters>() {

    override fun addCompletions(
        parameters: CompletionParameters,
        context: ProcessingContext,
        resultSet: CompletionResultSet,
    ) {
        val position = parameters.position
        if (position.node?.elementType != XidlTypes.STRING_LITERAL) return

        val document = parameters.editor.document
        val offset = parameters.offset
        val tokenStart = position.textRange.startOffset
        if (offset <= tokenStart) return

        val rawBeforeCaret = document.getText(TextRange(tokenStart, offset))
        val quote = rawBeforeCaret.firstOrNull() ?: return
        if (quote != '"' && quote != '\'' && quote != '`') return
        val innerBeforeCaret = rawBeforeCaret.substring(1)

        // 1. version "<caret>"
        if (PsiTreeUtil.getParentOfType(position, XidlVersionObject::class.java) != null) {
            val rs = resultSet.withPrefixMatcher(innerBeforeCaret)
            addChoice(rs, "2.0", "XIDL v2.0 规范版本", "version", 100.0)
            return
        }

        // 2. HTTP Content-Type: `. "<caret>"` 或 `200 "<caret>"`
        val reqBody = PsiTreeUtil.getParentOfType(position, XidlHttpRequestBody::class.java)
        val respBody = PsiTreeUtil.getParentOfType(position, XidlHttpStatusAndResponseBody::class.java)
        val bodyContainer = reqBody ?: respBody
        if (bodyContainer != null) {
            // 仅排除嵌套在请求/响应 inline schema 块内的注解字符串，不排除外层 endpoints 的 block_meta
            val innerBlock = PsiTreeUtil.getParentOfType(position, XidlBlockMeta::class.java)
            if (innerBlock == null || !PsiTreeUtil.isAncestor(bodyContainer, innerBlock, true)) {
                val rs = resultSet.withPrefixMatcher(innerBeforeCaret)
                for ((ct, desc) in CONTENT_TYPES) {
                    addChoice(rs, ct, desc, "Content-Type", 90.0)
                }
                return
            }
        }

        // 3. 注解字符串 XidlAnnoString
        val annoString = PsiTreeUtil.getParentOfType(position, XidlAnnoString::class.java) ?: return
        val parentBlock = annoString.parent as? XidlBlockMeta
        if (parentBlock != null) {
            val prevAnno = XidlPsiImplUtil.prevNonTriviaSibling(parentBlock) ?: return
            if (prevAnno.node?.elementType != XidlTypes.MULTI_PARAM_ANNOTATION) return
            completeMultiParamAnno(prevAnno.text, annoString, innerBeforeCaret, resultSet)
            return
        }

        val prevAnno = XidlPsiImplUtil.prevNonTriviaSibling(annoString) ?: return
        if (prevAnno.node?.elementType != XidlTypes.SINGLE_PARAM_ANNOTATION) return
        completeSingleParamAnno(prevAnno.text, annoString, innerBeforeCaret, resultSet)
    }

    private fun completeSingleParamAnno(
        annoName: String,
        annoString: XidlAnnoString,
        innerBeforeCaret: String,
        resultSet: CompletionResultSet,
    ) {
        when (annoName) {
            "@format" -> {
                val rs = resultSet.withPrefixMatcher(innerBeforeCaret)
                for ((value, desc) in FORMAT_VALUES) {
                    addChoice(rs, value, desc, "@format", 95.0)
                }
            }
            "@etype" -> {
                val rs = resultSet.withPrefixMatcher(innerBeforeCaret)
                for ((value, desc) in ETYPE_VALUES) {
                    addChoice(rs, value, desc, "@etype", 95.0)
                }
            }
            "@server" -> {
                val rs = resultSet.withPrefixMatcher(innerBeforeCaret)
                for ((value, desc) in SERVER_VALUES) {
                    addChoice(rs, value, desc, "@server", 95.0)
                }
            }
            "@timeout" -> {
                val rs = resultSet.withPrefixMatcher(innerBeforeCaret)
                for ((value, desc) in TIMEOUT_VALUES) {
                    addChoice(rs, value, desc, "ms", 85.0)
                }
            }
            "@level" -> {
                val rs = resultSet.withPrefixMatcher(innerBeforeCaret)
                for ((value, desc) in LEVEL_VALUES) {
                    addChoice(rs, value, desc, "@level", 85.0)
                }
            }
            "@template" -> completeTemplateValue(innerBeforeCaret, resultSet)
            "@column" -> completeColumnValue(innerBeforeCaret, resultSet)
            "@table" -> completeTableValue(annoString, innerBeforeCaret, resultSet)
        }
    }

    private fun completeMultiParamAnno(
        annoName: String,
        annoString: XidlAnnoString,
        innerBeforeCaret: String,
        resultSet: CompletionResultSet,
    ) {
        when (annoName) {
            "@x" -> {
                val rs = resultSet.withPrefixMatcher(innerBeforeCaret)
                for ((value, desc) in X_EXTENSION_VALUES) {
                    addChoice(rs, value, desc, "@x", 90.0)
                }
            }
            "@prefix_server" -> {
                val rs = resultSet.withPrefixMatcher(innerBeforeCaret)
                addChoice(rs, "public:/api", "公网服务路由前缀示例", "@prefix_server", 90.0)
                addChoice(rs, "private:/api", "内网服务路由前缀示例", "@prefix_server", 88.0)
            }
            "@middleware_replace_map" -> {
                // 当字符串里还没有 `:` 时，辅助补全 `<middleware>:`；已有 `:` 后交由 XidlMiddlewareReference 补全两端
                if (':' !in innerBeforeCaret && ':' !in XidlPsiImplUtil.unquote(annoString.text)) {
                    val dir = annoString.containingFile?.originalFile?.virtualFile?.parent
                        ?: annoString.containingFile?.virtualFile?.parent
                        ?: return
                    val rs = resultSet.withPrefixMatcher(innerBeforeCaret)
                    for (mw in XidlUtil.findMiddlewaresInScope(annoString.project, "", dir)) {
                        val name = mw.name.orEmpty()
                        if (name.isNotBlank()) {
                            addChoice(rs, "$name:", "替换原中间件 '$name'", "Middleware", 85.0)
                        }
                    }
                }
            }
        }
    }

    private fun completeTemplateValue(innerBeforeCaret: String, resultSet: CompletionResultSet) {
        val semiCount = innerBeforeCaret.count { it == ';' }
        when (semiCount) {
            0 -> {
                // 第 1 段：<op>
                val rs = resultSet.withPrefixMatcher(innerBeforeCaret)
                for ((op, desc) in TEMPLATE_OPS) {
                    val el = LookupElementBuilder.create(op)
                        .withIcon(PlatformIcons.METHOD_ICON)
                        .withTailText("  $desc", true)
                        .withTypeText("@template op")
                        .withInsertHandler { insertContext, _ ->
                            val doc = insertContext.document
                            val end = insertContext.selectionEndOffset
                            val nextChar = if (end < doc.textLength) doc.charsSequence[end] else '\u0000'
                            if (nextChar != ';') {
                                doc.insertString(end, ";")
                                insertContext.editor.caretModel.moveToOffset(end + 1)
                            }
                        }
                    rs.addElement(PrioritizedLookupElement.withPriority(el, 95.0))
                }
            }
            // 第 2 段 `<schema>` 已由 XidlAnnoStringMixin -> XidlSchemaStringReference.getVariants() 补全
            2 -> {
                val segPrefix = segmentPrefixAfterLast(innerBeforeCaret, ';')
                val rs = resultSet.withPrefixMatcher(segPrefix)
                addChoice(rs, "DO NOT EDIT", "禁止手动编辑生成文件", "@template flag", 95.0)
            }
        }
    }

    private fun completeColumnValue(innerBeforeCaret: String, resultSet: CompletionResultSet) {
        val segPrefix = segmentPrefixAfterLast(innerBeforeCaret, ';')
        val used = innerBeforeCaret
            .substringBeforeLast(';', "")
            .split(';')
            .map { it.trim().uppercase() }
            .toSet()

        val rs = resultSet.withPrefixMatcher(segPrefix)
        for ((tag, desc) in COLUMN_TAGS) {
            if (tag.uppercase() in used) continue
            addChoice(rs, tag, desc, "@column", 90.0)
        }
    }

    private fun completeTableValue(
        annoString: XidlAnnoString,
        innerBeforeCaret: String,
        resultSet: CompletionResultSet,
    ) {
        val lastSemi = innerBeforeCaret.lastIndexOf(';')
        if (lastSemi < 0) return // 第 1 段是自定义表名

        val currentSegment = innerBeforeCaret.substring(lastSemi + 1)
        val upperSeg = currentSegment.trimStart().uppercase()

        // 若光标位于 `INDEX idx_name(<caret>` 或 `UNIQUE INDEX uk_name(col1, <caret>` 括号内，补全所属 schema 的字段名
        if ((upperSeg.startsWith("INDEX ") || upperSeg.startsWith("UNIQUE INDEX ")) && '(' in currentSegment && ')' !in currentSegment) {
            val insideParen = currentSegment.substringAfterLast('(')
            val colPrefix = segmentPrefixAfterLast(insideParen, ',')
            val schemaObj = PsiTreeUtil.getParentOfType(annoString, XidlSchemaObject::class.java) ?: return
            val bodyBlock = schemaObj.blockMetaList.lastOrNull() ?: return
            val fields = PsiTreeUtil.getChildrenOfTypeAsList(bodyBlock, XidlKeyType::class.java)
            val rs = resultSet.withPrefixMatcher(colPrefix)
            for (field in fields) {
                val fieldName = XidlPsiImplUtil.extractKeyTypeName(field) ?: continue
                addChoice(rs, fieldName, "当前 schema 字段", "Column", 95.0)
            }
            return
        }

        val segPrefix = segmentPrefixAfterLast(innerBeforeCaret, ';')
        val rs = resultSet.withPrefixMatcher(segPrefix)
        for ((tag, desc) in TABLE_TAGS) {
            addChoice(rs, tag, desc, "@table", 90.0)
        }
    }

    private fun segmentPrefixAfterLast(text: String, delimiter: Char): String {
        val idx = text.lastIndexOf(delimiter)
        val after = if (idx >= 0) text.substring(idx + 1) else text
        return after.trimStart()
    }

    private fun addChoice(
        resultSet: CompletionResultSet,
        value: String,
        desc: String,
        typeText: String,
        priority: Double,
    ) {
        val el = LookupElementBuilder.create(value)
            .withIcon(PlatformIcons.PROPERTY_ICON)
            .withTailText("  $desc", true)
            .withTypeText(typeText)
        resultSet.addElement(PrioritizedLookupElement.withPriority(el, priority))
    }

    companion object {
        private val FORMAT_VALUES = listOf(
            "email" to "电子邮箱地址",
            "url" to "URL 链接",
            "uri" to "URI 标识符",
            "domain" to "域名",
            "phone" to "手机/电话号码",
            "date-time" to "RFC3339 日期时间",
            "binary" to "二进制数据流",
            "datauri" to "Data URI (Base64)",
        )

        private val ETYPE_VALUES = listOf(
            "admin" to "管理端接口",
            "policy" to "策略类接口",
        )

        private val SERVER_VALUES = listOf(
            "public" to "公网服务域",
            "private" to "内网服务域",
        )

        private val TIMEOUT_VALUES = listOf(
            "1000" to "1 秒",
            "3000" to "3 秒",
            "5000" to "5 秒",
            "10000" to "10 秒",
            "30000" to "30 秒",
        )

        private val LEVEL_VALUES = listOf(
            "0" to "Level 0",
            "1" to "Level 1",
            "2" to "Level 2",
            "3" to "Level 3",
        )

        private val TEMPLATE_OPS = listOf(
            "get" to "按主键查询单条记录",
            "create" to "创建记录",
            "update" to "更新记录",
            "list" to "分页列表查询",
            "delete" to "删除记录",
        )

        private val COLUMN_TAGS = listOf(
            "PK" to "主键 (Primary Key)",
            "AI" to "自增 (Auto Increment)",
            "CT" to "创建时间 (Create Time)",
            "UT" to "更新时间 (Update Time)",
            "DT" to "软删除时间 (Delete Time)",
            "NOT NULL" to "非空约束",
            "NULL" to "允许 NULL",
            "UNSIGNED" to "无符号数值",
            "TINYINT(1)" to "布尔 / 1位整型",
            "TINYINT(4)" to "小整型",
            "INT(11)" to "32位整型",
            "BIGINT(20)" to "64位整型",
            "DOUBLE" to "双精度浮点",
            "VARCHAR(255)" to "变长字符串",
            "TEXT" to "长文本",
            "DEFAULT " to "列默认值",
            "CRYPT()" to "加密列",
            "INDEX()" to "普通索引",
            "UNIQUE_INDEX()" to "唯一索引",
            "time.Time" to "映射为 Go time.Time",
            "-" to "忽略该数据库列",
        )

        private val TABLE_TAGS = listOf(
            "ORM(TORM)" to "使用 TORM 生成 DAO",
            "ORM(XDB)" to "使用 XDB 生成 DAO",
            "EDIT" to "允许手工编辑生成的 DAO",
            "INDEX idx_name(col)" to "普通索引声明",
            "UNIQUE INDEX uk_name(col)" to "唯一索引声明",
        )

        private val X_EXTENSION_VALUES = listOf(
            "x-tags" to "扩展标签",
            "mix:" to "混合模式扩展",
            "ex:" to "自定义扩展标记",
        )

        private val CONTENT_TYPES = listOf(
            "application/json" to "JSON 报文",
            "text/csv" to "CSV 表格流",
            "application/octet-stream" to "二进制文件流",
            "application/x-www-form-urlencoded" to "表单键值对",
            "multipart/form-data" to "文件上传表单",
            "text/plain" to "纯文本",
        )
    }
}

/**
 * HTTP 响应状态码补全提供者：在 `XidlOperation` 路径之后（且不在任何 `{ ... }` 块内）补全常用 HTTP 状态码。
 */
class XidlHttpStatusCompletionProvider : CompletionProvider<CompletionParameters>() {

    override fun addCompletions(
        parameters: CompletionParameters,
        context: ProcessingContext,
        resultSet: CompletionResultSet,
    ) {
        val position = parameters.position
        val op = PsiTreeUtil.getParentOfType(position, XidlOperation::class.java) ?: return
        val innerBlock = PsiTreeUtil.getParentOfType(position, XidlBlockMeta::class.java)
        if (innerBlock != null && PsiTreeUtil.isAncestor(op, innerBlock, true)) return
        if (position.textRange.startOffset <= op.httpMethod.textRange.endOffset) return

        val prevLeaf = PsiTreeUtil.prevVisibleLeaf(position)
        val prevType = prevLeaf?.node?.elementType

        // 排除直接类型位置与路径位置
        if (prevType == XidlTypes.COLON ||
            prevType == XidlTypes.DOT ||
            prevType == XidlTypes.DIVIDE ||
            prevType == XidlTypes.QUESTION ||
            prevType == XidlTypes.EXCLAMATION ||
            prevType == XidlTypes.TILDE ||
            prevType == XidlTypes.MULTIPLY ||
            prevType == XidlTypes.RBRACKET
        ) {
            return
        }

        // 情况 A: `200 <caret>`（空格之后）正在输入响应体类型，不是状态码
        if (prevLeaf != null && prevType == XidlTypes.INTEGER_LITERAL && prevLeaf.textRange.endOffset < position.textRange.startOffset) {
            return
        }

        // 情况 B: `20<caret>`（无空格紧跟数字，IntelliJ 把 `20IntellijIdeaRulezzz` 拆成了 INTEGER_LITERAL + IDENTIFIER）
        val prefix = if (prevLeaf != null &&
            prevType == XidlTypes.INTEGER_LITERAL &&
            prevLeaf.textRange.endOffset == position.textRange.startOffset
        ) {
            prevLeaf.text
        } else {
            val document = parameters.editor.document
            val start = minOf(position.textRange.startOffset, parameters.offset)
            document.getText(TextRange(start, parameters.offset))
        }

        // 只在光标前为空或全数字时提示状态码，避免在输入英文单词时混入干扰
        if (prefix.isNotEmpty() && !prefix.all { it.isDigit() }) return

        val rs = resultSet.withPrefixMatcher(prefix)
        for ((code, desc) in HTTP_STATUS_CODES) {
            val el = LookupElementBuilder.create(code)
                .bold()
                .withIcon(PlatformIcons.WEB_ICON)
                .withTailText("  $desc", true)
                .withTypeText("HTTP Status")
            rs.addElement(PrioritizedLookupElement.withPriority(el, 95.0))
        }
    }

    companion object {
        private val HTTP_STATUS_CODES = listOf(
            "200" to "OK - 成功响应",
            "201" to "Created - 创建成功",
            "204" to "No Content - 无响应体",
            "301" to "Moved Permanently - 永久重定向",
            "302" to "Found - 临时重定向",
            "400" to "Bad Request - 参数错误",
            "401" to "Unauthorized - 未认证",
            "403" to "Forbidden - 无权限",
            "404" to "Not Found - 资源不存在",
            "500" to "Internal Server Error - 服务端错误",
        )
    }
}

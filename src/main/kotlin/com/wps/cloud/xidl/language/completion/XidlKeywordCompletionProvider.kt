package com.wps.cloud.xidl.language.completion

import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.completion.CompletionProvider
import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.codeInsight.completion.PrioritizedLookupElement
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.openapi.editor.Document
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.util.PlatformIcons
import com.intellij.util.ProcessingContext
import com.wps.cloud.xidl.language.psi.XidlBlockMeta
import com.wps.cloud.xidl.language.psi.XidlCmdObject
import com.wps.cloud.xidl.language.psi.XidlDefObject
import com.wps.cloud.xidl.language.psi.XidlEndpointsObject
import com.wps.cloud.xidl.language.psi.XidlFile
import com.wps.cloud.xidl.language.psi.XidlFuncDeclaration
import com.wps.cloud.xidl.language.psi.XidlHttpCookie
import com.wps.cloud.xidl.language.psi.XidlHttpHeader
import com.wps.cloud.xidl.language.psi.XidlHttpQuery
import com.wps.cloud.xidl.language.psi.XidlHttpRequestBody
import com.wps.cloud.xidl.language.psi.XidlHttpResponse
import com.wps.cloud.xidl.language.psi.XidlHttpResponseHeader
import com.wps.cloud.xidl.language.psi.XidlHttpStatusAndResponseBody
import com.wps.cloud.xidl.language.psi.XidlIncludeObject
import com.wps.cloud.xidl.language.psi.XidlInterceptorsObject
import com.wps.cloud.xidl.language.psi.XidlMdependsObject
import com.wps.cloud.xidl.language.psi.XidlOperation
import com.wps.cloud.xidl.language.psi.XidlSchemaObject
import com.wps.cloud.xidl.language.psi.XidlTypes

/**
 * 上下文感知的注解、关键字与 `def` 常量键补全。
 *
 * 按所处语境（schema 头 / schema 字段 / endpoints / operation / cmd / func / def）精准筛选合法注解与关键字，
 * 并附带中文语义说明与自动补全模板光标定位。
 */
class XidlKeywordCompletionProvider : CompletionProvider<CompletionParameters>() {

    override fun addCompletions(
        parameters: CompletionParameters,
        context: ProcessingContext,
        resultSet: CompletionResultSet,
    ) {
        val position = parameters.position
        val document = parameters.editor.document
        val offset = parameters.offset

        val scope = detectScope(position)
        if (scope == CompletionScope.IGNORED_BLOCK) return

        // def { ... } 块内仅补全合法的 def 常量键
        if (scope == CompletionScope.DEF_BODY) {
            if (isLineStartContext(position, document, offset)) {
                addDefKeyCompletions(resultSet)
            }
            return
        }

        val atPrefix = extractAnnotationPrefix(position, document, offset)
        if (atPrefix != null) {
            // 重置前缀匹配器，让 `@de` / `@approval_su` 正确匹配，
            // 并确保 InsertHandler 的 startOffset 精确对齐到 `@` 字符本身，彻底避免 `@@` 重复。
            val annoResultSet = resultSet.withPrefixMatcher(atPrefix)
            addAnnotationCompletions(annoResultSet, scope)
            return
        }

        // 在 HTTP operation 路径之后的位置（且不是 block 内）不误弹顶层关键字
        if (isAfterOperationMethod(position)) return

        // 未输入 `@` 时：根据上下文在行首或顶层提供关键字与 `@注解` 补全
        if (isLineStartContext(position, document, offset)) {
            addKeywordCompletions(resultSet, scope)
        }
        addAnnotationCompletions(resultSet, scope)
    }

    private fun detectScope(position: PsiElement): CompletionScope {
        val enclosingBlock = PsiTreeUtil.getParentOfType(position, XidlBlockMeta::class.java)
            ?: findPrecedingUnclosedBlock(position)
        if (enclosingBlock != null) {
            return when (enclosingBlock.parent) {
                is XidlDefObject -> CompletionScope.DEF_BODY
                is XidlSchemaObject,
                is XidlHttpQuery,
                is XidlHttpHeader,
                is XidlHttpCookie,
                is XidlHttpResponseHeader,
                is XidlHttpRequestBody,
                is XidlHttpStatusAndResponseBody,
                is XidlHttpResponse,
                is XidlOperation -> CompletionScope.SCHEMA_FIELD
                is XidlEndpointsObject -> CompletionScope.OPERATION
                is XidlCmdObject -> {
                    if (peekNextDeclarationScope(position) == CompletionScope.CMD_HEADER) {
                        CompletionScope.CMD_HEADER
                    } else {
                        CompletionScope.CMD_BODY
                    }
                }
                is XidlIncludeObject,
                is XidlMdependsObject,
                is XidlInterceptorsObject -> CompletionScope.IGNORED_BLOCK
                else -> CompletionScope.IGNORED_BLOCK
            }
        }

        // 不在任何 block_meta 内：优先检查是否已归属于某个顶层声明头
        when {
            PsiTreeUtil.getParentOfType(position, XidlSchemaObject::class.java) != null ->
                return CompletionScope.SCHEMA_HEADER
            PsiTreeUtil.getParentOfType(position, XidlOperation::class.java) != null ->
                return CompletionScope.OPERATION
            PsiTreeUtil.getParentOfType(position, XidlEndpointsObject::class.java) != null ->
                return CompletionScope.ENDPOINTS_HEADER
            PsiTreeUtil.getParentOfType(position, XidlCmdObject::class.java) != null ->
                return CompletionScope.CMD_HEADER
            PsiTreeUtil.getParentOfType(position, XidlFuncDeclaration::class.java) != null ->
                return CompletionScope.FUNC
            PsiTreeUtil.getParentOfType(position, XidlDefObject::class.java) != null ->
                return CompletionScope.DEF_BODY
        }

        // 兜底：前瞻紧随其后的声明关键字（兼容尚未形成完整 PSI 节点的前置 `@...` 输入）
        return peekNextDeclarationScope(position) ?: CompletionScope.TOP_LEVEL_GENERIC
    }

    /**
     * 当块内正在输入尚未闭合的语句（如 `def { max_<caret> }`）时，错误恢复可能把当前 token 推到
     * 未闭合 `XidlBlockMeta` 外部的同级 `PsiErrorElement` 中。向前找最近一个未配对的 `{` 对应的 block。
     */
    private fun findPrecedingUnclosedBlock(position: PsiElement): XidlBlockMeta? {
        var braceBalance = 0
        var leaf: PsiElement? = PsiTreeUtil.prevVisibleLeaf(position)
        var steps = 0
        while (leaf != null && steps < 60) {
            when (leaf.node?.elementType) {
                XidlTypes.RBRACE -> braceBalance++
                XidlTypes.LBRACE -> {
                    if (braceBalance == 0) {
                        val block = leaf.parent as? XidlBlockMeta
                        if (block != null && block.node.findChildByType(XidlTypes.RBRACE) == null) {
                            return block
                        }
                        return null
                    }
                    braceBalance--
                }
            }
            leaf = PsiTreeUtil.prevVisibleLeaf(leaf)
            steps++
        }
        return null
    }

    private fun peekNextDeclarationScope(position: PsiElement): CompletionScope? {
        var leaf: PsiElement? = PsiTreeUtil.nextLeaf(position)
        var steps = 0
        while (leaf != null && steps < 40) {
            val type = leaf.node?.elementType
            when {
                leaf is PsiWhiteSpace || leaf is PsiComment -> {}
                type == XidlTypes.HTTP_METHOD -> return CompletionScope.OPERATION
                type == XidlTypes.KEYWORD -> when (leaf.text) {
                    "schema" -> return CompletionScope.SCHEMA_HEADER
                    "endpoints" -> return CompletionScope.ENDPOINTS_HEADER
                    "cmd" -> return CompletionScope.CMD_HEADER
                    "func", "xapi" -> return CompletionScope.FUNC
                    else -> return null
                }
                type == XidlTypes.ZERO_PARAM_ANNOTATION ||
                    type == XidlTypes.SINGLE_PARAM_ANNOTATION ||
                    type == XidlTypes.MULTI_PARAM_ANNOTATION ||
                    type == XidlTypes.CUSTOM_ANNOTATION ||
                    type == XidlTypes.STRING_LITERAL ||
                    type == XidlTypes.COMMA -> {}
                type == XidlTypes.LBRACE -> {
                    // 跳过紧随多参数注解后的 `{ ... }`
                    var depth = 1
                    while (leaf != null && depth > 0 && steps < 60) {
                        leaf = PsiTreeUtil.nextLeaf(leaf)
                        steps++
                        when (leaf?.node?.elementType) {
                            XidlTypes.LBRACE -> depth++
                            XidlTypes.RBRACE -> depth--
                        }
                    }
                }
                else -> return null
            }
            leaf = leaf?.let { PsiTreeUtil.nextLeaf(it) }
            steps++
        }
        return null
    }

    private fun isAfterOperationMethod(position: PsiElement): Boolean {
        val op = PsiTreeUtil.getParentOfType(position, XidlOperation::class.java) ?: return false
        val innerBlock = PsiTreeUtil.getParentOfType(position, XidlBlockMeta::class.java)
        if (innerBlock != null && PsiTreeUtil.isAncestor(op, innerBlock, true)) return false
        return position.textRange.startOffset > op.httpMethod.textRange.endOffset
    }

    /**
     * 如果光标正处于 `@...` 注解输入过程中，返回从 `@` 到光标处的文本（如 `"@"`、`"@de"`）；
     * 否则返回 `null`。按行限定，绝不跨行误判，也不受长度限制。
     */
    private fun extractAnnotationPrefix(
        position: PsiElement,
        document: Document,
        offset: Int,
    ): String? {
        val tokenType = position.node?.elementType
        if (tokenType == XidlTypes.CUSTOM_ANNOTATION ||
            tokenType == XidlTypes.ZERO_PARAM_ANNOTATION ||
            tokenType == XidlTypes.SINGLE_PARAM_ANNOTATION ||
            tokenType == XidlTypes.MULTI_PARAM_ANNOTATION
        ) {
            val tokenStart = position.textRange.startOffset
            if (offset >= tokenStart) {
                return document.getText(TextRange(tokenStart, offset))
            }
        }

        // 兜底：紧邻光标前在当前行内存在 `@[a-zA-Z0-9_]*`
        val lineNumber = document.getLineNumber(offset)
        val lineStart = document.getLineStartOffset(lineNumber)
        val lineBeforeCaret = document.getText(TextRange(lineStart, offset))
        val lastAt = lineBeforeCaret.lastIndexOf('@')
        if (lastAt >= 0) {
            val candidate = lineBeforeCaret.substring(lastAt)
            if (candidate.length == 1 || candidate.substring(1).all { it.isLetterOrDigit() || it == '_' }) {
                return candidate
            }
        }
        return null
    }

    private fun isLineStartContext(
        position: PsiElement,
        document: Document,
        offset: Int,
    ): Boolean {
        if (position.parent is XidlFile) return true
        val lineNumber = document.getLineNumber(offset)
        val lineStart = document.getLineStartOffset(lineNumber)
        val tokenStart = minOf(offset, position.textRange.startOffset)
        if (tokenStart < lineStart) return false
        val beforeTokenOnLine = document.getText(TextRange(lineStart, tokenStart))
        return beforeTokenOnLine.isBlank()
    }

    private fun addDefKeyCompletions(resultSet: CompletionResultSet) {
        for ((key, desc) in DEF_KEYS) {
            val element = LookupElementBuilder.create(key)
                .bold()
                .withIcon(PlatformIcons.VARIABLE_ICON)
                .withTailText("  $desc", true)
                .withTypeText("def constant")
                .withInsertHandler { insertContext, _ ->
                    val template = "$key = "
                    insertContext.document.replaceString(
                        insertContext.startOffset,
                        insertContext.selectionEndOffset,
                        template,
                    )
                    insertContext.editor.caretModel.moveToOffset(insertContext.startOffset + template.length)
                }
            resultSet.addElement(PrioritizedLookupElement.withPriority(element, 100.0))
        }
    }

    private fun addKeywordCompletions(resultSet: CompletionResultSet, scope: CompletionScope) {
        when (scope) {
            CompletionScope.SCHEMA_FIELD -> return
            CompletionScope.OPERATION -> {
                addHttpMethods(resultSet, priority = 90.0)
            }
            CompletionScope.CMD_BODY -> {
                resultSet.addElement(
                    PrioritizedLookupElement.withPriority(
                        LookupElementBuilder.create("cmd")
                            .bold()
                            .withIcon(PlatformIcons.CLASS_ICON)
                            .withTailText("  子命令定义", true)
                            .withTypeText("Keyword"),
                        80.0,
                    )
                )
            }
            else -> {
                for ((keyword, desc) in OBJECT_KEYWORDS) {
                    resultSet.addElement(
                        LookupElementBuilder.create(keyword)
                            .bold()
                            .withIcon(PlatformIcons.CLASS_ICON)
                            .withTailText("  $desc", true)
                            .withTypeText("Keyword")
                    )
                }
                addHttpMethods(resultSet, priority = 50.0)
            }
        }
    }

    private fun addHttpMethods(resultSet: CompletionResultSet, priority: Double) {
        for (method in HTTP_METHODS) {
            val element = LookupElementBuilder.create(method)
                .bold()
                .withIcon(PlatformIcons.WEB_ICON)
                .withTypeText("HTTP Method")
            resultSet.addElement(PrioritizedLookupElement.withPriority(element, priority))
        }
    }

    private fun addAnnotationCompletions(resultSet: CompletionResultSet, scope: CompletionScope) {
        val filtered = if (scope == CompletionScope.TOP_LEVEL_GENERIC) {
            ALL_ANNOTATIONS
        } else {
            ALL_ANNOTATIONS.filter { scope in it.scopes }
        }

        for (info in filtered) {
            val full = "@${info.name}"
            val builder = when (info.kind) {
                AnnoKind.ZERO -> LookupElementBuilder.create(full)
                    .withPresentableText(full)
                    .withIcon(PlatformIcons.ANNOTATION_TYPE_ICON)
                    .withTailText("  ${info.desc}", true)
                    .withTypeText("Annotation")

                AnnoKind.SINGLE -> LookupElementBuilder.create(full)
                    .withPresentableText("$full \"...\"")
                    .withIcon(PlatformIcons.ANNOTATION_TYPE_ICON)
                    .withTailText("  ${info.desc}", true)
                    .withTypeText("Single Param")
                    .withInsertHandler { insertContext, _ ->
                        val template = "$full \"\""
                        insertContext.document.replaceString(
                            insertContext.startOffset,
                            insertContext.selectionEndOffset,
                            template,
                        )
                        // 光标落在两个双引号中间: @desc "|"
                        insertContext.editor.caretModel.moveToOffset(insertContext.startOffset + template.length - 1)
                    }

                AnnoKind.MULTI -> LookupElementBuilder.create(full)
                    .withPresentableText("$full {...}")
                    .withIcon(PlatformIcons.ANNOTATION_TYPE_ICON)
                    .withTailText("  ${info.desc}", true)
                    .withTypeText("Multi Param")
                    .withInsertHandler { insertContext, _ ->
                        val template = "$full {\"\"}"
                        insertContext.document.replaceString(
                            insertContext.startOffset,
                            insertContext.selectionEndOffset,
                            template,
                        )
                        // 光标落在花括号内两个双引号中间: @tags {"|"}
                        insertContext.editor.caretModel.moveToOffset(insertContext.startOffset + template.length - 2)
                    }
            }
            resultSet.addElement(PrioritizedLookupElement.withPriority(builder, info.priority))
        }
    }

    private enum class CompletionScope {
        DEF_BODY,
        SCHEMA_FIELD,
        SCHEMA_HEADER,
        ENDPOINTS_HEADER,
        OPERATION,
        CMD_HEADER,
        CMD_BODY,
        FUNC,
        IGNORED_BLOCK,
        TOP_LEVEL_GENERIC,
    }

    private enum class AnnoKind { ZERO, SINGLE, MULTI }

    private data class AnnoInfo(
        val name: String,
        val kind: AnnoKind,
        val desc: String,
        val scopes: Set<CompletionScope>,
        val priority: Double = 60.0,
    )

    companion object {
        private val ALL_SCOPES = setOf(
            CompletionScope.SCHEMA_HEADER,
            CompletionScope.SCHEMA_FIELD,
            CompletionScope.ENDPOINTS_HEADER,
            CompletionScope.OPERATION,
            CompletionScope.CMD_HEADER,
            CompletionScope.CMD_BODY,
            CompletionScope.FUNC,
        )

        private val OP_AND_ENDPOINTS = setOf(
            CompletionScope.OPERATION,
            CompletionScope.ENDPOINTS_HEADER,
        )

        private val DEF_KEYS = listOf(
            "max_string_length" to "严格模式下默认最大字符串长度",
            "max_array_size" to "严格模式下默认最大数组长度",
        )

        private val OBJECT_KEYWORDS = listOf(
            "version" to "XIDL 规范版本 (\"2.0\")",
            "app" to "应用名称",
            "module" to "模块名称",
            "url" to "服务基础 URL",
            "def" to "全局默认限制常量块",
            "include" to "引入其它 .xidl 文件",
            "tag" to "接口分组标签定义",
            "cmd" to "Cobra CLI 命令定义",
            "schema" to "数据结构 / 枚举定义",
            "endpoints" to "HTTP 接口分组块",
            "middleware" to "HTTP 中间件声明",
            "mcode" to "模块错误码前缀",
            "mname" to "模块注册名",
            "mbasepath" to "模块路由基础路径",
            "mdepends" to "模块依赖声明",
            "interceptors" to "RPC/内部接口拦截器列表",
            "func" to "内部模块函数 (mapi)",
            "xapi" to "外部导出函数 (xapi)",
        )

        private val HTTP_METHODS = listOf(
            "get", "post", "put", "patch", "delete", "options", "head",
        )

        // 与 stage/core/lexer.go 严格同步（按上下文分组，移除 stage 不识别的 @prefix）
        private val ALL_ANNOTATIONS = listOf(
            // ================= 常用通用注解 =================
            AnnoInfo("desc", AnnoKind.SINGLE, "描述说明", ALL_SCOPES, priority = 95.0),
            AnnoInfo("summary", AnnoKind.SINGLE, "接口摘要", OP_AND_ENDPOINTS + CompletionScope.FUNC, priority = 95.0),
            AnnoInfo("name", AnnoKind.SINGLE, "接口实现名 / Go 文件名", setOf(CompletionScope.OPERATION), priority = 95.0),
            AnnoInfo("title", AnnoKind.SINGLE, "标题名称", setOf(CompletionScope.SCHEMA_HEADER, CompletionScope.SCHEMA_FIELD, CompletionScope.OPERATION, CompletionScope.ENDPOINTS_HEADER), priority = 75.0),
            AnnoInfo("deprecated", AnnoKind.ZERO, "标记为已废弃", ALL_SCOPES, priority = 70.0),

            // ================= Schema / 字段 / DAO 注解 =================
            AnnoInfo("table", AnnoKind.SINGLE, "数据库表与 ORM 配置 (t_name;ORM(TORM))", setOf(CompletionScope.SCHEMA_HEADER), priority = 90.0),
            AnnoInfo("column", AnnoKind.SINGLE, "数据库列属性 (PK/AI/CT/UT/DT/NOT NULL/...)", setOf(CompletionScope.SCHEMA_FIELD), priority = 90.0),
            AnnoInfo("format", AnnoKind.SINGLE, "字段格式校验 (email/url/phone/date-time/...)", setOf(CompletionScope.SCHEMA_FIELD), priority = 88.0),
            AnnoInfo("omitempty", AnnoKind.ZERO, "Go 结构体字段追加 omitempty", setOf(CompletionScope.SCHEMA_HEADER, CompletionScope.SCHEMA_FIELD, CompletionScope.CMD_BODY), priority = 80.0),
            AnnoInfo("allof", AnnoKind.MULTI, "组合继承多个 schema (allOf)", setOf(CompletionScope.SCHEMA_HEADER, CompletionScope.SCHEMA_FIELD), priority = 85.0),
            AnnoInfo("oneof", AnnoKind.MULTI, "互斥联合 schema (oneOf)", setOf(CompletionScope.SCHEMA_HEADER, CompletionScope.SCHEMA_FIELD), priority = 78.0),
            AnnoInfo("anyof", AnnoKind.MULTI, "任意联合 schema (anyOf)", setOf(CompletionScope.SCHEMA_HEADER, CompletionScope.SCHEMA_FIELD), priority = 78.0),
            AnnoInfo("min", AnnoKind.SINGLE, "最小值 / 最小长度约束", setOf(CompletionScope.SCHEMA_FIELD), priority = 70.0),
            AnnoInfo("order", AnnoKind.ZERO, "保持字段定义顺序", setOf(CompletionScope.SCHEMA_HEADER, CompletionScope.SCHEMA_FIELD, CompletionScope.OPERATION)),
            AnnoInfo("noescape", AnnoKind.ZERO, "禁止 JSON HTML 转义", setOf(CompletionScope.SCHEMA_HEADER, CompletionScope.SCHEMA_FIELD, CompletionScope.OPERATION, CompletionScope.ENDPOINTS_HEADER)),
            AnnoInfo("type", AnnoKind.SINGLE, "自定义类型映射", setOf(CompletionScope.SCHEMA_HEADER, CompletionScope.SCHEMA_FIELD)),
            AnnoInfo("xtype", AnnoKind.SINGLE, "扩展类型标记", setOf(CompletionScope.SCHEMA_HEADER, CompletionScope.SCHEMA_FIELD)),
            AnnoInfo("i18n", AnnoKind.ZERO, "提取文本用于国际化 (stage i18n)", setOf(CompletionScope.SCHEMA_HEADER, CompletionScope.SCHEMA_FIELD, CompletionScope.OPERATION, CompletionScope.ENDPOINTS_HEADER, CompletionScope.CMD_HEADER, CompletionScope.CMD_BODY)),

            // ================= Endpoint / Operation 注解 =================
            AnnoInfo("tags", AnnoKind.MULTI, "接口分组标签列表", OP_AND_ENDPOINTS, priority = 90.0),
            AnnoInfo("middlewares", AnnoKind.MULTI, "应用的中间件列表", OP_AND_ENDPOINTS, priority = 88.0),
            AnnoInfo("middleware_replace_map", AnnoKind.MULTI, "中间件替换映射 (src:dst)", OP_AND_ENDPOINTS, priority = 75.0),
            AnnoInfo("server", AnnoKind.SINGLE, "所属服务域 (public / private)", OP_AND_ENDPOINTS, priority = 85.0),
            AnnoInfo("prefix_server", AnnoKind.MULTI, "服务域路由前缀 (server:/path)", OP_AND_ENDPOINTS, priority = 75.0),
            AnnoInfo("template", AnnoKind.SINGLE, "CRUD 模板生成 (<op>;<schema>[;DO NOT EDIT])", setOf(CompletionScope.OPERATION), priority = 82.0),
            AnnoInfo("etype", AnnoKind.SINGLE, "接口分类 (admin / policy)", OP_AND_ENDPOINTS, priority = 75.0),
            AnnoInfo("level", AnnoKind.SINGLE, "接口等级", OP_AND_ENDPOINTS),
            AnnoInfo("timeout", AnnoKind.SINGLE, "超时时间（毫秒，大于 0）", OP_AND_ENDPOINTS + CompletionScope.FUNC, priority = 75.0),
            AnnoInfo("permissions", AnnoKind.MULTI, "所需权限列表", OP_AND_ENDPOINTS, priority = 72.0),
            AnnoInfo("scopes", AnnoKind.MULTI, "访问作用域列表", OP_AND_ENDPOINTS),
            AnnoInfo("identities", AnnoKind.MULTI, "允许的身份类型列表", OP_AND_ENDPOINTS),
            AnnoInfo("accountTags", AnnoKind.MULTI, "账号标签约束", OP_AND_ENDPOINTS),
            AnnoInfo("companyTypes", AnnoKind.MULTI, "企业类型约束", OP_AND_ENDPOINTS),
            AnnoInfo("register_gateway_with_auth", AnnoKind.SINGLE, "带鉴权注册到网关", OP_AND_ENDPOINTS),
            AnnoInfo("register_admin_with_auth", AnnoKind.SINGLE, "带鉴权注册到管理端", OP_AND_ENDPOINTS),
            AnnoInfo("nowrap", AnnoKind.ZERO, "响应体不包裹通用外层结构", OP_AND_ENDPOINTS + CompletionScope.SCHEMA_HEADER),
            AnnoInfo("nodoc", AnnoKind.ZERO, "从 OpenAPI 文档中隐藏", OP_AND_ENDPOINTS + setOf(CompletionScope.SCHEMA_HEADER, CompletionScope.SCHEMA_FIELD, CompletionScope.FUNC)),
            AnnoInfo("nonstandard", AnnoKind.ZERO, "标记为非标准接口或结构", OP_AND_ENDPOINTS + setOf(CompletionScope.SCHEMA_HEADER, CompletionScope.SCHEMA_FIELD)),
            AnnoInfo("external", AnnoKind.ZERO, "标记为外部导出接口", OP_AND_ENDPOINTS + CompletionScope.FUNC),
            AnnoInfo("norouter", AnnoKind.ZERO, "不自动注册 HTTP 路由", OP_AND_ENDPOINTS),
            AnnoInfo("approval_supported", AnnoKind.ZERO, "支持审批流接入", OP_AND_ENDPOINTS),

            // ================= CMD / Cobra CLI 注解 =================
            AnnoInfo("use", AnnoKind.SINGLE, "Cobra 命令使用语法", setOf(CompletionScope.CMD_HEADER), priority = 90.0),
            AnnoInfo("short", AnnoKind.SINGLE, "命令简短说明 / flag 简写", setOf(CompletionScope.CMD_HEADER, CompletionScope.CMD_BODY, CompletionScope.SCHEMA_FIELD), priority = 85.0),
            AnnoInfo("long", AnnoKind.SINGLE, "Cobra 命令详细说明", setOf(CompletionScope.CMD_HEADER), priority = 82.0),
            AnnoInfo("parent", AnnoKind.SINGLE, "父命令名称", setOf(CompletionScope.CMD_HEADER), priority = 80.0),
            AnnoInfo("aliases", AnnoKind.MULTI, "Cobra 命令别名列表", setOf(CompletionScope.CMD_HEADER), priority = 78.0),
            AnnoInfo("pflag", AnnoKind.ZERO, "导出为 Cobra pflag 命令行参数", setOf(CompletionScope.CMD_BODY, CompletionScope.SCHEMA_FIELD), priority = 85.0),
            AnnoInfo("pflagenv", AnnoKind.ZERO, "支持从环境变量读取 pflag 参数", setOf(CompletionScope.CMD_BODY, CompletionScope.SCHEMA_FIELD), priority = 82.0),
            AnnoInfo("shorthand", AnnoKind.SINGLE, "pflag 单字符短选项 (如 p)", setOf(CompletionScope.CMD_BODY, CompletionScope.SCHEMA_FIELD), priority = 82.0),

            // ================= OpenAPI 扩展 =================
            AnnoInfo("x", AnnoKind.MULTI, "OpenAPI 扩展属性 (x-tags / mix: / ex:)", ALL_SCOPES),
        )
    }
}

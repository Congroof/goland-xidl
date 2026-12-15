package com.wps.cloud.xidl.language.annotator

import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.lang.annotation.Annotator
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.editor.DefaultLanguageHighlighterColors
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiManager
import com.intellij.psi.PsiPolyVariantReference
import com.intellij.psi.util.PsiTreeUtil
import com.wps.cloud.xidl.language.psi.XidlAnnoString
import com.wps.cloud.xidl.language.psi.XidlBlockMeta
import com.wps.cloud.xidl.language.psi.XidlCmdObject
import com.wps.cloud.xidl.language.psi.XidlDataType
import com.wps.cloud.xidl.language.psi.XidlDefObject
import com.wps.cloud.xidl.language.psi.XidlFile
import com.wps.cloud.xidl.language.psi.XidlFuncDeclaration
import com.wps.cloud.xidl.language.psi.XidlFuncName
import com.wps.cloud.xidl.language.psi.XidlHttpCookie
import com.wps.cloud.xidl.language.psi.XidlHttpHeader
import com.wps.cloud.xidl.language.psi.XidlHttpQuery
import com.wps.cloud.xidl.language.psi.XidlHttpRequestBody
import com.wps.cloud.xidl.language.psi.XidlHttpResponseHeader
import com.wps.cloud.xidl.language.psi.XidlIncludePath
import com.wps.cloud.xidl.language.psi.XidlInterceptorItem
import com.wps.cloud.xidl.language.psi.XidlKeyType
import com.wps.cloud.xidl.language.psi.XidlKeyValue
import com.wps.cloud.xidl.language.psi.XidlMapType
import com.wps.cloud.xidl.language.psi.XidlOperation
import com.wps.cloud.xidl.language.psi.XidlSchemaName
import com.wps.cloud.xidl.language.psi.XidlSchemaObject
import com.wps.cloud.xidl.language.psi.XidlTagRef
import com.wps.cloud.xidl.language.psi.XidlTypeReference
import com.wps.cloud.xidl.language.psi.XidlTypes
import com.wps.cloud.xidl.language.psi.XidlVersionObject
import com.wps.cloud.xidl.language.psi.impl.XidlPsiImplUtil
import com.wps.cloud.xidl.language.reference.XidlInterceptorReference
import com.wps.cloud.xidl.language.reference.XidlSchemaStringReference
import com.wps.cloud.xidl.language.reference.XidlUtil

class XidlAnnotator : Annotator {
    override fun annotate(element: PsiElement, holder: AnnotationHolder) {
        when (element) {
            is XidlTypeReference -> annotateTypeReference(element, holder)
            is XidlFuncName -> annotateFuncName(element, holder)
            is XidlFuncDeclaration -> annotateFuncDeclaration(element, holder)
            is XidlSchemaName -> annotateSchemaName(element, holder)
            is XidlSchemaObject -> annotateSchemaObject(element, holder)
            is XidlKeyType -> annotateKeyType(element, holder)
            is XidlAnnoString -> annotateAnnoString(element, holder)
            is XidlOperation -> annotateOperation(element, holder)
            is XidlDefObject -> annotateDefObject(element, holder)
            is XidlVersionObject -> annotateVersionObject(element, holder)
            is XidlCmdObject -> annotateCmdObject(element, holder)
            is XidlInterceptorItem -> annotateInterceptorItem(element, holder)
            is XidlIncludePath -> annotateIncludePath(element, holder)
            is XidlTagRef -> annotateTagRef(element, holder)
        }
    }

    private fun annotateTypeReference(element: XidlTypeReference, holder: AnnotationHolder) {
        holder.newSilentAnnotation(HighlightSeverity.INFORMATION)
            .range(element.textRange)
            .textAttributes(DefaultLanguageHighlighterColors.CLASS_REFERENCE)
            .create()

        val logicalName = XidlPsiImplUtil.unquote(element.text)
        if (logicalName.isBlank() || logicalName in XidlPsiImplUtil.BUILTIN_TYPES) return

        val reference = element.reference ?: return
        val resolvedEmpty = if (reference is PsiPolyVariantReference) {
            reference.multiResolve(false).isEmpty()
        } else {
            reference.resolve() == null
        }
        if (resolvedEmpty) {
            holder.newAnnotation(HighlightSeverity.WARNING, "无法解析类型引用: $logicalName")
                .range(element.textRange)
                .highlightType(ProblemHighlightType.LIKE_UNKNOWN_SYMBOL)
                .withFix(CreateSchemaQuickFix(logicalName))
                .create()
        }
    }

    private fun annotateFuncName(element: XidlFuncName, holder: AnnotationHolder) {
        val target = element.identifier ?: element.stringLiteral ?: element
        holder.newSilentAnnotation(HighlightSeverity.INFORMATION)
            .range(target.textRange)
            .textAttributes(DefaultLanguageHighlighterColors.FUNCTION_DECLARATION)
            .create()
    }

    /** 校验重复的 `func` / `xapi` 声明（对齐 stage/core/stage.go:314, 335）。 */
    private fun annotateFuncDeclaration(element: XidlFuncDeclaration, holder: AnnotationHolder) {
        val funcName = element.funcName ?: return
        val name = funcName.name.orEmpty()
        if (name.isBlank()) return
        val currentDir = element.containingFile?.originalFile?.virtualFile?.parent
            ?: element.containingFile?.virtualFile?.parent
            ?: return
        val sameNameFuncs = XidlUtil.findFuncsInScope(element.project, name, currentDir)
        if (sameNameFuncs.size <= 1) return

        // 同名且同属 mapi (`func`) 或同属 xapi (`xapi` 或 `@external func`) 时报错
        val isXapi = isExternalOrXapi(element)
        val isMapi = isMapiFunc(element)
        val conflicts = sameNameFuncs.filter { other ->
            other != element && ((isMapi && isMapiFunc(other)) || (isXapi && isExternalOrXapi(other)))
        }
        if (conflicts.isEmpty()) return

        holder.newAnnotation(HighlightSeverity.ERROR, "重复的函数定义: '$name'")
            .range(funcName.textRange)
            .highlightType(ProblemHighlightType.GENERIC_ERROR)
            .create()
    }

    private fun isMapiFunc(decl: XidlFuncDeclaration): Boolean =
        decl.node.findChildByType(XidlTypes.KEYWORD)?.text == "func"

    private fun isExternalOrXapi(decl: XidlFuncDeclaration): Boolean =
        decl.node.findChildByType(XidlTypes.KEYWORD)?.text == "xapi" ||
            XidlPsiImplUtil.hasZeroParamAnno(decl, "@external")

    /**
     * 检测作用域内同名 schema（与 stage/core/stage.go 保持一致，豁免 `error`、`error_code`、`errorCode`）。
     */
    private fun annotateSchemaName(element: XidlSchemaName, holder: AnnotationHolder) {
        val name = element.name.orEmpty()
        if (name.isBlank() || name in ALLOWED_DUPLICATE_SCHEMAS) return

        val currentDir = element.containingFile?.originalFile?.virtualFile?.parent
            ?: element.containingFile?.virtualFile?.parent
            ?: return
        val schemas = XidlUtil.findSchemasInScopedDirectories(element.project, name, currentDir)
        if (schemas.size <= 1) return

        val otherLocations = schemas
            .asSequence()
            .filter { it != element }
            .mapNotNull { it.containingFile?.name }
            .distinct()
            .toList()

        val message = buildString {
            append("重复的 schema 名: '")
            append(name)
            append("' 在作用域内有 ")
            append(schemas.size)
            append(" 处定义")
            if (otherLocations.isNotEmpty()) {
                append(", 其它位置: ")
                append(otherLocations.joinToString(", "))
            }
        }

        holder.newAnnotation(HighlightSeverity.ERROR, message)
            .range(element.textRange)
            .highlightType(ProblemHighlightType.GENERIC_ERROR)
            .create()
    }

    /**
     * 校验 schema 整体语义：
     * 1. 枚举成员不能重复定义、不能混用不同字面量类型、不能与普通字段混写（trans_oai.go:98-190）
     * 2. 带 `@table` 的 DAO schema：ORM(...) 仅允许 XDB/TORM、必须有 PK、INDEX 引用列存在（trans_view.go:879, 2381, 2444）
     */
    private fun annotateSchemaObject(schema: XidlSchemaObject, holder: AnnotationHolder) {
        val bodyBlock = schema.blockMetaList.lastOrNull()
        val keyTypes = bodyBlock?.let { PsiTreeUtil.getChildrenOfTypeAsList(it, XidlKeyType::class.java) }.orEmpty()
        val keyValues = bodyBlock?.let { PsiTreeUtil.getChildrenOfTypeAsList(it, XidlKeyValue::class.java) }.orEmpty()

        // 1. 枚举 / 混合校验
        if (keyTypes.isNotEmpty() && keyValues.isNotEmpty()) {
            for (kv in keyValues) {
                holder.newAnnotation(HighlightSeverity.ERROR, "schema 不能同时混用字段定义与枚举常量")
                    .range(kv.textRange)
                    .create()
            }
        } else if (keyValues.isNotEmpty()) {
            var expectedKind: String? = null
            val seenNames = HashSet<String>()
            for (kv in keyValues) {
                val pair = XidlPsiImplUtil.extractKeyValuePair(kv) ?: continue
                val (keyEl, valEl) = pair
                val memberName = XidlPsiImplUtil.unquote(keyEl.text)
                if (!seenNames.add(memberName)) {
                    holder.newAnnotation(HighlightSeverity.WARNING, "枚举成员重复定义: '$memberName'")
                        .range(keyEl.textRange)
                        .create()
                }
                val currentKind = when (valEl.node?.elementType) {
                    XidlTypes.INTEGER_LITERAL -> "integer"
                    XidlTypes.STRING_LITERAL -> "string"
                    XidlTypes.FLOAT_LITERAL -> "float"
                    else -> "other"
                }
                if (currentKind == "other") {
                    holder.newAnnotation(HighlightSeverity.ERROR, "枚举值仅支持整数、字符串或浮点数常量")
                        .range(valEl.textRange)
                        .create()
                } else if (expectedKind == null) {
                    expectedKind = currentKind
                } else if (expectedKind != currentKind) {
                    holder.newAnnotation(HighlightSeverity.ERROR, "枚举成员类型不一致：期望 $expectedKind，实际为 $currentKind")
                        .range(valEl.textRange)
                        .create()
                }
            }
        }

        // 2. @table / @column (DAO / TORM) 校验
        val tableAnnoStr = findSingleParamAnnoElement(schema.annoStringList, "@table") ?: return
        val tableTag = XidlPsiImplUtil.unquote(tableAnnoStr.text).trim()
        if (tableTag.isEmpty()) return

        val parts = tableTag.split(';').map { it.trim() }
        val tableNamePart = parts.firstOrNull().orEmpty()
        val hasTableName = tableNamePart.substringAfter(':', tableNamePart).isNotBlank()

        for (part in parts) {
            val upper = part.uppercase()
            val ormMatch = ORM_TYPE_REGEX.find(upper)
            if (ormMatch != null) {
                val ormType = ormMatch.groupValues[1]
                if (ormType != "XDB" && ormType != "TORM") {
                    val range = subRangeInElement(tableAnnoStr, part)
                    holder.newAnnotation(HighlightSeverity.ERROR, "不支持的 ORM 类型 '$ormType'，仅支持 ORM(TORM) 或 ORM(XDB)")
                        .range(range)
                        .create()
                }
            }
        }

        if (hasTableName && bodyBlock != null) {
            val allFields = collectSchemaFieldsIncludingAllOf(schema, keyTypes)
            val hasPk = allFields.any { field ->
                val colTag = XidlPsiImplUtil.findSingleParamAnnoValue(field.annoStringList, "@column").orEmpty()
                colTag.split(';').any { it.trim().equals("PK", ignoreCase = true) }
            }
            if (!hasPk) {
                holder.newAnnotation(HighlightSeverity.ERROR, "带 @table 的 schema 至少需要一个字段标注 @column \"PK\" 主键")
                    .range(schema.schemaName?.textRange ?: tableAnnoStr.textRange)
                    .create()
            }

            // 校验 @table 里的 INDEX / UNIQUE INDEX 列名是否存在
            val fieldNames = allFields.mapNotNull { XidlPsiImplUtil.extractKeyTypeName(it) }.toSet()
            for (part in parts) {
                val upper = part.uppercase()
                if (upper.startsWith("INDEX ") || upper.startsWith("UNIQUE INDEX ")) {
                    val idxMatch = TABLE_INDEX_REGEX.find(part) ?: continue
                    val cols = idxMatch.groupValues[2].split(',').map { it.trim().trim('`') }.filter { it.isNotEmpty() }
                    for (col in cols) {
                        if (col !in fieldNames) {
                            val range = subRangeInElement(tableAnnoStr, col, part)
                            holder.newAnnotation(HighlightSeverity.WARNING, "@table 索引引用了不存在的字段: '$col'")
                                .range(range)
                                .create()
                        }
                    }
                }
            }
        }
    }

    private fun subRangeInElement(
        element: PsiElement,
        needle: String,
        withinSegment: String? = null,
    ): com.intellij.openapi.util.TextRange {
        val fullText = element.text
        val baseOffset = if (withinSegment != null) {
            fullText.indexOf(withinSegment).takeIf { it >= 0 } ?: 0
        } else {
            0
        }
        val found = fullText.indexOf(needle, baseOffset)
        return if (found >= 0) {
            com.intellij.openapi.util.TextRange(
                element.textRange.startOffset + found,
                element.textRange.startOffset + found + needle.length,
            )
        } else {
            element.textRange
        }
    }

    private fun collectSchemaFieldsIncludingAllOf(
        schema: XidlSchemaObject,
        directFields: List<XidlKeyType>,
    ): List<XidlKeyType> {
        val result = ArrayList<XidlKeyType>(directFields)
        val currentDir = schema.containingFile?.originalFile?.virtualFile?.parent
            ?: schema.containingFile?.virtualFile?.parent
            ?: return result
        for (block in schema.blockMetaList) {
            val prev = XidlPsiImplUtil.prevNonTriviaSibling(block) ?: continue
            if (prev.node?.elementType == XidlTypes.MULTI_PARAM_ANNOTATION && prev.text == "@allof") {
                val refs = PsiTreeUtil.getChildrenOfTypeAsList(block, XidlAnnoString::class.java)
                for (refStr in refs) {
                    val targetName = XidlPsiImplUtil.unquote(refStr.text)
                    val targetSchemas = XidlUtil.findSchemasInScopedDirectories(schema.project, targetName, currentDir)
                    for (targetNameEl in targetSchemas) {
                        val targetObj = targetNameEl.parent as? XidlSchemaObject ?: continue
                        val targetBlock = targetObj.blockMetaList.lastOrNull() ?: continue
                        result.addAll(PsiTreeUtil.getChildrenOfTypeAsList(targetBlock, XidlKeyType::class.java))
                    }
                }
            }
        }
        return result
    }

    /**
     * 校验字段/参数 (`XidlKeyType`) 规则：
     * 1. 必填字段禁止默认值 + 默认值类型匹配（parser.y:573-608）
     * 2. 禁止 map 嵌套、[]map、以及 path/query/header/cookie 中使用 map（trans_oai.go:280-295）
     * 3. 响应头 `!! { ... }` 仅允许非空 `string` 或 `[]string`（trans_oai.go:647-695）
     */
    private fun annotateKeyType(keyType: XidlKeyType, holder: AnnotationHolder) {
        val dataType = keyType.dataType
        val defaultLiteral = XidlPsiImplUtil.extractKeyTypeDefaultLiteral(keyType)
        val isOptional = XidlPsiImplUtil.isOptionalKeyType(keyType)

        // 1. 默认值校验
        if (defaultLiteral != null) {
            if (!isOptional) {
                holder.newAnnotation(HighlightSeverity.ERROR, "只有可选字段（带 '?'）才允许设置默认值")
                    .range(defaultLiteral.textRange)
                    .withFix(MakeFieldOptionalQuickFix(keyType))
                    .create()
            } else if (dataType != null) {
                checkDefaultValueType(dataType, defaultLiteral, holder)
            }
        }

        if (dataType == null) return

        // 2. 响应头类型校验（必须在通用 map 检查前或并列执行）
        val enclosingRespHeader = PsiTreeUtil.getParentOfType(keyType, XidlHttpResponseHeader::class.java)
        if (enclosingRespHeader != null) {
            if (!isValidResponseHeaderType(dataType)) {
                holder.newAnnotation(HighlightSeverity.ERROR, "响应头字段类型仅支持非空 string 或 []string")
                    .range(dataType.textRange)
                    .create()
            }
            return
        }

        // 3. map 约束校验
        val inHttpParam = isInHttpParameter(keyType)
        validateMapConstraints(dataType, allowTopLevelMap = !inHttpParam, holder = holder)
    }

    private fun checkDefaultValueType(dataType: XidlDataType, literal: PsiElement, holder: AnnotationHolder) {
        val litType = literal.node?.elementType ?: return
        val baseKind = resolveUnderlyingDefaultKind(dataType) ?: run {
            holder.newAnnotation(HighlightSeverity.ERROR, "当前字段类型不支持设置默认值")
                .range(literal.textRange)
                .create()
            return
        }
        val valid = when (litType) {
            XidlTypes.INTEGER_LITERAL -> baseKind == "integer"
            XidlTypes.FLOAT_LITERAL -> baseKind == "float"
            XidlTypes.BOOLEAN_LITERAL -> baseKind == "bool"
            XidlTypes.STRING_LITERAL -> baseKind == "string" || baseKind == "datetime" || baseKind == "object"
            else -> true
        }
        if (!valid) {
            holder.newAnnotation(HighlightSeverity.ERROR, "默认值类型与字段类型不匹配")
                .range(literal.textRange)
                .create()
        }
    }

    private fun resolveUnderlyingDefaultKind(dataType: XidlDataType): String? {
        val ptr = dataType.pointerType
        if (ptr != null) {
            // *T 的基础类型
            val innerScalar = ptr.scalarType
            if (innerScalar != null) return scalarKind(innerScalar.simpleType.text)
            if (ptr.typeReference != null) return "object"
            return null
        }
        val scalar = dataType.scalarType
        if (scalar != null) return scalarKind(scalar.simpleType.text)
        if (dataType.typeReference != null) return "object"
        return null
    }

    private fun scalarKind(simpleType: String): String? = when (simpleType) {
        in XidlPsiImplUtil.INTEGER_TYPES -> "integer"
        in XidlPsiImplUtil.FLOAT_TYPES -> "float"
        "bool" -> "bool"
        "string" -> "string"
        "datetime" -> "datetime"
        else -> null
    }

    private fun isInHttpParameter(keyType: XidlKeyType): Boolean {
        if (PsiTreeUtil.getParentOfType(
                keyType,
                XidlHttpQuery::class.java,
                XidlHttpHeader::class.java,
                XidlHttpCookie::class.java,
            ) != null
        ) {
            return true
        }
        // http_path 内的路径参数块：BLOCK_META 的 parent 是 XidlOperation 且前一个非 trivia 兄弟是 '/'
        val block = keyType.parent as? XidlBlockMeta ?: return false
        if (block.parent is XidlOperation) {
            val prev = XidlPsiImplUtil.prevNonTriviaSibling(block)
            if (prev?.node?.elementType == XidlTypes.DIVIDE) return true
        }
        return false
    }

    /** 检查 map 嵌套、`[]map` 以及在 path/query/header/cookie 中使用 map。 */
    private fun validateMapConstraints(dataType: XidlDataType, allowTopLevelMap: Boolean, holder: AnnotationHolder) {
        val mapNode = dataType.mapType ?: dataType.pointerType?.mapType
        if (mapNode != null) {
            if (!allowTopLevelMap) {
                holder.newAnnotation(HighlightSeverity.ERROR, "不支持在此位置使用 map（禁止在参数、数组或 map 内部嵌套使用 map）")
                    .range(mapNode.textRange)
                    .create()
                return
            }
            // map<K, V> 的 key 和 value 均不允许嵌套 map
            for (childType in mapNode.dataTypeList) {
                validateMapConstraints(childType, allowTopLevelMap = false, holder = holder)
            }
            return
        }

        val arrNode = dataType.arrayType
        if (arrNode != null) {
            validateMapConstraints(arrNode.dataType, allowTopLevelMap = false, holder = holder)
            return
        }

        val chanNode = dataType.chanType ?: dataType.pointerType?.chanType
        if (chanNode != null) {
            validateMapConstraints(chanNode.dataType, allowTopLevelMap = true, holder = holder)
        }
    }

    /** 对齐 stage/core/trans_oai.go `isStrings`：仅允许非空 `string` 或元素非空的 `[]string`。 */
    private fun isValidResponseHeaderType(dataType: XidlDataType): Boolean {
        val scalar = dataType.scalarType
        if (scalar != null && scalar.simpleType.text == "string") return true
        val arr = dataType.arrayType
        if (arr != null) {
            val elemScalar = arr.dataType.scalarType
            if (elemScalar != null && elemScalar.simpleType.text == "string") return true
        }
        return false
    }

    private fun annotateAnnoString(element: XidlAnnoString, holder: AnnotationHolder) {
        // 1. 校验 @allof / @oneof / @anyof / @template 引用的 schema 是否存在
        for (ref in element.references) {
            if (ref is XidlSchemaStringReference) {
                val targetName = ref.rangeInElement.substring(element.text)
                if (targetName.isNotBlank() &&
                    targetName !in XidlPsiImplUtil.BUILTIN_TYPES &&
                    ref.multiResolve(false).isEmpty()
                ) {
                    val absoluteRange = ref.rangeInElement.shiftRight(element.textRange.startOffset)
                    holder.newAnnotation(HighlightSeverity.WARNING, "无法解析 schema 引用: $targetName")
                        .range(absoluteRange)
                        .highlightType(ProblemHighlightType.LIKE_UNKNOWN_SYMBOL)
                        .withFix(CreateSchemaQuickFix(targetName))
                        .create()
                }
            }
        }

        val parentBlock = element.parent as? XidlBlockMeta
        if (parentBlock != null) {
            val prevAnno = XidlPsiImplUtil.prevNonTriviaSibling(parentBlock) ?: return
            if (prevAnno.node?.elementType != XidlTypes.MULTI_PARAM_ANNOTATION) return
            val value = XidlPsiImplUtil.unquote(element.text)
            when (prevAnno.text) {
                "@prefix_server" -> {
                    val errMsg = validatePrefixServer(value)
                    if (errMsg != null) {
                        holder.newAnnotation(HighlightSeverity.ERROR, "无效的 @prefix_server 格式: $errMsg")
                            .range(element.textRange)
                            .create()
                    }
                }
                "@middleware_replace_map" -> {
                    val parts = value.split(':')
                    if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) {
                        holder.newAnnotation(HighlightSeverity.ERROR, "无效的 @middleware_replace_map 格式，应为 \"src:dst\"")
                            .range(element.textRange)
                            .create()
                    }
                }
            }
            return
        }

        // 单参数注解格式校验
        val prevAnno = XidlPsiImplUtil.prevNonTriviaSibling(element) ?: return
        if (prevAnno.node?.elementType != XidlTypes.SINGLE_PARAM_ANNOTATION) return
        val value = XidlPsiImplUtil.unquote(element.text)
        when (prevAnno.text) {
            "@timeout" -> {
                val ms = value.toLongOrNull()
                if (ms == null || ms <= 0L) {
                    holder.newAnnotation(HighlightSeverity.ERROR, "@timeout 必须为大于 0 的整数（毫秒）")
                        .range(element.textRange)
                        .create()
                }
            }
            "@template" -> {
                val items = value.split(';')
                val op = items.firstOrNull().orEmpty()
                if (op !in VALID_TEMPLATES) {
                    holder.newAnnotation(
                        HighlightSeverity.ERROR,
                        "不支持的 @template 操作 '$op'，仅支持: ${VALID_TEMPLATES.joinToString(", ")}",
                    )
                        .range(element.textRange)
                        .create()
                } else if (items.size < 2 || items[1].isBlank()) {
                    holder.newAnnotation(HighlightSeverity.ERROR, "@template 缺少 schema 名，格式应为 \"<op>;<schema>[;DO NOT EDIT]\"")
                        .range(element.textRange)
                        .create()
                } else if (items.size > 2 && items[2] != "DO NOT EDIT") {
                    holder.newAnnotation(HighlightSeverity.WARNING, "@template 第三段仅支持 \"DO NOT EDIT\"")
                        .range(element.textRange)
                        .create()
                }
            }
        }
    }

    /**
     * 校验 operation 语义约束：
     * - `get`/`head`/`options` 禁止请求体
     * - 禁止重复 `?`/`!`/`~`/`.`
     * - 作用域内重复路由（同 method + path）与重复 `@name`
     */
    private fun annotateOperation(op: XidlOperation, holder: AnnotationHolder) {
        val method = op.httpMethod.text
        var queryCount = 0
        var headerCount = 0
        var cookieCount = 0
        var bodyCount = 0

        var child: PsiElement? = op.firstChild
        while (child != null) {
            when (child) {
                is XidlHttpQuery -> if (++queryCount > 1) {
                    holder.newAnnotation(HighlightSeverity.ERROR, "重复的请求 query 定义").range(child.textRange).create()
                }
                is XidlHttpHeader -> if (++headerCount > 1) {
                    holder.newAnnotation(HighlightSeverity.ERROR, "重复的请求 header 定义").range(child.textRange).create()
                }
                is XidlHttpCookie -> if (++cookieCount > 1) {
                    holder.newAnnotation(HighlightSeverity.ERROR, "重复的请求 cookie 定义").range(child.textRange).create()
                }
                is XidlHttpRequestBody -> {
                    bodyCount++
                    if (method in METHODS_WITHOUT_BODY) {
                        holder.newAnnotation(HighlightSeverity.ERROR, "$method 请求不允许携带请求体")
                            .range(child.textRange)
                            .withFix(RemoveRequestBodyQuickFix(child))
                            .create()
                    } else if (bodyCount > 1) {
                        holder.newAnnotation(HighlightSeverity.ERROR, "重复的请求体定义").range(child.textRange).create()
                    }
                }
            }
            child = child.nextSibling
        }

        // 作用域内重复路由 & 重复 @name 检查
        val currentDir = op.containingFile?.originalFile?.virtualFile?.parent
            ?: op.containingFile?.virtualFile?.parent
            ?: return
        val index = XidlUtil.getScopeIndex(op.project, currentDir)

        val myPath = XidlPsiImplUtil.extractOperationPath(op)
        if (myPath.isNotEmpty()) {
            val dupRoute = index.operations.any { other ->
                other != op &&
                    other.httpMethod.text == method &&
                    XidlPsiImplUtil.extractOperationPath(other) == myPath
            }
            if (dupRoute) {
                holder.newAnnotation(HighlightSeverity.ERROR, "重复的接口路由: '$method' $myPath")
                    .range(op.httpMethod.textRange)
                    .create()
            }
        }

        val nameAnno = findSingleParamAnnoElement(op.annoStringList, "@name")
        if (nameAnno != null) {
            val myName = XidlPsiImplUtil.unquote(nameAnno.text)
            if (myName.isNotBlank()) {
                val dupName = index.operations.any { other ->
                    other != op && XidlPsiImplUtil.findSingleParamAnnoValue(other.annoStringList, "@name") == myName
                }
                if (dupName) {
                    holder.newAnnotation(HighlightSeverity.ERROR, "重复的接口 @name: '$myName'")
                        .range(nameAnno.textRange)
                        .create()
                }
            }
        }
    }

    /** 校验 `def { ... }` 仅允许 `max_string_length` 与 `max_array_size` 整数常量（stage.go:1275-1287）。 */
    private fun annotateDefObject(defObj: XidlDefObject, holder: AnnotationHolder) {
        val kvs = PsiTreeUtil.findChildrenOfType(defObj, XidlKeyValue::class.java)
        for (kv in kvs) {
            val pair = XidlPsiImplUtil.extractKeyValuePair(kv)
            if (pair == null) {
                holder.newAnnotation(HighlightSeverity.ERROR, "def 块仅支持常量赋值（max_string_length / max_array_size）")
                    .range(kv.textRange)
                    .create()
                continue
            }
            val (keyEl, valEl) = pair
            val keyName = XidlPsiImplUtil.unquote(keyEl.text)
            if (keyName != "max_string_length" && keyName != "max_array_size") {
                holder.newAnnotation(HighlightSeverity.ERROR, "def 块仅允许 'max_string_length' 或 'max_array_size'")
                    .range(keyEl.textRange)
                    .create()
            }
            if (valEl.node?.elementType != XidlTypes.INTEGER_LITERAL) {
                holder.newAnnotation(HighlightSeverity.ERROR, "def 常量值必须为整数")
                    .range(valEl.textRange)
                    .create()
            }
        }
    }

    /** 校验 `version` 必须为 `"2.0"`（stage.go:936-945）。 */
    private fun annotateVersionObject(versionObj: XidlVersionObject, holder: AnnotationHolder) {
        val valueNode = versionObj.node.findChildByType(XidlTypes.STRING_LITERAL)
            ?: versionObj.node.findChildByType(XidlTypes.IDENTIFIER)
            ?: return
        val version = XidlPsiImplUtil.unquote(valueNode.text)
        if (version != "2.0") {
            holder.newAnnotation(HighlightSeverity.ERROR, "未知的 xidl 版本 '$version'，stage 要求必须为 \"2.0\"")
                .range(valueNode.textRange)
                .withFix(FixVersionQuickFix(versionObj))
                .create()
        }
    }

    /** 校验顶层 `cmd` 层级：重复 `cmd root` 或缺少 `cmd root`（stage.go:1321-1325）。 */
    private fun annotateCmdObject(cmdObj: XidlCmdObject, holder: AnnotationHolder) {
        // 仅检查顶层 cmd（嵌套子命令的 parent 是 XidlBlockMeta）
        if (cmdObj.parent !is XidlFile) return
        val cmdNameEl = cmdObj.cmdName ?: return
        val name = cmdNameEl.name
        val currentDir = cmdObj.containingFile?.originalFile?.virtualFile?.parent
            ?: cmdObj.containingFile?.virtualFile?.parent
            ?: return
        val topLevelCmds = XidlUtil.getScopeIndex(cmdObj.project, currentDir)
            .cmds
            .filter { it.parent is XidlFile }

        val roots = topLevelCmds.filter { it.cmdName?.name == "root" }
        if (name == "root" && roots.size > 1) {
            holder.newAnnotation(HighlightSeverity.ERROR, "重复定义顶层 cmd root")
                .range(cmdNameEl.textRange)
                .create()
        } else if (name != "root" && roots.isEmpty()) {
            holder.newAnnotation(HighlightSeverity.ERROR, "缺少顶层 'cmd root' 定义")
                .range(cmdNameEl.textRange)
                .create()
        }
    }

    /** 校验 `interceptors { "group:funcName" }` 格式（stage.go:1489-1496）。 */
    private fun annotateInterceptorItem(item: XidlInterceptorItem, holder: AnnotationHolder) {
        val raw = XidlPsiImplUtil.unquote(item.text)
        if (XidlInterceptorReference.interceptorFileBase(raw) == null) {
            holder.newAnnotation(HighlightSeverity.ERROR, "无效的 interceptor 格式，应为 \"group:funcName\"")
                .range(item.textRange)
                .create()
        }
    }

    /** 校验 `include { "..." }` 目标文件是否存在以及是否构成循环引用。 */
    private fun annotateIncludePath(includePath: XidlIncludePath, holder: AnnotationHolder) {
        val relPath = XidlPsiImplUtil.unquote(includePath.text)
        if (relPath.isEmpty()) return
        val currentFile = includePath.containingFile?.originalFile?.virtualFile
            ?: includePath.containingFile?.virtualFile
            ?: return
        val currentDir = currentFile.parent ?: return
        val targetFile = currentDir.findFileByRelativePath(relPath)
        if (targetFile == null || targetFile.isDirectory || !targetFile.exists()) {
            holder.newAnnotation(HighlightSeverity.ERROR, "找不到 include 文件: '$relPath'")
                .range(includePath.textRange)
                .highlightType(ProblemHighlightType.LIKE_UNKNOWN_SYMBOL)
                .create()
            return
        }

        // 检测循环 include（包括自引用与间接循环）
        val cycleChain = findIncludeCycle(includePath.project, currentFile, targetFile)
        if (cycleChain != null) {
            holder.newAnnotation(HighlightSeverity.ERROR, "检测到循环 include: ${cycleChain.joinToString(" -> ")}")
                .range(includePath.textRange)
                .create()
        }
    }

    private fun findIncludeCycle(
        project: com.intellij.openapi.project.Project,
        originFile: VirtualFile,
        firstTarget: VirtualFile,
    ): List<String>? {
        if (firstTarget == originFile) return listOf(originFile.name, firstTarget.name)
        val psiManager = PsiManager.getInstance(project)
        val visited = HashSet<VirtualFile>()
        val path = ArrayDeque<VirtualFile>()
        path.addLast(originFile)

        fun dfs(current: VirtualFile): List<String>? {
            if (current == originFile) {
                return (path.map { it.name }) + originFile.name
            }
            if (!visited.add(current)) return null
            path.addLast(current)
            val psi = psiManager.findFile(current) as? XidlFile
            if (psi != null) {
                val includes = PsiTreeUtil.findChildrenOfType(psi, XidlIncludePath::class.java)
                val dir = current.parent
                for (inc in includes) {
                    val rel = XidlPsiImplUtil.unquote(inc.text)
                    val next = dir?.findFileByRelativePath(rel) ?: continue
                    if (next.isDirectory || !next.exists()) continue
                    val found = dfs(next)
                    if (found != null) return found
                }
            }
            path.removeLast()
            return null
        }

        return dfs(firstTarget)
    }

    /** 校验 `tag "group" { "tag1" }` 中引用的 tag 是否在作用域内定义。 */
    private fun annotateTagRef(tagRef: XidlTagRef, holder: AnnotationHolder) {
        val currentDir = tagRef.containingFile?.originalFile?.virtualFile?.parent
            ?: tagRef.containingFile?.virtualFile?.parent
            ?: return
        val index = XidlUtil.getScopeIndex(tagRef.project, currentDir)
        // 仅当作用域内存在 tag 定义时提示未找到
        if (index.tags.isEmpty()) return
        val ref = tagRef.reference as? PsiPolyVariantReference ?: return
        if (ref.multiResolve(false).isEmpty()) {
            val name = XidlPsiImplUtil.unquote(tagRef.text)
            holder.newAnnotation(HighlightSeverity.WARNING, "未找到 tag 定义: '$name'")
                .range(tagRef.textRange)
                .highlightType(ProblemHighlightType.LIKE_UNKNOWN_SYMBOL)
                .create()
        }
    }

    private fun findSingleParamAnnoElement(annoStrings: List<XidlAnnoString>, annoName: String): XidlAnnoString? {
        for (annoStr in annoStrings) {
            val prev = XidlPsiImplUtil.prevNonTriviaSibling(annoStr) ?: continue
            if (prev.node?.elementType == XidlTypes.SINGLE_PARAM_ANNOTATION && prev.text == annoName) {
                return annoStr
            }
        }
        return null
    }

    companion object {
        private val ALLOWED_DUPLICATE_SCHEMAS = setOf("error", "error_code", "errorCode")
        private val METHODS_WITHOUT_BODY = setOf("get", "head", "options")
        private val VALID_TEMPLATES = setOf("get", "create", "update", "list", "delete")
        private val ORM_TYPE_REGEX = Regex("ORM\\((.*?)\\)")
        private val TABLE_INDEX_REGEX = Regex("(?i)INDEX\\s+([^(]*)\\(([^)]*)\\)")

        fun validatePrefixServer(s: String): String? {
            if (s.isEmpty()) return "值不能为空"
            val hashIdx = s.indexOf('#')
            val serverPort = if (hashIdx >= 0) {
                if (hashIdx == 0) return "'#' 前缺少 prefix"
                if (hashIdx + 1 >= s.length) return "'#' 后缺少 server:port"
                s.substring(hashIdx + 1)
            } else {
                s
            }
            val parts = serverPort.split(':')
            if (parts.size != 2) return "应为 prefix#server:port 或 server:port 格式"
            if (parts[0].isEmpty()) return "server 不能为空"
            if (parts[1].isEmpty()) return "port 不能为空"
            if (parts[1].any { it !in '0'..'9' }) return "port 必须为纯数字"
            return null
        }
    }
}

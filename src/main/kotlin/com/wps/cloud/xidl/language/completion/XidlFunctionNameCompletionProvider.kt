package com.wps.cloud.xidl.language.completion

import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.completion.CompletionProvider
import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.util.PlatformIcons
import com.intellij.util.ProcessingContext
import com.wps.cloud.xidl.language.navigation.XidlPresentationUtil
import com.wps.cloud.xidl.language.psi.XidlFile
import com.wps.cloud.xidl.language.psi.XidlFuncDeclaration
import com.wps.cloud.xidl.language.psi.XidlHttpResponse
import com.wps.cloud.xidl.language.psi.XidlOperation
import com.wps.cloud.xidl.language.psi.XidlSchemaName
import com.wps.cloud.xidl.language.psi.XidlTypes
import com.wps.cloud.xidl.language.psi.impl.XidlPsiImplUtil
import com.wps.cloud.xidl.language.reference.XidlUtil

class XidlFunctionNameCompletionProvider : CompletionProvider<CompletionParameters>() {
    override fun addCompletions(
        parameters: CompletionParameters,
        context: ProcessingContext,
        resultSet: CompletionResultSet,
    ) {
        val position = parameters.position
        if (!isTypePosition(position)) return

        val project = position.project
        val currentFile = parameters.originalFile
        val currentDir = currentFile.virtualFile?.parent

        val addedNames = HashSet<String>()

        val currentXidlFile = currentFile as? XidlFile
        val localSchemas = currentXidlFile?.let {
            PsiTreeUtil.findChildrenOfType(it, XidlSchemaName::class.java)
        } ?: emptyList()

        for (schema in localSchemas) {
            val schemaName = schema.name ?: continue
            if (schemaName.isEmpty() || !addedNames.add(schemaName)) continue
            resultSet.addElement(
                LookupElementBuilder.create(schemaName)
                    .withIcon(PlatformIcons.CLASS_ICON)
                    .withTypeText("Schema")
            )
        }

        if (currentDir != null) {
            val scopedSchemas = XidlUtil.findAllSchemasInScope(project, currentDir)
            for (schema in scopedSchemas) {
                val schemaName = (schema as? XidlSchemaName)?.name ?: XidlPsiImplUtil.unquote(schema.text)
                if (schemaName.isEmpty() || !addedNames.add(schemaName)) continue
                val vFile = schema.containingFile?.virtualFile
                val tail = vFile?.let { " (${XidlPresentationUtil.relativePath(project, it)})" }.orEmpty()
                resultSet.addElement(
                    LookupElementBuilder.create(schemaName)
                        .withIcon(PlatformIcons.CLASS_ICON)
                        .withTailText(tail, true)
                        .withTypeText("Schema")
                )
            }
        }

        for (type in BUILTIN_TYPES) {
            resultSet.addElement(
                LookupElementBuilder.create(type)
                    .withIcon(PlatformIcons.CLASS_ICON)
                    .withTypeText("Built-in Type")
            )
        }
    }

    /**
     * 精确判断光标是否位于合法的类型上下文，避免在逗号分隔的字段列表中误弹类型补全：
     * - 直接跟在 `:`, `*`, `]`, `<`, `chan`, `.` 之后
     * - 位于 HTTP 响应状态码（如 `200 <caret>`）之后
     * - 位于 `map<K, <caret>>` 逗号之后
     * - 位于 `func`/`xapi` 的参数类型或返回值括号内
     */
    private fun isTypePosition(position: PsiElement): Boolean {
        val prevLeaf = PsiTreeUtil.prevVisibleLeaf(position) ?: return false
        val prevType = prevLeaf.node?.elementType ?: return false

        if (prevType in DIRECT_TYPE_PREV_TOKENS) return true

        // 200 <caret> 响应体类型（必须与状态码之间有空白，排除正在输入状态码本身 `20<caret>`）
        if (prevType == XidlTypes.INTEGER_LITERAL && prevLeaf.textRange.endOffset < position.textRange.startOffset) {
            return PsiTreeUtil.getParentOfType(position, XidlHttpResponse::class.java, XidlOperation::class.java) != null
        }

        // map<K, <caret>> 的 value 类型
        if (prevType == XidlTypes.COMMA && isInsideMapGeneric(prevLeaf)) {
            return true
        }

        // func / xapi 参数类型和返回值列表
        val funcDecl = PsiTreeUtil.getParentOfType(position, XidlFuncDeclaration::class.java)
        if (funcDecl != null) {
            // func Name(param <caret>) 或 func Name() (<caret>) 或 func Name() (T1, <caret>)
            if (prevType == XidlTypes.IDENTIFIER) {
                // 排除紧跟在 func/xapi 后的函数名本身
                val beforePrev = PsiTreeUtil.prevVisibleLeaf(prevLeaf)
                if (beforePrev?.node?.elementType == XidlTypes.KEYWORD) return false
                return true
            }
            if (prevType == XidlTypes.LPAREN || prevType == XidlTypes.COMMA) {
                // 只有在第二个 '(' (返回值列表) 内才直接由 '(' / ',' 触发类型补全
                return isInFuncReturnList(funcDecl, position)
            }
        }

        return false
    }

    private fun isInsideMapGeneric(commaLeaf: PsiElement): Boolean {
        var angleDepth = 0
        var cur: PsiElement? = PsiTreeUtil.prevVisibleLeaf(commaLeaf)
        var steps = 0
        while (cur != null && steps < 30) {
            when (cur.node?.elementType) {
                XidlTypes.RANGLE -> angleDepth++
                XidlTypes.LANGLE -> {
                    if (angleDepth == 0) {
                        return PsiTreeUtil.prevVisibleLeaf(cur)?.node?.elementType == XidlTypes.MAP
                    }
                    angleDepth--
                }
                XidlTypes.SEMICOLON, XidlTypes.LBRACE, XidlTypes.RBRACE -> return false
            }
            cur = PsiTreeUtil.prevVisibleLeaf(cur)
            steps++
        }
        return false
    }

    private fun isInFuncReturnList(funcDecl: XidlFuncDeclaration, position: PsiElement): Boolean {
        val offset = position.textRange.startOffset
        var parenPairsClosed = 0
        var leaf: PsiElement? = PsiTreeUtil.getDeepestFirst(funcDecl)
        while (leaf != null && leaf.textRange.startOffset < offset) {
            if (leaf.node?.elementType == XidlTypes.RPAREN) {
                parenPairsClosed++
            }
            leaf = PsiTreeUtil.nextLeaf(leaf)
        }
        return parenPairsClosed >= 1
    }

    companion object {
        private val DIRECT_TYPE_PREV_TOKENS = setOf(
            XidlTypes.COLON,
            XidlTypes.MULTIPLY,
            XidlTypes.RBRACKET,
            XidlTypes.LANGLE,
            XidlTypes.CHAN,
            XidlTypes.DOT,
        )

        private val BUILTIN_TYPES = listOf(
            "byte", "int", "int8", "int16", "int32", "int64",
            "uint", "uint8", "uint16", "uint32", "uint64",
            "float32", "float64", "bool", "string", "datetime",
            "any", "map", "chan", "interface", "RawMessage",
        )
    }
}

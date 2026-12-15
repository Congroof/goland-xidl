package com.wps.cloud.xidl.language.formatting

import com.intellij.formatting.ASTBlock
import com.intellij.formatting.Alignment
import com.intellij.formatting.Block
import com.intellij.formatting.ChildAttributes
import com.intellij.formatting.FormattingContext
import com.intellij.formatting.FormattingModel
import com.intellij.formatting.FormattingModelBuilder
import com.intellij.formatting.FormattingModelProvider
import com.intellij.formatting.Indent
import com.intellij.formatting.Spacing
import com.intellij.formatting.SpacingBuilder
import com.intellij.formatting.Wrap
import com.intellij.lang.ASTNode
import com.intellij.psi.PsiComment
import com.intellij.psi.TokenType
import com.intellij.psi.codeStyle.CodeStyleSettings
import com.intellij.psi.formatter.common.AbstractBlock
import com.wps.cloud.xidl.language.XidlLanguage
import com.wps.cloud.xidl.language.psi.XidlTypes

/**
 * Xidl AST 格式化模型（用于选区/片段格式化、粘贴缩进、Live Template 格式化与回车自动缩进；
 * 全文件格式化由 [XidlDocumentFormattingService] 执行，规则与 VSCode `xidl-lsp/format.go` 完全对齐）。
 */
class XidlFormattingModelBuilder : FormattingModelBuilder {

    override fun createModel(formattingContext: FormattingContext): FormattingModel {
        val settings = formattingContext.codeStyleSettings
        val spacingBuilder = createSpacingBuilder(settings)
        val rootBlock = XidlBlock(formattingContext.node, null, null, spacingBuilder)
        return FormattingModelProvider.createFormattingModelForPsiFile(
            formattingContext.containingFile,
            rootBlock,
            settings,
        )
    }

    private fun createSpacingBuilder(settings: CodeStyleSettings): SpacingBuilder {
        return SpacingBuilder(settings, XidlLanguage.INSTANCE)
            // ================= operation 布局 =================
            .beforeInside(XidlTypes.HTTP_QUERY, XidlTypes.OPERATION).lineBreakInCode()
            .beforeInside(XidlTypes.HTTP_HEADER, XidlTypes.OPERATION).lineBreakInCode()
            .beforeInside(XidlTypes.HTTP_COOKIE, XidlTypes.OPERATION).lineBreakInCode()
            .beforeInside(XidlTypes.HTTP_REQUEST_BODY, XidlTypes.OPERATION).lineBreakInCode()
            .beforeInside(XidlTypes.HTTP_RESPONSE, XidlTypes.OPERATION).lineBreakInCode()
            .beforeInside(XidlTypes.SEMICOLON, XidlTypes.OPERATION).lineBreakInCode()
            // HTTP_METHOD 和紧随的 `/` 之间必须有空格: `get /a/b`
            .after(XidlTypes.HTTP_METHOD).spaces(1)
            // 响应头 `!! { ... }` 与状态码分列在相邻行
            .beforeInside(XidlTypes.HTTP_RESPONSE_HEADER, XidlTypes.HTTP_RESPONSE).lineBreakInCode()
            .afterInside(XidlTypes.HTTP_RESPONSE_HEADER, XidlTypes.HTTP_RESPONSE).lineBreakInCode()

            // ================= 请求/响应段前缀符号 =================
            .between(XidlTypes.QUESTION, XidlTypes.BLOCK_META).spaces(1)
            .between(XidlTypes.EXCLAMATION, XidlTypes.BLOCK_META).spaces(1)
            .between(XidlTypes.TILDE, XidlTypes.BLOCK_META).spaces(1)
            // `!!` 两个叹号紧贴，不插入空格
            .between(XidlTypes.EXCLAMATION, XidlTypes.HTTP_HEADER).spaces(0)
            // HTTP 请求体 `. body` / `. { ... }` / `. "application/json" body`：`.` 后保留 1 空格
            .afterInside(XidlTypes.DOT, XidlTypes.HTTP_REQUEST_BODY).spaces(1)

            // `/` 两侧默认紧贴（http_path `/a/b` 和 `/{id: string}/b`）；
            // 放在 before(BLOCK_META) 之前，确保 `/{` 之间不插入空格
            .around(XidlTypes.DIVIDE).spaces(0)

            // ================= 通用 block: `{` 前 1 空格，`{` 后换行、`}` 前换行 =================
            .before(XidlTypes.BLOCK_META).spaces(1)
            .afterInside(XidlTypes.LBRACE, XidlTypes.BLOCK_META).lineBreakInCode()
            .beforeInside(XidlTypes.RBRACE, XidlTypes.BLOCK_META).lineBreakInCode()

            // 函数名与 `(` 紧贴；`)` 与返回值 `(` 之间 1 空格；括号/方括号/尖括号内侧紧贴
            .between(XidlTypes.FUNC_NAME, XidlTypes.LPAREN).spaces(0)
            .between(XidlTypes.RPAREN, XidlTypes.LPAREN).spaces(1)
            .after(XidlTypes.LPAREN).spaces(0)
            .before(XidlTypes.RPAREN).spaces(0)
            .after(XidlTypes.LBRACKET).spaces(0)
            .before(XidlTypes.RBRACKET).spaces(0)
            .after(XidlTypes.LANGLE).spaces(0)
            .before(XidlTypes.RANGLE).spaces(0)
            .before(XidlTypes.LANGLE).spaces(0)

            // 类型细节：指针 `*T`、范围 `string[1, 64]`、数组 `[]T` / `[][]T` 均紧贴
            .after(XidlTypes.MULTIPLY).spaces(0)
            .betweenInside(XidlTypes.SIMPLE_TYPE, XidlTypes.LBRACKET, XidlTypes.SCALAR_TYPE).spaces(0)
            .afterInside(XidlTypes.RBRACKET, XidlTypes.ARRAY_TYPE).spaces(0)

            // 关键字与 chan 之后保留 1 空格
            .after(XidlTypes.KEYWORD).spaces(1)
            .after(XidlTypes.CHAN).spaces(1)

            // 逗号/冒号/等号/可选标记/分号
            .before(XidlTypes.COMMA).spaces(0)
            .after(XidlTypes.COMMA).spaces(1)
            .before(XidlTypes.COLON).spaces(0)
            .after(XidlTypes.COLON).spaces(1)
            .around(XidlTypes.ASSIGN).spaces(1)
            .before(XidlTypes.QUESTION).spaces(0)
            .before(XidlTypes.SEMICOLON).spaces(0)

            // chan 方向符: `<- chan T` / `-> chan T`
            .after(XidlTypes.CHAN_RECV).spaces(1)
            .after(XidlTypes.CHAN_SEND).spaces(1)
    }
}

/**
 * `{` 和 `}` 之间保持单行 + 单个空格的 Spacing（如 `@tags { "a", "b" }`）。
 */
private val INLINE_BRACE_SPACING: Spacing =
    Spacing.createSpacing(1, 1, 0, /* keepLineBreaks = */ false, /* keepBlankLines = */ 0)

/**
 * 路径内嵌参数块 `/{@xtype "int64" id: string}` 内侧紧贴且强制单行（对齐 VSCode `format.go`）。
 */
private val INLINE_TIGHT_BRACE_SPACING: Spacing =
    Spacing.createSpacing(0, 0, 0, /* keepLineBreaks = */ false, /* keepBlankLines = */ 0)

private val OPERATION_INNER_COMPOSITES: Set<com.intellij.psi.tree.IElementType> = setOf(
    XidlTypes.HTTP_QUERY,
    XidlTypes.HTTP_HEADER,
    XidlTypes.HTTP_COOKIE,
    XidlTypes.HTTP_REQUEST_BODY,
    XidlTypes.HTTP_RESPONSE,
)

private class XidlBlock(
    node: ASTNode,
    wrap: Wrap?,
    alignment: Alignment?,
    private val spacingBuilder: SpacingBuilder,
) : AbstractBlock(node, wrap, alignment) {

    override fun buildChildren(): List<Block> {
        val result = mutableListOf<Block>()
        var child: ASTNode? = myNode.firstChildNode
        while (child != null) {
            if (shouldCreateBlockFor(child)) {
                result.add(XidlBlock(child, null, null, spacingBuilder))
            }
            child = child.treeNext
        }
        return result
    }

    private fun shouldCreateBlockFor(child: ASTNode): Boolean {
        if (child.elementType === TokenType.WHITE_SPACE) return false
        return child.textRange.length > 0
    }

    override fun getIndent(): Indent {
        val parent = myNode.treeParent ?: return Indent.getNoneIndent()
        val parentType = parent.elementType
        val selfType = myNode.elementType

        if (parentType == XidlTypes.BLOCK_META) {
            return when (selfType) {
                XidlTypes.LBRACE, XidlTypes.RBRACE -> Indent.getNoneIndent()
                else -> Indent.getNormalIndent()
            }
        }

        if (parentType == XidlTypes.OPERATION) {
            return if (selfType in OPERATION_INNER_COMPOSITES) {
                Indent.getNormalIndent()
            } else {
                Indent.getNoneIndent()
            }
        }

        return Indent.getNoneIndent()
    }

    override fun getSpacing(child1: Block?, child2: Block): Spacing? {
        if (myNode.elementType == XidlTypes.BLOCK_META) {
            val c1Type = (child1 as? ASTBlock)?.node?.elementType
            val c2Type = (child2 as? ASTBlock)?.node?.elementType

            // 注解 block `@tags { ... }` 折叠成单行
            if (isAnnotationBlock(myNode) && (c1Type == XidlTypes.LBRACE || c2Type == XidlTypes.RBRACE)) {
                return INLINE_BRACE_SPACING
            }

            // HTTP 路径内嵌参数块 `/{id: string}` 强制单行且花括号内侧紧贴（对齐 VSCode format.go）
            if (isPathParamBlock(myNode) && (c1Type == XidlTypes.LBRACE || c2Type == XidlTypes.RBRACE)) {
                return INLINE_TIGHT_BRACE_SPACING
            }
        }
        return spacingBuilder.getSpacing(this, child1, child2)
    }

    override fun getChildAttributes(newChildIndex: Int): ChildAttributes {
        val indent = when (myNode.elementType) {
            XidlTypes.BLOCK_META, XidlTypes.OPERATION -> Indent.getNormalIndent()
            else -> Indent.getNoneIndent()
        }
        return ChildAttributes(indent, null)
    }

    override fun isLeaf(): Boolean = myNode.firstChildNode == null
}

private fun prevNonTriviaNode(node: ASTNode): ASTNode? {
    var prev = node.treePrev
    while (prev != null && (prev.elementType === TokenType.WHITE_SPACE || prev.psi is PsiComment)) {
        prev = prev.treePrev
    }
    return prev
}

private fun isAnnotationBlock(blockMetaNode: ASTNode): Boolean {
    if (blockMetaNode.elementType != XidlTypes.BLOCK_META) return false
    val type = prevNonTriviaNode(blockMetaNode)?.elementType ?: return false
    return type == XidlTypes.MULTI_PARAM_ANNOTATION || type == XidlTypes.CUSTOM_ANNOTATION
}

/**
 * 判定一个 BLOCK_META 节点是否是 HTTP 路径中的内嵌参数块（如 `get /users/{id: string}/profile`）。
 */
private fun isPathParamBlock(blockMetaNode: ASTNode): Boolean {
    if (blockMetaNode.elementType != XidlTypes.BLOCK_META) return false
    if (blockMetaNode.treeParent?.elementType != XidlTypes.OPERATION) return false
    return prevNonTriviaNode(blockMetaNode)?.elementType == XidlTypes.DIVIDE
}

package com.wps.cloud.xidl.language.folding

import com.intellij.lang.ASTNode
import com.intellij.lang.folding.FoldingBuilderEx
import com.intellij.lang.folding.FoldingDescriptor
import com.intellij.openapi.editor.Document
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.util.elementType
import com.wps.cloud.xidl.language.psi.XidlFile
import com.wps.cloud.xidl.language.psi.XidlTypes

class XidlFoldingBuilder : FoldingBuilderEx(), DumbAware {

    override fun buildFoldRegions(root: PsiElement, document: Document, quick: Boolean): Array<FoldingDescriptor> {
        if (root !is XidlFile) return emptyArray()

        val descriptors = mutableListOf<FoldingDescriptor>()
        val lineComments = mutableListOf<PsiElement>()

        PsiTreeUtil.processElements(root) { element ->
            when (element.node.elementType) {
                XidlTypes.BLOCK_COMMENT -> {
                    val range = element.textRange
                    if (isMultiLine(document, range)) {
                        descriptors.add(FoldingDescriptor(element.node, range, null, "/*...*/"))
                    }
                }
                XidlTypes.BLOCK_META -> {
                    val range = element.textRange
                    // 仅折叠跨行代码块，避免为单行 `@tags { "a" }` 或 `/{id: string}` 生成多余折叠图标
                    if (isMultiLine(document, range)) {
                        descriptors.add(FoldingDescriptor(element.node, range, null, "{...}"))
                    }
                }
                XidlTypes.LINE_COMMENT -> {
                    lineComments.add(element)
                }
            }
            true
        }

        // 基于真实的 LINE_COMMENT PSI 节点匹配 region / endregion / regionend：
        // - 不会误匹配多行反引号字符串或块注释内的文本
        // - 先判 end 再判 start，修复 `// regionend` 被 `// region.*` 抢先匹配的 Bug
        // - 锚定在注释自身 ASTNode 而非行首 PsiWhiteSpace
        addRegionFoldingDescriptors(lineComments, descriptors)

        return descriptors.toTypedArray()
    }

    private fun isMultiLine(document: Document, range: TextRange): Boolean {
        if (range.startOffset < 0 || range.endOffset > document.textLength || range.length == 0) {
            return false
        }
        return document.getLineNumber(range.startOffset) < document.getLineNumber(range.endOffset)
    }

    private fun addRegionFoldingDescriptors(
        lineComments: List<PsiElement>,
        descriptors: MutableList<FoldingDescriptor>,
    ) {
        val regionStack = ArrayDeque<PsiElement>()
        for (comment in lineComments) {
            val text = comment.text.trim()
            when {
                REGION_END_REGEX.matches(text) -> {
                    val startComment = regionStack.removeLastOrNull() ?: continue
                    val startOffset = startComment.textRange.startOffset
                    val endOffset = comment.textRange.endOffset
                    if (endOffset > startOffset) {
                        val regionName = extractRegionName(startComment.text)
                        val placeholder = if (regionName.isNotEmpty()) "// region $regionName..." else "// region..."
                        descriptors.add(
                            FoldingDescriptor(
                                startComment.node,
                                TextRange(startOffset, endOffset),
                                null,
                                placeholder,
                            )
                        )
                    }
                }
                REGION_START_REGEX.matches(text) -> {
                    regionStack.addLast(comment)
                }
            }
        }
    }

    private fun extractRegionName(commentText: String): String {
        val match = REGION_NAME_REGEX.find(commentText.trim())
        return match?.groupValues?.get(1)?.trim().orEmpty()
    }

    override fun getPlaceholderText(node: ASTNode): String = when (node.psi.elementType) {
        XidlTypes.BLOCK_COMMENT -> "/*...*/"
        XidlTypes.BLOCK_META -> "{...}"
        else -> "..."
    }

    override fun isCollapsedByDefault(node: ASTNode): Boolean = false

    companion object {
        private val REGION_END_REGEX = Regex("^//\\s*(regionend|endregion)(\\s.*)?$", RegexOption.IGNORE_CASE)
        private val REGION_START_REGEX = Regex("^//\\s*region(\\s+.*)?$", RegexOption.IGNORE_CASE)
        private val REGION_NAME_REGEX = Regex("^//\\s*region\\s+(.+)$", RegexOption.IGNORE_CASE)
    }
}

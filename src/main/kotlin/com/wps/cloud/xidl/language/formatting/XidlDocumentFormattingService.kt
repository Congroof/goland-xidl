package com.wps.cloud.xidl.language.formatting

import com.intellij.formatting.FormattingContext
import com.intellij.formatting.service.AbstractDocumentFormattingService
import com.intellij.formatting.service.FormattingService
import com.intellij.openapi.editor.Document
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiFile
import com.wps.cloud.xidl.language.XidlFileType
import com.wps.cloud.xidl.language.psi.XidlFile

/**
 * 全文件格式化服务：直接复用与 VSCode (`xidl-lsp/format.go`) 1:1 等价的 [XidlSourceFormatter]，
 * 确保 GoLand 与 VSCode 的格式化结果逐字节一致（零 diff）。
 *
 * 未声明 `Feature.FORMAT_FRAGMENTS`，因此局部选区格式化、粘贴格式化、Live Template 格式化与回车自动缩进
 * 仍无缝委托给 [XidlFormattingModelBuilder]。
 */
class XidlDocumentFormattingService : AbstractDocumentFormattingService() {

    override fun getFeatures(): Set<FormattingService.Feature> = emptySet()

    override fun canFormat(file: PsiFile): Boolean = file is XidlFile

    override fun formatDocument(
        document: Document,
        formattingRanges: List<TextRange>,
        formattingContext: FormattingContext,
        canChangeWhiteSpaceOnly: Boolean,
        quickFormat: Boolean,
    ) {
        val original = document.text
        val indentOptions = formattingContext.codeStyleSettings.getIndentOptions(XidlFileType.INSTANCE)
        val indentUnit = when {
            indentOptions.USE_TAB_CHARACTER -> "\t"
            indentOptions.INDENT_SIZE > 0 -> " ".repeat(indentOptions.INDENT_SIZE)
            else -> "  "
        }

        val formatted = XidlSourceFormatter.formatSource(
            original,
            XidlSourceFormatter.FormatOptions(indentUnit = indentUnit),
        )
        if (formatted == original) return

        applyMinimalReplacement(document, original, formatted)
    }

    /**
     * 仅替换首尾公共前缀/后缀之间的最小差异区间，尽量保留光标位置、折叠状态与断点/书签标记。
     */
    private fun applyMinimalReplacement(document: Document, oldText: String, newText: String) {
        val minLen = minOf(oldText.length, newText.length)
        var prefix = 0
        while (prefix < minLen && oldText[prefix] == newText[prefix]) {
            prefix++
        }
        var suffix = 0
        val maxSuffix = minLen - prefix
        while (suffix < maxSuffix && oldText[oldText.length - 1 - suffix] == newText[newText.length - 1 - suffix]) {
            suffix++
        }
        val replaceStart = prefix
        val replaceEnd = oldText.length - suffix
        val replacement = newText.substring(prefix, newText.length - suffix)
        document.replaceString(replaceStart, replaceEnd, replacement)
    }
}

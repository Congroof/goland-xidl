package com.wps.cloud.xidl.language.quote

import com.intellij.codeInsight.editorActions.SimpleTokenSetQuoteHandler
import com.intellij.codeInsight.editorActions.TypedHandlerDelegate
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.fileTypes.FileType
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiFile
import com.intellij.psi.TokenType
import com.wps.cloud.xidl.language.psi.XidlFile
import com.wps.cloud.xidl.language.psi.XidlTypes

class XidlQuoteHandler : SimpleTokenSetQuoteHandler(
    XidlTypes.STRING_LITERAL,
    TokenType.BAD_CHARACTER,
)

/**
 * 为 Xidl 反引号原始字符串（`` `...` ``）提供自动闭合与跳过闭合字符支持，
 * 补齐 [SimpleTokenSetQuoteHandler] 仅处理双引号/单引号的缺口。
 */
class XidlBacktickTypedHandler : TypedHandlerDelegate() {

    override fun beforeCharTyped(
        c: Char,
        project: Project,
        editor: Editor,
        file: PsiFile,
        fileType: FileType,
    ): Result {
        if (c != '`' || file !is XidlFile) return Result.CONTINUE
        val offset = editor.caretModel.offset
        val chars = editor.document.charsSequence
        // 若光标紧邻一个反引号且当前处于已闭合的 raw string 尾部，直接跳过而不是插入重复反引号
        if (offset < chars.length && chars[offset] == '`') {
            val element = file.findElementAt(offset)
            if (element != null &&
                element.node?.elementType == XidlTypes.STRING_LITERAL &&
                element.text.startsWith('`') &&
                offset == element.textRange.endOffset - 1
            ) {
                editor.caretModel.moveToOffset(offset + 1)
                return Result.STOP
            }
        }
        return Result.CONTINUE
    }

    override fun charTyped(c: Char, project: Project, editor: Editor, file: PsiFile): Result {
        if (c != '`' || file !is XidlFile) return Result.CONTINUE
        val offset = editor.caretModel.offset
        if (offset <= 0) return Result.CONTINUE

        // 注释或双引号字符串内部不自动闭合反引号
        val prevElement = file.findElementAt(offset - 1)
        if (prevElement is PsiComment) return Result.CONTINUE
        if (prevElement != null &&
            prevElement.node?.elementType == XidlTypes.STRING_LITERAL &&
            prevElement.text.startsWith('"')
        ) {
            return Result.CONTINUE
        }

        // 若刚刚输入的反引号与前面已有的未闭合反引号配对了，不再追加新的反引号
        val text = editor.document.charsSequence
        val backtickCountBefore = countBackticks(text, 0, offset)
        if (backtickCountBefore % 2 == 1) {
            editor.document.insertString(offset, "`")
            editor.caretModel.moveToOffset(offset)
        }
        return Result.CONTINUE
    }

    private fun countBackticks(seq: CharSequence, start: Int, end: Int): Int {
        var count = 0
        for (i in start until end) {
            if (seq[i] == '`') count++
        }
        return count
    }
}

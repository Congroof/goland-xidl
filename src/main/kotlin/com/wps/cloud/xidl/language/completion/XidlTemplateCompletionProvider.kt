package com.wps.cloud.xidl.language.completion

import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.completion.CompletionProvider
import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.codeInsight.completion.InsertionContext
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.openapi.util.TextRange
import com.intellij.util.PlatformIcons
import com.intellij.util.ProcessingContext

class XidlTemplateCompletionProvider : CompletionProvider<CompletionParameters>() {
    override fun addCompletions(
        parameters: CompletionParameters,
        context: ProcessingContext,
        resultSet: CompletionResultSet,
    ) {
        addTemplate(
            resultSet = resultSet,
            key = "schema",
            icon = PlatformIcons.CLASS_ICON,
            template = """schema NewSchema {
  @desc "field description"
  id: int64
}""",
            caretMarker = "NewSchema",
        )

        addTemplate(
            resultSet = resultSet,
            key = "func",
            icon = PlatformIcons.FUNCTION_ICON,
            template = "func NewFunc(id int64) (*Response)",
            caretMarker = "NewFunc",
        )

        addTemplate(
            resultSet = resultSet,
            key = "xapi",
            icon = PlatformIcons.FUNCTION_ICON,
            template = "xapi NewExternalFunc(id int64) (*Response)",
            caretMarker = "NewExternalFunc",
        )

        addTemplate(
            resultSet = resultSet,
            key = "endpoints",
            icon = PlatformIcons.WEB_ICON,
            template = """endpoints {
  @summary "endpoint summary"
  @desc "endpoint description"
  @name "endpoint_name"
  get /api/v1/resource
    200 Response
  ;
}""",
            caretMarker = "endpoint_name",
        )

        addTemplate(
            resultSet = resultSet,
            key = "get",
            icon = PlatformIcons.WEB_ICON,
            template = """@summary "get resource"
@name "get_resource"
get /api/v1/resource
  ? {
    @desc "query param"
    id?: string
  }
  200 Response
;""",
            caretMarker = "get_resource",
        )

        addTemplate(
            resultSet = resultSet,
            key = "post",
            icon = PlatformIcons.WEB_ICON,
            template = """@summary "create resource"
@name "create_resource"
post /api/v1/resource
  . CreateRequest
  200 CreateResponse
;""",
            caretMarker = "create_resource",
        )
    }

    private fun addTemplate(
        resultSet: CompletionResultSet,
        key: String,
        icon: javax.swing.Icon,
        template: String,
        caretMarker: String,
    ) {
        resultSet.addElement(
            LookupElementBuilder.create(key)
                .withPresentableText("$key (template)")
                .withTypeText("Template")
                .withIcon(icon)
                .withInsertHandler { insertContext, _ ->
                    val adjusted = adjustIndentation(insertContext, template)
                    insertContext.document.replaceString(
                        insertContext.startOffset,
                        insertContext.selectionEndOffset,
                        adjusted,
                    )
                    val markerIdx = adjusted.indexOf(caretMarker)
                    if (markerIdx >= 0) {
                        val caretOffset = insertContext.startOffset + markerIdx
                        insertContext.editor.caretModel.moveToOffset(caretOffset)
                        insertContext.editor.selectionModel.setSelection(caretOffset, caretOffset + caretMarker.length)
                    }
                }
        )
    }

    private fun adjustIndentation(insertContext: InsertionContext, template: String): String {
        val document = insertContext.document
        val offset = insertContext.startOffset
        val lineNumber = document.getLineNumber(offset)
        val lineStartOffset = document.getLineStartOffset(lineNumber)
        val textBeforeCursor = document.getText(TextRange(lineStartOffset, offset))
        val currentIndent = textBeforeCursor.takeWhile { it.isWhitespace() }
        val lines = template.split("\n")
        return lines.mapIndexed { index, line ->
            when {
                index == 0 -> line
                line.isBlank() -> line
                else -> currentIndent + line
            }
        }.joinToString("\n")
    }
}

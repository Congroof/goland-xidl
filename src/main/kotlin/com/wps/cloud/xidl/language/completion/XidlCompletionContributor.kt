package com.wps.cloud.xidl.language.completion

import com.intellij.codeInsight.completion.CompletionContributor
import com.intellij.codeInsight.completion.CompletionType
import com.intellij.patterns.PlatformPatterns
import com.intellij.patterns.StandardPatterns
import com.wps.cloud.xidl.language.psi.XidlFile
import com.wps.cloud.xidl.language.psi.XidlFuncDeclaration
import com.wps.cloud.xidl.language.psi.XidlHttpResponse
import com.wps.cloud.xidl.language.psi.XidlOperation
import com.wps.cloud.xidl.language.psi.XidlTypes

class XidlCompletionContributor : CompletionContributor() {
    init {
        val notInCommentOrString = PlatformPatterns.psiElement().andNot(
            StandardPatterns.or(
                PlatformPatterns.psiElement(XidlTypes.LINE_COMMENT),
                PlatformPatterns.psiElement(XidlTypes.BLOCK_COMMENT),
                PlatformPatterns.psiElement(XidlTypes.STRING_LITERAL),
            )
        )

        val directTypeTrigger = PlatformPatterns.psiElement().afterLeaf(
            StandardPatterns.or(
                PlatformPatterns.psiElement(XidlTypes.COLON),
                PlatformPatterns.psiElement(XidlTypes.MULTIPLY),
                PlatformPatterns.psiElement(XidlTypes.RBRACKET),
                PlatformPatterns.psiElement(XidlTypes.LANGLE),
                PlatformPatterns.psiElement(XidlTypes.CHAN),
                PlatformPatterns.psiElement(XidlTypes.DOT),
            )
        )

        val responseStatusTypeTrigger = PlatformPatterns.psiElement()
            .afterLeaf(PlatformPatterns.psiElement(XidlTypes.INTEGER_LITERAL))
            .inside(
                StandardPatterns.or(
                    PlatformPatterns.psiElement(XidlHttpResponse::class.java),
                    PlatformPatterns.psiElement(XidlOperation::class.java),
                )
            )

        val commaOrFuncTypeTrigger = PlatformPatterns.psiElement().andOr(
            PlatformPatterns.psiElement().afterLeaf(PlatformPatterns.psiElement(XidlTypes.COMMA)),
            PlatformPatterns.psiElement().inside(XidlFuncDeclaration::class.java),
        )

        // 1. 类型与 Schema 补全（覆盖字段类型、指针、数组、map、chan、请求/响应体、func 参数与返回值）
        extend(
            CompletionType.BASIC,
            notInCommentOrString.and(
                StandardPatterns.or(
                    directTypeTrigger,
                    responseStatusTypeTrigger,
                    commaOrFuncTypeTrigger,
                )
            ),
            XidlFunctionNameCompletionProvider(),
        )

        // 2. 注解字符串值 / Content-Type / version 补全
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement(XidlTypes.STRING_LITERAL),
            XidlAnnotationValueCompletionProvider(),
        )

        // 3. HTTP 响应状态码补全（位于 XidlOperation 路径之后）
        extend(
            CompletionType.BASIC,
            notInCommentOrString.inside(XidlOperation::class.java),
            XidlHttpStatusCompletionProvider(),
        )

        // 4. 顶层结构模板补全（排除注释、字符串、注解和直接类型位置）
        extend(
            CompletionType.BASIC,
            notInCommentOrString
                .andNot(directTypeTrigger)
                .andNot(
                    StandardPatterns.or(
                        PlatformPatterns.psiElement(XidlTypes.CUSTOM_ANNOTATION),
                        PlatformPatterns.psiElement(XidlTypes.ZERO_PARAM_ANNOTATION),
                        PlatformPatterns.psiElement(XidlTypes.SINGLE_PARAM_ANNOTATION),
                        PlatformPatterns.psiElement(XidlTypes.MULTI_PARAM_ANNOTATION),
                    )
                )
                .andOr(
                    PlatformPatterns.psiElement().afterLeaf(
                        StandardPatterns.or(
                            PlatformPatterns.psiElement(XidlTypes.RBRACE),
                            PlatformPatterns.psiElement(XidlTypes.SEMICOLON),
                            PlatformPatterns.psiElement(XidlTypes.RPAREN),
                        )
                    ),
                    PlatformPatterns.psiElement().withSuperParent(2, XidlFile::class.java),
                ),
            XidlTemplateCompletionProvider(),
        )

        // 5. 上下文感知的注解、关键字与 def 键补全（排除注释、字符串与直接类型位置）
        extend(
            CompletionType.BASIC,
            notInCommentOrString.andNot(directTypeTrigger),
            XidlKeywordCompletionProvider(),
        )
    }
}

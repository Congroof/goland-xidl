package com.wps.cloud.xidl.language.reference

import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementResolveResult
import com.intellij.psi.PsiPolyVariantReference
import com.intellij.psi.PsiReferenceBase
import com.intellij.psi.ResolveResult
import com.wps.cloud.xidl.language.navigation.XidlGoCodeNavigator

/**
 * 用于 operation 上 `@name "xxx"` 注解里的字符串字面量，解析其对应的所有 Go 实现文件，
 * 复用 [XidlGoCodeNavigator.findOperationTargets]（支持 genmodule / gensingle / gen / gensdk 与 snake_case）。
 */
class XidlModuleImplReference(
    element: PsiElement,
    rangeInElement: TextRange,
) : PsiReferenceBase<PsiElement>(element, rangeInElement, /* soft = */ true),
    PsiPolyVariantReference {

    private fun currentTargetName(): String {
        val text = element.text
        val range = rangeInElement
        if (range.startOffset < 0 || range.endOffset > text.length) return ""
        return range.substring(text)
    }

    override fun multiResolve(incompleteCode: Boolean): Array<ResolveResult> {
        val targetName = currentTargetName()
        if (targetName.isEmpty()) return ResolveResult.EMPTY_ARRAY
        val currentFile = element.containingFile?.originalFile?.virtualFile
            ?: element.containingFile?.virtualFile
            ?: return ResolveResult.EMPTY_ARRAY
        val targets = XidlGoCodeNavigator.findOperationTargets(element.project, currentFile, targetName)
        return targets.map { PsiElementResolveResult(it) }.toTypedArray()
    }

    override fun resolve(): PsiElement? = multiResolve(false).firstOrNull()?.element

    override fun getVariants(): Array<Any> = emptyArray()
}

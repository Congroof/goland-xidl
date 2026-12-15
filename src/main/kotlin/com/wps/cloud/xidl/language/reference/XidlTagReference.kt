package com.wps.cloud.xidl.language.reference

import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.icons.AllIcons
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementResolveResult
import com.intellij.psi.PsiPolyVariantReference
import com.intellij.psi.PsiReferenceBase
import com.intellij.psi.ResolveResult
import com.wps.cloud.xidl.language.navigation.XidlPresentationUtil

/**
 * 用于 `@tags { "file" }` 与 `tag "group" { "file" }` 中的标签引用，
 * 解析到作用域内 `tag <name>` 声明，支持跳转、补全、Find Usages 与 Rename。
 */
class XidlTagReference(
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
        val currentDir = currentFile.parent ?: return ResolveResult.EMPTY_ARRAY
        val tags = XidlUtil.findTagsInScope(element.project, targetName, currentDir)
        return tags.map { PsiElementResolveResult(it) }.toTypedArray()
    }

    override fun resolve(): PsiElement? {
        val results = multiResolve(false)
        return if (results.size == 1) results[0].element else null
    }

    override fun getVariants(): Array<Any> {
        val currentFile = element.containingFile?.originalFile?.virtualFile
            ?: element.containingFile?.virtualFile
            ?: return emptyArray()
        val currentDir = currentFile.parent ?: return emptyArray()
        val seen = HashSet<String>()
        return XidlUtil.findTagsInScope(element.project, "", currentDir)
            .mapNotNull { tag ->
                val name = tag.name.orEmpty()
                if (name.isEmpty() || !seen.add(name)) return@mapNotNull null
                val vFile = tag.containingFile?.virtualFile
                val tail = vFile?.let { " (${XidlPresentationUtil.relativePath(element.project, it)})" }.orEmpty()
                LookupElementBuilder.create(name)
                    .withIcon(AllIcons.Nodes.Tag)
                    .withTailText(tail, true)
                    .withTypeText("Tag")
            }
            .toTypedArray()
    }
}

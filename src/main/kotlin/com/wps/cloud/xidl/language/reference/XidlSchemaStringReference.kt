package com.wps.cloud.xidl.language.reference

import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementResolveResult
import com.intellij.psi.PsiPolyVariantReference
import com.intellij.psi.PsiReferenceBase
import com.intellij.psi.ResolveResult
import com.intellij.util.PlatformIcons
import com.wps.cloud.xidl.language.navigation.XidlPresentationUtil
import com.wps.cloud.xidl.language.psi.XidlSchemaName

/**
 * 用于 `@allof / @anyof / @oneof { "Foo", "Bar" }` 这类注解里的字符串字面量,
 * 将字符串内容指向对应的 schema 定义, 支持 Ctrl+Click 跳转、补全与 Rename 重构。
 */
class XidlSchemaStringReference(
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
        val schemas = XidlUtil.findSchemasInScopedDirectories(element.project, targetName, currentDir)
        return schemas
            .map { PsiElementResolveResult(it) }
            .toTypedArray()
    }

    override fun resolve(): PsiElement? {
        val results = multiResolve(false)
        return when (results.size) {
            0 -> null
            1 -> results[0].element
            else -> null // 多个候选时返回 null, 让 IDE 弹出选择列表
        }
    }

    override fun getVariants(): Array<Any> {
        val currentFile = element.containingFile?.originalFile?.virtualFile
            ?: element.containingFile?.virtualFile
            ?: return emptyArray()
        val currentDir = currentFile.parent ?: return emptyArray()
        val seen = HashSet<String>()
        return XidlUtil.findAllSchemasInScope(element.project, currentDir)
            .mapNotNull { schema ->
                val name = (schema as? XidlSchemaName)?.name ?: schema.text
                if (name.isEmpty() || !seen.add(name)) return@mapNotNull null
                val file = schema.containingFile?.virtualFile
                val tail = file?.let { " (${XidlPresentationUtil.relativePath(element.project, it)})" }.orEmpty()
                LookupElementBuilder.create(name)
                    .withIcon(PlatformIcons.CLASS_ICON)
                    .withTailText(tail, true)
                    .withTypeText("Schema")
            }
            .toTypedArray()
    }
}

package com.wps.cloud.xidl.language.reference

import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementResolveResult
import com.intellij.psi.PsiManager
import com.intellij.psi.PsiPolyVariantReference
import com.intellij.psi.PsiReferenceBase
import com.intellij.psi.ResolveResult
import com.wps.cloud.xidl.language.psi.impl.XidlPsiImplUtil

/**
 * 解析 `interceptors { "dc/drive:CreateFile" }` 到 stage 生成的拦截器 Go 文件：
 * - `interceptors/<snake(group)>_<snake(funcName)>_inter_impl.go`
 * - `interceptors/<snake(group)>_<snake(funcName)>_inter_schema.go`
 *
 * 命名规则对齐 `stage/core/stage.go` `InterceptorView.FileName()`。
 */
class XidlInterceptorReference(
    element: PsiElement,
    rangeInElement: TextRange,
) : PsiReferenceBase<PsiElement>(element, rangeInElement, /* soft = */ true),
    PsiPolyVariantReference {

    override fun multiResolve(incompleteCode: Boolean): Array<ResolveResult> {
        val raw = element.text
        val range = rangeInElement
        if (range.startOffset < 0 || range.endOffset > raw.length) return ResolveResult.EMPTY_ARRAY
        val spec = range.substring(raw)
        val fileBase = interceptorFileBase(spec) ?: return ResolveResult.EMPTY_ARRAY

        val currentFile = element.containingFile?.originalFile?.virtualFile
            ?: element.containingFile?.virtualFile
            ?: return ResolveResult.EMPTY_ARRAY
        val projectRoot = XidlUtil.findXidlProjectRoot(currentFile.parent ?: return ResolveResult.EMPTY_ARRAY)
            ?: return ResolveResult.EMPTY_ARRAY

        val psiManager = PsiManager.getInstance(element.project)
        val results = listOf(
            "interceptors/${fileBase}_inter_impl.go",
            "interceptors/${fileBase}_inter_schema.go",
        ).mapNotNull { rel ->
            projectRoot.findFileByRelativePath(rel)
                ?.takeIf { !it.isDirectory && it.exists() }
                ?.let { psiManager.findFile(it) }
                ?.let { PsiElementResolveResult(it) }
        }
        return results.toTypedArray()
    }

    override fun resolve(): PsiElement? = multiResolve(false).firstOrNull()?.element

    override fun getVariants(): Array<Any> = emptyArray()

    companion object {
        fun interceptorFileBase(spec: String): String? {
            val parts = spec.split(':')
            if (parts.size != 2) return null
            val group = parts[0].trim('/')
            val funcName = parts[1].trim()
            if (group.isEmpty() || funcName.isEmpty()) return null
            val snakeGroup = XidlPsiImplUtil.toSnakeCase(group.replace('/', '_'))
            val snakeFunc = XidlPsiImplUtil.toSnakeCase(funcName)
            return "${snakeGroup}_${snakeFunc}"
        }
    }
}

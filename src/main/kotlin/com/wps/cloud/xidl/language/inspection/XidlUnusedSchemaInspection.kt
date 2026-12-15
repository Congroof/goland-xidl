package com.wps.cloud.xidl.language.inspection

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.openapi.util.Key
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementVisitor
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiModificationTracker
import com.intellij.psi.util.PsiTreeUtil
import com.wps.cloud.xidl.language.annotator.DeleteUnusedSchemaQuickFix
import com.wps.cloud.xidl.language.psi.XidlAnnoString
import com.wps.cloud.xidl.language.psi.XidlSchemaObject
import com.wps.cloud.xidl.language.psi.XidlTypeReference
import com.wps.cloud.xidl.language.psi.impl.XidlPsiImplUtil
import com.wps.cloud.xidl.language.reference.XidlSchemaStringReference
import com.wps.cloud.xidl.language.reference.XidlUtil
import java.util.concurrent.ConcurrentHashMap

/**
 * 检测作用域内从未被任何类型引用、`@allof/@oneof/@anyof` 或 `@template` 使用的孤立 schema。
 * 自动豁免带 `@table` 的 DAO 表结构以及内建约定名称（`error` / `error_code` / `errorCode` / `response_common`）。
 */
class XidlUnusedSchemaInspection : LocalInspectionTool() {

    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor {
        val currentDir = holder.file.originalFile.virtualFile?.parent ?: holder.file.virtualFile?.parent
            ?: return PsiElementVisitor.EMPTY_VISITOR
        val referencedNames = getReferencedSchemaNames(holder.project, currentDir)

        return object : PsiElementVisitor() {
            override fun visitElement(element: PsiElement) {
                if (element !is XidlSchemaObject) return
                val schemaNameEl = element.schemaName ?: return
                val name = schemaNameEl.name.orEmpty()
                if (name.isBlank() || name in EXEMPT_SCHEMAS) return
                // 带 @table 的 schema 作为数据库表模型会被 gendao 直接生成代码，即使无接口引用也视为已使用
                if (XidlPsiImplUtil.findSingleParamAnnoValue(element.annoStringList, "@table") != null) return
                if (name in referencedNames) return

                holder.registerProblem(
                    schemaNameEl,
                    "schema '$name' 在当前作用域内未被引用",
                    ProblemHighlightType.LIKE_UNUSED_SYMBOL,
                    DeleteUnusedSchemaQuickFix(),
                )
            }
        }
    }

    private fun getReferencedSchemaNames(
        project: com.intellij.openapi.project.Project,
        currentDir: com.intellij.openapi.vfs.VirtualFile,
    ): Set<String> {
        val cache = CachedValuesManager.getManager(project).getCachedValue(
            project,
            REFERENCED_SCHEMAS_CACHE_KEY,
            {
                CachedValueProvider.Result.create(
                    ConcurrentHashMap<String, Set<String>>(),
                    PsiModificationTracker.MODIFICATION_COUNT,
                    VirtualFileManager.VFS_STRUCTURE_MODIFICATIONS,
                )
            },
            false,
        )
        val scopeRoot = XidlUtil.findXidlProjectRoot(currentDir) ?: currentDir
        return cache.computeIfAbsent(scopeRoot.path) {
            val index = XidlUtil.getScopeIndex(project, currentDir)
            val used = HashSet<String>()
            for (file in index.files) {
                PsiTreeUtil.processElements(file) { el ->
                    when (el) {
                        is XidlTypeReference -> {
                            val name = XidlPsiImplUtil.unquote(el.text)
                            if (name.isNotEmpty()) used.add(name)
                        }
                        is XidlAnnoString -> {
                            for (ref in el.references) {
                                if (ref is XidlSchemaStringReference) {
                                    val name = ref.rangeInElement.substring(el.text)
                                    if (name.isNotEmpty()) used.add(name)
                                }
                            }
                        }
                    }
                    true
                }
            }
            used
        }
    }

    companion object {
        private val EXEMPT_SCHEMAS = setOf("error", "error_code", "errorCode", "response_common")

        private val REFERENCED_SCHEMAS_CACHE_KEY: Key<CachedValue<ConcurrentHashMap<String, Set<String>>>> =
            Key.create("XIDL_REFERENCED_SCHEMAS_CACHE")
    }
}

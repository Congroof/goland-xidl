package com.wps.cloud.xidl.language.reference

import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.ProjectFileIndex
import com.intellij.openapi.util.Key
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementResolveResult
import com.intellij.psi.PsiManager
import com.intellij.psi.PsiPolyVariantReference
import com.intellij.psi.PsiReferenceBase
import com.intellij.psi.ResolveResult
import com.intellij.psi.search.FileTypeIndex
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.GlobalSearchScopesCore
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiModificationTracker
import com.intellij.psi.util.PsiTreeUtil
import com.wps.cloud.xidl.language.XidlFileType
import com.wps.cloud.xidl.language.psi.XidlCmdObject
import com.wps.cloud.xidl.language.psi.XidlDefObject
import com.wps.cloud.xidl.language.psi.XidlFile
import com.wps.cloud.xidl.language.psi.XidlFuncDeclaration
import com.wps.cloud.xidl.language.psi.XidlKeyValue
import com.wps.cloud.xidl.language.psi.XidlMiddlewareName
import com.wps.cloud.xidl.language.psi.XidlOperation
import com.wps.cloud.xidl.language.psi.XidlSchemaName
import com.wps.cloud.xidl.language.psi.XidlTagName
import com.wps.cloud.xidl.language.psi.impl.XidlPsiImplUtil
import org.jetbrains.annotations.NotNull
import java.util.concurrent.ConcurrentHashMap

class XidlReference(element: PsiElement) :
    PsiReferenceBase<PsiElement>(element, computeRangeInElement(element)),
    PsiPolyVariantReference {

    override fun multiResolve(incompleteCode: Boolean): Array<ResolveResult> {
        val name = XidlPsiImplUtil.unquote(element.text)
        if (name.isEmpty()) return ResolveResult.EMPTY_ARRAY
        val project = element.project
        val currentFile = element.containingFile?.originalFile?.virtualFile
            ?: element.containingFile?.virtualFile
        val currentDir = currentFile?.parent

        val schemas = if (currentDir != null) {
            XidlUtil.findSchemasInScopedDirectories(project, name, currentDir)
        } else {
            val psiFile = element.containingFile as? XidlFile ?: return ResolveResult.EMPTY_ARRAY
            PsiTreeUtil.findChildrenOfType(psiFile, XidlSchemaName::class.java)
                .filter { it.name == name }
                .toTypedArray<PsiElement>()
        }
        return schemas.map { PsiElementResolveResult(it) }.toTypedArray()
    }

    override fun resolve(): PsiElement? {
        val resolveResults = multiResolve(false)
        return when {
            resolveResults.isEmpty() -> null
            resolveResults.size == 1 -> resolveResults[0].element
            else -> null // 多个匹配项时返回 null，让 IDE 显示选择列表
        }
    }

    override fun getVariants(): Array<Any> = emptyArray()

    companion object {
        private fun computeRangeInElement(element: PsiElement): TextRange {
            val text = element.text
            return if (XidlPsiImplUtil.isQuoted(text) && text.length >= 3) {
                TextRange(1, text.length - 1)
            } else {
                TextRange(0, text.length)
            }
        }
    }
}

/**
 * 某个作用域（Xidl 项目根 / spec 目录 / 全项目）内的所有符号快照，由 [CachedValuesManager] 缓存。
 * 一次遍历构建全部符号表，供引用解析、Annotator/Inspection、补全、GotoSymbol、双向跳转共享。
 */
data class XidlScopeIndex(
    val files: List<XidlFile>,
    val schemas: Map<String, List<XidlSchemaName>>,
    val funcs: Map<String, List<XidlFuncDeclaration>>,
    val middlewares: Map<String, List<XidlMiddlewareName>>,
    val tags: Map<String, List<XidlTagName>>,
    val cmds: List<XidlCmdObject>,
    val operations: List<XidlOperation>,
    val hasDefMaxStringLength: Boolean,
    val hasDefMaxArraySize: Boolean,
)

object XidlUtil {

    private const val MARKER_STAGE = ".stage"
    private const val MARKER_GO_MOD = "go.mod"
    private const val MARKER_SPEC_DIR = "spec"

    private data class ScopeKey(val rootPath: String, val withSubdirectories: Boolean)

    private val SCOPED_INDEX_CACHE_KEY: Key<CachedValue<ConcurrentHashMap<ScopeKey, XidlScopeIndex>>> =
        Key.create("XIDL_SCOPED_SYMBOL_INDEX_CACHE")

    private val PROJECT_INDEX_CACHE_KEY: Key<CachedValue<XidlScopeIndex>> =
        Key.create("XIDL_PROJECT_SYMBOL_INDEX_CACHE")

    /**
     * 向上查找当前位置所属的 Xidl 项目根目录：
     * 1. `.stage` + `spec/`（最高优先级）；
     * 2. `go.mod` + `spec/`（兼容 `stage gensdk` 与新初始化仓库）。
     */
    fun findXidlProjectRoot(start: VirtualFile): VirtualFile? {
        val startDir = if (start.isDirectory) start else start.parent ?: return null
        var dir: VirtualFile? = startDir
        while (dir != null) {
            if (hasMarkerAndSpec(dir, MARKER_STAGE)) return dir
            dir = dir.parent
        }
        dir = startDir
        while (dir != null) {
            if (hasMarkerAndSpec(dir, MARKER_GO_MOD)) return dir
            dir = dir.parent
        }
        return null
    }

    private fun hasMarkerAndSpec(dir: VirtualFile, marker: String): Boolean {
        if (!dir.isDirectory) return false
        if (dir.findChild(marker) == null) return false
        val spec = dir.findChild(MARKER_SPEC_DIR) ?: return false
        return spec.isDirectory
    }

    fun getScopeIndex(project: Project, currentDir: VirtualFile): XidlScopeIndex {
        val startDir = if (currentDir.isDirectory) currentDir else currentDir.parent ?: return EMPTY_INDEX
        val (scopeRoot, withSubdirs) = resolveSearchScopeRoot(project, startDir)
        val cache = CachedValuesManager.getManager(project).getCachedValue(
            project,
            SCOPED_INDEX_CACHE_KEY,
            {
                CachedValueProvider.Result.create(
                    ConcurrentHashMap<ScopeKey, XidlScopeIndex>(),
                    PsiModificationTracker.MODIFICATION_COUNT,
                    VirtualFileManager.VFS_STRUCTURE_MODIFICATIONS,
                )
            },
            false,
        )
        val key = ScopeKey(scopeRoot.path, withSubdirs)
        return cache.computeIfAbsent(key) {
            val scope = GlobalSearchScopesCore.directoryScope(project, scopeRoot, withSubdirs)
            buildIndex(project, scope)
        }
    }

    fun getProjectIndex(project: Project): XidlScopeIndex {
        return CachedValuesManager.getManager(project).getCachedValue(
            project,
            PROJECT_INDEX_CACHE_KEY,
            {
                val index = buildIndex(project, GlobalSearchScope.projectScope(project))
                CachedValueProvider.Result.create(
                    index,
                    PsiModificationTracker.MODIFICATION_COUNT,
                    VirtualFileManager.VFS_STRUCTURE_MODIFICATIONS,
                )
            },
            false,
        )
    }

    fun findSchemasInScopedDirectories(
        @NotNull project: Project,
        @NotNull name: String,
        @NotNull currentDir: VirtualFile,
    ): Array<PsiElement> {
        val index = getScopeIndex(project, currentDir)
        return if (name.isEmpty()) {
            index.schemas.values.flatten().toTypedArray()
        } else {
            val logicalName = XidlPsiImplUtil.unquote(name)
            (index.schemas[logicalName] ?: emptyList()).toTypedArray()
        }
    }

    fun findAllSchemasInScope(
        @NotNull project: Project,
        @NotNull currentDir: VirtualFile,
    ): Array<PsiElement> = findSchemasInScopedDirectories(project, "", currentDir)

    fun findMiddlewaresInScope(
        project: Project,
        name: String,
        currentDir: VirtualFile,
    ): List<XidlMiddlewareName> {
        val index = getScopeIndex(project, currentDir)
        return if (name.isEmpty()) {
            index.middlewares.values.flatten()
        } else {
            index.middlewares[XidlPsiImplUtil.unquote(name)] ?: emptyList()
        }
    }

    fun findTagsInScope(
        project: Project,
        name: String,
        currentDir: VirtualFile,
    ): List<XidlTagName> {
        val index = getScopeIndex(project, currentDir)
        return if (name.isEmpty()) {
            index.tags.values.flatten()
        } else {
            index.tags[XidlPsiImplUtil.unquote(name)] ?: emptyList()
        }
    }

    fun findFuncsInScope(
        project: Project,
        name: String,
        currentDir: VirtualFile,
    ): List<XidlFuncDeclaration> {
        val index = getScopeIndex(project, currentDir)
        return if (name.isEmpty()) {
            index.funcs.values.flatten()
        } else {
            index.funcs[XidlPsiImplUtil.unquote(name)] ?: emptyList()
        }
    }

    private fun resolveSearchScopeRoot(project: Project, startDir: VirtualFile): Pair<VirtualFile, Boolean> {
        val projectRoot = findXidlProjectRoot(startDir)
        if (projectRoot != null) {
            return projectRoot to true
        }
        val specDir = findSpecAncestorWithinProject(project, startDir)
        if (specDir != null) {
            return specDir to true
        }
        return startDir to false
    }

    private fun findSpecAncestorWithinProject(project: Project, startDir: VirtualFile): VirtualFile? {
        val fileIndex = ProjectFileIndex.getInstance(project)
        val contentRoot = fileIndex.getContentRootForFile(startDir)
        var dir: VirtualFile? = startDir
        while (dir != null) {
            if (dir.name == MARKER_SPEC_DIR) return dir
            if (dir == contentRoot) break
            dir = dir.parent
        }
        return null
    }

    private fun buildIndex(project: Project, scope: GlobalSearchScope): XidlScopeIndex {
        val psiManager = PsiManager.getInstance(project)
        val xidlFiles = FileTypeIndex.getFiles(XidlFileType.INSTANCE, scope)

        val files = mutableListOf<XidlFile>()
        val schemas = LinkedHashMap<String, MutableList<XidlSchemaName>>()
        val funcs = LinkedHashMap<String, MutableList<XidlFuncDeclaration>>()
        val middlewares = LinkedHashMap<String, MutableList<XidlMiddlewareName>>()
        val tags = LinkedHashMap<String, MutableList<XidlTagName>>()
        val cmds = mutableListOf<XidlCmdObject>()
        val operations = mutableListOf<XidlOperation>()
        var hasMaxStr = false
        var hasMaxArr = false

        for (vFile in xidlFiles) {
            val psiFile = psiManager.findFile(vFile) as? XidlFile ?: continue
            files.add(psiFile)

            PsiTreeUtil.processElements(psiFile) { el ->
                when (el) {
                    is XidlSchemaName -> {
                        val name = el.name
                        if (!name.isNullOrEmpty()) {
                            schemas.getOrPut(name) { mutableListOf() }.add(el)
                        }
                    }
                    is XidlFuncDeclaration -> {
                        val name = el.funcName?.name
                        if (!name.isNullOrEmpty()) {
                            funcs.getOrPut(name) { mutableListOf() }.add(el)
                        }
                    }
                    is XidlMiddlewareName -> {
                        val name = el.name
                        if (!name.isNullOrEmpty()) {
                            middlewares.getOrPut(name) { mutableListOf() }.add(el)
                        }
                    }
                    is XidlTagName -> {
                        val name = el.name
                        if (!name.isNullOrEmpty()) {
                            tags.getOrPut(name) { mutableListOf() }.add(el)
                        }
                    }
                    is XidlCmdObject -> cmds.add(el)
                    is XidlOperation -> operations.add(el)
                    is XidlDefObject -> {
                        val kvs = PsiTreeUtil.findChildrenOfType(el, XidlKeyValue::class.java)
                        for (kv in kvs) {
                            val key = kv.identifier?.text ?: continue
                            if (key == "max_string_length") hasMaxStr = true
                            if (key == "max_array_size") hasMaxArr = true
                        }
                    }
                }
                true
            }
        }

        return XidlScopeIndex(
            files = files,
            schemas = schemas,
            funcs = funcs,
            middlewares = middlewares,
            tags = tags,
            cmds = cmds,
            operations = operations,
            hasDefMaxStringLength = hasMaxStr,
            hasDefMaxArraySize = hasMaxArr,
        )
    }

    private val EMPTY_INDEX = XidlScopeIndex(
        files = emptyList(),
        schemas = emptyMap(),
        funcs = emptyMap(),
        middlewares = emptyMap(),
        tags = emptyMap(),
        cmds = emptyList(),
        operations = emptyList(),
        hasDefMaxStringLength = false,
        hasDefMaxArraySize = false,
    )
}

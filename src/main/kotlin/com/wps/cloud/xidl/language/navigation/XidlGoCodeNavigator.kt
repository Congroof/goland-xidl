package com.wps.cloud.xidl.language.navigation

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiManager
import com.intellij.psi.search.FilenameIndex
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.util.PsiTreeUtil
import com.wps.cloud.xidl.language.psi.XidlCmdObject
import com.wps.cloud.xidl.language.psi.XidlFuncDeclaration
import com.wps.cloud.xidl.language.psi.XidlInterceptorItem
import com.wps.cloud.xidl.language.psi.XidlMiddlewareObject
import com.wps.cloud.xidl.language.psi.XidlOperation
import com.wps.cloud.xidl.language.psi.XidlTypes
import com.wps.cloud.xidl.language.psi.impl.XidlPsiImplUtil
import com.wps.cloud.xidl.language.reference.XidlInterceptorReference
import com.wps.cloud.xidl.language.reference.XidlUtil

/**
 * XIDL ↔ Go 双向导航解析引擎，统一服务于：
 * - [com.wps.cloud.xidl.language.reference.XidlModuleImplReference]（Ctrl+Click）
 * - [com.wps.cloud.xidl.language.marker.XidlLineMarkerProvider]（XIDL → Go Gutter 图标）
 * - [com.wps.cloud.xidl.language.marker.XidlGoReverseLineMarkerProvider]（Go → XIDL 反向 Gutter 图标）
 */
object XidlGoCodeNavigator {

    private val OPERATION_IMPL_DIRS = listOf(
        "modules/impl/http", // stage genmodule / gensingle 核心实现
        "services",          // stage gen 服务实现
        "http/services",     // stage genmodule / gensingle 封装层
        "endpoints",         // stage gen 端点层
        "http/endpoints",    // stage genmodule / gensingle 端点层
        "mapis/httpdef",     // stage gensingle 请求响应定义
        ".mapis/httpdef",    // stage genmodule 请求响应定义
        "httpdef",           // stage gencomm 请求响应定义
        "",                  // stage gensdk 根目录操作文件
    )

    private val OPERATION_SUFFIXES = listOf(".go", "_spec.go", "_test.go")

    /** XIDL operation `@name "xxx"` → 所有实际生成的 Go 文件（按实现优先级排序）。 */
    fun findOperationTargets(project: Project, currentFile: VirtualFile, opName: String): List<PsiFile> {
        if (opName.isEmpty()) return emptyList()
        val currentDir = currentFile.parent ?: return emptyList()
        val candidateBases = linkedSetOf(opName, XidlPsiImplUtil.toSnakeCase(opName)).filter { it.isNotEmpty() }
        val psiManager = PsiManager.getInstance(project)

        val projectRoot = resolveStageRoot(currentDir)
        if (projectRoot != null) {
            return collectOperationFilesUnderRoot(psiManager, projectRoot, candidateBases)
        }

        // 无项目根标记时沿祖先目录兜底（不检查裸根目录文件）
        val scopedDirs = OPERATION_IMPL_DIRS.filter { it.isNotEmpty() } +
            listOf("modules/impl/http/test", "services/test")
        var dir: VirtualFile? = currentDir
        while (dir != null) {
            val found = collectFilesByDirsAndSuffixes(psiManager, dir, scopedDirs, candidateBases, OPERATION_SUFFIXES)
            if (found.isNotEmpty()) return found
            dir = dir.parent
        }

        // 最后兜底全局 FilenameIndex
        val scope = GlobalSearchScope.projectScope(project)
        val result = LinkedHashSet<PsiFile>()
        for (base in candidateBases) {
            val fileName = "$base.go"
            for (vFile in FilenameIndex.getVirtualFilesByName(fileName, scope)) {
                if (isUnderKnownOpDir(vFile)) {
                    psiManager.findFile(vFile)?.let { result.add(it) }
                }
            }
        }
        return result.toList()
    }

    private fun collectOperationFilesUnderRoot(
        psiManager: PsiManager,
        projectRoot: VirtualFile,
        candidateBases: List<String>,
    ): List<PsiFile> {
        val result = LinkedHashSet<PsiFile>()
        // 先收集最核心的主实现文件 (.go)，再补充 _spec.go / _test.go
        for (dir in OPERATION_IMPL_DIRS) {
            for (base in candidateBases) {
                val rel = if (dir.isEmpty()) "$base.go" else "$dir/$base.go"
                resolveGoPsiFile(psiManager, projectRoot, rel)?.let { result.add(it) }
            }
        }
        for (dir in listOf("modules/impl/http", "services")) {
            for (base in candidateBases) {
                for (suffix in listOf("_spec.go", "_test.go")) {
                    resolveGoPsiFile(psiManager, projectRoot, "$dir/$base$suffix")?.let { result.add(it) }
                }
            }
        }
        for (dir in listOf("modules/impl/http/test", "services/test")) {
            for (base in candidateBases) {
                resolveGoPsiFile(psiManager, projectRoot, "$dir/${base}_test.go")?.let { result.add(it) }
            }
        }
        return result.toList()
    }

    /** XIDL `func` / `xapi` → Go 接口声明 (`core_api.go`)、核心实现 (`modules/impl/core/`)、external 与测试文件。 */
    fun findFuncTargets(project: Project, currentFile: VirtualFile, funcDecl: XidlFuncDeclaration): List<PsiElement> {
        val rawName = funcDecl.funcName?.name ?: return emptyList()
        if (rawName.isEmpty()) return emptyList()
        val currentDir = currentFile.parent ?: return emptyList()
        val projectRoot = resolveStageRoot(currentDir) ?: return emptyList()

        val pascalName = XidlPsiImplUtil.toPascalCase(rawName)
        val snakeName = XidlPsiImplUtil.toSnakeCase(rawName)
        val psiManager = PsiManager.getInstance(project)
        val targets = LinkedHashSet<PsiElement>()

        val isXapi = funcDecl.node.findChildByType(XidlTypes.KEYWORD)?.text == "xapi"
        val isExternal = isXapi || XidlPsiImplUtil.hasZeroParamAnno(funcDecl, "@external")

        // 1. modules/impl/core 下查找具体方法实现
        if (!isXapi) {
            val coreDir = projectRoot.findFileByRelativePath("modules/impl/core")
            if (coreDir != null && coreDir.isDirectory) {
                val methodRegex = Regex("""func\s*\([^)]*\)\s*${Regex.escape(pascalName)}\s*\(""")
                for (child in coreDir.children) {
                    if (child.isDirectory || child.extension != "go") continue
                    if (child.name.endsWith("_noop_impl.go")) continue
                    val psi = psiManager.findFile(child) ?: continue
                    val match = methodRegex.find(psi.text)
                    if (match != null) {
                        val el = psi.findElementAt(match.range.first) ?: psi
                        targets.add(el)
                    }
                }
            }
        }

        // 2. external/<snake>.go（xapi 或 @external func）
        if (isExternal) {
            resolveGoPsiFile(psiManager, projectRoot, "external/$snakeName.go")?.let { targets.add(it) }
            resolveGoPsiFile(psiManager, projectRoot, "external/test/${snakeName}_test.go")?.let { targets.add(it) }
        }

        // 3. core_api.go 接口声明（精确定位到方法所在行）
        val ifaceRegex = Regex("""\b${Regex.escape(pascalName)}\s*\(""")
        for (rel in listOf("mapis/core_api.go", ".mapis/core_api.go", "core_api.go")) {
            val psi = resolveGoPsiFile(psiManager, projectRoot, rel) ?: continue
            val match = ifaceRegex.find(psi.text)
            targets.add(if (match != null) psi.findElementAt(match.range.first) ?: psi else psi)
        }

        // 4. core test suite
        if (!isXapi) {
            resolveGoPsiFile(psiManager, projectRoot, "modules/impl/core/test/${snakeName}_test.go")?.let { targets.add(it) }
        }

        return targets.toList()
    }

    /** XIDL `schema` → 生成的 Go 结构体/枚举/DAO/DB 文件。 */
    fun findSchemaTargets(project: Project, currentFile: VirtualFile, schemaName: String): List<PsiFile> {
        if (schemaName.isEmpty()) return emptyList()
        val currentDir = currentFile.parent ?: return emptyList()
        val projectRoot = resolveStageRoot(currentDir) ?: return emptyList()
        val psiManager = PsiManager.getInstance(project)

        val candidateBases = linkedSetOf(schemaName, XidlPsiImplUtil.toSnakeCase(schemaName)).filter { it.isNotEmpty() }
        val defaultPkg = "${projectRoot.name.replace("-", "").lowercase()}_schemas"
        val schemaDirs = linkedSetOf(
            "schemas",
            defaultPkg,
            "mapis/schemas",
            ".mapis/schemas",
            "mapis/$defaultPkg",
            ".mapis/$defaultPkg",
        ).toList()

        val result = LinkedHashSet<PsiFile>()
        result.addAll(collectFilesByDirsAndSuffixes(psiManager, projectRoot, schemaDirs, candidateBases, listOf(".go")))
        // DAO / DB 层生成文件
        for (base in candidateBases) {
            for (rel in listOf(
                "dao/$base.go",
                "dao/${base}_enum.go",
                "db/${base}_spec.go",
                "db/${base}_impl.go",
                "db/enum_$base.go",
            )) {
                resolveGoPsiFile(psiManager, projectRoot, rel)?.let { result.add(it) }
            }
        }
        return result.toList()
    }

    /** XIDL `middleware` → `middlewares/<file>.go` / `middlewares/<file>_spec.go`。 */
    fun findMiddlewareTargets(project: Project, currentFile: VirtualFile, mwObj: XidlMiddlewareObject): List<PsiFile> {
        val mwName = mwObj.middlewareName?.name ?: return emptyList()
        if (mwName.isEmpty()) return emptyList()
        val currentDir = currentFile.parent ?: return emptyList()
        val projectRoot = resolveStageRoot(currentDir) ?: return emptyList()
        val psiManager = PsiManager.getInstance(project)

        val server = XidlPsiImplUtil.findSingleParamAnnoValue(mwObj.annoStringList, "@server").orEmpty()
        val combined = if (server.isNotEmpty()) "${server}_$mwName" else mwName
        val candidateBases = linkedSetOf(
            combined.lowercase().replace('-', '_'),
            XidlPsiImplUtil.toSnakeCase(combined),
            mwName.lowercase().replace('-', '_'),
            XidlPsiImplUtil.toSnakeCase(mwName),
        ).filter { it.isNotEmpty() }

        return collectFilesByDirsAndSuffixes(
            psiManager,
            projectRoot,
            listOf("middlewares"),
            candidateBases,
            listOf(".go", "_spec.go"),
        )
    }

    /** XIDL `cmd` → `cmds/<file>_handler.go` / `cmds/<file>.go`。 */
    fun findCmdTargets(project: Project, currentFile: VirtualFile, cmdObj: XidlCmdObject): List<PsiFile> {
        val fileBase = computeCmdFileName(cmdObj) ?: return emptyList()
        val currentDir = currentFile.parent ?: return emptyList()
        val projectRoot = resolveStageRoot(currentDir) ?: return emptyList()
        val psiManager = PsiManager.getInstance(project)

        val bases = linkedSetOf(fileBase, XidlPsiImplUtil.toSnakeCase(fileBase)).filter { it.isNotEmpty() }
        return collectFilesByDirsAndSuffixes(
            psiManager,
            projectRoot,
            listOf("cmds"),
            bases,
            listOf("_handler.go", ".go"),
        )
    }

    /** 计算与 stage/core/stage.go `Command.FileName()` 一致的命令文件名（排除顶层 `root` 前缀）。 */
    fun computeCmdFileName(cmdObj: XidlCmdObject): String? {
        val chain = mutableListOf<String>()
        var cur: XidlCmdObject? = cmdObj
        while (cur != null) {
            val name = cur.cmdName?.name
            if (!name.isNullOrEmpty()) {
                chain.add(0, name)
            }
            cur = PsiTreeUtil.getParentOfType(cur, XidlCmdObject::class.java)
        }
        if (chain.isEmpty()) return null
        if (chain.size > 1 && chain.first() == "root") {
            chain.removeAt(0)
        }
        return chain.joinToString("_")
    }

    /** XIDL `interceptors` → `interceptors/<fileBase>_inter_impl.go` / `_inter_schema.go`。 */
    fun findInterceptorTargets(project: Project, currentFile: VirtualFile, spec: String): List<PsiFile> {
        val fileBase = XidlInterceptorReference.interceptorFileBase(spec) ?: return emptyList()
        val currentDir = currentFile.parent ?: return emptyList()
        val projectRoot = resolveStageRoot(currentDir) ?: return emptyList()
        val psiManager = PsiManager.getInstance(project)
        return collectFilesByDirsAndSuffixes(
            psiManager,
            projectRoot,
            listOf("interceptors"),
            listOf(fileBase),
            listOf("_inter_impl.go", "_inter_schema.go"),
        )
    }

    // ====================== Go → XIDL 反向解析 ======================

    /**
     * 给定一个位于 XIDL 项目内的 `.go` 文件，反向定位其在 `.xidl` 中的原始声明（operation / schema / func / middleware / cmd / interceptor）。
     */
    fun findXidlTargetsForGoFile(project: Project, goFile: VirtualFile): List<PsiElement> {
        if (goFile.extension != "go") return emptyList()
        val goDir = goFile.parent ?: return emptyList()
        val projectRoot = resolveStageRoot(goDir) ?: return emptyList()

        val relPath = goFile.path.removePrefix(projectRoot.path).trimStart('/')
        if (relPath == goFile.path) return emptyList()

        val parentRelDir = relPath.substringBeforeLast('/', "")
        val rawBase = goFile.nameWithoutExtension
        val scopeStart = projectRoot.findChild("spec")?.takeIf { it.isDirectory } ?: projectRoot
        val index = XidlUtil.getScopeIndex(project, scopeStart)

        return when {
            isOperationGoDir(parentRelDir) -> {
                val base = stripSuffixes(rawBase, "_test", "_spec")
                index.operations.filter { op ->
                    val name = XidlPsiImplUtil.findSingleParamAnnoValue(op.annoStringList, "@name") ?: return@filter false
                    matchesFileBase(name, base)
                }
            }
            isSchemaGoDir(parentRelDir, projectRoot.name) -> {
                val base = stripSuffixes(rawBase, "_enum", "_spec", "_impl", "_ex").removePrefix("enum_")
                index.schemas.values.flatten().filter { schema ->
                    val name = schema.name ?: return@filter false
                    matchesFileBase(name, base)
                }
            }
            parentRelDir == "external" || parentRelDir == "external/test" || parentRelDir == "modules/impl/core/test" -> {
                val base = stripSuffixes(rawBase, "_test")
                index.funcs.values.flatten().filter { decl ->
                    val name = decl.funcName?.name ?: return@filter false
                    matchesFileBase(name, base)
                }
            }
            parentRelDir == "middlewares" -> {
                val base = stripSuffixes(rawBase, "_spec")
                index.middlewares.values.flatten().filter { mw ->
                    val mwName = mw.name ?: return@filter false
                    val mwObj = mw.parent as? XidlMiddlewareObject
                    val server = mwObj?.let { XidlPsiImplUtil.findSingleParamAnnoValue(it.annoStringList, "@server") }.orEmpty()
                    val combined = if (server.isNotEmpty()) "${server}_$mwName" else mwName
                    matchesFileBase(mwName, base) || matchesFileBase(combined, base)
                }
            }
            parentRelDir == "cmds" -> {
                val base = stripSuffixes(rawBase, "_handler")
                index.cmds.filter { cmd ->
                    val cmdFile = computeCmdFileName(cmd) ?: return@filter false
                    matchesFileBase(cmdFile, base)
                }
            }
            parentRelDir == "interceptors" -> {
                val base = stripSuffixes(rawBase, "_inter_impl", "_inter_schema")
                val matches = mutableListOf<PsiElement>()
                for (xidlFile in index.files) {
                    val items = PsiTreeUtil.findChildrenOfType(xidlFile, XidlInterceptorItem::class.java)
                    for (item in items) {
                        val spec = XidlPsiImplUtil.unquote(item.text)
                        if (XidlInterceptorReference.interceptorFileBase(spec) == base) {
                            matches.add(item)
                        }
                    }
                }
                matches
            }
            else -> emptyList()
        }
    }

    /** 定位带 `// @x-hookable` 注释的 Go 函数对应的自动生成文件 `js_extension_4_<snake>_autogen.go`（stage/core/hook.go:85）。 */
    fun findHookAutogenFile(project: Project, goFile: VirtualFile, funcName: String): PsiFile? {
        if (funcName.isEmpty()) return null
        val dir = goFile.parent ?: return null
        val fileName = "js_extension_4_${XidlPsiImplUtil.toSnakeCase(funcName)}_autogen.go"
        val target = dir.findChild(fileName) ?: return null
        if (target.isDirectory || !target.exists()) return null
        return PsiManager.getInstance(project).findFile(target)
    }

    private fun isOperationGoDir(relDir: String): Boolean = relDir in setOf(
        "modules/impl/http",
        "services",
        "http/services",
        "endpoints",
        "http/endpoints",
        "mapis/httpdef",
        ".mapis/httpdef",
        "httpdef",
    )

    private fun isSchemaGoDir(relDir: String, rootName: String): Boolean {
        val defaultPkg = "${rootName.replace("-", "").lowercase()}_schemas"
        return relDir in setOf(
            "schemas",
            defaultPkg,
            "mapis/schemas",
            ".mapis/schemas",
            "mapis/$defaultPkg",
            ".mapis/$defaultPkg",
            "dao",
            "db",
        ) || relDir.endsWith("_schemas")
    }

    private fun matchesFileBase(logicalName: String, goFileBase: String): Boolean {
        if (logicalName == goFileBase) return true
        if (XidlPsiImplUtil.toSnakeCase(logicalName) == goFileBase) return true
        if (logicalName.lowercase().replace('-', '_') == goFileBase) return true
        return false
    }

    private fun stripSuffixes(name: String, vararg suffixes: String): String {
        for (s in suffixes) {
            if (name.endsWith(s) && name.length > s.length) {
                return name.removeSuffix(s)
            }
        }
        return name
    }

    private fun collectFilesByDirsAndSuffixes(
        psiManager: PsiManager,
        root: VirtualFile,
        dirs: List<String>,
        bases: List<String>,
        suffixes: List<String>,
    ): List<PsiFile> {
        val result = LinkedHashSet<PsiFile>()
        for (dir in dirs) {
            for (suffix in suffixes) {
                for (base in bases) {
                    val rel = if (dir.isEmpty()) "$base$suffix" else "$dir/$base$suffix"
                    resolveGoPsiFile(psiManager, root, rel)?.let { result.add(it) }
                }
            }
        }
        return result.toList()
    }

    private fun resolveGoPsiFile(psiManager: PsiManager, root: VirtualFile, relativePath: String): PsiFile? {
        val vFile = root.findFileByRelativePath(relativePath) ?: return null
        if (vFile.isDirectory || !vFile.exists()) return null
        return psiManager.findFile(vFile)
    }

    private fun resolveStageRoot(startDir: VirtualFile): VirtualFile? {
        XidlUtil.findXidlProjectRoot(startDir)?.let { return it }
        var cur: VirtualFile? = startDir
        var steps = 0
        while (cur != null && steps < 10) {
            if (cur.name == "spec" && cur.parent != null) return cur.parent
            val spec = cur.findChild("spec")
            if (spec != null && spec.isDirectory) return cur
            cur = cur.parent
            steps++
        }
        return null
    }

    private fun isUnderKnownOpDir(file: VirtualFile): Boolean {
        val p1 = file.parent ?: return false
        if (p1.name == "services" || p1.name == "endpoints" || p1.name == "httpdef") return true
        if (p1.name != "http") return false
        val p2 = p1.parent ?: return false
        if (p2.name != "impl") return false
        val p3 = p2.parent ?: return false
        return p3.name == "modules"
    }
}

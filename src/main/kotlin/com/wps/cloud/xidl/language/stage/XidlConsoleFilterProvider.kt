package com.wps.cloud.xidl.language.stage

import com.intellij.execution.filters.ConsoleFilterProvider
import com.intellij.execution.filters.Filter
import com.intellij.execution.filters.OpenFileHyperlinkInfo
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.search.FilenameIndex
import com.intellij.psi.search.GlobalSearchScope
import java.io.File

/**
 * 控制台输出过滤器提供者：将任意控制台（含 Stage Run 与终端）中出现的
 * `<file>.xidl:<line>[:<col>]` 报错转换为可点击跳转的源码链接。
 */
class XidlConsoleFilterProvider : ConsoleFilterProvider {
    override fun getDefaultFilters(project: Project): Array<Filter> =
        arrayOf(XidlConsoleFilter(project, null))
}

class XidlConsoleFilter(
    private val project: Project,
    private val baseDir: VirtualFile?,
) : Filter {

    override fun applyFilter(line: String, entireLength: Int): Filter.Result? {
        if (!line.contains(".xidl:")) return null
        val lineStartOffset = entireLength - line.length
        val items = mutableListOf<Filter.ResultItem>()

        for (match in XIDL_LOCATION_REGEX.findAll(line)) {
            val rawPath = match.groupValues[1]
            val lineNum = match.groupValues[2].toIntOrNull() ?: continue
            val colNum = match.groupValues[3].toIntOrNull() ?: 1

            val targetFile = resolveXidlFile(rawPath) ?: continue
            val hyperlink = OpenFileHyperlinkInfo(
                project,
                targetFile,
                maxOf(0, lineNum - 1),
                maxOf(0, colNum - 1),
            )
            val start = lineStartOffset + match.range.first
            val end = lineStartOffset + match.range.last + 1
            items.add(Filter.ResultItem(start, end, hyperlink))
        }

        if (items.isEmpty()) return null
        return Filter.Result(items)
    }

    internal fun resolveXidlFile(rawPath: String): VirtualFile? {
        val normalized = rawPath.replace('\\', '/').removePrefix("./")

        // 1. 绝对路径
        if (File(rawPath).isAbsolute) {
            LocalFileSystem.getInstance().findFileByPath(normalized)
                ?.takeIf { !it.isDirectory }
                ?.let { return it }
        }

        // 2. 相对工作目录
        baseDir?.findFileByRelativePath(normalized)
            ?.takeIf { !it.isDirectory }
            ?.let { return it }

        // 3. 相对项目根目录
        val projectBase = project.basePath
        if (projectBase != null) {
            val candidate = File(projectBase, normalized).canonicalPath.replace('\\', '/')
            LocalFileSystem.getInstance().findFileByPath(candidate)
                ?.takeIf { !it.isDirectory }
                ?.let { return it }
        }

        // 4. 按文件名在项目索引中匹配后缀（兼容相对路径或测试内存文件系统）
        val fileName = normalized.substringAfterLast('/')
        if (fileName.isNotBlank()) {
            val matches = FilenameIndex.getVirtualFilesByName(fileName, GlobalSearchScope.projectScope(project))
            val suffix = "/$normalized"
            matches.firstOrNull { !it.isDirectory && it.path.replace('\\', '/').endsWith(suffix) }
                ?.let { return it }
            matches.firstOrNull { !it.isDirectory }
                ?.let { return it }
        }

        return null
    }

    companion object {
        // 匹配 `spec/order.xidl:42:10`、`./spec/order.xidl:42`、`/abs/path/a.xidl:12:3`
        internal val XIDL_LOCATION_REGEX = Regex("""([A-Za-z0-9_./\\-]+\.xidl):(\d+)(?::(\d+))?""")
    }
}

package com.wps.cloud.xidl.language.navigation

import com.intellij.icons.AllIcons
import com.intellij.navigation.ItemPresentation
import com.intellij.navigation.ItemPresentationProvider
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiElement
import com.intellij.util.PlatformIcons
import com.wps.cloud.xidl.language.psi.XidlCmdName
import com.wps.cloud.xidl.language.psi.XidlFuncName
import com.wps.cloud.xidl.language.psi.XidlMiddlewareName
import com.wps.cloud.xidl.language.psi.XidlSchemaName
import com.wps.cloud.xidl.language.psi.XidlTagName
import com.wps.cloud.xidl.language.psi.impl.XidlPsiImplUtil
import java.io.File
import javax.swing.Icon

class XidlSchemaPresentationProvider : ItemPresentationProvider<XidlSchemaName> {
    override fun getPresentation(element: XidlSchemaName): ItemPresentation {
        return XidlSchemaPresentation(element)
    }
}

class XidlSchemaPresentation(private val element: PsiElement) : ItemPresentation {

    override fun getPresentableText(): String {
        return XidlPsiImplUtil.unquote(element.text)
    }

    override fun getLocationString(): String? {
        val file = element.containingFile?.virtualFile ?: return null
        return "(${XidlPresentationUtil.relativePath(element.project, file)})"
    }

    override fun getIcon(unused: Boolean): Icon = when (element) {
        is XidlFuncName -> AllIcons.Nodes.Function
        is XidlMiddlewareName -> AllIcons.Nodes.Plugin
        is XidlTagName -> AllIcons.Nodes.Tag
        is XidlCmdName -> AllIcons.Nodes.Console
        else -> PlatformIcons.CLASS_ICON
    }
}

object XidlPresentationUtil {

    fun relativePath(project: Project, file: VirtualFile): String {
        val basePath = project.basePath
        if (basePath != null) {
            try {
                val base = File(basePath).toPath().normalize()
                val target = File(file.path).toPath().normalize()
                return base.relativize(target).toString().replace('\\', '/')
            } catch (_: Exception) {
                // fallback below
            }
        }
        val parent = file.parent
        return if (parent != null) "${parent.name}/${file.name}" else file.name
    }
}

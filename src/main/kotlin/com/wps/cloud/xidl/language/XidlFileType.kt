package com.wps.cloud.xidl.language

import com.intellij.openapi.fileTypes.LanguageFileType
import com.intellij.openapi.util.IconLoader
import javax.swing.Icon

class XidlFileType private constructor() : LanguageFileType(XidlLanguage.INSTANCE) {
    companion object {
        @JvmStatic
        val INSTANCE = XidlFileType()

        // 与 VSCode 保持一致的矢量文件图标；IntelliJ 会按主题自动在 xidlFile.svg 与 xidlFile_dark.svg 间切换
        private val FILE_ICON: Icon = IconLoader.getIcon("/icons/xidlFile.svg", XidlFileType::class.java)
    }

    override fun getName(): String = "Xidl"
    override fun getDescription(): String = "Xidl language file"
    override fun getDefaultExtension(): String = "xidl"
    override fun getIcon(): Icon = FILE_ICON
}

package com.wps.cloud.xidl.language.template

import com.intellij.codeInsight.template.TemplateActionContext
import com.intellij.codeInsight.template.TemplateContextType
import com.wps.cloud.xidl.language.XidlLanguage

/**
 * 标准 IntelliJ Live Templates 上下文：在 `.xidl` 文件中激活 `liveTemplates/Xidl.xml` 定义的代码片段。
 */
class XidlTemplateContextType : TemplateContextType("Xidl") {
    override fun isInContext(templateActionContext: TemplateActionContext): Boolean =
        templateActionContext.file.language.`is`(XidlLanguage.INSTANCE)
}

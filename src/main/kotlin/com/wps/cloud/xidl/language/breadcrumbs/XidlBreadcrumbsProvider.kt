package com.wps.cloud.xidl.language.breadcrumbs

import com.intellij.lang.Language
import com.intellij.psi.PsiElement
import com.intellij.ui.breadcrumbs.BreadcrumbsProvider
import com.wps.cloud.xidl.language.XidlLanguage
import com.wps.cloud.xidl.language.psi.XidlCmdObject
import com.wps.cloud.xidl.language.psi.XidlEndpointsObject
import com.wps.cloud.xidl.language.psi.XidlFuncDeclaration
import com.wps.cloud.xidl.language.psi.XidlHttpCookie
import com.wps.cloud.xidl.language.psi.XidlHttpHeader
import com.wps.cloud.xidl.language.psi.XidlHttpQuery
import com.wps.cloud.xidl.language.psi.XidlHttpRequestBody
import com.wps.cloud.xidl.language.psi.XidlHttpResponse
import com.wps.cloud.xidl.language.psi.XidlOperation
import com.wps.cloud.xidl.language.psi.XidlSchemaObject
import com.wps.cloud.xidl.language.psi.XidlTypes
import com.wps.cloud.xidl.language.psi.impl.XidlPsiImplUtil

/**
 * 为 Xidl 语言提供编辑器顶部的 Breadcrumbs (面包屑) 导航。
 */
class XidlBreadcrumbsProvider : BreadcrumbsProvider {

    override fun getLanguages(): Array<Language> = arrayOf(XidlLanguage.INSTANCE)

    override fun acceptElement(e: PsiElement): Boolean = when (e) {
        is XidlSchemaObject,
        is XidlEndpointsObject,
        is XidlCmdObject,
        is XidlFuncDeclaration,
        is XidlOperation,
        is XidlHttpQuery,
        is XidlHttpHeader,
        is XidlHttpCookie,
        is XidlHttpRequestBody,
        is XidlHttpResponse,
        -> true
        else -> false
    }

    override fun getElementInfo(e: PsiElement): String = when (e) {
        is XidlSchemaObject -> "schema ${e.schemaName?.name ?: "<anonymous>"}"
        is XidlEndpointsObject -> "endpoints"
        is XidlCmdObject -> "cmd ${e.cmdName?.name ?: "<anonymous>"}"
        is XidlFuncDeclaration -> funcLabel(e)
        is XidlOperation -> operationLabel(e)
        is XidlHttpQuery -> "? query"
        is XidlHttpHeader -> "! header"
        is XidlHttpCookie -> "~ cookie"
        is XidlHttpRequestBody -> ". body"
        is XidlHttpResponse -> "response"
        else -> ""
    }

    override fun getElementTooltip(e: PsiElement): String? = when (e) {
        is XidlOperation -> operationTooltip(e)
        else -> null
    }

    private fun funcLabel(func: XidlFuncDeclaration): String {
        val kind = func.node.findChildByType(XidlTypes.KEYWORD)?.text ?: "func"
        val name = func.funcName?.name ?: "<anonymous>"
        return "$kind $name"
    }

    private fun operationLabel(op: XidlOperation): String {
        val method = op.httpMethod.text.uppercase()
        val path = XidlPsiImplUtil.extractOperationPath(op)
        return if (path.isEmpty()) method else "$method $path"
    }

    private fun operationTooltip(op: XidlOperation): String? {
        val summary = XidlPsiImplUtil.findSingleParamAnnoValue(op.annoStringList, "@summary")
        val name = XidlPsiImplUtil.findSingleParamAnnoValue(op.annoStringList, "@name")
        if (summary.isNullOrBlank() && name.isNullOrBlank()) return null
        return buildString {
            append(operationLabel(op))
            if (!summary.isNullOrBlank()) {
                append('\n')
                append(summary)
            }
            if (!name.isNullOrBlank()) {
                append('\n')
                append("@name ")
                append(name)
            }
        }
    }
}

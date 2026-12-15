package com.wps.cloud.xidl.language.inspection

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementVisitor
import com.intellij.psi.util.PsiTreeUtil
import com.wps.cloud.xidl.language.annotator.AddArrayMaxItemsQuickFix
import com.wps.cloud.xidl.language.annotator.AddStringMaxLengthQuickFix
import com.wps.cloud.xidl.language.annotator.ChangeStatusTo204QuickFix
import com.wps.cloud.xidl.language.psi.XidlCmdObject
import com.wps.cloud.xidl.language.psi.XidlDataType
import com.wps.cloud.xidl.language.psi.XidlHttpResponseHeader
import com.wps.cloud.xidl.language.psi.XidlKeyType
import com.wps.cloud.xidl.language.psi.XidlOperation
import com.wps.cloud.xidl.language.psi.XidlTypes
import com.wps.cloud.xidl.language.psi.impl.XidlPsiImplUtil
import com.wps.cloud.xidl.language.reference.XidlUtil

/**
 * 与 stage `--strict` 模式及 `endpoint_mini.tmpl` 运行期校验对齐的规范检查（弱提示 + 一键修复）：
 *  1. `string` 缺少最大长度约束（且作用域内未定义 `def { max_string_length }`）
 *  2. `[]T` 数组缺少最大元素数约束（且作用域内未定义 `def { max_array_size }`）
 *  3. 空响应体接口使用 `200/201/...` 而非 `204`；有响应体接口使用 `204` 或 `3xx`
 *  4. 非 `@nonstandard` 接口使用非 `get`/`post` 方法或路径含非法字符
 */
class XidlStrictModeInspection : LocalInspectionTool() {

    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor {
        val currentDir = holder.file.originalFile.virtualFile?.parent ?: holder.file.virtualFile?.parent
        val scopeIndex = currentDir?.let { XidlUtil.getScopeIndex(holder.project, it) }

        return object : PsiElementVisitor() {
            override fun visitElement(element: PsiElement) {
                when (element) {
                    is XidlKeyType -> checkKeyTypeStrict(element, holder, scopeIndex)
                    is XidlOperation -> checkOperationStrict(element, holder)
                }
            }
        }
    }

    private fun checkKeyTypeStrict(
        keyType: XidlKeyType,
        holder: ProblemsHolder,
        scopeIndex: com.wps.cloud.xidl.language.reference.XidlScopeIndex?,
    ) {
        // cmd 参数和响应头不适用 strict maxLength/maxItems 校验
        if (PsiTreeUtil.getParentOfType(keyType, XidlCmdObject::class.java, XidlHttpResponseHeader::class.java) != null) {
            return
        }
        val dataType = keyType.dataType ?: return
        val hasFormatOrXtype = XidlPsiImplUtil.findSingleParamAnnoValue(keyType.annoStringList, "@format") != null ||
            XidlPsiImplUtil.findSingleParamAnnoValue(keyType.annoStringList, "@xtype") != null

        checkTypeStrict(dataType, hasFormatOrXtype, holder, scopeIndex)
    }

    private fun checkTypeStrict(
        dataType: XidlDataType,
        hasFormatOrXtype: Boolean,
        holder: ProblemsHolder,
        scopeIndex: com.wps.cloud.xidl.language.reference.XidlScopeIndex?,
    ) {
        val arr = dataType.arrayType
        if (arr != null) {
            val hasMaxItems = hasUpperBound(arr)
            if (!hasMaxItems && scopeIndex?.hasDefMaxArraySize != true) {
                holder.registerProblem(
                    arr,
                    "建议为数组指定最大元素数量（例如 [,100]），或在 def 块中配置 max_array_size",
                    ProblemHighlightType.WEAK_WARNING,
                    AddArrayMaxItemsQuickFix(),
                )
            }
            checkTypeStrict(arr.dataType, hasFormatOrXtype, holder, scopeIndex)
            return
        }

        val scalar = dataType.scalarType ?: dataType.pointerType?.scalarType ?: return
        if (scalar.simpleType.text == "string" && !hasFormatOrXtype) {
            val hasMaxLen = hasUpperBound(scalar)
            if (!hasMaxLen && scopeIndex?.hasDefMaxStringLength != true) {
                holder.registerProblem(
                    scalar,
                    "建议为 string 指定最大长度（例如 string[,100]），或在 def 块中配置 max_string_length",
                    ProblemHighlightType.WEAK_WARNING,
                    AddStringMaxLengthQuickFix(),
                )
            }
        }
    }

    /** 判断 `scalar_type` 或 `array_type` 的 `[min, max]` 中是否指定了上界（`,` 后紧跟字面量）。 */
    private fun hasUpperBound(element: PsiElement): Boolean {
        val comma = element.node.findChildByType(XidlTypes.COMMA) ?: return false
        var next = comma.treeNext
        while (next != null && next.elementType != XidlTypes.RBRACKET) {
            if (next.elementType == XidlTypes.INTEGER_LITERAL || next.elementType == XidlTypes.FLOAT_LITERAL) {
                return true
            }
            next = next.treeNext
        }
        return false
    }

    private fun checkOperationStrict(op: XidlOperation, holder: ProblemsHolder) {
        // 1. 响应状态码与响应体一致性检查（trans_view.go:1747-1757）
        val statusAndBody = op.httpResponse?.httpStatusAndResponseBody
        if (statusAndBody != null) {
            val statusEl = statusAndBody.integerLiteral
            val status = statusEl.text
            val hasBody = statusAndBody.dataType != null || statusAndBody.blockMeta != null
            if (!hasBody && status.startsWith("2") && status != "204") {
                holder.registerProblem(
                    statusEl,
                    "响应体为空时建议使用状态码 204（当前为 $status）",
                    ProblemHighlightType.WEAK_WARNING,
                    ChangeStatusTo204QuickFix(),
                )
            } else if (hasBody && (status == "204" || status.startsWith("3"))) {
                holder.registerProblem(
                    statusEl,
                    "存在响应体时不建议使用状态码 $status",
                    ProblemHighlightType.WEAK_WARNING,
                )
            }
        }

        // 2. 非 @nonstandard 接口规范检查（endpoint_mini.tmpl:289-302）
        if (!XidlPsiImplUtil.hasZeroParamAnno(op, "@nonstandard")) {
            val method = op.httpMethod.text.lowercase()
            if (method != "get" && method != "post") {
                holder.registerProblem(
                    op.httpMethod,
                    "标准 mini 接口建议使用 get 或 post（如需使用 $method 可添加 @nonstandard）",
                    ProblemHighlightType.WEAK_WARNING,
                )
            }
            val path = XidlPsiImplUtil.extractOperationPath(op)
            if (path.isNotEmpty() && !STANDARD_URL_REGEX.matches(path)) {
                holder.registerProblem(
                    op.httpMethod,
                    "标准接口路径 '$path' 包含非常规字符（应匹配 ^/[a-z0-9/_{}\\-]+$，或添加 @nonstandard）",
                    ProblemHighlightType.WEAK_WARNING,
                )
            }
        }
    }

    companion object {
        private val STANDARD_URL_REGEX = Regex("^/[a-z0-9/_{}\\-]+$")
    }
}

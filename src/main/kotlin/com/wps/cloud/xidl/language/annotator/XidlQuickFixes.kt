package com.wps.cloud.xidl.language.annotator

import com.intellij.codeInsight.intention.impl.BaseIntentionAction
import com.intellij.codeInspection.LocalQuickFix
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiFile
import com.intellij.psi.SmartPointerManager
import com.intellij.psi.SmartPsiElementPointer
import com.wps.cloud.xidl.language.psi.XidlArrayType
import com.wps.cloud.xidl.language.psi.XidlHttpRequestBody
import com.wps.cloud.xidl.language.psi.XidlHttpStatusAndResponseBody
import com.wps.cloud.xidl.language.psi.XidlKeyType
import com.wps.cloud.xidl.language.psi.XidlScalarType
import com.wps.cloud.xidl.language.psi.XidlSchemaObject
import com.wps.cloud.xidl.language.psi.XidlTypes
import com.wps.cloud.xidl.language.psi.XidlVersionObject
import com.wps.cloud.xidl.language.psi.impl.XidlPsiImplUtil

/** Quick Fix：在文件末尾生成缺失的 `schema <name> {}` 声明。 */
class CreateSchemaQuickFix(private val schemaName: String) : BaseIntentionAction() {
    override fun getFamilyName(): String = "Xidl"
    override fun getText(): String = "创建 schema '$schemaName'"
    override fun isAvailable(project: Project, editor: Editor?, file: PsiFile?): Boolean =
        file != null && schemaName.isNotBlank()

    override fun invoke(project: Project, editor: Editor?, file: PsiFile?) {
        if (file == null) return
        val doc = PsiDocumentManager.getInstance(project).getDocument(file) ?: return
        val tokenText = if (XidlPsiImplUtil.isValidUnquotedIdentifier(schemaName)) {
            schemaName
        } else {
            "\"$schemaName\""
        }
        val snippet = "\n\nschema $tokenText {\n  \n}\n"
        val insertOffset = doc.textLength
        doc.insertString(insertOffset, snippet)
        PsiDocumentManager.getInstance(project).commitDocument(doc)
        editor?.caretModel?.moveToOffset(insertOffset + snippet.indexOf("{\n  ") + 4)
    }
}

/** Quick Fix：为带默认值的必填字段自动补充 `?` 标记为可选。 */
class MakeFieldOptionalQuickFix(keyType: XidlKeyType) : BaseIntentionAction() {
    private val pointer: SmartPsiElementPointer<XidlKeyType> =
        SmartPointerManager.getInstance(keyType.project).createSmartPsiElementPointer(keyType)

    override fun getFamilyName(): String = "Xidl"
    override fun getText(): String = "添加 '?' 将字段标记为可选"
    override fun isAvailable(project: Project, editor: Editor?, file: PsiFile?): Boolean = pointer.element != null

    override fun invoke(project: Project, editor: Editor?, file: PsiFile?) {
        val keyType = pointer.element ?: return
        val colon = keyType.node.findChildByType(XidlTypes.COLON) ?: return
        val doc = PsiDocumentManager.getInstance(project).getDocument(keyType.containingFile) ?: return
        doc.insertString(colon.startOffset, "?")
        PsiDocumentManager.getInstance(project).commitDocument(doc)
    }
}

/** Quick Fix：将 `version` 修正为 `"2.0"`。 */
class FixVersionQuickFix(versionObj: XidlVersionObject) : BaseIntentionAction() {
    private val pointer: SmartPsiElementPointer<XidlVersionObject> =
        SmartPointerManager.getInstance(versionObj.project).createSmartPsiElementPointer(versionObj)

    override fun getFamilyName(): String = "Xidl"
    override fun getText(): String = "将 version 修改为 \"2.0\""
    override fun isAvailable(project: Project, editor: Editor?, file: PsiFile?): Boolean = pointer.element != null

    override fun invoke(project: Project, editor: Editor?, file: PsiFile?) {
        val versionObj = pointer.element ?: return
        val valueNode = versionObj.node.findChildByType(XidlTypes.STRING_LITERAL)
            ?: versionObj.node.findChildByType(XidlTypes.IDENTIFIER)
            ?: return
        val doc = PsiDocumentManager.getInstance(project).getDocument(versionObj.containingFile) ?: return
        doc.replaceString(valueNode.startOffset, valueNode.textRange.endOffset, "\"2.0\"")
        PsiDocumentManager.getInstance(project).commitDocument(doc)
    }
}

/** Quick Fix：移除 `get`/`head`/`options` 接口上非法的请求体节点。 */
class RemoveRequestBodyQuickFix(body: XidlHttpRequestBody) : BaseIntentionAction() {
    private val pointer: SmartPsiElementPointer<XidlHttpRequestBody> =
        SmartPointerManager.getInstance(body.project).createSmartPsiElementPointer(body)

    override fun getFamilyName(): String = "Xidl"
    override fun getText(): String = "移除请求体"
    override fun isAvailable(project: Project, editor: Editor?, file: PsiFile?): Boolean = pointer.element != null

    override fun invoke(project: Project, editor: Editor?, file: PsiFile?) {
        pointer.element?.delete()
    }
}

/** Inspection Quick Fix：为 `string` 类型补充默认长度上限 `[,100]`。 */
class AddStringMaxLengthQuickFix : LocalQuickFix {
    override fun getFamilyName(): String = "添加默认最大长度 [,100]"

    override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
        val scalar = descriptor.psiElement as? XidlScalarType ?: return
        val doc = PsiDocumentManager.getInstance(project).getDocument(scalar.containingFile) ?: return
        val rBracket = scalar.node.findChildByType(XidlTypes.RBRACKET)
        if (rBracket != null) {
            val comma = scalar.node.findChildByType(XidlTypes.COMMA)
            val insertion = if (comma != null) "100" else ",100"
            doc.insertString(rBracket.startOffset, insertion)
        } else {
            doc.insertString(scalar.textRange.endOffset, "[,100]")
        }
        PsiDocumentManager.getInstance(project).commitDocument(doc)
    }
}

/** Inspection Quick Fix：为 `[]T` 数组补充默认元素上限 `[,100]`。 */
class AddArrayMaxItemsQuickFix : LocalQuickFix {
    override fun getFamilyName(): String = "添加默认最大元素数 [,100]"

    override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
        val arr = descriptor.psiElement as? XidlArrayType ?: return
        val lBracket = arr.node.findChildByType(XidlTypes.LBRACKET) ?: return
        val rBracket = arr.node.findChildByType(XidlTypes.RBRACKET) ?: return
        val doc = PsiDocumentManager.getInstance(project).getDocument(arr.containingFile) ?: return
        val comma = arr.node.findChildByType(XidlTypes.COMMA)
        when {
            comma != null -> doc.insertString(rBracket.startOffset, "100")
            lBracket.textRange.endOffset == rBracket.startOffset ->
                doc.replaceString(lBracket.startOffset, rBracket.textRange.endOffset, "[,100]")
            else -> doc.insertString(rBracket.startOffset, ",100")
        }
        PsiDocumentManager.getInstance(project).commitDocument(doc)
    }
}

/** Inspection Quick Fix：将空响应体接口的 2xx 状态码修改为 `204`。 */
class ChangeStatusTo204QuickFix : LocalQuickFix {
    override fun getFamilyName(): String = "将响应状态码改为 204"

    override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
        val statusNode = descriptor.psiElement.let {
            if (it is XidlHttpStatusAndResponseBody) it.integerLiteral else it
        }
        val doc = PsiDocumentManager.getInstance(project).getDocument(statusNode.containingFile) ?: return
        doc.replaceString(statusNode.textRange.startOffset, statusNode.textRange.endOffset, "204")
        PsiDocumentManager.getInstance(project).commitDocument(doc)
    }
}

/** Inspection Quick Fix：删除未被引用的孤立 schema。 */
class DeleteUnusedSchemaQuickFix : LocalQuickFix {
    override fun getFamilyName(): String = "删除未使用的 schema"

    override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
        val schema = descriptor.psiElement.let { el ->
            el as? XidlSchemaObject ?: el.parent as? XidlSchemaObject
        } ?: return
        schema.delete()
    }
}

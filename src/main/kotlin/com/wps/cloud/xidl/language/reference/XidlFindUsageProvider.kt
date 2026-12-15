package com.wps.cloud.xidl.language.reference

import com.intellij.lang.cacheBuilder.DefaultWordsScanner
import com.intellij.lang.cacheBuilder.WordsScanner
import com.intellij.lang.findUsages.FindUsagesProvider
import com.intellij.psi.PsiElement
import com.intellij.psi.tree.TokenSet
import com.wps.cloud.xidl.language.lexer.XidlLexerAdapter
import com.wps.cloud.xidl.language.psi.XidlCmdName
import com.wps.cloud.xidl.language.psi.XidlFuncName
import com.wps.cloud.xidl.language.psi.XidlMiddlewareName
import com.wps.cloud.xidl.language.psi.XidlNamedElement
import com.wps.cloud.xidl.language.psi.XidlSchemaName
import com.wps.cloud.xidl.language.psi.XidlTagName
import com.wps.cloud.xidl.language.psi.XidlTokenSets
import com.wps.cloud.xidl.language.psi.XidlTypeReference
import com.wps.cloud.xidl.language.psi.XidlTypes
import com.wps.cloud.xidl.language.psi.impl.XidlPsiImplUtil
import org.jetbrains.annotations.NotNull
import org.jetbrains.annotations.Nullable

class XidlFindUsageProvider : FindUsagesProvider {

    @Nullable
    override fun getWordsScanner(): WordsScanner {
        return DefaultWordsScanner(
            XidlLexerAdapter(),
            TokenSet.create(XidlTypes.IDENTIFIER),
            XidlTokenSets.COMMENTS,
            XidlTokenSets.LITERALS,
        )
    }

    override fun canFindUsagesFor(@NotNull psiElement: PsiElement): Boolean {
        return psiElement is XidlNamedElement || psiElement is XidlTypeReference
    }

    @Nullable
    override fun getHelpId(@NotNull psiElement: PsiElement): String? = null

    @NotNull
    override fun getType(@NotNull element: PsiElement): String = when (element) {
        is XidlSchemaName -> "schema"
        is XidlMiddlewareName -> "middleware"
        is XidlTagName -> "tag"
        is XidlFuncName -> "func"
        is XidlCmdName -> "cmd"
        is XidlTypeReference -> "type reference"
        else -> ""
    }

    @NotNull
    override fun getDescriptiveName(@NotNull element: PsiElement): String = when (element) {
        is XidlNamedElement -> element.name ?: ""
        is XidlTypeReference -> XidlPsiImplUtil.unquote(element.text)
        else -> ""
    }

    @NotNull
    override fun getNodeText(@NotNull element: PsiElement, useFullName: Boolean): String = when (element) {
        is XidlSchemaName -> {
            val name = element.name ?: ""
            if (useFullName) "schema $name" else name
        }
        is XidlMiddlewareName -> {
            val name = element.name ?: ""
            if (useFullName) "middleware $name" else name
        }
        is XidlTagName -> {
            val name = element.name ?: ""
            if (useFullName) "tag $name" else name
        }
        is XidlFuncName -> {
            val name = element.name ?: ""
            if (useFullName) "func $name" else name
        }
        is XidlCmdName -> {
            val name = element.name ?: ""
            if (useFullName) "cmd $name" else name
        }
        is XidlTypeReference -> XidlPsiImplUtil.unquote(element.text)
        else -> element.text ?: ""
    }
}

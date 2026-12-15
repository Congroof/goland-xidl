package com.wps.cloud.xidl.language.structure

import com.intellij.ide.structureView.StructureViewModel
import com.intellij.ide.structureView.StructureViewModelBase
import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.ide.util.treeView.smartTree.Sorter
import com.intellij.psi.PsiFile
import com.wps.cloud.xidl.language.psi.XidlFuncDeclaration
import com.wps.cloud.xidl.language.psi.XidlOperation
import com.wps.cloud.xidl.language.psi.XidlSchemaObject

class XidlStructureViewModel(
    psiFile: PsiFile,
) : StructureViewModelBase(psiFile, XidlStructureViewElement(psiFile)),
    StructureViewModel.ElementInfoProvider {

    init {
        withSuitableClasses(*SUITABLE_CLASSES)
    }

    override fun getSorters(): Array<Sorter> = arrayOf(Sorter.ALPHA_SORTER)

    override fun isAlwaysShowsPlus(element: StructureViewTreeElement): Boolean = false

    override fun isAlwaysLeaf(element: StructureViewTreeElement): Boolean {
        val value = element.value
        return value !is PsiFile
    }

    companion object {
        private val SUITABLE_CLASSES = arrayOf(
            XidlSchemaObject::class.java,
            XidlOperation::class.java,
            XidlFuncDeclaration::class.java,
        )
    }
}

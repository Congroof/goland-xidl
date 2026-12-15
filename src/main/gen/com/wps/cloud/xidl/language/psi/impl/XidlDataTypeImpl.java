// This is a generated file. Not intended for manual editing.
package com.wps.cloud.xidl.language.psi.impl;

import java.util.List;
import org.jetbrains.annotations.*;
import com.intellij.lang.ASTNode;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiElementVisitor;
import com.intellij.psi.util.PsiTreeUtil;
import static com.wps.cloud.xidl.language.psi.XidlTypes.*;
import com.intellij.extapi.psi.ASTWrapperPsiElement;
import com.wps.cloud.xidl.language.psi.*;

public class XidlDataTypeImpl extends ASTWrapperPsiElement implements XidlDataType {

  public XidlDataTypeImpl(@NotNull ASTNode node) {
    super(node);
  }

  public void accept(@NotNull XidlVisitor visitor) {
    visitor.visitDataType(this);
  }

  @Override
  public void accept(@NotNull PsiElementVisitor visitor) {
    if (visitor instanceof XidlVisitor) accept((XidlVisitor)visitor);
    else super.accept(visitor);
  }

  @Override
  @Nullable
  public XidlArrayType getArrayType() {
    return findChildByClass(XidlArrayType.class);
  }

  @Override
  @Nullable
  public XidlChanDirType getChanDirType() {
    return findChildByClass(XidlChanDirType.class);
  }

  @Override
  @Nullable
  public XidlChanType getChanType() {
    return findChildByClass(XidlChanType.class);
  }

  @Override
  @Nullable
  public XidlMapType getMapType() {
    return findChildByClass(XidlMapType.class);
  }

  @Override
  @Nullable
  public XidlPointerType getPointerType() {
    return findChildByClass(XidlPointerType.class);
  }

  @Override
  @Nullable
  public XidlScalarType getScalarType() {
    return findChildByClass(XidlScalarType.class);
  }

  @Override
  @Nullable
  public XidlTypeReference getTypeReference() {
    return findChildByClass(XidlTypeReference.class);
  }

}

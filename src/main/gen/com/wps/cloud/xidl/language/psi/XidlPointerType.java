// This is a generated file. Not intended for manual editing.
package com.wps.cloud.xidl.language.psi;

import java.util.List;
import org.jetbrains.annotations.*;
import com.intellij.psi.PsiElement;

public interface XidlPointerType extends PsiElement {

  @Nullable
  XidlChanType getChanType();

  @Nullable
  XidlMapType getMapType();

  @Nullable
  XidlPointerType getPointerType();

  @Nullable
  XidlScalarType getScalarType();

  @Nullable
  XidlTypeReference getTypeReference();

}

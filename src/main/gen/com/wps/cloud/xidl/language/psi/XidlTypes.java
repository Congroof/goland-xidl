// This is a generated file. Not intended for manual editing.
package com.wps.cloud.xidl.language.psi;

import com.intellij.psi.tree.IElementType;
import com.intellij.psi.PsiElement;
import com.intellij.lang.ASTNode;
import com.wps.cloud.xidl.language.psi.impl.*;

public interface XidlTypes {

  IElementType ANNO_STRING = new XidlElementType("ANNO_STRING");
  IElementType ARRAY_TYPE = new XidlElementType("ARRAY_TYPE");
  IElementType BLOCK_META = new XidlElementType("BLOCK_META");
  IElementType CHAN_DIR_TYPE = new XidlElementType("CHAN_DIR_TYPE");
  IElementType CHAN_TYPE = new XidlElementType("CHAN_TYPE");
  IElementType CMD_NAME = new XidlElementType("CMD_NAME");
  IElementType CMD_OBJECT = new XidlElementType("CMD_OBJECT");
  IElementType DATA_TYPE = new XidlElementType("DATA_TYPE");
  IElementType DEF_OBJECT = new XidlElementType("DEF_OBJECT");
  IElementType ENDPOINTS_OBJECT = new XidlElementType("ENDPOINTS_OBJECT");
  IElementType FUNC_DECLARATION = new XidlElementType("FUNC_DECLARATION");
  IElementType FUNC_NAME = new XidlElementType("FUNC_NAME");
  IElementType HTTP_COOKIE = new XidlElementType("HTTP_COOKIE");
  IElementType HTTP_HEADER = new XidlElementType("HTTP_HEADER");
  IElementType HTTP_QUERY = new XidlElementType("HTTP_QUERY");
  IElementType HTTP_REQUEST_BODY = new XidlElementType("HTTP_REQUEST_BODY");
  IElementType HTTP_RESPONSE = new XidlElementType("HTTP_RESPONSE");
  IElementType HTTP_RESPONSE_HEADER = new XidlElementType("HTTP_RESPONSE_HEADER");
  IElementType HTTP_STATUS_AND_RESPONSE_BODY = new XidlElementType("HTTP_STATUS_AND_RESPONSE_BODY");
  IElementType INCLUDE_OBJECT = new XidlElementType("INCLUDE_OBJECT");
  IElementType INCLUDE_PATH = new XidlElementType("INCLUDE_PATH");
  IElementType INTERCEPTORS_OBJECT = new XidlElementType("INTERCEPTORS_OBJECT");
  IElementType INTERCEPTOR_ITEM = new XidlElementType("INTERCEPTOR_ITEM");
  IElementType KEY_TYPE = new XidlElementType("KEY_TYPE");
  IElementType KEY_VALUE = new XidlElementType("KEY_VALUE");
  IElementType MAP_TYPE = new XidlElementType("MAP_TYPE");
  IElementType MDEPENDS_OBJECT = new XidlElementType("MDEPENDS_OBJECT");
  IElementType MIDDLEWARE_NAME = new XidlElementType("MIDDLEWARE_NAME");
  IElementType MIDDLEWARE_OBJECT = new XidlElementType("MIDDLEWARE_OBJECT");
  IElementType OPERATION = new XidlElementType("OPERATION");
  IElementType POINTER_TYPE = new XidlElementType("POINTER_TYPE");
  IElementType SCALAR_TYPE = new XidlElementType("SCALAR_TYPE");
  IElementType SCHEMA_NAME = new XidlElementType("SCHEMA_NAME");
  IElementType SCHEMA_OBJECT = new XidlElementType("SCHEMA_OBJECT");
  IElementType TAG_NAME = new XidlElementType("TAG_NAME");
  IElementType TAG_OBJECT = new XidlElementType("TAG_OBJECT");
  IElementType TAG_REF = new XidlElementType("TAG_REF");
  IElementType TYPE_REFERENCE = new XidlElementType("TYPE_REFERENCE");
  IElementType VERSION_OBJECT = new XidlElementType("VERSION_OBJECT");

  IElementType ASSIGN = new XidlTokenType("=");
  IElementType BLOCK_COMMENT = new XidlTokenType("BLOCK_COMMENT");
  IElementType BOOLEAN_LITERAL = new XidlTokenType("BOOLEAN_LITERAL");
  IElementType CHAN = new XidlTokenType("chan");
  IElementType CHAN_RECV = new XidlTokenType("<-");
  IElementType CHAN_SEND = new XidlTokenType("->");
  IElementType COLON = new XidlTokenType(":");
  IElementType COMMA = new XidlTokenType(",");
  IElementType CUSTOM_ANNOTATION = new XidlTokenType("CUSTOM_ANNOTATION");
  IElementType DIVIDE = new XidlTokenType("/");
  IElementType DOT = new XidlTokenType(".");
  IElementType EXCLAMATION = new XidlTokenType("!");
  IElementType FLOAT_LITERAL = new XidlTokenType("FLOAT_LITERAL");
  IElementType HTTP_METHOD = new XidlTokenType("HTTP_METHOD");
  IElementType IDENTIFIER = new XidlTokenType("IDENTIFIER");
  IElementType INTEGER_LITERAL = new XidlTokenType("INTEGER_LITERAL");
  IElementType KEYWORD = new XidlTokenType("KEYWORD");
  IElementType LANGLE = new XidlTokenType("<");
  IElementType LBRACE = new XidlTokenType("{");
  IElementType LBRACKET = new XidlTokenType("[");
  IElementType LINE_COMMENT = new XidlTokenType("LINE_COMMENT");
  IElementType LPAREN = new XidlTokenType("(");
  IElementType MAP = new XidlTokenType("map");
  IElementType MULTIPLY = new XidlTokenType("*");
  IElementType MULTI_PARAM_ANNOTATION = new XidlTokenType("MULTI_PARAM_ANNOTATION");
  IElementType QUESTION = new XidlTokenType("?");
  IElementType RANGLE = new XidlTokenType(">");
  IElementType RBRACE = new XidlTokenType("}");
  IElementType RBRACKET = new XidlTokenType("]");
  IElementType RPAREN = new XidlTokenType(")");
  IElementType SEMICOLON = new XidlTokenType(";");
  IElementType SIMPLE_TYPE = new XidlTokenType("SIMPLE_TYPE");
  IElementType SINGLE_PARAM_ANNOTATION = new XidlTokenType("SINGLE_PARAM_ANNOTATION");
  IElementType STRING_LITERAL = new XidlTokenType("STRING_LITERAL");
  IElementType TILDE = new XidlTokenType("~");
  IElementType ZERO_PARAM_ANNOTATION = new XidlTokenType("ZERO_PARAM_ANNOTATION");

  class Factory {
    public static PsiElement createElement(ASTNode node) {
      IElementType type = node.getElementType();
      if (type == ANNO_STRING) {
        return new XidlAnnoStringImpl(node);
      }
      else if (type == ARRAY_TYPE) {
        return new XidlArrayTypeImpl(node);
      }
      else if (type == BLOCK_META) {
        return new XidlBlockMetaImpl(node);
      }
      else if (type == CHAN_DIR_TYPE) {
        return new XidlChanDirTypeImpl(node);
      }
      else if (type == CHAN_TYPE) {
        return new XidlChanTypeImpl(node);
      }
      else if (type == CMD_NAME) {
        return new XidlCmdNameImpl(node);
      }
      else if (type == CMD_OBJECT) {
        return new XidlCmdObjectImpl(node);
      }
      else if (type == DATA_TYPE) {
        return new XidlDataTypeImpl(node);
      }
      else if (type == DEF_OBJECT) {
        return new XidlDefObjectImpl(node);
      }
      else if (type == ENDPOINTS_OBJECT) {
        return new XidlEndpointsObjectImpl(node);
      }
      else if (type == FUNC_DECLARATION) {
        return new XidlFuncDeclarationImpl(node);
      }
      else if (type == FUNC_NAME) {
        return new XidlFuncNameImpl(node);
      }
      else if (type == HTTP_COOKIE) {
        return new XidlHttpCookieImpl(node);
      }
      else if (type == HTTP_HEADER) {
        return new XidlHttpHeaderImpl(node);
      }
      else if (type == HTTP_QUERY) {
        return new XidlHttpQueryImpl(node);
      }
      else if (type == HTTP_REQUEST_BODY) {
        return new XidlHttpRequestBodyImpl(node);
      }
      else if (type == HTTP_RESPONSE) {
        return new XidlHttpResponseImpl(node);
      }
      else if (type == HTTP_RESPONSE_HEADER) {
        return new XidlHttpResponseHeaderImpl(node);
      }
      else if (type == HTTP_STATUS_AND_RESPONSE_BODY) {
        return new XidlHttpStatusAndResponseBodyImpl(node);
      }
      else if (type == INCLUDE_OBJECT) {
        return new XidlIncludeObjectImpl(node);
      }
      else if (type == INCLUDE_PATH) {
        return new XidlIncludePathImpl(node);
      }
      else if (type == INTERCEPTORS_OBJECT) {
        return new XidlInterceptorsObjectImpl(node);
      }
      else if (type == INTERCEPTOR_ITEM) {
        return new XidlInterceptorItemImpl(node);
      }
      else if (type == KEY_TYPE) {
        return new XidlKeyTypeImpl(node);
      }
      else if (type == KEY_VALUE) {
        return new XidlKeyValueImpl(node);
      }
      else if (type == MAP_TYPE) {
        return new XidlMapTypeImpl(node);
      }
      else if (type == MDEPENDS_OBJECT) {
        return new XidlMdependsObjectImpl(node);
      }
      else if (type == MIDDLEWARE_NAME) {
        return new XidlMiddlewareNameImpl(node);
      }
      else if (type == MIDDLEWARE_OBJECT) {
        return new XidlMiddlewareObjectImpl(node);
      }
      else if (type == OPERATION) {
        return new XidlOperationImpl(node);
      }
      else if (type == POINTER_TYPE) {
        return new XidlPointerTypeImpl(node);
      }
      else if (type == SCALAR_TYPE) {
        return new XidlScalarTypeImpl(node);
      }
      else if (type == SCHEMA_NAME) {
        return new XidlSchemaNameImpl(node);
      }
      else if (type == SCHEMA_OBJECT) {
        return new XidlSchemaObjectImpl(node);
      }
      else if (type == TAG_NAME) {
        return new XidlTagNameImpl(node);
      }
      else if (type == TAG_OBJECT) {
        return new XidlTagObjectImpl(node);
      }
      else if (type == TAG_REF) {
        return new XidlTagRefImpl(node);
      }
      else if (type == TYPE_REFERENCE) {
        return new XidlTypeReferenceImpl(node);
      }
      else if (type == VERSION_OBJECT) {
        return new XidlVersionObjectImpl(node);
      }
      throw new AssertionError("Unknown element type: " + type);
    }
  }
}

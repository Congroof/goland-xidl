// This is a generated file. Not intended for manual editing.
package com.wps.cloud.xidl.language.parser;

import com.intellij.lang.PsiBuilder;
import com.intellij.lang.PsiBuilder.Marker;
import static com.wps.cloud.xidl.language.psi.XidlTypes.*;
import static com.intellij.lang.parser.GeneratedParserUtilBase.*;
import com.intellij.psi.tree.IElementType;
import com.intellij.lang.ASTNode;
import com.intellij.psi.tree.TokenSet;
import com.intellij.lang.PsiParser;
import com.intellij.lang.LightPsiParser;

@SuppressWarnings({"SimplifiableIfStatement", "UnusedAssignment"})
public class XidlParser implements PsiParser, LightPsiParser {

  public ASTNode parse(IElementType root_, PsiBuilder builder_) {
    parseLight(root_, builder_);
    return builder_.getTreeBuilt();
  }

  public void parseLight(IElementType root_, PsiBuilder builder_) {
    boolean result_;
    builder_ = adapt_builder_(root_, builder_, this, null);
    Marker marker_ = enter_section_(builder_, 0, _COLLAPSE_, null);
    result_ = parse_root_(root_, builder_);
    exit_section_(builder_, 0, marker_, root_, result_, true, TRUE_CONDITION);
  }

  protected boolean parse_root_(IElementType root_, PsiBuilder builder_) {
    return parse_root_(root_, builder_, 0);
  }

  static boolean parse_root_(IElementType root_, PsiBuilder builder_, int level_) {
    return xidlFile(builder_, level_ + 1);
  }

  /* ********************************************************** */
  // cmd_object | def_object | tag_object | middleware_object | version_object
  //                       | (<<text_empty_block_object text_empty_object_key>>)
  //                       | include_object | schema_object | endpoints_object | mdepends_object | interceptors_object | common_object
  static boolean all_object(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "all_object")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = cmd_object(builder_, level_ + 1);
    if (!result_) result_ = def_object(builder_, level_ + 1);
    if (!result_) result_ = tag_object(builder_, level_ + 1);
    if (!result_) result_ = middleware_object(builder_, level_ + 1);
    if (!result_) result_ = version_object(builder_, level_ + 1);
    if (!result_) result_ = all_object_5(builder_, level_ + 1);
    if (!result_) result_ = include_object(builder_, level_ + 1);
    if (!result_) result_ = schema_object(builder_, level_ + 1);
    if (!result_) result_ = endpoints_object(builder_, level_ + 1);
    if (!result_) result_ = mdepends_object(builder_, level_ + 1);
    if (!result_) result_ = interceptors_object(builder_, level_ + 1);
    if (!result_) result_ = common_object(builder_, level_ + 1);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // <<text_empty_block_object text_empty_object_key>>
  private static boolean all_object_5(PsiBuilder builder_, int level_) {
    return text_empty_block_object(builder_, level_ + 1, XidlParser::text_empty_object_key);
  }

  /* ********************************************************** */
  // STRING_LITERAL
  public static boolean anno_string(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "anno_string")) return false;
    if (!nextTokenIs(builder_, STRING_LITERAL)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, STRING_LITERAL);
    exit_section_(builder_, marker_, ANNO_STRING, result_);
    return result_;
  }

  /* ********************************************************** */
  // <<comma_separated_list anno_string>>
  static boolean anno_string_list(PsiBuilder builder_, int level_) {
    return comma_separated_list(builder_, level_ + 1, XidlParser::anno_string);
  }

  /* ********************************************************** */
  // zero_param_anno | single_param_anno | multi_param_anno | custom_anno
  static boolean annotation(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "annotation")) return false;
    boolean result_;
    result_ = zero_param_anno(builder_, level_ + 1);
    if (!result_) result_ = single_param_anno(builder_, level_ + 1);
    if (!result_) result_ = multi_param_anno(builder_, level_ + 1);
    if (!result_) result_ = custom_anno(builder_, level_ + 1);
    return result_;
  }

  /* ********************************************************** */
  // <<range_scope INTEGER_LITERAL>> data_type
  public static boolean array_type(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "array_type")) return false;
    if (!nextTokenIs(builder_, LBRACKET)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = range_scope(builder_, level_ + 1, INTEGER_LITERAL_parser_);
    result_ = result_ && data_type(builder_, level_ + 1);
    exit_section_(builder_, marker_, ARRAY_TYPE, result_);
    return result_;
  }

  /* ********************************************************** */
  // "{" <<param>> "}"
  public static boolean block_meta(PsiBuilder builder_, int level_, Parser param) {
    if (!recursion_guard_(builder_, level_, "block_meta")) return false;
    if (!nextTokenIs(builder_, LBRACE)) return false;
    boolean result_, pinned_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, BLOCK_META, null);
    result_ = consumeToken(builder_, LBRACE);
    pinned_ = result_; // pin = 1
    result_ = result_ && report_error_(builder_, param.parse(builder_, level_));
    result_ = pinned_ && consumeToken(builder_, RBRACE) && result_;
    exit_section_(builder_, level_, marker_, result_, pinned_, null);
    return result_ || pinned_;
  }

  /* ********************************************************** */
  // ("<-" | "->") data_type
  public static boolean chan_dir_type(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "chan_dir_type")) return false;
    if (!nextTokenIs(builder_, "<chan dir type>", CHAN_RECV, CHAN_SEND)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, CHAN_DIR_TYPE, "<chan dir type>");
    result_ = chan_dir_type_0(builder_, level_ + 1);
    result_ = result_ && data_type(builder_, level_ + 1);
    exit_section_(builder_, level_, marker_, result_, false, null);
    return result_;
  }

  // "<-" | "->"
  private static boolean chan_dir_type_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "chan_dir_type_0")) return false;
    boolean result_;
    result_ = consumeToken(builder_, CHAN_RECV);
    if (!result_) result_ = consumeToken(builder_, CHAN_SEND);
    return result_;
  }

  /* ********************************************************** */
  // CHAN data_type
  public static boolean chan_type(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "chan_type")) return false;
    if (!nextTokenIs(builder_, CHAN)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, CHAN);
    result_ = result_ && data_type(builder_, level_ + 1);
    exit_section_(builder_, marker_, CHAN_TYPE, result_);
    return result_;
  }

  /* ********************************************************** */
  // (cmd_object | key_type) ","?
  static boolean cmd_body_item(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "cmd_body_item")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = cmd_body_item_0(builder_, level_ + 1);
    result_ = result_ && cmd_body_item_1(builder_, level_ + 1);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // cmd_object | key_type
  private static boolean cmd_body_item_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "cmd_body_item_0")) return false;
    boolean result_;
    result_ = cmd_object(builder_, level_ + 1);
    if (!result_) result_ = key_type(builder_, level_ + 1);
    return result_;
  }

  // ","?
  private static boolean cmd_body_item_1(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "cmd_body_item_1")) return false;
    consumeToken(builder_, COMMA);
    return true;
  }

  /* ********************************************************** */
  // text
  public static boolean cmd_name(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "cmd_name")) return false;
    if (!nextTokenIs(builder_, "<cmd name>", IDENTIFIER, STRING_LITERAL)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, CMD_NAME, "<cmd name>");
    result_ = text(builder_, level_ + 1);
    exit_section_(builder_, level_, marker_, result_, false, null);
    return result_;
  }

  /* ********************************************************** */
  // annotation* "cmd" cmd_name <<block_meta cmd_body_item*>>?
  public static boolean cmd_object(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "cmd_object")) return false;
    boolean result_, pinned_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, CMD_OBJECT, "<cmd object>");
    result_ = cmd_object_0(builder_, level_ + 1);
    result_ = result_ && consumeToken(builder_, "cmd");
    pinned_ = result_; // pin = 2
    result_ = result_ && report_error_(builder_, cmd_name(builder_, level_ + 1));
    result_ = pinned_ && cmd_object_3(builder_, level_ + 1) && result_;
    exit_section_(builder_, level_, marker_, result_, pinned_, null);
    return result_ || pinned_;
  }

  // annotation*
  private static boolean cmd_object_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "cmd_object_0")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!annotation(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "cmd_object_0", pos_)) break;
    }
    return true;
  }

  // <<block_meta cmd_body_item*>>?
  private static boolean cmd_object_3(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "cmd_object_3")) return false;
    block_meta(builder_, level_ + 1, XidlParser::cmd_object_3_0_0);
    return true;
  }

  // cmd_body_item*
  private static boolean cmd_object_3_0_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "cmd_object_3_0_0")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!cmd_body_item(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "cmd_object_3_0_0", pos_)) break;
    }
    return true;
  }

  /* ********************************************************** */
  // <<param>> (","? <<param>>)* ","?
  static boolean comma_separated_list(PsiBuilder builder_, int level_, Parser param) {
    if (!recursion_guard_(builder_, level_, "comma_separated_list")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = param.parse(builder_, level_);
    result_ = result_ && comma_separated_list_1(builder_, level_ + 1, param);
    result_ = result_ && comma_separated_list_2(builder_, level_ + 1);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // (","? <<param>>)*
  private static boolean comma_separated_list_1(PsiBuilder builder_, int level_, Parser param) {
    if (!recursion_guard_(builder_, level_, "comma_separated_list_1")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!comma_separated_list_1_0(builder_, level_ + 1, param)) break;
      if (!empty_element_parsed_guard_(builder_, "comma_separated_list_1", pos_)) break;
    }
    return true;
  }

  // ","? <<param>>
  private static boolean comma_separated_list_1_0(PsiBuilder builder_, int level_, Parser param) {
    if (!recursion_guard_(builder_, level_, "comma_separated_list_1_0")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = comma_separated_list_1_0_0(builder_, level_ + 1);
    result_ = result_ && param.parse(builder_, level_);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // ","?
  private static boolean comma_separated_list_1_0_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "comma_separated_list_1_0_0")) return false;
    consumeToken(builder_, COMMA);
    return true;
  }

  // ","?
  private static boolean comma_separated_list_2(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "comma_separated_list_2")) return false;
    consumeToken(builder_, COMMA);
    return true;
  }

  /* ********************************************************** */
  // LINE_COMMENT | BLOCK_COMMENT
  static boolean comment(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "comment")) return false;
    if (!nextTokenIs(builder_, "", BLOCK_COMMENT, LINE_COMMENT)) return false;
    boolean result_;
    result_ = consumeToken(builder_, LINE_COMMENT);
    if (!result_) result_ = consumeToken(builder_, BLOCK_COMMENT);
    return result_;
  }

  /* ********************************************************** */
  // annotation* (!known_object_key KEYWORD) text? <<block_meta mixed_body_item*>>?
  static boolean common_object(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "common_object")) return false;
    boolean result_, pinned_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_);
    result_ = common_object_0(builder_, level_ + 1);
    result_ = result_ && common_object_1(builder_, level_ + 1);
    pinned_ = result_; // pin = 2
    result_ = result_ && report_error_(builder_, common_object_2(builder_, level_ + 1));
    result_ = pinned_ && common_object_3(builder_, level_ + 1) && result_;
    exit_section_(builder_, level_, marker_, result_, pinned_, null);
    return result_ || pinned_;
  }

  // annotation*
  private static boolean common_object_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "common_object_0")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!annotation(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "common_object_0", pos_)) break;
    }
    return true;
  }

  // !known_object_key KEYWORD
  private static boolean common_object_1(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "common_object_1")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = common_object_1_0(builder_, level_ + 1);
    result_ = result_ && consumeToken(builder_, KEYWORD);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // !known_object_key
  private static boolean common_object_1_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "common_object_1_0")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_, level_, _NOT_);
    result_ = !known_object_key(builder_, level_ + 1);
    exit_section_(builder_, level_, marker_, result_, false, null);
    return result_;
  }

  // text?
  private static boolean common_object_2(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "common_object_2")) return false;
    text(builder_, level_ + 1);
    return true;
  }

  // <<block_meta mixed_body_item*>>?
  private static boolean common_object_3(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "common_object_3")) return false;
    block_meta(builder_, level_ + 1, XidlParser::common_object_3_0_0);
    return true;
  }

  // mixed_body_item*
  private static boolean common_object_3_0_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "common_object_3_0_0")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!mixed_body_item(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "common_object_3_0_0", pos_)) break;
    }
    return true;
  }

  /* ********************************************************** */
  // !ZERO_PARAM_ANNOTATION !SINGLE_PARAM_ANNOTATION !MULTI_PARAM_ANNOTATION CUSTOM_ANNOTATION (STRING_LITERAL | <<block_meta anno_string_list>>)?
  static boolean custom_anno(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "custom_anno")) return false;
    if (!nextTokenIs(builder_, CUSTOM_ANNOTATION)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = custom_anno_0(builder_, level_ + 1);
    result_ = result_ && custom_anno_1(builder_, level_ + 1);
    result_ = result_ && custom_anno_2(builder_, level_ + 1);
    result_ = result_ && consumeToken(builder_, CUSTOM_ANNOTATION);
    result_ = result_ && custom_anno_4(builder_, level_ + 1);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // !ZERO_PARAM_ANNOTATION
  private static boolean custom_anno_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "custom_anno_0")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_, level_, _NOT_);
    result_ = !consumeToken(builder_, ZERO_PARAM_ANNOTATION);
    exit_section_(builder_, level_, marker_, result_, false, null);
    return result_;
  }

  // !SINGLE_PARAM_ANNOTATION
  private static boolean custom_anno_1(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "custom_anno_1")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_, level_, _NOT_);
    result_ = !consumeToken(builder_, SINGLE_PARAM_ANNOTATION);
    exit_section_(builder_, level_, marker_, result_, false, null);
    return result_;
  }

  // !MULTI_PARAM_ANNOTATION
  private static boolean custom_anno_2(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "custom_anno_2")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_, level_, _NOT_);
    result_ = !consumeToken(builder_, MULTI_PARAM_ANNOTATION);
    exit_section_(builder_, level_, marker_, result_, false, null);
    return result_;
  }

  // (STRING_LITERAL | <<block_meta anno_string_list>>)?
  private static boolean custom_anno_4(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "custom_anno_4")) return false;
    custom_anno_4_0(builder_, level_ + 1);
    return true;
  }

  // STRING_LITERAL | <<block_meta anno_string_list>>
  private static boolean custom_anno_4_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "custom_anno_4_0")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, STRING_LITERAL);
    if (!result_) result_ = block_meta(builder_, level_ + 1, XidlParser::anno_string_list);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  /* ********************************************************** */
  // array_type | chan_dir_type | data_type0
  public static boolean data_type(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "data_type")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, DATA_TYPE, "<data type>");
    result_ = array_type(builder_, level_ + 1);
    if (!result_) result_ = chan_dir_type(builder_, level_ + 1);
    if (!result_) result_ = data_type0(builder_, level_ + 1);
    exit_section_(builder_, level_, marker_, result_, false, null);
    return result_;
  }

  /* ********************************************************** */
  // pointer_type | map_type | chan_type | scalar_type | type_reference
  static boolean data_type0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "data_type0")) return false;
    boolean result_;
    result_ = pointer_type(builder_, level_ + 1);
    if (!result_) result_ = map_type(builder_, level_ + 1);
    if (!result_) result_ = chan_type(builder_, level_ + 1);
    if (!result_) result_ = scalar_type(builder_, level_ + 1);
    if (!result_) result_ = type_reference(builder_, level_ + 1);
    return result_;
  }

  /* ********************************************************** */
  // annotation* "def" <<block_meta key_value_list?>>
  public static boolean def_object(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "def_object")) return false;
    boolean result_, pinned_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, DEF_OBJECT, "<def object>");
    result_ = def_object_0(builder_, level_ + 1);
    result_ = result_ && consumeToken(builder_, "def");
    pinned_ = result_; // pin = 2
    result_ = result_ && block_meta(builder_, level_ + 1, XidlParser::def_object_2_0);
    exit_section_(builder_, level_, marker_, result_, pinned_, null);
    return result_ || pinned_;
  }

  // annotation*
  private static boolean def_object_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "def_object_0")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!annotation(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "def_object_0", pos_)) break;
    }
    return true;
  }

  // key_value_list?
  private static boolean def_object_2_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "def_object_2_0")) return false;
    key_value_list(builder_, level_ + 1);
    return true;
  }

  /* ********************************************************** */
  // "{" "}"
  static boolean empty_block(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "empty_block")) return false;
    if (!nextTokenIs(builder_, LBRACE)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeTokens(builder_, 0, LBRACE, RBRACE);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  /* ********************************************************** */
  // annotation* "endpoints" <<block_meta operation_list?>>
  public static boolean endpoints_object(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "endpoints_object")) return false;
    boolean result_, pinned_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, ENDPOINTS_OBJECT, "<endpoints object>");
    result_ = endpoints_object_0(builder_, level_ + 1);
    result_ = result_ && consumeToken(builder_, "endpoints");
    pinned_ = result_; // pin = 2
    result_ = result_ && block_meta(builder_, level_ + 1, XidlParser::endpoints_object_2_0);
    exit_section_(builder_, level_, marker_, result_, pinned_, null);
    return result_ || pinned_;
  }

  // annotation*
  private static boolean endpoints_object_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "endpoints_object_0")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!annotation(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "endpoints_object_0", pos_)) break;
    }
    return true;
  }

  // operation_list?
  private static boolean endpoints_object_2_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "endpoints_object_2_0")) return false;
    operation_list(builder_, level_ + 1);
    return true;
  }

  /* ********************************************************** */
  // annotation* ("func" | "xapi") func_name "(" func_params? ")" func_return?
  public static boolean func_declaration(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "func_declaration")) return false;
    boolean result_, pinned_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, FUNC_DECLARATION, "<func declaration>");
    result_ = func_declaration_0(builder_, level_ + 1);
    result_ = result_ && func_declaration_1(builder_, level_ + 1);
    pinned_ = result_; // pin = 2
    result_ = result_ && report_error_(builder_, func_name(builder_, level_ + 1));
    result_ = pinned_ && report_error_(builder_, consumeToken(builder_, LPAREN)) && result_;
    result_ = pinned_ && report_error_(builder_, func_declaration_4(builder_, level_ + 1)) && result_;
    result_ = pinned_ && report_error_(builder_, consumeToken(builder_, RPAREN)) && result_;
    result_ = pinned_ && func_declaration_6(builder_, level_ + 1) && result_;
    exit_section_(builder_, level_, marker_, result_, pinned_, null);
    return result_ || pinned_;
  }

  // annotation*
  private static boolean func_declaration_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "func_declaration_0")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!annotation(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "func_declaration_0", pos_)) break;
    }
    return true;
  }

  // "func" | "xapi"
  private static boolean func_declaration_1(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "func_declaration_1")) return false;
    boolean result_;
    result_ = consumeToken(builder_, "func");
    if (!result_) result_ = consumeToken(builder_, "xapi");
    return result_;
  }

  // func_params?
  private static boolean func_declaration_4(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "func_declaration_4")) return false;
    func_params(builder_, level_ + 1);
    return true;
  }

  // func_return?
  private static boolean func_declaration_6(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "func_declaration_6")) return false;
    func_return(builder_, level_ + 1);
    return true;
  }

  /* ********************************************************** */
  // text
  public static boolean func_name(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "func_name")) return false;
    if (!nextTokenIs(builder_, "<func name>", IDENTIFIER, STRING_LITERAL)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, FUNC_NAME, "<func name>");
    result_ = text(builder_, level_ + 1);
    exit_section_(builder_, level_, marker_, result_, false, null);
    return result_;
  }

  /* ********************************************************** */
  // text ("," text)* data_type
  static boolean func_param_group(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "func_param_group")) return false;
    if (!nextTokenIs(builder_, "", IDENTIFIER, STRING_LITERAL)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = text(builder_, level_ + 1);
    result_ = result_ && func_param_group_1(builder_, level_ + 1);
    result_ = result_ && data_type(builder_, level_ + 1);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // ("," text)*
  private static boolean func_param_group_1(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "func_param_group_1")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!func_param_group_1_0(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "func_param_group_1", pos_)) break;
    }
    return true;
  }

  // "," text
  private static boolean func_param_group_1_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "func_param_group_1_0")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, COMMA);
    result_ = result_ && text(builder_, level_ + 1);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  /* ********************************************************** */
  // func_param_group ("," func_param_group)*
  static boolean func_params(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "func_params")) return false;
    if (!nextTokenIs(builder_, "", IDENTIFIER, STRING_LITERAL)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = func_param_group(builder_, level_ + 1);
    result_ = result_ && func_params_1(builder_, level_ + 1);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // ("," func_param_group)*
  private static boolean func_params_1(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "func_params_1")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!func_params_1_0(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "func_params_1", pos_)) break;
    }
    return true;
  }

  // "," func_param_group
  private static boolean func_params_1_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "func_params_1_0")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, COMMA);
    result_ = result_ && func_param_group(builder_, level_ + 1);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  /* ********************************************************** */
  // "(" data_type ("," data_type)* ")"
  static boolean func_return(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "func_return")) return false;
    if (!nextTokenIs(builder_, LPAREN)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, LPAREN);
    result_ = result_ && data_type(builder_, level_ + 1);
    result_ = result_ && func_return_2(builder_, level_ + 1);
    result_ = result_ && consumeToken(builder_, RPAREN);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // ("," data_type)*
  private static boolean func_return_2(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "func_return_2")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!func_return_2_0(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "func_return_2", pos_)) break;
    }
    return true;
  }

  // "," data_type
  private static boolean func_return_2_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "func_return_2_0")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, COMMA);
    result_ = result_ && data_type(builder_, level_ + 1);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  /* ********************************************************** */
  // "~" <<block_meta key_type_list>>
  public static boolean http_cookie(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_cookie")) return false;
    if (!nextTokenIs(builder_, TILDE)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, TILDE);
    result_ = result_ && block_meta(builder_, level_ + 1, XidlParser::key_type_list);
    exit_section_(builder_, marker_, HTTP_COOKIE, result_);
    return result_;
  }

  /* ********************************************************** */
  // "!" <<block_meta key_type_list>>
  public static boolean http_header(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_header")) return false;
    if (!nextTokenIs(builder_, EXCLAMATION)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, EXCLAMATION);
    result_ = result_ && block_meta(builder_, level_ + 1, XidlParser::key_type_list);
    exit_section_(builder_, marker_, HTTP_HEADER, result_);
    return result_;
  }

  /* ********************************************************** */
  // ("/" (text | <<block_meta (key_type ","?)>>))+
  static boolean http_path(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_path")) return false;
    if (!nextTokenIs(builder_, DIVIDE)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = http_path_0(builder_, level_ + 1);
    while (result_) {
      int pos_ = current_position_(builder_);
      if (!http_path_0(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "http_path", pos_)) break;
    }
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // "/" (text | <<block_meta (key_type ","?)>>)
  private static boolean http_path_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_path_0")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, DIVIDE);
    result_ = result_ && http_path_0_1(builder_, level_ + 1);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // text | <<block_meta (key_type ","?)>>
  private static boolean http_path_0_1(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_path_0_1")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = text(builder_, level_ + 1);
    if (!result_) result_ = block_meta(builder_, level_ + 1, XidlParser::http_path_0_1_1_0);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // key_type ","?
  private static boolean http_path_0_1_1_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_path_0_1_1_0")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = key_type(builder_, level_ + 1);
    result_ = result_ && http_path_0_1_1_0_1(builder_, level_ + 1);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // ","?
  private static boolean http_path_0_1_1_0_1(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_path_0_1_1_0_1")) return false;
    consumeToken(builder_, COMMA);
    return true;
  }

  /* ********************************************************** */
  // "?" <<block_meta key_type_list>>
  public static boolean http_query(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_query")) return false;
    if (!nextTokenIs(builder_, QUESTION)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, QUESTION);
    result_ = result_ && block_meta(builder_, level_ + 1, XidlParser::key_type_list);
    exit_section_(builder_, marker_, HTTP_QUERY, result_);
    return result_;
  }

  /* ********************************************************** */
  // "." (
  //     (STRING_LITERAL (data_type | inline_body_block))
  //   | data_type
  //   | inline_body_block
  // )
  public static boolean http_request_body(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_request_body")) return false;
    if (!nextTokenIs(builder_, DOT)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, DOT);
    result_ = result_ && http_request_body_1(builder_, level_ + 1);
    exit_section_(builder_, marker_, HTTP_REQUEST_BODY, result_);
    return result_;
  }

  // (STRING_LITERAL (data_type | inline_body_block))
  //   | data_type
  //   | inline_body_block
  private static boolean http_request_body_1(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_request_body_1")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = http_request_body_1_0(builder_, level_ + 1);
    if (!result_) result_ = data_type(builder_, level_ + 1);
    if (!result_) result_ = inline_body_block(builder_, level_ + 1);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // STRING_LITERAL (data_type | inline_body_block)
  private static boolean http_request_body_1_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_request_body_1_0")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, STRING_LITERAL);
    result_ = result_ && http_request_body_1_0_1(builder_, level_ + 1);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // data_type | inline_body_block
  private static boolean http_request_body_1_0_1(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_request_body_1_0_1")) return false;
    boolean result_;
    result_ = data_type(builder_, level_ + 1);
    if (!result_) result_ = inline_body_block(builder_, level_ + 1);
    return result_;
  }

  /* ********************************************************** */
  // http_query | http_header | http_cookie | http_request_body
  static boolean http_request_info(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_request_info")) return false;
    boolean result_;
    result_ = http_query(builder_, level_ + 1);
    if (!result_) result_ = http_header(builder_, level_ + 1);
    if (!result_) result_ = http_cookie(builder_, level_ + 1);
    if (!result_) result_ = http_request_body(builder_, level_ + 1);
    return result_;
  }

  /* ********************************************************** */
  // (http_response_header http_status_and_response_body?)
  //                 | (http_status_and_response_body http_response_header?)
  public static boolean http_response(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_response")) return false;
    if (!nextTokenIs(builder_, "<http response>", EXCLAMATION, INTEGER_LITERAL)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, HTTP_RESPONSE, "<http response>");
    result_ = http_response_0(builder_, level_ + 1);
    if (!result_) result_ = http_response_1(builder_, level_ + 1);
    exit_section_(builder_, level_, marker_, result_, false, null);
    return result_;
  }

  // http_response_header http_status_and_response_body?
  private static boolean http_response_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_response_0")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = http_response_header(builder_, level_ + 1);
    result_ = result_ && http_response_0_1(builder_, level_ + 1);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // http_status_and_response_body?
  private static boolean http_response_0_1(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_response_0_1")) return false;
    http_status_and_response_body(builder_, level_ + 1);
    return true;
  }

  // http_status_and_response_body http_response_header?
  private static boolean http_response_1(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_response_1")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = http_status_and_response_body(builder_, level_ + 1);
    result_ = result_ && http_response_1_1(builder_, level_ + 1);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // http_response_header?
  private static boolean http_response_1_1(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_response_1_1")) return false;
    http_response_header(builder_, level_ + 1);
    return true;
  }

  /* ********************************************************** */
  // "!" http_header
  public static boolean http_response_header(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_response_header")) return false;
    if (!nextTokenIs(builder_, EXCLAMATION)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, EXCLAMATION);
    result_ = result_ && http_header(builder_, level_ + 1);
    exit_section_(builder_, marker_, HTTP_RESPONSE_HEADER, result_);
    return result_;
  }

  /* ********************************************************** */
  // INTEGER_LITERAL (
  //     (STRING_LITERAL (data_type | inline_body_block))
  //   | data_type
  //   | inline_body_block
  // )?
  public static boolean http_status_and_response_body(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_status_and_response_body")) return false;
    if (!nextTokenIs(builder_, INTEGER_LITERAL)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, INTEGER_LITERAL);
    result_ = result_ && http_status_and_response_body_1(builder_, level_ + 1);
    exit_section_(builder_, marker_, HTTP_STATUS_AND_RESPONSE_BODY, result_);
    return result_;
  }

  // (
  //     (STRING_LITERAL (data_type | inline_body_block))
  //   | data_type
  //   | inline_body_block
  // )?
  private static boolean http_status_and_response_body_1(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_status_and_response_body_1")) return false;
    http_status_and_response_body_1_0(builder_, level_ + 1);
    return true;
  }

  // (STRING_LITERAL (data_type | inline_body_block))
  //   | data_type
  //   | inline_body_block
  private static boolean http_status_and_response_body_1_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_status_and_response_body_1_0")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = http_status_and_response_body_1_0_0(builder_, level_ + 1);
    if (!result_) result_ = data_type(builder_, level_ + 1);
    if (!result_) result_ = inline_body_block(builder_, level_ + 1);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // STRING_LITERAL (data_type | inline_body_block)
  private static boolean http_status_and_response_body_1_0_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_status_and_response_body_1_0_0")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, STRING_LITERAL);
    result_ = result_ && http_status_and_response_body_1_0_0_1(builder_, level_ + 1);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // data_type | inline_body_block
  private static boolean http_status_and_response_body_1_0_0_1(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "http_status_and_response_body_1_0_0_1")) return false;
    boolean result_;
    result_ = data_type(builder_, level_ + 1);
    if (!result_) result_ = inline_body_block(builder_, level_ + 1);
    return result_;
  }

  /* ********************************************************** */
  // annotation* "include" <<block_meta include_path_list?>>
  public static boolean include_object(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "include_object")) return false;
    boolean result_, pinned_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, INCLUDE_OBJECT, "<include object>");
    result_ = include_object_0(builder_, level_ + 1);
    result_ = result_ && consumeToken(builder_, "include");
    pinned_ = result_; // pin = 2
    result_ = result_ && block_meta(builder_, level_ + 1, XidlParser::include_object_2_0);
    exit_section_(builder_, level_, marker_, result_, pinned_, null);
    return result_ || pinned_;
  }

  // annotation*
  private static boolean include_object_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "include_object_0")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!annotation(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "include_object_0", pos_)) break;
    }
    return true;
  }

  // include_path_list?
  private static boolean include_object_2_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "include_object_2_0")) return false;
    include_path_list(builder_, level_ + 1);
    return true;
  }

  /* ********************************************************** */
  // STRING_LITERAL
  public static boolean include_path(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "include_path")) return false;
    if (!nextTokenIs(builder_, STRING_LITERAL)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, STRING_LITERAL);
    exit_section_(builder_, marker_, INCLUDE_PATH, result_);
    return result_;
  }

  /* ********************************************************** */
  // <<comma_separated_list include_path>>
  static boolean include_path_list(PsiBuilder builder_, int level_) {
    return comma_separated_list(builder_, level_ + 1, XidlParser::include_path);
  }

  /* ********************************************************** */
  // <<block_meta schema_body_content?>>
  static boolean inline_body_block(PsiBuilder builder_, int level_) {
    return block_meta(builder_, level_ + 1, XidlParser::inline_body_block_0_0);
  }

  // schema_body_content?
  private static boolean inline_body_block_0_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "inline_body_block_0_0")) return false;
    schema_body_content(builder_, level_ + 1);
    return true;
  }

  /* ********************************************************** */
  // STRING_LITERAL
  public static boolean interceptor_item(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "interceptor_item")) return false;
    if (!nextTokenIs(builder_, STRING_LITERAL)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, STRING_LITERAL);
    exit_section_(builder_, marker_, INTERCEPTOR_ITEM, result_);
    return result_;
  }

  /* ********************************************************** */
  // <<comma_separated_list interceptor_item>>
  static boolean interceptor_item_list(PsiBuilder builder_, int level_) {
    return comma_separated_list(builder_, level_ + 1, XidlParser::interceptor_item);
  }

  /* ********************************************************** */
  // annotation* "interceptors" <<block_meta interceptor_item_list?>>
  public static boolean interceptors_object(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "interceptors_object")) return false;
    boolean result_, pinned_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, INTERCEPTORS_OBJECT, "<interceptors object>");
    result_ = interceptors_object_0(builder_, level_ + 1);
    result_ = result_ && consumeToken(builder_, "interceptors");
    pinned_ = result_; // pin = 2
    result_ = result_ && block_meta(builder_, level_ + 1, XidlParser::interceptors_object_2_0);
    exit_section_(builder_, level_, marker_, result_, pinned_, null);
    return result_ || pinned_;
  }

  // annotation*
  private static boolean interceptors_object_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "interceptors_object_0")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!annotation(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "interceptors_object_0", pos_)) break;
    }
    return true;
  }

  // interceptor_item_list?
  private static boolean interceptors_object_2_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "interceptors_object_2_0")) return false;
    interceptor_item_list(builder_, level_ + 1);
    return true;
  }

  /* ********************************************************** */
  // annotation* text "?"? ":" data_type ("=" literal)?
  public static boolean key_type(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "key_type")) return false;
    boolean result_, pinned_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, KEY_TYPE, "<key type>");
    result_ = key_type_0(builder_, level_ + 1);
    result_ = result_ && text(builder_, level_ + 1);
    result_ = result_ && key_type_2(builder_, level_ + 1);
    result_ = result_ && consumeToken(builder_, COLON);
    pinned_ = result_; // pin = 4
    result_ = result_ && report_error_(builder_, data_type(builder_, level_ + 1));
    result_ = pinned_ && key_type_5(builder_, level_ + 1) && result_;
    exit_section_(builder_, level_, marker_, result_, pinned_, null);
    return result_ || pinned_;
  }

  // annotation*
  private static boolean key_type_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "key_type_0")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!annotation(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "key_type_0", pos_)) break;
    }
    return true;
  }

  // "?"?
  private static boolean key_type_2(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "key_type_2")) return false;
    consumeToken(builder_, QUESTION);
    return true;
  }

  // ("=" literal)?
  private static boolean key_type_5(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "key_type_5")) return false;
    key_type_5_0(builder_, level_ + 1);
    return true;
  }

  // "=" literal
  private static boolean key_type_5_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "key_type_5_0")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, ASSIGN);
    result_ = result_ && literal(builder_, level_ + 1);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  /* ********************************************************** */
  // <<comma_separated_list key_type>>
  static boolean key_type_list(PsiBuilder builder_, int level_) {
    return comma_separated_list(builder_, level_ + 1, XidlParser::key_type);
  }

  /* ********************************************************** */
  // annotation* ((text "=" literal) | STRING_LITERAL | INTEGER_LITERAL)
  public static boolean key_value(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "key_value")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, KEY_VALUE, "<key value>");
    result_ = key_value_0(builder_, level_ + 1);
    result_ = result_ && key_value_1(builder_, level_ + 1);
    exit_section_(builder_, level_, marker_, result_, false, null);
    return result_;
  }

  // annotation*
  private static boolean key_value_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "key_value_0")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!annotation(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "key_value_0", pos_)) break;
    }
    return true;
  }

  // (text "=" literal) | STRING_LITERAL | INTEGER_LITERAL
  private static boolean key_value_1(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "key_value_1")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = key_value_1_0(builder_, level_ + 1);
    if (!result_) result_ = consumeToken(builder_, STRING_LITERAL);
    if (!result_) result_ = consumeToken(builder_, INTEGER_LITERAL);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // text "=" literal
  private static boolean key_value_1_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "key_value_1_0")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = text(builder_, level_ + 1);
    result_ = result_ && consumeToken(builder_, ASSIGN);
    result_ = result_ && literal(builder_, level_ + 1);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  /* ********************************************************** */
  // <<comma_separated_list key_value>>
  static boolean key_value_list(PsiBuilder builder_, int level_) {
    return comma_separated_list(builder_, level_ + 1, XidlParser::key_value);
  }

  /* ********************************************************** */
  // "cmd" | "def" | "tag" | "middleware" | "version" | text_empty_object_key | "func" | "xapi" | "schema" | "endpoints" | "mdepends" | "interceptors" | "include"
  static boolean known_object_key(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "known_object_key")) return false;
    boolean result_;
    result_ = consumeToken(builder_, "cmd");
    if (!result_) result_ = consumeToken(builder_, "def");
    if (!result_) result_ = consumeToken(builder_, "tag");
    if (!result_) result_ = consumeToken(builder_, "middleware");
    if (!result_) result_ = consumeToken(builder_, "version");
    if (!result_) result_ = text_empty_object_key(builder_, level_ + 1);
    if (!result_) result_ = consumeToken(builder_, "func");
    if (!result_) result_ = consumeToken(builder_, "xapi");
    if (!result_) result_ = consumeToken(builder_, "schema");
    if (!result_) result_ = consumeToken(builder_, "endpoints");
    if (!result_) result_ = consumeToken(builder_, "mdepends");
    if (!result_) result_ = consumeToken(builder_, "interceptors");
    if (!result_) result_ = consumeToken(builder_, "include");
    return result_;
  }

  /* ********************************************************** */
  // INTEGER_LITERAL | FLOAT_LITERAL | BOOLEAN_LITERAL | STRING_LITERAL
  static boolean literal(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "literal")) return false;
    boolean result_;
    result_ = consumeToken(builder_, INTEGER_LITERAL);
    if (!result_) result_ = consumeToken(builder_, FLOAT_LITERAL);
    if (!result_) result_ = consumeToken(builder_, BOOLEAN_LITERAL);
    if (!result_) result_ = consumeToken(builder_, STRING_LITERAL);
    return result_;
  }

  /* ********************************************************** */
  // MAP ("<" data_type "," data_type ">")?
  public static boolean map_type(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "map_type")) return false;
    if (!nextTokenIs(builder_, MAP)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, MAP);
    result_ = result_ && map_type_1(builder_, level_ + 1);
    exit_section_(builder_, marker_, MAP_TYPE, result_);
    return result_;
  }

  // ("<" data_type "," data_type ">")?
  private static boolean map_type_1(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "map_type_1")) return false;
    map_type_1_0(builder_, level_ + 1);
    return true;
  }

  // "<" data_type "," data_type ">"
  private static boolean map_type_1_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "map_type_1_0")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, LANGLE);
    result_ = result_ && data_type(builder_, level_ + 1);
    result_ = result_ && consumeToken(builder_, COMMA);
    result_ = result_ && data_type(builder_, level_ + 1);
    result_ = result_ && consumeToken(builder_, RANGLE);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  /* ********************************************************** */
  // annotation* "mdepends" <<block_meta string_list?>>
  public static boolean mdepends_object(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "mdepends_object")) return false;
    boolean result_, pinned_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, MDEPENDS_OBJECT, "<mdepends object>");
    result_ = mdepends_object_0(builder_, level_ + 1);
    result_ = result_ && consumeToken(builder_, "mdepends");
    pinned_ = result_; // pin = 2
    result_ = result_ && block_meta(builder_, level_ + 1, XidlParser::mdepends_object_2_0);
    exit_section_(builder_, level_, marker_, result_, pinned_, null);
    return result_ || pinned_;
  }

  // annotation*
  private static boolean mdepends_object_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "mdepends_object_0")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!annotation(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "mdepends_object_0", pos_)) break;
    }
    return true;
  }

  // string_list?
  private static boolean mdepends_object_2_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "mdepends_object_2_0")) return false;
    string_list(builder_, level_ + 1);
    return true;
  }

  /* ********************************************************** */
  // text
  public static boolean middleware_name(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "middleware_name")) return false;
    if (!nextTokenIs(builder_, "<middleware name>", IDENTIFIER, STRING_LITERAL)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, MIDDLEWARE_NAME, "<middleware name>");
    result_ = text(builder_, level_ + 1);
    exit_section_(builder_, level_, marker_, result_, false, null);
    return result_;
  }

  /* ********************************************************** */
  // annotation* "middleware" middleware_name empty_block?
  public static boolean middleware_object(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "middleware_object")) return false;
    boolean result_, pinned_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, MIDDLEWARE_OBJECT, "<middleware object>");
    result_ = middleware_object_0(builder_, level_ + 1);
    result_ = result_ && consumeToken(builder_, "middleware");
    pinned_ = result_; // pin = 2
    result_ = result_ && report_error_(builder_, middleware_name(builder_, level_ + 1));
    result_ = pinned_ && middleware_object_3(builder_, level_ + 1) && result_;
    exit_section_(builder_, level_, marker_, result_, pinned_, null);
    return result_ || pinned_;
  }

  // annotation*
  private static boolean middleware_object_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "middleware_object_0")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!annotation(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "middleware_object_0", pos_)) break;
    }
    return true;
  }

  // empty_block?
  private static boolean middleware_object_3(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "middleware_object_3")) return false;
    empty_block(builder_, level_ + 1);
    return true;
  }

  /* ********************************************************** */
  // (cmd_object | key_type | key_value | operation | common_object) ","?
  static boolean mixed_body_item(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "mixed_body_item")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = mixed_body_item_0(builder_, level_ + 1);
    result_ = result_ && mixed_body_item_1(builder_, level_ + 1);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // cmd_object | key_type | key_value | operation | common_object
  private static boolean mixed_body_item_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "mixed_body_item_0")) return false;
    boolean result_;
    result_ = cmd_object(builder_, level_ + 1);
    if (!result_) result_ = key_type(builder_, level_ + 1);
    if (!result_) result_ = key_value(builder_, level_ + 1);
    if (!result_) result_ = operation(builder_, level_ + 1);
    if (!result_) result_ = common_object(builder_, level_ + 1);
    return result_;
  }

  // ","?
  private static boolean mixed_body_item_1(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "mixed_body_item_1")) return false;
    consumeToken(builder_, COMMA);
    return true;
  }

  /* ********************************************************** */
  // MULTI_PARAM_ANNOTATION <<block_meta anno_string_list>>
  static boolean multi_param_anno(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "multi_param_anno")) return false;
    if (!nextTokenIs(builder_, MULTI_PARAM_ANNOTATION)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, MULTI_PARAM_ANNOTATION);
    result_ = result_ && block_meta(builder_, level_ + 1, XidlParser::anno_string_list);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  /* ********************************************************** */
  // annotation* HTTP_METHOD http_path http_request_info* http_response ";"
  public static boolean operation(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "operation")) return false;
    boolean result_, pinned_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, OPERATION, "<operation>");
    result_ = operation_0(builder_, level_ + 1);
    result_ = result_ && consumeToken(builder_, HTTP_METHOD);
    pinned_ = result_; // pin = 2
    result_ = result_ && report_error_(builder_, http_path(builder_, level_ + 1));
    result_ = pinned_ && report_error_(builder_, operation_3(builder_, level_ + 1)) && result_;
    result_ = pinned_ && report_error_(builder_, http_response(builder_, level_ + 1)) && result_;
    result_ = pinned_ && consumeToken(builder_, SEMICOLON) && result_;
    exit_section_(builder_, level_, marker_, result_, pinned_, null);
    return result_ || pinned_;
  }

  // annotation*
  private static boolean operation_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "operation_0")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!annotation(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "operation_0", pos_)) break;
    }
    return true;
  }

  // http_request_info*
  private static boolean operation_3(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "operation_3")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!http_request_info(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "operation_3", pos_)) break;
    }
    return true;
  }

  /* ********************************************************** */
  // <<comma_separated_list operation>>
  static boolean operation_list(PsiBuilder builder_, int level_) {
    return comma_separated_list(builder_, level_ + 1, XidlParser::operation);
  }

  /* ********************************************************** */
  // "*" data_type0
  public static boolean pointer_type(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "pointer_type")) return false;
    if (!nextTokenIs(builder_, MULTIPLY)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, MULTIPLY);
    result_ = result_ && data_type0(builder_, level_ + 1);
    exit_section_(builder_, marker_, POINTER_TYPE, result_);
    return result_;
  }

  /* ********************************************************** */
  // INTEGER_LITERAL | FLOAT_LITERAL
  static boolean range_bound(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "range_bound")) return false;
    if (!nextTokenIs(builder_, "", FLOAT_LITERAL, INTEGER_LITERAL)) return false;
    boolean result_;
    result_ = consumeToken(builder_, INTEGER_LITERAL);
    if (!result_) result_ = consumeToken(builder_, FLOAT_LITERAL);
    return result_;
  }

  /* ********************************************************** */
  // "[" ((<<param>> "," <<param>>) | (<<param>> ",") | ("," <<param>>))? "]"
  static boolean range_scope(PsiBuilder builder_, int level_, Parser param) {
    if (!recursion_guard_(builder_, level_, "range_scope")) return false;
    if (!nextTokenIs(builder_, LBRACKET)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, LBRACKET);
    result_ = result_ && range_scope_1(builder_, level_ + 1, param);
    result_ = result_ && consumeToken(builder_, RBRACKET);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // ((<<param>> "," <<param>>) | (<<param>> ",") | ("," <<param>>))?
  private static boolean range_scope_1(PsiBuilder builder_, int level_, Parser param) {
    if (!recursion_guard_(builder_, level_, "range_scope_1")) return false;
    range_scope_1_0(builder_, level_ + 1, param);
    return true;
  }

  // (<<param>> "," <<param>>) | (<<param>> ",") | ("," <<param>>)
  private static boolean range_scope_1_0(PsiBuilder builder_, int level_, Parser param) {
    if (!recursion_guard_(builder_, level_, "range_scope_1_0")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = range_scope_1_0_0(builder_, level_ + 1, param);
    if (!result_) result_ = range_scope_1_0_1(builder_, level_ + 1, param);
    if (!result_) result_ = range_scope_1_0_2(builder_, level_ + 1, param);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // <<param>> "," <<param>>
  private static boolean range_scope_1_0_0(PsiBuilder builder_, int level_, Parser param) {
    if (!recursion_guard_(builder_, level_, "range_scope_1_0_0")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = param.parse(builder_, level_);
    result_ = result_ && consumeToken(builder_, COMMA);
    result_ = result_ && param.parse(builder_, level_);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // <<param>> ","
  private static boolean range_scope_1_0_1(PsiBuilder builder_, int level_, Parser param) {
    if (!recursion_guard_(builder_, level_, "range_scope_1_0_1")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = param.parse(builder_, level_);
    result_ = result_ && consumeToken(builder_, COMMA);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // "," <<param>>
  private static boolean range_scope_1_0_2(PsiBuilder builder_, int level_, Parser param) {
    if (!recursion_guard_(builder_, level_, "range_scope_1_0_2")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, COMMA);
    result_ = result_ && param.parse(builder_, level_);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  /* ********************************************************** */
  // SIMPLE_TYPE <<range_scope range_bound>>?
  public static boolean scalar_type(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "scalar_type")) return false;
    if (!nextTokenIs(builder_, SIMPLE_TYPE)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, SIMPLE_TYPE);
    result_ = result_ && scalar_type_1(builder_, level_ + 1);
    exit_section_(builder_, marker_, SCALAR_TYPE, result_);
    return result_;
  }

  // <<range_scope range_bound>>?
  private static boolean scalar_type_1(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "scalar_type_1")) return false;
    range_scope(builder_, level_ + 1, XidlParser::range_bound);
    return true;
  }

  /* ********************************************************** */
  // (schema_item ","?)+
  static boolean schema_body_content(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "schema_body_content")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = schema_body_content_0(builder_, level_ + 1);
    while (result_) {
      int pos_ = current_position_(builder_);
      if (!schema_body_content_0(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "schema_body_content", pos_)) break;
    }
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // schema_item ","?
  private static boolean schema_body_content_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "schema_body_content_0")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = schema_item(builder_, level_ + 1);
    result_ = result_ && schema_body_content_0_1(builder_, level_ + 1);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // ","?
  private static boolean schema_body_content_0_1(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "schema_body_content_0_1")) return false;
    consumeToken(builder_, COMMA);
    return true;
  }

  /* ********************************************************** */
  // key_type | key_value
  static boolean schema_item(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "schema_item")) return false;
    boolean result_;
    result_ = key_type(builder_, level_ + 1);
    if (!result_) result_ = key_value(builder_, level_ + 1);
    return result_;
  }

  /* ********************************************************** */
  // text
  public static boolean schema_name(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "schema_name")) return false;
    if (!nextTokenIs(builder_, "<schema name>", IDENTIFIER, STRING_LITERAL)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, SCHEMA_NAME, "<schema name>");
    result_ = text(builder_, level_ + 1);
    exit_section_(builder_, level_, marker_, result_, false, null);
    return result_;
  }

  /* ********************************************************** */
  // annotation* "schema" schema_name <<block_meta schema_body_content?>>?
  public static boolean schema_object(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "schema_object")) return false;
    boolean result_, pinned_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, SCHEMA_OBJECT, "<schema object>");
    result_ = schema_object_0(builder_, level_ + 1);
    result_ = result_ && consumeToken(builder_, "schema");
    pinned_ = result_; // pin = 2
    result_ = result_ && report_error_(builder_, schema_name(builder_, level_ + 1));
    result_ = pinned_ && schema_object_3(builder_, level_ + 1) && result_;
    exit_section_(builder_, level_, marker_, result_, pinned_, null);
    return result_ || pinned_;
  }

  // annotation*
  private static boolean schema_object_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "schema_object_0")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!annotation(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "schema_object_0", pos_)) break;
    }
    return true;
  }

  // <<block_meta schema_body_content?>>?
  private static boolean schema_object_3(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "schema_object_3")) return false;
    block_meta(builder_, level_ + 1, XidlParser::schema_object_3_0_0);
    return true;
  }

  // schema_body_content?
  private static boolean schema_object_3_0_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "schema_object_3_0_0")) return false;
    schema_body_content(builder_, level_ + 1);
    return true;
  }

  /* ********************************************************** */
  // SINGLE_PARAM_ANNOTATION anno_string
  static boolean single_param_anno(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "single_param_anno")) return false;
    if (!nextTokenIs(builder_, SINGLE_PARAM_ANNOTATION)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, SINGLE_PARAM_ANNOTATION);
    result_ = result_ && anno_string(builder_, level_ + 1);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  /* ********************************************************** */
  // <<comma_separated_list STRING_LITERAL>>
  static boolean string_list(PsiBuilder builder_, int level_) {
    return comma_separated_list(builder_, level_ + 1, STRING_LITERAL_parser_);
  }

  /* ********************************************************** */
  // text
  public static boolean tag_name(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "tag_name")) return false;
    if (!nextTokenIs(builder_, "<tag name>", IDENTIFIER, STRING_LITERAL)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, TAG_NAME, "<tag name>");
    result_ = text(builder_, level_ + 1);
    exit_section_(builder_, level_, marker_, result_, false, null);
    return result_;
  }

  /* ********************************************************** */
  // annotation* "tag" tag_name <<block_meta tag_ref_list?>>?
  public static boolean tag_object(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "tag_object")) return false;
    boolean result_, pinned_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, TAG_OBJECT, "<tag object>");
    result_ = tag_object_0(builder_, level_ + 1);
    result_ = result_ && consumeToken(builder_, "tag");
    pinned_ = result_; // pin = 2
    result_ = result_ && report_error_(builder_, tag_name(builder_, level_ + 1));
    result_ = pinned_ && tag_object_3(builder_, level_ + 1) && result_;
    exit_section_(builder_, level_, marker_, result_, pinned_, null);
    return result_ || pinned_;
  }

  // annotation*
  private static boolean tag_object_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "tag_object_0")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!annotation(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "tag_object_0", pos_)) break;
    }
    return true;
  }

  // <<block_meta tag_ref_list?>>?
  private static boolean tag_object_3(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "tag_object_3")) return false;
    block_meta(builder_, level_ + 1, XidlParser::tag_object_3_0_0);
    return true;
  }

  // tag_ref_list?
  private static boolean tag_object_3_0_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "tag_object_3_0_0")) return false;
    tag_ref_list(builder_, level_ + 1);
    return true;
  }

  /* ********************************************************** */
  // STRING_LITERAL
  public static boolean tag_ref(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "tag_ref")) return false;
    if (!nextTokenIs(builder_, STRING_LITERAL)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = consumeToken(builder_, STRING_LITERAL);
    exit_section_(builder_, marker_, TAG_REF, result_);
    return result_;
  }

  /* ********************************************************** */
  // <<comma_separated_list tag_ref>>
  static boolean tag_ref_list(PsiBuilder builder_, int level_) {
    return comma_separated_list(builder_, level_ + 1, XidlParser::tag_ref);
  }

  /* ********************************************************** */
  // IDENTIFIER | STRING_LITERAL
  static boolean text(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "text")) return false;
    if (!nextTokenIs(builder_, "", IDENTIFIER, STRING_LITERAL)) return false;
    boolean result_;
    result_ = consumeToken(builder_, IDENTIFIER);
    if (!result_) result_ = consumeToken(builder_, STRING_LITERAL);
    return result_;
  }

  /* ********************************************************** */
  // annotation* <<param>> text empty_block?
  static boolean text_empty_block_object(PsiBuilder builder_, int level_, Parser param) {
    if (!recursion_guard_(builder_, level_, "text_empty_block_object")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_);
    result_ = text_empty_block_object_0(builder_, level_ + 1);
    result_ = result_ && param.parse(builder_, level_);
    result_ = result_ && text(builder_, level_ + 1);
    result_ = result_ && text_empty_block_object_3(builder_, level_ + 1);
    exit_section_(builder_, marker_, null, result_);
    return result_;
  }

  // annotation*
  private static boolean text_empty_block_object_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "text_empty_block_object_0")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!annotation(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "text_empty_block_object_0", pos_)) break;
    }
    return true;
  }

  // empty_block?
  private static boolean text_empty_block_object_3(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "text_empty_block_object_3")) return false;
    empty_block(builder_, level_ + 1);
    return true;
  }

  /* ********************************************************** */
  // "app" | "url" | "module" | "mcode" | "mname" | "mbasepath"
  static boolean text_empty_object_key(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "text_empty_object_key")) return false;
    boolean result_;
    result_ = consumeToken(builder_, "app");
    if (!result_) result_ = consumeToken(builder_, "url");
    if (!result_) result_ = consumeToken(builder_, "module");
    if (!result_) result_ = consumeToken(builder_, "mcode");
    if (!result_) result_ = consumeToken(builder_, "mname");
    if (!result_) result_ = consumeToken(builder_, "mbasepath");
    return result_;
  }

  /* ********************************************************** */
  // comment | func_declaration | all_object | operation
  static boolean top_level_item(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "top_level_item")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_);
    result_ = comment(builder_, level_ + 1);
    if (!result_) result_ = func_declaration(builder_, level_ + 1);
    if (!result_) result_ = all_object(builder_, level_ + 1);
    if (!result_) result_ = operation(builder_, level_ + 1);
    exit_section_(builder_, level_, marker_, result_, false, XidlParser::top_level_recover);
    return result_;
  }

  /* ********************************************************** */
  // !top_level_start
  static boolean top_level_recover(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "top_level_recover")) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_, level_, _NOT_);
    result_ = !top_level_start(builder_, level_ + 1);
    exit_section_(builder_, level_, marker_, result_, false, null);
    return result_;
  }

  /* ********************************************************** */
  // KEYWORD
  //   | HTTP_METHOD
  //   | ZERO_PARAM_ANNOTATION
  //   | SINGLE_PARAM_ANNOTATION
  //   | MULTI_PARAM_ANNOTATION
  //   | CUSTOM_ANNOTATION
  //   | LINE_COMMENT
  //   | BLOCK_COMMENT
  static boolean top_level_start(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "top_level_start")) return false;
    boolean result_;
    result_ = consumeToken(builder_, KEYWORD);
    if (!result_) result_ = consumeToken(builder_, HTTP_METHOD);
    if (!result_) result_ = consumeToken(builder_, ZERO_PARAM_ANNOTATION);
    if (!result_) result_ = consumeToken(builder_, SINGLE_PARAM_ANNOTATION);
    if (!result_) result_ = consumeToken(builder_, MULTI_PARAM_ANNOTATION);
    if (!result_) result_ = consumeToken(builder_, CUSTOM_ANNOTATION);
    if (!result_) result_ = consumeToken(builder_, LINE_COMMENT);
    if (!result_) result_ = consumeToken(builder_, BLOCK_COMMENT);
    return result_;
  }

  /* ********************************************************** */
  // IDENTIFIER | STRING_LITERAL
  public static boolean type_reference(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "type_reference")) return false;
    if (!nextTokenIs(builder_, "<type reference>", IDENTIFIER, STRING_LITERAL)) return false;
    boolean result_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, TYPE_REFERENCE, "<type reference>");
    result_ = consumeToken(builder_, IDENTIFIER);
    if (!result_) result_ = consumeToken(builder_, STRING_LITERAL);
    exit_section_(builder_, level_, marker_, result_, false, null);
    return result_;
  }

  /* ********************************************************** */
  // annotation* "version" text empty_block?
  public static boolean version_object(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "version_object")) return false;
    boolean result_, pinned_;
    Marker marker_ = enter_section_(builder_, level_, _NONE_, VERSION_OBJECT, "<version object>");
    result_ = version_object_0(builder_, level_ + 1);
    result_ = result_ && consumeToken(builder_, "version");
    pinned_ = result_; // pin = 2
    result_ = result_ && report_error_(builder_, text(builder_, level_ + 1));
    result_ = pinned_ && version_object_3(builder_, level_ + 1) && result_;
    exit_section_(builder_, level_, marker_, result_, pinned_, null);
    return result_ || pinned_;
  }

  // annotation*
  private static boolean version_object_0(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "version_object_0")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!annotation(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "version_object_0", pos_)) break;
    }
    return true;
  }

  // empty_block?
  private static boolean version_object_3(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "version_object_3")) return false;
    empty_block(builder_, level_ + 1);
    return true;
  }

  /* ********************************************************** */
  // top_level_item*
  static boolean xidlFile(PsiBuilder builder_, int level_) {
    if (!recursion_guard_(builder_, level_, "xidlFile")) return false;
    while (true) {
      int pos_ = current_position_(builder_);
      if (!top_level_item(builder_, level_ + 1)) break;
      if (!empty_element_parsed_guard_(builder_, "xidlFile", pos_)) break;
    }
    return true;
  }

  /* ********************************************************** */
  // ZERO_PARAM_ANNOTATION
  static boolean zero_param_anno(PsiBuilder builder_, int level_) {
    return consumeToken(builder_, ZERO_PARAM_ANNOTATION);
  }

  static final Parser INTEGER_LITERAL_parser_ = (builder_, level_) -> consumeToken(builder_, INTEGER_LITERAL);
  static final Parser STRING_LITERAL_parser_ = (builder_, level_) -> consumeToken(builder_, STRING_LITERAL);
}

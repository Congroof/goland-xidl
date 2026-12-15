package com.wps.cloud.xidl.language

import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.wps.cloud.xidl.language.inspection.XidlStrictModeInspection
import com.wps.cloud.xidl.language.inspection.XidlUnusedSchemaInspection

/**
 * 支柱 1 全面测试：
 * - XidlAnnotator 语义规则（默认值、map 约束、响应头类型、枚举校验、@table/@column、
 *   @middleware_replace_map/@timeout/@template、def、version、cmd root、interceptors、
 *   include 缺失与循环引用、重复 func/route/@name、tag_ref 校验）
 * - XidlStrictModeInspection 与 XidlUnusedSchemaInspection
 * - 全部 8 个 Quick Fix 一键修复验证
 */
class XidlSemanticAndInspectionTest : BasePlatformTestCase() {

    fun testDefaultValueRequiredAndTypeMismatchWithQuickFix() {
        myFixture.configureByText(
            "defaults.xidl",
            """
            schema BadDefaults {
              req: int64 = <caret>10
              wrong_int?: int64 = "oops"
              wrong_bool?: bool = 123
              ok_opt?: string = "hi"
            }
            """.trimIndent(),
        )
        val errors = myFixture.doHighlighting()
            .filter { it.severity == HighlightSeverity.ERROR }
            .mapNotNull { it.description }

        assertTrue("Required field with default should error: $errors", errors.any { it.contains("可选字段") })
        assertTrue("Mismatched int/bool default should error: $errors", errors.count { it.contains("默认值类型") } == 2)

        val fix = myFixture.findSingleIntention("添加 '?' 将字段标记为可选")
        myFixture.launchAction(fix)
        assertTrue("Expected req?: int64 = 10 after fix, got:\n${myFixture.file.text}", myFixture.file.text.contains("req?: int64 = 10"))
    }

    fun testMapConstraintsAndResponseHeaderTypes() {
        myFixture.configureByText(
            "map_header.xidl",
            """
            schema MapTest {
              ok_map: map<string, int64>
              nested: map<string, map<string, int64>>
              arr_map: []map<string, int64>
            }

            endpoints {
              get /items/{id: map<string, string>}
                ? {
                  bad_q: map<string, string>
                }
                !! {
                  "Location": string
                  "Set-Cookie": []string
                  "Bad-Int": int64
                  "Bad-Ptr": *string
                }
                200 MapTest
              ;
            }
            """.trimIndent(),
        )
        val errors = myFixture.doHighlighting()
            .filter { it.severity == HighlightSeverity.ERROR }
            .mapNotNull { it.description }

        assertEquals("Expected 4 map constraint errors: $errors", 4, errors.count { it.contains("map") })
        assertEquals("Expected 2 response header type errors: $errors", 2, errors.count { it.contains("响应头字段类型") })
    }

    fun testEnumValidationAndTableDaoValidation() {
        myFixture.configureByText(
            "enum_dao.xidl",
            """
            schema BadEnum {
              A = 1
              A = 2
              B = "mixed"
            }

            schema MixedSchema {
              id: int64
              CONST = 1
            }

            schema BaseId {
              @column "PK;AI"
              id: int64
            }

            @allof { "BaseId" }
            @table "t_good;ORM(TORM);INDEX idx_name(name)"
            schema GoodDao {
              name: string
            }

            @table "t_bad;ORM(GORM);INDEX idx_missing(ghost_col)"
            schema BadDao {
              name: string
            }
            """.trimIndent(),
        )
        val highlights = myFixture.doHighlighting()
        val errors = highlights.filter { it.severity == HighlightSeverity.ERROR }.mapNotNull { it.description }
        val warnings = highlights.filter { it.severity == HighlightSeverity.WARNING }.mapNotNull { it.description }

        assertTrue("Duplicate enum member should warn: $warnings", warnings.any { it.contains("枚举成员重复") })
        assertTrue("Mixed enum literal types should error: $errors", errors.any { it.contains("枚举成员类型不一致") })
        assertTrue("Mixing fields and enum constants should error: $errors", errors.any { it.contains("混用字段定义与枚举常量") })
        assertTrue("Unsupported ORM(GORM) should error: $errors", errors.any { it.contains("GORM") })
        assertTrue("Missing PK on BadDao should error: $errors", errors.any { it.contains("PK") })
        assertTrue("Missing index column ghost_col should warn: $warnings", warnings.any { it.contains("ghost_col") })
        // GoodDao inherits PK via @allof and has valid ORM(TORM) + existing column `name`, so only BadDao triggers PK error
        assertEquals("Only BadDao should trigger PK error: $errors", 1, errors.count { it.contains("PK") })
    }

    fun testAnnotationsDefVersionCmdInterceptorsAndDuplicates() {
        myFixture.configureByText(
            "semantic_rules.xidl",
            """
            version <caret>"1.0"

            def {
              max_string_length = 100
              bad_key = "not_int"
            }

            cmd sub_only {
              port?: int = 8080
            }

            interceptors {
              "valid_group:ok_func"
              "invalid_without_colon"
            }

            tag "group" {
              "missing_tag"
            }

            func DoWork(a int64) (string)
            func DoWork(a int64) (string)

            endpoints {
              @middleware_replace_map { "missing_colon" }
              @timeout "0"
              @template "badop;MissingModel"
              @name "dup_ep"
              get /v1/dup
                204
              ;

              @name "dup_ep"
              get /v1/dup
                204
              ;
            }
            """.trimIndent(),
        )

        val highlights = myFixture.doHighlighting()
        val errors = highlights.filter { it.severity == HighlightSeverity.ERROR }.mapNotNull { it.description }
        val warnings = highlights.filter { it.severity == HighlightSeverity.WARNING }.mapNotNull { it.description }

        assertTrue("Invalid version should error: $errors", errors.any { it.contains("2.0") })
        assertTrue("Invalid def key should error: $errors", errors.any { it.contains("max_string_length") })
        assertTrue("Non-integer def value should error: $errors", errors.any { it.contains("整数") })
        assertTrue("Missing cmd root should error: $errors", errors.any { it.contains("cmd root") })
        assertTrue("Invalid interceptor format should error: $errors", errors.any { it.contains("group:funcName") })
        assertTrue("Duplicate func should error: $errors", errors.any { it.contains("重复的函数定义") })
        assertTrue("Invalid @middleware_replace_map should error: $errors", errors.any { it.contains("src:dst") })
        assertTrue("Invalid @timeout should error: $errors", errors.any { it.contains("@timeout") })
        assertTrue("Invalid @template op should error: $errors", errors.any { it.contains("@template") })
        assertTrue("Duplicate route should error: $errors", errors.any { it.contains("重复的接口路由") })
        assertTrue("Duplicate @name should error: $errors", errors.any { it.contains("重复的接口 @name") })
        assertTrue("Unresolved tag_ref should warn: $warnings", warnings.any { it.contains("missing_tag") })

        // 验证 FixVersionQuickFix
        val fixVersion = myFixture.findSingleIntention("将 version 修改为 \"2.0\"")
        myFixture.launchAction(fixVersion)
        assertTrue(myFixture.file.text.startsWith("version \"2.0\""))
    }

    fun testIncludeMissingAndCircularDetection() {
        myFixture.addFileToProject(
            "spec/b.xidl",
            """
            include {
              "a.xidl"
            }
            """.trimIndent(),
        )
        val aFile = myFixture.addFileToProject(
            "spec/a.xidl",
            """
            include {
              "b.xidl"
              "nonexistent.xidl"
            }
            """.trimIndent(),
        )
        myFixture.configureFromExistingVirtualFile(aFile.virtualFile)

        val errors = myFixture.doHighlighting()
            .filter { it.severity == HighlightSeverity.ERROR }
            .mapNotNull { it.description }

        assertTrue("Circular include should error: $errors", errors.any { it.contains("循环 include") })
        assertTrue("Missing include file should error: $errors", errors.any { it.contains("找不到 include 文件") })
    }

    fun testCreateSchemaAndRemoveRequestBodyQuickFixes() {
        myFixture.configureByText(
            "qf_schema.xidl",
            """
            schema Holder {
              item: <caret>NewItem
            }
            """.trimIndent(),
        )
        myFixture.doHighlighting()
        val createFix = myFixture.findSingleIntention("创建 schema 'NewItem'")
        myFixture.launchAction(createFix)
        assertTrue("Expected generated schema NewItem:\n${myFixture.file.text}", myFixture.file.text.contains("schema NewItem {"))

        myFixture.configureByText(
            "qf_body.xidl",
            """
            schema Req { id: int64 }
            endpoints {
              get /items
                <caret>. Req
                204
              ;
            }
            """.trimIndent(),
        )
        myFixture.doHighlighting()
        val removeBodyFix = myFixture.findSingleIntention("移除请求体")
        myFixture.launchAction(removeBodyFix)
        assertFalse("Request body should be removed:\n${myFixture.file.text}", myFixture.file.text.contains(". Req"))
    }

    fun testStrictModeInspectionAndQuickFixes() {
        myFixture.enableInspections(XidlStrictModeInspection())

        // 1. string 与 []int64 缺上限 + 空 200 响应 + 非标准 delete 路径
        myFixture.configureByText(
            "strict_bad.xidl",
            """
            schema User {
              name: <caret>string
              tags: []int64
              @format "email"
              email: string
            }

            endpoints {
              delete /BadPath
                200
              ;
              @nonstandard
              delete /AllowedBadPath
                204
              ;
            }
            """.trimIndent(),
        )
        val warnings = myFixture.doHighlighting()
            .filter { it.severity == HighlightSeverity.WEAK_WARNING }
            .mapNotNull { it.description }

        assertEquals("Only bare string without @format should warn: $warnings", 1, warnings.count { it.contains("最大长度") })
        assertEquals("[]int64 without max items should warn: $warnings", 1, warnings.count { it.contains("最大元素数量") })
        assertTrue("Empty 200 should suggest 204: $warnings", warnings.any { it.contains("204") })
        assertTrue("Non-@nonstandard delete should warn: $warnings", warnings.any { it.contains("get 或 post") })
        assertTrue("Uppercase path without @nonstandard should warn: $warnings", warnings.any { it.contains("非常规字符") })

        // 测试 AddStringMaxLengthQuickFix
        val addLenFix = myFixture.findSingleIntention("添加默认最大长度 [,100]")
        myFixture.launchAction(addLenFix)
        assertTrue(myFixture.file.text.contains("name: string[,100]"))

        // 测试 AddArrayMaxItemsQuickFix
        myFixture.editor.caretModel.moveToOffset(myFixture.file.text.indexOf("[]int64") + 1)
        myFixture.doHighlighting()
        val addArrFix = myFixture.findSingleIntention("添加默认最大元素数 [,100]")
        myFixture.launchAction(addArrFix)
        assertTrue(myFixture.file.text.contains("tags: [,100]int64"))

        // 测试 ChangeStatusTo204QuickFix
        myFixture.editor.caretModel.moveToOffset(myFixture.file.text.indexOf("200") + 1)
        myFixture.doHighlighting()
        val to204Fix = myFixture.findSingleIntention("将响应状态码改为 204")
        myFixture.launchAction(to204Fix)
        assertTrue(myFixture.file.text.contains("delete /BadPath\n    204"))

        // 2. 配置 def 块后，string 与 []int64 的上限提示自动静默
        myFixture.configureByText(
            "strict_with_def.xidl",
            """
            def {
              max_string_length = 256
              max_array_size = 100
            }
            schema Clean {
              name: string
              tags: []int64
            }
            """.trimIndent(),
        )
        val defWarnings = myFixture.doHighlighting()
            .filter { it.severity == HighlightSeverity.WEAK_WARNING }
            .mapNotNull { it.description }
        assertTrue("def limits should suppress string/array strict warnings: $defWarnings", defWarnings.isEmpty())
    }

    fun testUnusedSchemaInspectionAndDeleteQuickFix() {
        myFixture.enableInspections(XidlUnusedSchemaInspection())
        myFixture.configureByText(
            "unused.xidl",
            """
            schema <caret>OrphanModel {
              id: int64
            }

            schema UsedByField {
              id: int64
            }

            @table "t_dao;ORM(TORM)"
            schema DaoModel {
              @column "PK"
              id: int64
            }

            schema error {
              code: int
            }

            endpoints {
              get /ok
                200 UsedByField
              ;
            }
            """.trimIndent(),
        )

        val unusedHighlights = myFixture.doHighlighting()
            .filter { it.description?.contains("未被引用") == true }
            .mapNotNull { it.description }

        assertEquals("Only OrphanModel should be flagged as unused: $unusedHighlights", 1, unusedHighlights.size)
        assertTrue(unusedHighlights[0].contains("OrphanModel"))

        val deleteFix = myFixture.findSingleIntention("删除未使用的 schema")
        myFixture.launchAction(deleteFix)
        assertFalse("OrphanModel should be deleted:\n${myFixture.file.text}", myFixture.file.text.contains("OrphanModel"))
        assertTrue("UsedByField must remain", myFixture.file.text.contains("UsedByField"))
    }
}

package com.wps.cloud.xidl.language

import com.intellij.codeInsight.completion.CompletionType
import com.intellij.codeInsight.template.TemplateActionContext
import com.intellij.codeInsight.template.impl.TemplateSettings
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.wps.cloud.xidl.language.template.XidlTemplateContextType

/**
 * 支柱 3 全面测试：
 * - 上下文感知注解筛选与 def 常量键补全
 * - 注解字符串值补全（@format/@etype/@server/@template/@column/@table+索引字段/@x/version/Content-Type）
 * - HTTP 响应状态码补全
 * - 标准 IntelliJ Live Templates（XidlTemplateContextType 与 liveTemplates/Xidl.xml）
 */
class XidlSmartCompletionAndTemplateTest : BasePlatformTestCase() {

    fun testContextAwareAnnotationFilteringAndDefKeys() {
        // 1. schema 内部字段：应有 @column / @format / @desc，不应出现 @table / @middlewares / @register_gateway_with_auth
        myFixture.configureByText(
            "ctx_field.xidl",
            """
            schema User {
              @<caret>
              id: int64
            }
            """.trimIndent(),
        )
        val fieldAnnos = myFixture.complete(CompletionType.BASIC)?.map { it.lookupString }.orEmpty()
        assertTrue("Field context should include @column: $fieldAnnos", "@column" in fieldAnnos)
        assertTrue("Field context should include @format: $fieldAnnos", "@format" in fieldAnnos)
        assertTrue("Field context should include @desc: $fieldAnnos", "@desc" in fieldAnnos)
        assertFalse("Field context should exclude @table", "@table" in fieldAnnos)
        assertFalse("Field context should exclude @middlewares", "@middlewares" in fieldAnnos)
        assertFalse("Field context should exclude @register_gateway_with_auth", "@register_gateway_with_auth" in fieldAnnos)

        // 2. schema 头位置：应有 @table / @allof，不应出现 @column / @middlewares / @use
        myFixture.configureByText(
            "ctx_schema_header.xidl",
            """
            @<caret>
            schema User {}
            """.trimIndent(),
        )
        val schemaAnnos = myFixture.complete(CompletionType.BASIC)?.map { it.lookupString }.orEmpty()
        assertTrue("Schema header should include @table: $schemaAnnos", "@table" in schemaAnnos)
        assertTrue("Schema header should include @allof: $schemaAnnos", "@allof" in schemaAnnos)
        assertFalse("Schema header should exclude @column", "@column" in schemaAnnos)
        assertFalse("Schema header should exclude @middlewares", "@middlewares" in schemaAnnos)
        assertFalse("Schema header should exclude @use", "@use" in schemaAnnos)

        // 3. endpoints 内 operation 位置：应有 @summary / @name / @middlewares / @tags，不应出现 @table / @column / @use
        myFixture.configureByText(
            "ctx_op.xidl",
            """
            endpoints {
              @<caret>
              get /u 204 ;
            }
            """.trimIndent(),
        )
        val opAnnos = myFixture.complete(CompletionType.BASIC)?.map { it.lookupString }.orEmpty()
        assertTrue("Operation context should include @summary: $opAnnos", "@summary" in opAnnos)
        assertTrue("Operation context should include @name: $opAnnos", "@name" in opAnnos)
        assertTrue("Operation context should include @middlewares: $opAnnos", "@middlewares" in opAnnos)
        assertFalse("Operation context should exclude @table", "@table" in opAnnos)
        assertFalse("Operation context should exclude @column", "@column" in opAnnos)
        assertFalse("Operation context should exclude @use", "@use" in opAnnos)

        // 4. cmd 头位置：应有 @use / @short / @long / @aliases / @parent，不应出现 @table / @middlewares
        myFixture.configureByText(
            "ctx_cmd.xidl",
            """
            @<caret>
            cmd root {}
            """.trimIndent(),
        )
        val cmdAnnos = myFixture.complete(CompletionType.BASIC)?.map { it.lookupString }.orEmpty()
        assertTrue("Cmd header should include @use: $cmdAnnos", "@use" in cmdAnnos)
        assertTrue("Cmd header should include @short: $cmdAnnos", "@short" in cmdAnnos)
        assertTrue("Cmd header should include @aliases: $cmdAnnos", "@aliases" in cmdAnnos)
        assertFalse("Cmd header should exclude @table", "@table" in cmdAnnos)
        assertFalse("Cmd header should exclude @middlewares", "@middlewares" in cmdAnnos)

        // 5. def 块内补全 max_string_length / max_array_size
        myFixture.configureByText(
            "ctx_def.xidl",
            """
            def {
              max_<caret>
            }
            """.trimIndent(),
        )
        val defKeys = myFixture.complete(CompletionType.BASIC)?.map { it.lookupString }.orEmpty()
        assertTrue("def block should suggest max_string_length: $defKeys", "max_string_length" in defKeys)
        assertTrue("def block should suggest max_array_size: $defKeys", "max_array_size" in defKeys)
    }

    fun testAnnotationValueAndHttpCompletions() {
        // 1. @format
        assertCompletionsContain(
            """schema A { @format "<caret>" s: string }""",
            "email", "url", "phone", "date-time", "binary", "datauri",
        )

        // 2. @etype & @server & @x & version
        assertCompletionsContain("""endpoints { @etype "<caret>" get /a 204 ; }""", "admin", "policy")
        assertCompletionsContain("""endpoints { @server "<caret>" get /a 204 ; }""", "public", "private")
        assertCompletionsContain("""schema A { @x { "<caret>" } id: int64 }""", "x-tags", "mix:", "ex:")
        assertCompletionsContain("""version "<caret>"""", "2.0")

        // 3. @template 3 段补全：<op> -> <schema> -> DO NOT EDIT
        assertCompletionsContain("""endpoints { @template "<caret>" get /a 204 ; }""", "get", "create", "update", "list", "delete")
        assertCompletionsContain(
            """schema User {} endpoints { @template "get;<caret>" get /a 204 ; }""",
            "User",
        )
        assertCompletionsContain(
            """schema User {} endpoints { @template "get;User;<caret>" get /a 204 ; }""",
            "DO NOT EDIT",
        )

        // 4. @column 分号多段补全（并自动过滤已填写的 PK）
        myFixture.configureByText(
            "col_complete.xidl",
            """
            schema T {
              @column "PK;<caret>"
              id: int64
            }
            """.trimIndent(),
        )
        val colLookups = myFixture.complete(CompletionType.BASIC)?.map { it.lookupString }.orEmpty()
        assertTrue("Expected AI in @column completion: $colLookups", "AI" in colLookups)
        assertTrue("Expected NOT NULL in @column completion: $colLookups", "NOT NULL" in colLookups)
        assertFalse("Already-used PK should not be duplicated: $colLookups", "PK" in colLookups)

        // 5. @table 多段补全与 INDEX (col) 当前 schema 字段补全
        assertCompletionsContain(
            """@table "t_user;<caret>" schema T { id: int64 }""",
            "ORM(TORM)", "ORM(XDB)", "EDIT",
        )
        assertCompletionsContain(
            """@table "t_user;INDEX idx_em(<caret>)" schema T { id: int64, email: string }""",
            "id", "email",
        )

        // 6. HTTP Content-Type 补全
        assertCompletionsContain(
            """endpoints { post /u . "<caret>" User 204 ; }""",
            "application/json", "text/csv", "application/octet-stream",
        )
        assertCompletionsContain(
            """endpoints { get /u 200 "<caret>" User ; }""",
            "application/json", "text/csv", "application/octet-stream",
        )

        // 7. HTTP 状态码补全
        assertCompletionsContain(
            """endpoints { get /users\n  20<caret>\n; }""".replace("\\n", "\n"),
            "200", "201", "204",
        )
    }

    fun testLiveTemplatesRegisteredAndContextMatchesXidl() {
        val xidlFile = myFixture.configureByText("tpl.xidl", "schema A {}\n")
        val txtFile = myFixture.addFileToProject("plain.txt", "hello")

        val ctxType = XidlTemplateContextType()
        assertTrue("Xidl file should match XidlTemplateContextType", ctxType.isInContext(TemplateActionContext.create(xidlFile, null, 0, 0, false)))
        assertFalse("Plain text file should NOT match XidlTemplateContextType", ctxType.isInContext(TemplateActionContext.create(txtFile, null, 0, 0, false)))

        val templates = TemplateSettings.getInstance().templates.filter { it.groupName == "Xidl" }.map { it.key }
        for (expected in listOf("xschema", "xenum", "xtable", "xget", "xpost", "xput", "xdel", "xredirect", "xendpoints", "xfunc", "xxapi", "xcmd", "xdef", "xinc")) {
            assertTrue("Expected Live Template '$expected' in group 'Xidl', got: $templates", expected in templates)
        }
    }

    private fun assertCompletionsContain(code: String, vararg expected: String) {
        myFixture.configureByText("c_${code.hashCode()}.xidl", code)
        val lookups = myFixture.complete(CompletionType.BASIC)?.map { it.lookupString }.orEmpty()
        for (item in expected) {
            assertTrue("Expected '$item' in completion for `$code`, got: $lookups", item in lookups)
        }
    }
}

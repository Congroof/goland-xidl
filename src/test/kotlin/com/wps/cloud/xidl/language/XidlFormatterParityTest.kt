package com.wps.cloud.xidl.language

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.codeStyle.CodeStyleManager
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.wps.cloud.xidl.language.formatting.XidlSourceFormatter
import java.io.File

/**
 * 与 VSCode (`vscode-xidl/stage/cmd/xidl-lsp/format_test.go`) 逐用例 100% 对齐的格式化一致性测试，
 * 同时通过 IntelliJ [CodeStyleManager.reformat] 端到端验证 [com.wps.cloud.xidl.language.formatting.XidlDocumentFormattingService]。
 */
class XidlFormatterParityTest : BasePlatformTestCase() {

    private fun assertFormatsExactly(name: String, input: String, expected: String) {
        // 1. 直接引擎校验 + 幂等性校验
        val got = XidlSourceFormatter.formatSource(input)
        assertEquals("[$name] direct format mismatch", expected, got)
        val got2 = XidlSourceFormatter.formatSource(got)
        assertEquals("[$name] formatter is not idempotent", got, got2)

        // 2. 端到端通过 IntelliJ CodeStyleManager.reformat(file) 校验
        val file = myFixture.configureByText("fmt_${name.hashCode()}.xidl", input)
        WriteCommandAction.runWriteCommandAction(project) {
            CodeStyleManager.getInstance(project).reformat(file)
        }
        assertEquals("[$name] IDE CodeStyleManager.reformat mismatch", expected, file.text)
    }

    fun testSchemaBasicAndConstraintsParity() {
        assertFormatsExactly(
            "minimal schema",
            "schema User{id:int64,name:string}",
            "schema User {\n  id: int64,\n  name: string\n}\n",
        )
        assertFormatsExactly(
            "indent normalises",
            "schema User {\n\t\tid:int64\n\t}\n",
            "schema User {\n  id: int64\n}\n",
        )
        assertFormatsExactly(
            "optional + default + constraints",
            """
            schema User {
              id:int64
              age?:int[0,150]=18
              name:string[1,64]
              avatar:*Image
              tags:[]string
              buddies:[]*User
              meta:map<string,int>
              roles:[1,10]string
            }
            """.trimIndent() + "\n",
            """
            schema User {
              id: int64
              age?: int[0, 150] = 18
              name: string[1, 64]
              avatar: *Image
              tags: []string
              buddies: []*User
              meta: map<string, int>
              roles: [1, 10]string
            }
            """.trimIndent() + "\n",
        )
    }

    fun testAnnotationsDefCmdCommentsAndBlankLinesParity() {
        assertFormatsExactly(
            "single-arg annotation on its own line",
            """schema U{@desc "primary key" id:int64}""",
            "schema U {\n  @desc \"primary key\"\n  id: int64\n}\n",
        )
        assertFormatsExactly(
            "tags block inline",
            "schema U {\n@tags {\n  \"a\",\n  \"b\"\n}\n  id:int64\n}\n",
            "schema U {\n  @tags { \"a\", \"b\" }\n  id: int64\n}\n",
        )
        assertFormatsExactly(
            "custom annotation block inline",
            "schema U {\n  @custom {\n    \"a\",\n    \"b\"\n  }\n  id:int64\n}",
            "schema U {\n  @custom { \"a\", \"b\" }\n  id: int64\n}\n",
        )
        assertFormatsExactly(
            "zero-arg annotation",
            "schema U {\n@deprecated\n   id:int64\n}\n",
            "schema U {\n  @deprecated\n  id: int64\n}\n",
        )
        assertFormatsExactly(
            "def constants",
            "def{max_string_length=100\nmax_name=\"thing\"}",
            "def {\n  max_string_length = 100\n  max_name = \"thing\"\n}\n",
        )
        assertFormatsExactly(
            "cmd tree with annotations",
            "cmd root{@pflagenv\n@desc \"log level\"\n\"log-level\"?:string=\"info\"\n@summary \"X\"\ncmd version\ncmd serve {\n  port?:int=8080\n}}",
            "cmd root {\n  @pflagenv\n  @desc \"log level\"\n  \"log-level\"?: string = \"info\"\n  @summary \"X\"\n  cmd version\n  cmd serve {\n    port?: int = 8080\n  }\n}\n",
        )
        assertFormatsExactly(
            "comments preserved",
            "schema User {\n  // leading comment\n  id:int64  // trailing comment\n  /* block\n     comment */\n  name:string\n}",
            "schema User {\n  // leading comment\n  id: int64 // trailing comment\n  /* block\n     comment */\n  name: string\n}\n",
        )
        assertFormatsExactly(
            "blank lines collapse",
            "schema A { x:int }\n\n\n\n\nschema B { y:int }",
            "schema A {\n  x: int\n}\n\nschema B {\n  y: int\n}\n",
        )
    }

    fun testHttpOperationPathParamDoubleBangAndMapiParity() {
        assertFormatsExactly(
            "operation markers indent +1 and request body dot space",
            """
            endpoints ep {
              get /users/{id}
              ? {
                limit?:int=10
                offset?:int=0
              }
              ! {
                x_auth:string
              }
              . body
              200 User
              ;
            }
            """.trimIndent(),
            """
            endpoints ep {
              get /users/{id}
                ? {
                  limit?: int = 10
                  offset?: int = 0
                }
                ! {
                  x_auth: string
                }
                . body
                200 User
              ;
            }
            """.trimIndent() + "\n",
        )
        assertFormatsExactly(
            "request body with content-type and inline block keeps space after dot",
            """
            endpoints {
              post /a
                ."application/json"{
                  id:int64
                }
                200 {
                  ok:bool
                }
              ;
            }
            """.trimIndent(),
            """
            endpoints {
              post /a
                . "application/json" {
                  id: int64
                }
                200 {
                  ok: bool
                }
              ;
            }
            """.trimIndent() + "\n",
        )
        assertFormatsExactly(
            "path param with @noescape",
            "get /users/{@noescape name: string[,100]}\n  200 User\n;",
            "get /users/{@noescape name: string[, 100]}\n  200 User\n;\n",
        )
        assertFormatsExactly(
            "path param with @xtype",
            "get /org/dev/v1/companies/{@xtype \"int64\" company_id:string}\n  200 Company\n;",
            "get /org/dev/v1/companies/{@xtype \"int64\" company_id: string}\n  200 Company\n;\n",
        )
        assertFormatsExactly(
            "multiline path param collapses cleanly",
            "get /users/{\n  @noescape\n  name: string[,100]\n}\n  200 User\n;",
            "get /users/{@noescape name: string[, 100]}\n  200 User\n;\n",
        )
        assertFormatsExactly(
            "response headers double bang",
            "get /redirect\n  !! {\n    \"location\":string\n    \"set-cookie\"?:string = \"a\"\n  }\n  302\n;",
            "get /redirect\n  !! {\n    \"location\": string\n    \"set-cookie\"?: string = \"a\"\n  }\n  302\n;\n",
        )
        assertFormatsExactly(
            "nested arrays, map pointer value, directional chan",
            "schema S {\n  matrix:[][]string\n  bounded:[1,10][]int64\n  m:map<string,*User>\n  rx:<- chan string\n  tx:-> chan []int64\n  ch:chan []string\n}",
            "schema S {\n  matrix: [][]string\n  bounded: [1, 10][]int64\n  m: map<string, *User>\n  rx: <- chan string\n  tx: -> chan []int64\n  ch: chan []string\n}\n",
        )
        assertFormatsExactly(
            "mapi funcs",
            "func TranslateMultiLangV2 (resource resource_type,resourceId int64,key,source string)(string)\n",
            "func TranslateMultiLangV2(resource resource_type, resourceId int64, key, source string) (string)\n",
        )
        assertFormatsExactly(
            "func with bounded array param and pointer return tuple",
            "func Save(ids [1,10]int64, name string[1,64]) (*User,*Error)",
            "func Save(ids [1, 10]int64, name string[1, 64]) (*User, *Error)\n",
        )
        assertFormatsExactly(
            "mbasepath and top-level breaks",
            """mbasepath "docmini/appfile/mapis" @allof {"Base"} schema Child schema Sibling { x: int }""",
            "mbasepath \"docmini/appfile/mapis\"\n@allof { \"Base\" }\nschema Child\nschema Sibling {\n  x: int\n}\n",
        )
    }

    fun testEmptyWhitespaceAndLexErrorPreserveInput() {
        assertEquals("", XidlSourceFormatter.formatSource(""))
        assertEquals("", XidlSourceFormatter.formatSource("   \n\n\t\n"))
        val broken = "schema U {\n  @desc \"unterminated\n  id:int64\n}\n"
        assertEquals(broken, XidlSourceFormatter.formatSource(broken))
    }

    fun testRealSamplesIdempotency() {
        val sampleDirs = listOf(
            File("/Users/leibuyun/Documents/github.com/vscode-xidl/stage/sample"),
            File("/Users/leibuyun/Documents/github.com/vscode-xidl/stage/spec"),
            File("/Users/leibuyun/Documents/github.com/vscode-xidl/stage/test"),
            File("/Users/leibuyun/Documents/github.com/vscode-xidl/samples"),
        )
        val xidlFiles = sampleDirs
            .filter { it.isDirectory }
            .flatMap { it.listFiles { f -> f.isFile && f.extension == "xidl" }?.toList().orEmpty() }

        if (xidlFiles.isEmpty()) return // 在无本地参考目录的 CI 环境下静默跳过

        for (file in xidlFiles) {
            val raw = file.readText().replace("\r\n", "\n")
            val first = XidlSourceFormatter.formatSource(raw)
            val second = XidlSourceFormatter.formatSource(first)
            assertEquals("Formatter is not idempotent on ${file.name}", first, second)
        }
    }
}

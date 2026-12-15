package com.wps.cloud.xidl.language

import com.intellij.psi.PsiErrorElement
import com.intellij.psi.TokenType
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.wps.cloud.xidl.language.lexer.XidlLexerAdapter
import com.wps.cloud.xidl.language.psi.XidlBlockMeta
import com.wps.cloud.xidl.language.psi.XidlSchemaObject
import com.wps.cloud.xidl.language.psi.XidlTypes
import java.io.File

class XidlLexerAndParserTest : BasePlatformTestCase() {

    private fun tokenize(text: String): List<Pair<com.intellij.psi.tree.IElementType, String>> {
        val lexer = XidlLexerAdapter()
        lexer.start(text)
        val tokens = mutableListOf<Pair<com.intellij.psi.tree.IElementType, String>>()
        while (lexer.tokenType != null) {
            tokens.add(lexer.tokenType!! to text.substring(lexer.tokenStart, lexer.tokenEnd))
            lexer.advance()
        }
        return tokens
    }

    private fun assertParsesCleanly(name: String, code: String) {
        val file = myFixture.configureByText(name, code)
        val errors = PsiTreeUtil.findChildrenOfType(file, PsiErrorElement::class.java)
        assertTrue(
            "Expected no parse errors in $name, but found: ${errors.map { "${it.errorDescription} at '${it.text}'" }}",
            errors.isEmpty(),
        )
        val badChars = tokenize(code).filter { it.first == TokenType.BAD_CHARACTER }
        assertTrue(
            "Expected no BAD_CHARACTER tokens in $name, but found: $badChars",
            badChars.isEmpty(),
        )
    }

    fun testExclamationTildeChanAndMbasepathTokens() {
        val tokens = tokenize("! ~ <- -> mbasepath @prefix @prefix_server")
            .filter { it.first != TokenType.WHITE_SPACE }
        assertEquals(
            listOf(
                XidlTypes.EXCLAMATION to "!",
                XidlTypes.TILDE to "~",
                XidlTypes.CHAN_RECV to "<-",
                XidlTypes.CHAN_SEND to "->",
                XidlTypes.KEYWORD to "mbasepath",
                XidlTypes.CUSTOM_ANNOTATION to "@prefix",
                XidlTypes.MULTI_PARAM_ANNOTATION to "@prefix_server",
            ),
            tokens,
        )
    }

    fun testBlockCommentNonGreedyAndCrlf() {
        val code = "/* first */\r\nschema A {\r\n  id: int64\r\n}\r\n/* second\r\n * line 2 */"
        val tokens = tokenize(code).filter { it.first != TokenType.WHITE_SPACE }
        val blockComments = tokens.filter { it.first == XidlTypes.BLOCK_COMMENT }
        assertEquals("Should produce two distinct block comments without swallowing schema A", 2, blockComments.size)
        assertEquals("/* first */", blockComments[0].second)
        assertTrue(tokens.any { it.first == XidlTypes.KEYWORD && it.second == "schema" })
        assertParsesCleanly("block_comment.xidl", code)
    }

    fun testEscapedDoubleQuotedAndRawStrings() {
        val code = """
            @desc "say \"hello\" \\ world"
            @title `multi
            line "raw" string`
            schema Msg {
              text: string
            }
        """.trimIndent()
        assertParsesCleanly("strings.xidl", code)
    }

    fun testHttpHeadersCookiesResponseHeadersAndContentTypes() {
        val code = """
            version "2.0"

            schema Req {
              name: string
            }

            schema Resp {
              ok: bool
            }

            @name "full_http"
            post /api/v1/items/{id: string}
              ? {
                page?: int64 = 1
              }
              ! {
                trace_id: string
              }
              ~ {
                "wps_sid": string[1, 127]
              }
              . "application/x-www-form-urlencoded" Req
              200 "text/csv" Resp
            ;

            @name "redirect_ep"
            get /redirect
              !! {
                "location": string
                "set-cookie": string
              }
              302
            ;

            @name "resp_header_after_status"
            get /with_header
              200 Resp
              !! {
                "X-Custom": string
              }
            ;

            @name "resp_header_only"
            get /header_only
              !! {
                "X-Only": string
              }
            ;
        """.trimIndent()
        assertParsesCleanly("http_all.xidl", code)
    }

    fun testAllCompositeDataTypesAndQuotedSchemaRefs() {
        val code = """
            version "2.0"
            mbasepath "docmini/appfile/mapis"

            interceptors {
              "dc/drive:CreateFile"
            }

            def {}
            schema Empty {}
            endpoints {}

            schema "server" {
              host: string
            }

            schema Complex {
              score?: float64[1.0, 5.5]
              ratio?: float32[0.5,]
              limit?: float64[,9.9]
              ptr_map: *map<string, *int64>
              bare_map: map
              arr_map: []map<string, int>
              matrix: [][]string[,100]
              bounded_matrix: [1,10][,5]int64[0,100]
              "server"?: []"server"
              raw_map: "map"
              recv_ch: <- chan int
              send_ch: -> chan *Complex
              ptr_ch: *chan string
              arr_ch: []chan int
            }

            func "GetItem"(a, "type" string, b *map<string, int>) (*"server", []string)
            xapi ExportItem(id int64) (Complex)

            @name "quoted_body"
            post /quoted
              . "map"
              200 "map"
            ;
        """.trimIndent()
        assertParsesCleanly("complex_types.xidl", code)
    }

    fun testPartialEditInsideSchemaPreservesSchemaAndBlockMeta() {
        val code = """
            schema User {
              id: int64
              name:
            }

            schema NextSchema {
              ok: bool
            }
        """.trimIndent()
        val file = myFixture.configureByText("partial.xidl", code)
        val schemas = PsiTreeUtil.findChildrenOfType(file, XidlSchemaObject::class.java).toList()
        assertEquals(2, schemas.size)
        assertEquals("User", schemas[0].schemaName?.name)
        assertNotNull("Incomplete schema should still retain its BLOCK_META", PsiTreeUtil.findChildOfType(schemas[0], XidlBlockMeta::class.java))
        assertEquals("NextSchema", schemas[1].schemaName?.name)
    }

    fun testStageSamplesAndPluginDemoParseCleanly() {
        // 1. 始终校验本仓库 samples/demo.xidl
        val demoFile = File("samples/demo.xidl")
        if (demoFile.exists()) {
            assertParsesCleanly(demoFile.name, demoFile.readText())
        }

        // 2. 本地存在 stage 源码仓时，全量回归检验所有官方 sample / spec / test xidl 文件
        val stageRoot = File("/Users/leibuyun/Documents/ksogit/docmini/fx/stage")
        if (!stageRoot.isDirectory) return

        val xidlFiles = buildList {
            File(stageRoot, "sample").listFiles { f -> f.extension == "xidl" }?.let { addAll(it) }
            File(stageRoot, "spec/stage.xidl").takeIf { it.exists() }?.let { add(it) }
            File(stageRoot, "test/test.xidl").takeIf { it.exists() }?.let { add(it) }
        }.sortedBy { it.path }

        assertTrue("Expected stage xidl files to be found", xidlFiles.isNotEmpty())
        for (xidlFile in xidlFiles) {
            assertParsesCleanly("stage_${xidlFile.name}", xidlFile.readText())
        }
    }
}

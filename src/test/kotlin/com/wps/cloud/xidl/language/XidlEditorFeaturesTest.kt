package com.wps.cloud.xidl.language

import com.intellij.codeInsight.completion.CompletionType
import com.intellij.lang.documentation.DocumentationProvider
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.codeStyle.CodeStyleManager
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.wps.cloud.xidl.language.brace.XidlBraceMatcher
import com.wps.cloud.xidl.language.breadcrumbs.XidlBreadcrumbsProvider
import com.wps.cloud.xidl.language.documentation.XidlDocumentationProvider
import com.wps.cloud.xidl.language.folding.XidlFoldingBuilder
import com.wps.cloud.xidl.language.formatting.XidlLanguageCodeStyleSettingsProvider
import com.wps.cloud.xidl.language.highlighting.XidlSyntaxHighlighter
import com.wps.cloud.xidl.language.psi.XidlBlockMeta
import com.wps.cloud.xidl.language.psi.XidlEndpointsObject
import com.wps.cloud.xidl.language.psi.XidlOperation
import com.wps.cloud.xidl.language.psi.XidlSchemaName
import com.wps.cloud.xidl.language.psi.XidlSchemaObject
import com.wps.cloud.xidl.language.psi.XidlTypes
import com.wps.cloud.xidl.language.structure.XidlStructureViewElement
import com.intellij.psi.TokenType

class XidlEditorFeaturesTest : BasePlatformTestCase() {

    fun testAnnotationCompletionPrefixAndCaretPosition() {
        // 1. 输入 `@de` 能正确补全 `@desc` 和 `@deprecated`，且不重复 `@@`
        myFixture.configureByText(
            "anno1.xidl",
            """
            @de<caret>
            schema Foo {}
            """.trimIndent(),
        )
        val lookups = myFixture.complete(CompletionType.BASIC)?.map { it.lookupString }.orEmpty()
        assertTrue("Expected @desc in $lookups", "@desc" in lookups)
        assertTrue("Expected @deprecated in $lookups", "@deprecated" in lookups)
        assertFalse("@prefix should not be suggested", "@prefix" in lookups)

        // 2. 长注解 `@approval_su` (> 10 chars) 也能正常补全
        myFixture.configureByText(
            "anno_long.xidl",
            """
            @approval_su<caret>
            get /a 200 ;
            """.trimIndent(),
        )
        myFixture.complete(CompletionType.BASIC)
        myFixture.checkResult(
            """
            @approval_supported<caret>
            get /a 200 ;
            """.trimIndent(),
        )

        // 3. 多参数注解 `@tags` 选中插入后光标落在 `{"|"}` 中间而非 `{` 之前（无 `@@` 重复）
        myFixture.configureByText(
            "anno_multi.xidl",
            """
            @tag<caret>
            get /a 200 ;
            """.trimIndent(),
        )
        val tagLookups = myFixture.complete(CompletionType.BASIC)!!
        val tagsElement = tagLookups.first { it.lookupString == "@tags" }
        myFixture.lookup.currentItem = tagsElement
        myFixture.finishLookup(com.intellij.codeInsight.lookup.Lookup.NORMAL_SELECT_CHAR)
        myFixture.checkResult(
            """
            @tags {"<caret>"}
            get /a 200 ;
            """.trimIndent(),
        )

        // 4. 单参数注解 `@desc` 选中插入后光标落在 `"|"` 中间（无 `@@` 重复）
        myFixture.configureByText(
            "anno_single.xidl",
            """
            @des<caret>
            schema Foo {}
            """.trimIndent(),
        )
        myFixture.complete(CompletionType.BASIC)
        myFixture.checkResult(
            """
            @desc "<caret>"
            schema Foo {}
            """.trimIndent(),
        )
    }

    fun testNoAnnotationCompletionInsideCommentOrString() {
        myFixture.configureByText("comment.xidl", "// @de<caret>\nschema A {}\n")
        val commentLookups = myFixture.complete(CompletionType.BASIC)?.map { it.lookupString }.orEmpty()
        assertFalse("Should not suggest @desc inside comment", "@desc" in commentLookups)

        myFixture.configureByText("str.xidl", "@desc \"@de<caret>\"\nschema A {}\n")
        val strLookups = myFixture.complete(CompletionType.BASIC)?.map { it.lookupString }.orEmpty()
        assertFalse("Should not suggest @desc inside string", "@desc" in strLookups)
    }

    fun testTypeAndAllofCompletionInAllTypePositions() {
        val base = "schema MyUser { id: int64 }\n"

        val cases = listOf(
            "schema A { u: <caret> }",
            "schema A { u: *<caret> }",
            "schema A { u: []<caret> }",
            "schema A { u: map<string, <caret>> }",
            "schema A { u: chan <caret> }",
            "post /u\n  . <caret>\n  200\n;",
            "get /u\n  200 <caret>\n;",
            "func Get(a <caret>) ()",
            "@allof { \"<caret>\" }\nschema B {}",
        )
        for ((idx, snippet) in cases.withIndex()) {
            myFixture.configureByText("type_pos_$idx.xidl", base + snippet)
            val lookups = myFixture.complete(CompletionType.BASIC)?.map { it.lookupString }.orEmpty()
            assertTrue("Expected MyUser in completion for case #$idx ($snippet), got: $lookups", "MyUser" in lookups)
        }
    }

    fun testFormatterMatchesVscodeOnOperationHeadersAndEmptyBlock() {
        val input = """
            schema Empty{}
            func Foo(a int)(string)
            endpoints{
            @tags{
            "a",
            "b"
            }
            post /users/{id:string}
            !{trace:string}
            ~{sid:string}
            . ReqBody
            !!{"location":string}
            200 RespBody;
            }
        """.trimIndent()
        val file = myFixture.configureByText("fmt.xidl", input)
        WriteCommandAction.runWriteCommandAction(project) {
            CodeStyleManager.getInstance(project).reformat(file)
        }
        val formatted = file.text
        assertTrue("Empty block follows VSCode format.go: $formatted", formatted.contains("schema Empty {\n}"))
        assertTrue("func return parens should have 1 space: $formatted", formatted.contains("func Foo(a int) (string)"))
        assertTrue("Request body dot keeps 1 space '. ReqBody': $formatted", formatted.contains(". ReqBody"))
        assertFalse("Request body dot must not collapse to '.ReqBody': $formatted", formatted.contains(".ReqBody"))
        assertTrue("Inline path param stays single line: $formatted", formatted.contains("post /users/{id: string}"))
        assertTrue("Header should have space after '!': $formatted", formatted.contains("! {"))
        assertTrue("Cookie should have space after '~': $formatted", formatted.contains("~ {"))
        assertTrue("Response header should keep '!!' tight: $formatted", formatted.contains("!! {"))
        assertTrue("Multi-line @tags collapses to inline: $formatted", formatted.contains("@tags { \"a\", \"b\" }"))
        assertTrue("Code style settings sample must not be empty", XidlLanguageCodeStyleSettingsProvider().getCodeSample(
            com.intellij.psi.codeStyle.LanguageCodeStyleSettingsProvider.SettingsType.INDENT_SETTINGS
        ).isNotBlank())
    }

    fun testDocumentationDoesNotSwallowPrecedingDefBlock() {
        val file = myFixture.configureByText(
            "doc.xidl",
            """
            def {
              max_string_length = 100
            }

            // User doc comment
            @desc "User description"
            schema User {
              id: int64
            }
            """.trimIndent(),
        )
        val provider: DocumentationProvider = XidlDocumentationProvider()
        val schemaName = PsiTreeUtil.findChildOfType(file, XidlSchemaName::class.java)!!
        val html = provider.generateDoc(schemaName, schemaName)!!

        assertFalse("Doc must NOT contain preceding def block: $html", html.contains("max_string_length"))
        assertTrue("Doc should contain leading comment: $html", html.contains("User doc comment"))
        assertTrue("Doc should contain schema @desc: $html", html.contains("@desc &quot;User description&quot;"))

        // 悬浮在 schema 内部基础类型 int64 上不应弹出外层 schema 文档
        val intLeaf = file.findElementAt(file.text.indexOf("int64"))!!
        assertNull("Hovering on primitive type inside schema should not show enclosing schema doc", provider.generateDoc(intLeaf, intLeaf))
    }

    fun testFoldingSupportsRegionEndAndSkipsSingleLineAndRawString() {
        val file = myFixture.configureByText(
            "fold.xidl",
            """
            // region 区域一
            @tags { "a", "b" }
            schema Multi {
              @desc `
              // region fake inside raw string
              // endregion
              `
              id: int64
            }
            // regionend

            // region 区域二
            schema Second {
              name: string
            }
            // endregion 区域二结束
            """.trimIndent(),
        )
        val builder = XidlFoldingBuilder()
        val regions = builder.buildFoldRegions(file, myFixture.editor.document, false)
        val placeholders = regions.mapNotNull { it.placeholderText }

        assertTrue("Should fold '// region 区域一 ... // regionend', got: $placeholders", "// region 区域一..." in placeholders)
        assertTrue("Should fold '// region 区域二 ... // endregion 区域二结束', got: $placeholders", "// region 区域二..." in placeholders)
        assertFalse("Must not match fake region inside raw string", placeholders.any { it.contains("fake") })
        // 只有 Multi 和 Second 两个多行 BLOCK_META 折叠，单行 @tags { "a", "b" } 不应折叠
        assertEquals("Only 2 multi-line BLOCK_META should be foldable", 2, placeholders.count { it == "{...}" })
    }

    fun testBreadcrumbsAndStructureView() {
        val file = myFixture.configureByText(
            "ui.xidl",
            """
            schema "endpoints" {
              id: int64
            }

            func GetUser(id int64) (string)
            xapi ExportUser(id int64) (string)

            endpoints {
              @summary "Read profile"
              @name "v1_read_profile"
              get /users/{
                @desc "user id"
                user_id: string
              }/profile
                200 "endpoints"
              ;
            }
            """.trimIndent(),
        )

        val breadcrumbs = XidlBreadcrumbsProvider()
        val schemaObj = PsiTreeUtil.findChildOfType(file, XidlSchemaObject::class.java)!!
        val schemaBlock = PsiTreeUtil.findChildOfType(schemaObj, XidlBlockMeta::class.java)!!
        assertFalse("BLOCK_META of `schema \"endpoints\"` must NOT be accepted as endpoints breadcrumb", breadcrumbs.acceptElement(schemaBlock))

        val op = PsiTreeUtil.findChildOfType(file, XidlOperation::class.java)!!
        val endpointsObj = PsiTreeUtil.getParentOfType(op, XidlEndpointsObject::class.java)!!
        assertTrue("Real `endpoints { ... }` should be accepted as endpoints breadcrumb", breadcrumbs.acceptElement(endpointsObj))
        assertEquals("endpoints", breadcrumbs.getElementInfo(endpointsObj))
        val opLabel = breadcrumbs.getElementInfo(op)
        assertEquals("GET /users/{user_id}/profile", opLabel)
        assertFalse("Breadcrumb label must not contain newlines", opLabel.contains('\n'))

        val root = XidlStructureViewElement(file)
        val childTexts = root.children.map { it.presentation.presentableText }
        assertTrue("Structure should distinguish func: $childTexts", "func GetUser" in childTexts)
        assertTrue("Structure should distinguish xapi: $childTexts", "xapi ExportUser" in childTexts)
        val opNode = root.children.first { it.presentation.presentableText?.startsWith("GET") == true }
        assertEquals("/users/{user_id}/profile", opNode.presentation.locationString)
    }

    fun testBacktickQuoteBraceMatcherAndHighlighter() {
        myFixture.configureByText("bt.xidl", "@desc <caret>\nschema A {}\n")
        myFixture.type('`')
        myFixture.checkResult("@desc `<caret>`\nschema A {}\n")
        myFixture.type('`')
        myFixture.checkResult("@desc ``<caret>\nschema A {}\n")

        val pairs = XidlBraceMatcher().pairs
        assertTrue(pairs.any { it.leftBraceType == XidlTypes.LANGLE && it.rightBraceType == XidlTypes.RANGLE })

        val highlighter = XidlSyntaxHighlighter()
        assertTrue(highlighter.getTokenHighlights(XidlTypes.EXCLAMATION).isNotEmpty())
        assertTrue(highlighter.getTokenHighlights(XidlTypes.TILDE).isNotEmpty())
        assertTrue(highlighter.getTokenHighlights(XidlTypes.CHAN_RECV).isNotEmpty())
        assertTrue(highlighter.getTokenHighlights(XidlTypes.CHAN_SEND).isNotEmpty())
        assertTrue(highlighter.getTokenHighlights(TokenType.BAD_CHARACTER).isNotEmpty())

        // 验证与 VSCode 一致的 Light/Dark 16x16 SVG 文件图标加载正常
        val fileIcon = XidlFileType.INSTANCE.icon
        assertEquals(16, fileIcon.iconWidth)
        assertEquals(16, fileIcon.iconHeight)
        assertNotNull(XidlFileType::class.java.getResource("/icons/xidlFile.svg"))
        assertNotNull(XidlFileType::class.java.getResource("/icons/xidlFile_dark.svg"))
    }
}

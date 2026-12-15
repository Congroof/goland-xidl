package com.wps.cloud.xidl.language

import com.intellij.codeInsight.daemon.impl.DaemonCodeAnalyzerImpl
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiPolyVariantReference
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.wps.cloud.xidl.language.psi.XidlAnnoString
import com.wps.cloud.xidl.language.psi.XidlSchemaName
import com.wps.cloud.xidl.language.psi.XidlTypeReference
import com.wps.cloud.xidl.language.reference.XidlUtil

class XidlReferenceAnnotatorRenameTest : BasePlatformTestCase() {

    fun testDuplicateSchemaDoesNotCauseFalseUnresolvedWarningOnUsage() {
        myFixture.configureByText(
            "dup.xidl",
            """
            schema Dup {
              id: int64
            }

            schema Dup {
              name: string
            }

            schema Consumer {
              d: Dup
            }
            """.trimIndent(),
        )

        val highlights = myFixture.doHighlighting()
        val dupErrors = highlights.filter {
            it.severity == HighlightSeverity.ERROR && it.description?.contains("重复的 schema 名") == true
        }
        assertEquals("Both duplicate declarations should be flagged", 2, dupErrors.size)

        val unresolvedWarnings = highlights.filter {
            it.severity == HighlightSeverity.WARNING && it.description?.contains("无法解析类型引用") == true
        }
        assertTrue(
            "Usage of a duplicated schema must not be falsely flagged as unresolved: $unresolvedWarnings",
            unresolvedWarnings.isEmpty(),
        )
    }

    fun testErrorAndErrorCodeDuplicatesAreExempted() {
        myFixture.configureByText(
            "errors.xidl",
            """
            schema error {
              code: int
            }
            schema error {
              code: int
              msg: string
            }
            schema error_code {
              OK = 0
            }
            schema error_code {
              OK = 0
              FAIL = 1
            }
            schema Quoted {
              m: "map"
            }
            """.trimIndent(),
        )
        val highlights = myFixture.doHighlighting()
        val relevant = highlights.filter {
            it.severity == HighlightSeverity.ERROR || it.severity == HighlightSeverity.WARNING
        }
        assertTrue("Expected no errors/warnings for error/error_code/\"map\", got: $relevant", relevant.isEmpty())
    }

    fun testAnnotatorValidatesAllofPrefixServerAndOperations() {
        myFixture.configureByText(
            "checks.xidl",
            """
            @allof { "MissingSchema" }
            schema Sub {}

            @prefix_server { "bad_format", "api#svc:8080", "svc:9090" }
            endpoints {
              get /invalid_body
                ? { a: int }
                ? { b: int }
                . Sub
                200
              ;
            }
            """.trimIndent(),
        )
        val highlights = myFixture.doHighlighting()
        assertTrue(highlights.any { it.description?.contains("无法解析 schema 引用: MissingSchema") == true })
        assertTrue(highlights.any { it.description?.contains("无效的 @prefix_server 格式") == true })
        assertTrue(highlights.any { it.description?.contains("重复的请求 query 定义") == true })
        assertTrue(highlights.any { it.description?.contains("get 请求不允许携带请求体") == true })
        // 合法的两个 prefix_server 不应报错
        assertEquals(1, highlights.count { it.description?.contains("无效的 @prefix_server 格式") == true })
    }

    fun testRenameUpdatesBothTypeRefAndAllofAnnoString() {
        myFixture.configureByText(
            "rename.xidl",
            """
            schema <caret>BaseModel {
              id: int64
            }

            @allof { "BaseModel" }
            schema Child {
              ref: BaseModel
            }
            """.trimIndent(),
        )
        myFixture.renameElementAtCaret("RenamedModel")
        myFixture.checkResult(
            """
            schema RenamedModel {
              id: int64
            }

            @allof { "RenamedModel" }
            schema Child {
              ref: RenamedModel
            }
            """.trimIndent(),
        )
    }

    fun testRenameToReservedWordAutoQuotesSchemaAndReference() {
        myFixture.configureByText(
            "rename_reserved.xidl",
            """
            schema <caret>MyCfg {
              host: string
            }

            schema App {
              cfg: MyCfg
            }
            """.trimIndent(),
        )
        myFixture.renameElementAtCaret("server")
        myFixture.checkResult(
            """
            schema "server" {
              host: string
            }

            schema App {
              cfg: "server"
            }
            """.trimIndent(),
        )
    }

    fun testQuotedSchemaMatchesAllofAndQuotedTypeReference() {
        val file = myFixture.configureByText(
            "quoted.xidl",
            """
            schema "<caret>server" {
              host: string
            }

            @allof { "server" }
            schema Wrapper {
              s: "server"
            }
            """.trimIndent(),
        )
        val schemaName = PsiTreeUtil.findChildrenOfType(file, XidlSchemaName::class.java).first { it.name == "server" }
        val typeRef = PsiTreeUtil.findChildOfType(file, XidlTypeReference::class.java)!!
        assertEquals(schemaName, typeRef.reference?.resolve())

        val annoStr = PsiTreeUtil.findChildOfType(file, XidlAnnoString::class.java)!!
        assertEquals(schemaName, annoStr.reference?.resolve())

        val usages = myFixture.findUsages(schemaName)
        assertEquals("Find Usages should locate both @allof and quoted type reference", 2, usages.size)
    }

    fun testProjectRootGoModFallbackAndScopeIsolation() {
        // 模拟 SDK 仓库：有 go.mod + spec/，但无 .stage
        myFixture.addFileToProject("sdkproj/go.mod", "module example.com/sdkproj\n")
        myFixture.addFileToProject("sdkproj/spec/common.xidl", "schema Shared { id: int64 }\n")
        val sdkMain = myFixture.addFileToProject(
            "sdkproj/spec/sub/api.xidl",
            "schema Use { s: Shared }\n",
        )

        // 模拟无 .stage 也无 spec/ 的两个无关同级目录，确保不会通过 fallback 爬到根目录互相串扰
        myFixture.addFileToProject("dirA/a.xidl", "schema OnlyInA { id: int }\n")
        val dirBFile = myFixture.addFileToProject("dirB/b.xidl", "schema UseB { a: OnlyInA }\n")

        val sdkRoot = XidlUtil.findXidlProjectRoot(sdkMain.virtualFile.parent)
        assertNotNull("Should detect go.mod + spec/ as Xidl project root", sdkRoot)
        assertEquals("sdkproj", sdkRoot!!.name)

        val sdkTypeRef = PsiTreeUtil.findChildOfType(sdkMain, XidlTypeReference::class.java)!!
        assertNotNull("Should resolve Shared across sdkproj/spec", sdkTypeRef.reference?.resolve())

        val dirBRef = PsiTreeUtil.findChildOfType(dirBFile, XidlTypeReference::class.java)!!
        val dirBResults = (dirBRef.reference as PsiPolyVariantReference).multiResolve(false)
        assertTrue("dirB must not resolve schema from unrelated sibling dirA", dirBResults.isEmpty())
    }

    fun testModuleImplReferenceSupportsGenModuleGenSnakeCaseAndIsolation() {
        // 项目 A: stage genmodule + goodCaseType (snake_case)
        myFixture.addFileToProject("modA/.stage", "{}")
        val goImplA = myFixture.addFileToProject("modA/modules/impl/http/get_user_info.go", "package http\n")
        val xidlA = myFixture.addFileToProject(
            "modA/spec/a.xidl",
            """
            @name "GetUserInfo"
            get /user 200 ;

            @name "OnlyInModB"
            get /missing 200 ;

            @name "GetUserInfo"
            schema NotAnOperation {}
            """.trimIndent(),
        )

        // 项目 B: stage gen (services/<name>.go)
        myFixture.addFileToProject("modB/.stage", "{}")
        val goServiceB = myFixture.addFileToProject("modB/services/only_in_mod_b.go", "package srv\n")
        val xidlB = myFixture.addFileToProject(
            "modB/spec/b.xidl",
            """
            @name "OnlyInModB"
            get /b 200 ;
            """.trimIndent(),
        )

        val annoStringsA = PsiTreeUtil.findChildrenOfType(xidlA, XidlAnnoString::class.java).toList()
        // 1. GetUserInfo -> modA/modules/impl/http/get_user_info.go (snake_case 匹配)
        assertEquals(goImplA, annoStringsA[0].reference?.resolve())
        // 2. OnlyInModB 在 modA 不存在，严禁跨项目误跳到 modB
        assertNull("Must not leak across project roots into modB", annoStringsA[1].reference?.resolve())
        // 3. schema 上的 @name 不应挂 Go 文件引用
        assertNull("@name on schema should not resolve as Go impl", annoStringsA[2].reference)

        // 4. stage gen 模式跳转到 services/only_in_mod_b.go
        val annoStringsB = PsiTreeUtil.findChildrenOfType(xidlB, XidlAnnoString::class.java).toList()
        assertEquals(goServiceB, annoStringsB[0].reference?.resolve())

        // 5. LineMarker 正常生成且 tooltip 显示相对路径
        myFixture.openFileInEditor(xidlA.virtualFile)
        myFixture.doHighlighting()
        val markers = DaemonCodeAnalyzerImpl.getLineMarkers(myFixture.editor.document, project)
        assertEquals("Should produce exactly 1 line marker for resolved @name", 1, markers.size)
        val tooltip = markers[0].lineMarkerTooltip ?: ""
        assertTrue("Tooltip should show relative path, got: $tooltip", tooltip.contains("modA/modules/impl/http/get_user_info.go"))
    }
}

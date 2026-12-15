package com.wps.cloud.xidl.language

import com.intellij.codeInsight.completion.CompletionType
import com.intellij.navigation.NavigationItem
import com.intellij.psi.PsiElement
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.indexing.FindSymbolParameters
import com.wps.cloud.xidl.language.marker.XidlGoReverseLineMarkerProvider
import com.wps.cloud.xidl.language.marker.XidlLineMarkerProvider
import com.wps.cloud.xidl.language.navigation.XidlChooseByNameContributor
import com.wps.cloud.xidl.language.navigation.XidlGoCodeNavigator
import com.wps.cloud.xidl.language.psi.XidlCmdObject
import com.wps.cloud.xidl.language.psi.XidlInterceptorItem
import com.wps.cloud.xidl.language.psi.XidlMiddlewareName
import com.wps.cloud.xidl.language.psi.XidlOperation
import com.wps.cloud.xidl.language.psi.XidlSchemaName
import com.wps.cloud.xidl.language.psi.XidlTagName

/**
 * 支柱 2 全面测试：
 * - @middlewares / @middleware_replace_map / @tags / tag_ref / @template / interceptors 的引用、补全与 Rename
 * - XIDL -> Go 多目标导航与 Gutter LineMarker（@name / func / xapi / schema / middleware / cmd / interceptors）
 * - Go -> XIDL 反向导航（含 // @x-hookable -> js_extension_4_<snake>_autogen.go）
 * - Cmd+Opt+O 全局符号搜索 (XidlChooseByNameContributor)
 */
class XidlNavigationAndGotoSymbolTest : BasePlatformTestCase() {

    fun testMiddlewareTagAndTemplateReferencesCompletionAndRename() {
        val file = myFixture.addFileToProject(
            "spec/svc.xidl",
            """
            middleware "auth"
            middleware "jwt"

            tag "user"
            tag "group" {
              "user"
            }

            schema UserModel {
              id: int64
            }

            endpoints {
              @tags { "user" }
              @middlewares { "auth" }
              @middleware_replace_map { "auth:jwt" }
              @template "create;UserModel"
              post /v1/users
                200 UserModel
              ;
            }
            """.trimIndent(),
        )
        myFixture.configureFromExistingVirtualFile(file.virtualFile)

        // 1. 验证 @middlewares 中的 "auth" 解析到 XidlMiddlewareName
        val mwRefOffset = myFixture.file.text.indexOf("@middlewares { \"auth\"") + "@middlewares { \"au".length
        val mwRef = myFixture.file.findReferenceAt(mwRefOffset)
        assertNotNull("Expected middleware reference", mwRef)
        val mwTarget = mwRef!!.resolve() as? XidlMiddlewareName
        assertEquals("auth", mwTarget?.name)

        // 2. 验证 @middleware_replace_map 两端分别解析到 auth 与 jwt
        val repIdx = myFixture.file.text.indexOf("\"auth:jwt\"")
        val srcTarget = myFixture.file.findReferenceAt(repIdx + 2)?.resolve() as? XidlMiddlewareName
        val dstTarget = myFixture.file.findReferenceAt(repIdx + 7)?.resolve() as? XidlMiddlewareName
        assertEquals("auth", srcTarget?.name)
        assertEquals("jwt", dstTarget?.name)

        // 3. Rename middleware "auth" -> "session_auth"，同步更新声明、@middlewares、@middleware_replace_map
        myFixture.editor.caretModel.moveToOffset(mwRefOffset)
        myFixture.renameElementAtCaret("session_auth")
        val afterMwRename = myFixture.file.text
        assertTrue("Expected middleware \"session_auth\":\n$afterMwRename", afterMwRename.contains("middleware \"session_auth\""))
        assertTrue("Expected @middlewares { \"session_auth\" }:\n$afterMwRename", afterMwRename.contains("@middlewares { \"session_auth\" }"))
        assertTrue("Expected \"session_auth:jwt\":\n$afterMwRename", afterMwRename.contains("\"session_auth:jwt\""))

        // 4. Rename tag "user" -> "account"，同步更新声明、tag_ref、@tags
        val tagRefOffset = myFixture.file.text.indexOf("@tags { \"user\"") + "@tags { \"us".length
        val tagTarget = myFixture.file.findReferenceAt(tagRefOffset)?.resolve() as? XidlTagName
        assertEquals("user", tagTarget?.name)
        myFixture.editor.caretModel.moveToOffset(tagRefOffset)
        myFixture.renameElementAtCaret("account")
        val afterTagRename = myFixture.file.text
        assertTrue("Expected tag \"account\":\n$afterTagRename", afterTagRename.contains("tag \"account\""))
        assertTrue("Expected tag group child \"account\":\n$afterTagRename", afterTagRename.contains("tag \"group\" {\n  \"account\"\n}"))
        assertTrue("Expected @tags { \"account\" }:\n$afterTagRename", afterTagRename.contains("@tags { \"account\" }"))

        // 5. Rename @template "create;UserModel" 中的 UserModel -> AccountModel
        val tplOffset = myFixture.file.text.indexOf("create;UserModel") + "create;User".length
        val tplTarget = myFixture.file.findReferenceAt(tplOffset)?.resolve() as? XidlSchemaName
        assertEquals("UserModel", tplTarget?.name)
        myFixture.editor.caretModel.moveToOffset(tplOffset)
        myFixture.renameElementAtCaret("AccountModel")
        val afterTplRename = myFixture.file.text
        assertTrue("Expected @template \"create;AccountModel\":\n$afterTplRename", afterTplRename.contains("@template \"create;AccountModel\""))
        assertTrue("Expected schema AccountModel:\n$afterTplRename", afterTplRename.contains("schema AccountModel"))
        assertTrue("Expected 200 AccountModel:\n$afterTplRename", afterTplRename.contains("200 AccountModel"))
    }

    fun testMiddlewareAndTagCompletionVariants() {
        myFixture.configureByText(
            "refs_complete.xidl",
            """
            middleware "rate_limit"
            tag "billing"
            endpoints {
              @middlewares { "<caret>" }
              get /bill 204 ;
            }
            """.trimIndent(),
        )
        val mwLookups = myFixture.complete(CompletionType.BASIC)?.map { it.lookupString }.orEmpty()
        assertTrue("Expected rate_limit in middleware completion: $mwLookups", "rate_limit" in mwLookups)

        myFixture.configureByText(
            "tag_complete.xidl",
            """
            tag "billing"
            endpoints {
              @tags { "<caret>" }
              get /bill 204 ;
            }
            """.trimIndent(),
        )
        val tagLookups = myFixture.complete(CompletionType.BASIC)?.map { it.lookupString }.orEmpty()
        assertTrue("Expected billing in tag completion: $tagLookups", "billing" in tagLookups)
    }

    fun testBidirectionalXidlGoNavigationAndLineMarkers() {
        val xidl = myFixture.addFileToProject(
            "demo/spec/demo.xidl",
            """
            version "2.0"
            middleware "auth_guard"
            cmd serve {
              port?: int = 8080
            }
            interceptors {
              "order:check_quota"
            }
            schema UserInfo {
              id: int64
            }
            func GetUser(id int64) (*UserInfo)
            xapi ExportUser(id int64) (*UserInfo)
            endpoints {
              @summary "Query user"
              @name "v1_get_user"
              get /api/v1/users/{id: int64}
                200 UserInfo
              ;
            }
            """.trimIndent(),
        )
        val opImplGo = myFixture.addFileToProject("demo/modules/impl/http/v1_get_user.go", "package http\n")
        val opSvcGo = myFixture.addFileToProject("demo/services/v1_get_user.go", "package services\n")
        val opTestGo = myFixture.addFileToProject("demo/modules/impl/http/test/v1_get_user_test.go", "package test\n")
        val coreApiGo = myFixture.addFileToProject("demo/modules/impl/core/core_api.go", "package core\nfunc GetUser() {}\n")
        val xapiGo = myFixture.addFileToProject("demo/external/export_user.go", "package external\n")
        val schemaGo = myFixture.addFileToProject("demo/schemas/user_info.go", "package schemas\n")
        val daoGo = myFixture.addFileToProject("demo/dao/user_info.go", "package dao\n")
        val mwGo = myFixture.addFileToProject("demo/middlewares/auth_guard.go", "package middlewares\n")
        val cmdHandlerGo = myFixture.addFileToProject("demo/cmds/serve_handler.go", "package cmds\n")
        val interceptorGo = myFixture.addFileToProject("demo/interceptors/order_check_quota_inter_impl.go", "package interceptors\n")
        val hookSourceGo = myFixture.addFileToProject(
            "demo/modules/impl/core/order_service.go",
            """
            package core

            // @x-hookable
            func (s *Service) CreateOrder(id int64) error {
                return nil
            }
            """.trimIndent(),
        )
        val hookGenGo = myFixture.addFileToProject(
            "demo/modules/impl/core/js_extension_4_create_order_autogen.go",
            "package core\n",
        )

        myFixture.configureFromExistingVirtualFile(xidl.virtualFile)

        // 1. 正向 XIDL -> Go 多目标导航校验
        val opTargets = XidlGoCodeNavigator.findOperationTargets(project, xidl.virtualFile, "v1_get_user")
            .mapNotNull { it.containingFile?.virtualFile?.path }
        assertTrue("Expected impl http go: $opTargets", opTargets.contains(opImplGo.virtualFile.path))
        assertTrue("Expected services go: $opTargets", opTargets.contains(opSvcGo.virtualFile.path))
        assertTrue("Expected test go: $opTargets", opTargets.contains(opTestGo.virtualFile.path))

        val schemaTargets = XidlGoCodeNavigator.findSchemaTargets(project, xidl.virtualFile, "UserInfo")
            .mapNotNull { it.containingFile?.virtualFile?.path }
        assertTrue("Expected schemas/user_info.go: $schemaTargets", schemaTargets.contains(schemaGo.virtualFile.path))
        assertTrue("Expected dao/user_info.go: $schemaTargets", schemaTargets.contains(daoGo.virtualFile.path))

        val interTargets = XidlGoCodeNavigator.findInterceptorTargets(project, xidl.virtualFile, "order:check_quota")
            .mapNotNull { it.containingFile?.virtualFile?.path }
        assertTrue("Expected interceptor go: $interTargets", interTargets.contains(interceptorGo.virtualFile.path))

        // 验证 XidlLineMarkerProvider 对全部 6 种符号都产出了 Gutter 图标
        val provider = XidlLineMarkerProvider()
        val allElements = mutableListOf<PsiElement>()
        PsiTreeUtil.processElements(myFixture.file) { el ->
            allElements.add(el)
            true
        }
        val markers = mutableListOf<com.intellij.codeInsight.daemon.LineMarkerInfo<*>>()
        provider.collectSlowLineMarkers(allElements, markers)
        assertTrue("Expected at least 6 gutter markers (op, func, xapi, schema, mw, cmd, interceptor), got ${markers.size}", markers.size >= 6)

        // 2. 反向 Go -> XIDL 导航校验
        val revOp = XidlGoCodeNavigator.findXidlTargetsForGoFile(project, opImplGo.virtualFile)
        assertTrue("v1_get_user.go should jump back to XidlOperation: $revOp", revOp.any { it is XidlOperation })

        val revSchema = XidlGoCodeNavigator.findXidlTargetsForGoFile(project, schemaGo.virtualFile)
        assertTrue("user_info.go should jump back to XidlSchemaName: $revSchema", revSchema.any { (it as? XidlSchemaName)?.name == "UserInfo" })

        val revXapi = XidlGoCodeNavigator.findXidlTargetsForGoFile(project, xapiGo.virtualFile)
        assertTrue("export_user.go should jump back to xapi ExportUser: $revXapi", revXapi.isNotEmpty())

        val revMw = XidlGoCodeNavigator.findXidlTargetsForGoFile(project, mwGo.virtualFile)
        assertTrue("auth_guard.go should jump back to XidlMiddlewareName: $revMw", revMw.any { (it as? XidlMiddlewareName)?.name == "auth_guard" })

        val revCmd = XidlGoCodeNavigator.findXidlTargetsForGoFile(project, cmdHandlerGo.virtualFile)
        assertTrue("serve_handler.go should jump back to XidlCmdObject: $revCmd", revCmd.any { (it as? XidlCmdObject)?.cmdName?.name == "serve" })

        val revInter = XidlGoCodeNavigator.findXidlTargetsForGoFile(project, interceptorGo.virtualFile)
        assertTrue("interceptor go should jump back to XidlInterceptorItem: $revInter", revInter.any { it is XidlInterceptorItem })

        // 3. // @x-hookable 注释解析与 autogen 文件定位
        val hookCommentEnd = hookSourceGo.text.indexOf("@x-hookable") + "@x-hookable".length
        val extractedFunc = XidlGoReverseLineMarkerProvider.extractFollowingGoFuncName(hookSourceGo.text, hookCommentEnd)
        assertEquals("CreateOrder", extractedFunc)
        val hookTarget = XidlGoCodeNavigator.findHookAutogenFile(project, hookSourceGo.virtualFile, extractedFunc!!)
        assertEquals(hookGenGo.virtualFile.path, hookTarget?.virtualFile?.path)
        assertNotNull(coreApiGo)
    }

    fun testGotoSymbolContributorFindsAllSymbolKinds() {
        val xidl = myFixture.addFileToProject(
            "spec/search.xidl",
            """
            tag "order_tag"
            middleware "trace_mw"
            cmd migrate {}
            schema OrderDTO {
              id: int64
            }
            func CalcTotal(id int64) (int64)
            endpoints {
              @summary "获取订单详情"
              @name "v1_get_order"
              get /api/v1/orders/{order_id: int64}
                200 OrderDTO
              ;
            }
            """.trimIndent(),
        )
        myFixture.configureFromExistingVirtualFile(xidl.virtualFile)

        val contributor = XidlChooseByNameContributor()
        val scope = GlobalSearchScope.projectScope(project)
        val names = mutableSetOf<String>()
        contributor.processNames({ names.add(it); true }, scope, null)

        val expectedNames = listOf(
            "OrderDTO",
            "CalcTotal",
            "trace_mw",
            "order_tag",
            "migrate",
            "v1_get_order",
            "/api/v1/orders/{order_id}",
            "获取订单详情",
        )
        for (expected in expectedNames) {
            assertTrue("Expected '$expected' in GotoSymbol names: $names", expected in names)
            val items = mutableListOf<NavigationItem>()
            contributor.processElementsWithName(
                expected,
                { items.add(it); true },
                FindSymbolParameters.simple(project, false),
            )
            assertTrue("Expected non-empty NavigationItems for '$expected'", items.isNotEmpty())
            assertTrue("Expected navigable item for '$expected'", items.first().canNavigate())
        }
    }
}

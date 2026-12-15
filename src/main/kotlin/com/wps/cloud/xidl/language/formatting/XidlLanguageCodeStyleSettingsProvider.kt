package com.wps.cloud.xidl.language.formatting

import com.intellij.application.options.IndentOptionsEditor
import com.intellij.application.options.SmartIndentOptionsEditor
import com.intellij.lang.Language
import com.intellij.psi.codeStyle.CodeStyleSettingsCustomizable
import com.intellij.psi.codeStyle.CommonCodeStyleSettings
import com.intellij.psi.codeStyle.LanguageCodeStyleSettingsProvider
import com.wps.cloud.xidl.language.XidlLanguage

class XidlLanguageCodeStyleSettingsProvider : LanguageCodeStyleSettingsProvider() {

    override fun getLanguage(): Language = XidlLanguage.INSTANCE

    override fun getCodeSample(settingsType: SettingsType): String = """
        version "2.0"

        @desc "User info"
        schema User {
          id: int64
          name?: string[1, 64]
          tags?: []string
        }

        @server "public"
        endpoints {
          @summary "Get user by id"
          @name "v1_get_user"
          @tags { "user", "api" }
          get /api/v1/users/{id: string}
            ? {
              verbose?: bool = false
            }
            ! {
              trace_id: string
            }
            200 User
          ;
        }
    """.trimIndent()

    override fun customizeDefaults(
        commonSettings: CommonCodeStyleSettings,
        indentOptions: CommonCodeStyleSettings.IndentOptions,
    ) {
        commonSettings.KEEP_BLANK_LINES_IN_CODE = 1
        commonSettings.KEEP_BLANK_LINES_IN_DECLARATIONS = 1
        commonSettings.KEEP_BLANK_LINES_BEFORE_RBRACE = 0
        indentOptions.INDENT_SIZE = 2
        indentOptions.CONTINUATION_INDENT_SIZE = 2
        indentOptions.TAB_SIZE = 2
        indentOptions.USE_TAB_CHARACTER = false
    }

    override fun getIndentOptionsEditor(): IndentOptionsEditor = SmartIndentOptionsEditor()

    override fun customizeSettings(consumer: CodeStyleSettingsCustomizable, settingsType: SettingsType) {
    }
}

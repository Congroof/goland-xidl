package com.wps.cloud.xidl.language.stage

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage

/**
 * `stage` CLI 工具链全局配置，持久化至 `xidlStageSettings.xml`。
 */
@State(
    name = "XidlStageSettings",
    storages = [Storage("xidlStageSettings.xml")],
)
class XidlStageSettings : PersistentStateComponent<XidlStageSettings.State> {

    data class State(
        var stageBinaryPath: String = "",
        var extraArgs: String = "",
        var autoRefreshAfterGen: Boolean = true,
    )

    private var myState = State()

    override fun getState(): State = myState

    override fun loadState(state: State) {
        myState = state
    }

    var stageBinaryPath: String
        get() = myState.stageBinaryPath
        set(value) {
            myState.stageBinaryPath = value.trim()
        }

    var extraArgs: String
        get() = myState.extraArgs
        set(value) {
            myState.extraArgs = value.trim()
        }

    var autoRefreshAfterGen: Boolean
        get() = myState.autoRefreshAfterGen
        set(value) {
            myState.autoRefreshAfterGen = value
        }

    companion object {
        fun getInstance(): XidlStageSettings =
            ApplicationManager.getApplication().getService(XidlStageSettings::class.java)
    }
}

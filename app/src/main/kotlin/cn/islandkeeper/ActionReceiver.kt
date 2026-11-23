package cn.islandkeeper

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** 常驻通知上的「关闭常驻」按钮，以及内部恢复动作。组件 exported=false，只有本 App 能发。 */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            IslandService.ACTION_STOP -> IslandService.requestStop(context)
            IslandService.ACTION_RESUME -> IslandService.requestResume(context)
        }
    }
}

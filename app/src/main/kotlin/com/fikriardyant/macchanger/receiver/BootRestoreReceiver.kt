package com.fikriardyant.macchanger.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.fikriardyant.macchanger.data.MacSpooferRepository
import com.fikriardyant.macchanger.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = SettingsRepository(context)
                if (!settings.restoreOnBoot.first()) return@launch
                val (iface, mac) = settings.lastApplied.first() ?: return@launch
                MacSpooferRepository().applyMac(iface, mac)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

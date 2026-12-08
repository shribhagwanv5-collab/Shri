package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AdminBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        val ctx = context ?: return
        val action = intent?.action.orEmpty()
        if (
            action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            AdminPaymentMonitorService.startIfAdminApp(ctx)
        }
    }
}

package com.klass.mpi

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import android.app.Notification
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, "klass/notifications")
            .setMethodCallHandler { call, result ->
                when (call.method) {
                    "requestPermission" -> {
                        if (Build.VERSION.SDK_INT >= 33 &&
                            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                            PackageManager.PERMISSION_GRANTED
                        ) {
                            requestPermissions(
                                arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
                        }
                        result.success(true)
                    }
                    "show" -> {
                        val title = call.argument<String>("title") ?: "Klass"
                        val body = call.argument<String>("body") ?: ""
                        val manager = getSystemService(NotificationManager::class.java)
                        if (Build.VERSION.SDK_INT >= 26) {
                            manager.createNotificationChannel(
                                NotificationChannel("klass_updates", "আপডেট",
                                    NotificationManager.IMPORTANCE_HIGH))
                        }
                        val builder = if (Build.VERSION.SDK_INT >= 26) {
                            Notification.Builder(this, "klass_updates")
                        } else {
                            @Suppress("DEPRECATION") Notification.Builder(this)
                        }
                        val notification = builder
                            .setSmallIcon(R.mipmap.ic_launcher)
                            .setContentTitle(title)
                            .setContentText(body)
                            .setAutoCancel(true)
                            .build()
                        try {
                            manager.notify(1001, notification)
                        } catch (_: SecurityException) {
                        }
                        result.success(true)
                    }
                    else -> result.notImplemented()
                }
            }
    }
}

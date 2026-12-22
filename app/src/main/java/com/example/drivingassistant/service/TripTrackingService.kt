package com.example.drivingassistant.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.drivingassistant.MainActivity
import com.example.drivingassistant.worker.TripSync

/**
 * Dịch vụ chạy nền (có thông báo) trong lúc đang có hành trình.
 * Giúp app vẫn nhận GPS khi người dùng chuyển sang app khác trong chốc lát (tối đa 1 phút,
 * xem [BackgroundExit]), nên quay lại kịp thì quãng đường không bị thiếu. Việc đọc GPS nằm ở [TripTracking].
 */
class TripTrackingService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {

        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(this, leavingApp = false),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                } else {
                    0
                }
            )
        } catch (e: Exception) {
            // Không chạy nền được thì app vẫn đo GPS khi đang mở
            Log.w(TAG, "Không bật được dịch vụ chạy nền", e)
            stopSelf()
        }

        return START_NOT_STICKY
    }

    /**
     * Người dùng vuốt tắt app khỏi danh sách đa nhiệm khi đang lái:
     * kết thúc hành trình luôn để không bị treo "Chưa kết thúc".
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (TripTracking.isRunning) {
            TripTracking.finish(applicationContext, TripTracking.warningCount)
            TripSync.schedule(applicationContext)
        }

        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    companion object {
        private const val TAG = "TripTrackingService"
        private const val CHANNEL_ID = "trip_tracking"
        private const val NOTIFICATION_ID = 1001

        /** Đổi nội dung thông báo đang hiện khi app xuống nền / hiện lại. */
        fun updateNotification(context: Context, leavingApp: Boolean) {
            context.getSystemService(NotificationManager::class.java)
                .notify(NOTIFICATION_ID, buildNotification(context, leavingApp))
        }

        private fun buildNotification(context: Context, leavingApp: Boolean): Notification {

            val manager = context.getSystemService(NotificationManager::class.java)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "Hành trình đang chạy",
                        NotificationManager.IMPORTANCE_LOW
                    )
                )
            }

            // Giống bấm icon app: đưa app đang chạy lên, không mở thêm màn mới
            val launchIntent =
                context.packageManager.getLaunchIntentForPackage(context.packageName)
                    ?: Intent(context, MainActivity::class.java)

            val openApp =
                PendingIntent.getActivity(
                    context,
                    0,
                    launchIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )

            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentTitle(
                    if (leavingApp) {
                        "Hành trình sẽ tự động tắt sau 1 phút"
                    } else {
                        "Đang ghi hành trình"
                    }
                )
                .setContentText(if (leavingApp) null else "Chạm để quay lại màn hình lái xe")
                .setContentIntent(openApp)
                .setOngoing(true)
                .setSilent(true)
                .build()
        }

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, TripTrackingService::class.java)
                )
            } catch (e: Exception) {
                Log.w(TAG, "Không khởi động được dịch vụ chạy nền", e)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, TripTrackingService::class.java))
        }
    }
}

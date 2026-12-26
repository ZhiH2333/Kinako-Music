package com.example.music.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.music.MainActivity

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val launch = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(EXTRA_AUTOPLAY, true)
        }
        context.startActivity(launch)
        context.startService(Intent(context, PlaybackService::class.java))
    }

    companion object {
        const val EXTRA_AUTOPLAY = "autoplay"
    }
}

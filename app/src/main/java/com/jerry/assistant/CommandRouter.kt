package com.jerry.assistant

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock

object CommandRouter {

    fun execute(context: Context, spokenText: String): String {
        val text = spokenText.lowercase().trim()
        val access = JerryAccessibilityService.instance

        return when {
            text.contains("open youtube") -> {
                launchApp(context, "com.google.android.youtube")
                "Opening YouTube."
            }
            text.contains("open whatsapp") -> {
                launchApp(context, "com.whatsapp")
                "Opening WhatsApp."
            }
            text.contains("go home") -> {
                access?.goHome()
                "Going home."
            }
            text.contains("go back") -> {
                access?.goBack()
                "Going back."
            }
            text.contains("scroll down") -> {
                access?.scrollDown()
                "Scrolling down."
            }
            text.startsWith("tap ") -> {
                val target = text.removePrefix("tap ").trim()
                val ok = access?.tapText(target) == true
                if (ok) "Tapped $target." else "I couldn't find $target on screen."
            }
            text.contains("set alarm") -> {
                val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
                "Opening alarm setup."
            }
            text.startsWith("search ") -> {
                val q = text.removePrefix("search ").trim()
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$q")).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
                "Searching for $q."
            }
            else -> "" // Empty = pass to offline LLM brain
        }
    }

    private fun launchApp(context: Context, packageName: String) {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }
}

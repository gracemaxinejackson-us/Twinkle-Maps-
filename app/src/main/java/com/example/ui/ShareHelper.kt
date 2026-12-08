package com.example.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import com.example.R
import com.example.model.LightDisplay
import com.example.routing.OptimizedRouteResult

object ShareHelper {

  fun getSharedAppUrl(context: Context): String =
    context.getString(R.string.shared_app_url)

  fun copyAppLink(context: Context): String {
    val url = getSharedAppUrl(context)
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("TwinkleMap Play Store Link", url))
    return url
  }

  fun shareTwinkleMapApp(context: Context): Boolean {
    val url = getSharedAppUrl(context)
    val text =
      "Check out Christmas light displays across Jacksonville, major U.S. cities, and Canada on TwinkleMap — browse free lights and build driving routes:\n$url"
    return launchTextShare(
      context = context,
      chooserTitle = "Share TwinkleMap",
      subject = "Christmas Lights on TwinkleMap",
      text = text,
    )
  }

  fun shareDisplay(context: Context, display: LightDisplay, viewerId: String = ""): Boolean {
    val url = getSharedAppUrl(context)
    val admission =
      display.ticketPriceLabel?.takeIf { it.isNotBlank() } ?: display.resolvedAdmission.label
    val addr = display.visibleAddressFor(viewerId)
    val text = buildString {
      appendLine("${display.title} (${display.neighborhood})")
      appendLine("$addr • $admission • ${display.viewingHours}")
      if (display.description.isNotBlank()) {
        appendLine(display.description)
      }
      append("Get TwinkleMap to view the map & build a route: $url")
    }
    return launchTextShare(
      context = context,
      chooserTitle = "Share ${display.title}",
      subject = "${display.title} - Holiday Lights",
      text = text,
    )
  }

  fun shareOptimizedRoute(
    context: Context,
    route: OptimizedRouteResult,
    viewerId: String = "",
  ): Boolean {
    val url = getSharedAppUrl(context)
    val text = buildString {
      appendLine(
        "My TwinkleMap Holiday Light Route (${route.orderedStops.size} stops • ${route.totalDistanceMiles} mi • ${route.totalDriveMinutes} min drive):"
      )
      route.orderedStops.forEachIndexed { index, stop ->
        appendLine("${index + 1}. ${stop.title} — ${stop.visibleAddressFor(viewerId)}")
      }
      append("Get TwinkleMap: $url")
    }
    return launchTextShare(
      context = context,
      chooserTitle = "Share Holiday Light Route",
      subject = "TwinkleMap Christmas Light Route",
      text = text,
    )
  }

  private fun launchTextShare(
    context: Context,
    chooserTitle: String,
    subject: String,
    text: String,
  ): Boolean {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(subject, text))

    val sendIntent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
      }
    if (context !is Activity) {
      sendIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    val pm = context.packageManager
    if (sendIntent.resolveActivity(pm) == null) {
      return false
    }

    return try {
      val chooser =
        Intent.createChooser(sendIntent, chooserTitle).apply {
          if (context !is Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
        }
      context.startActivity(chooser)
      true
    } catch (_: Exception) {
      false
    }
  }
}

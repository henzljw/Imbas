package com.example.qrscanner.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import com.example.qrscanner.MainActivity
import com.example.qrscanner.R

/*
 * Home screen widgets with three buttons: Scan QR, Scan document and Snap notes.
 * There are three entries in the widget picker (small 2×1, medium 4×1, large 4×2). Each one can
 * be resized afterwards and then switches to whichever of the three layouts fits.
 */

/** Small widget: three icon buttons that follow the widget's rounded shape. */
class SmallScanWidget : ScanWidgetProvider(R.layout.widget_small)

/** Medium widget: icon and short name on each button. */
class MediumScanWidget : ScanWidgetProvider(R.layout.widget_medium)

/** Large widget: app name on top and three tall tiles with a hint. */
class LargeScanWidget : ScanWidgetProvider(R.layout.widget_large)

abstract class ScanWidgetProvider(@LayoutRes private val defaultLayout: Int) : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { id -> update(context, manager, id) }
    }

    /** Called when the widget is resized. */
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        update(context, manager, id)
    }

    private fun update(context: Context, manager: AppWidgetManager, id: Int) {
        manager.updateAppWidget(id, ScanWidgets.views(context, defaultLayout, manager.getAppWidgetOptions(id)))
    }
}

object ScanWidgets {
    // Smallest size (dp) at which each layout is used
    private val SMALL = SizeF(110f, 40f)
    private val MEDIUM = SizeF(250f, 40f)
    private val LARGE = SizeF(250f, 110f)

    fun views(context: Context, @LayoutRes defaultLayout: Int, options: Bundle?): RemoteViews =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Android 12+: the launcher picks the biggest layout that fits, even while resizing
            RemoteViews(
                mapOf(
                    SMALL to build(context, R.layout.widget_small),
                    MEDIUM to build(context, R.layout.widget_medium),
                    LARGE to build(context, R.layout.widget_large),
                )
            )
        } else {
            build(context, layoutFor(options) ?: defaultLayout)
        }

    /** Android 8–11: choose from the size the launcher reports (null until it reports one). */
    @LayoutRes
    private fun layoutFor(options: Bundle?): Int? {
        val width = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 0
        val height = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) ?: 0
        if (width == 0) return null
        return when {
            width >= LARGE.width && height >= LARGE.height -> R.layout.widget_large
            width >= MEDIUM.width -> R.layout.widget_medium
            else -> R.layout.widget_small
        }
    }

    private fun build(context: Context, @LayoutRes layout: Int) = RemoteViews(context.packageName, layout).apply {
        setOnClickPendingIntent(R.id.widget_qr, open(context, MainActivity.ACTION_SCAN, 1))
        setOnClickPendingIntent(R.id.widget_doc, open(context, MainActivity.ACTION_SCAN_DOC, 2))
        setOnClickPendingIntent(R.id.widget_note, open(context, MainActivity.ACTION_SNAP_NOTE, 3))
    }

    private fun open(context: Context, action: String, requestCode: Int): PendingIntent =
        PendingIntent.getActivity(
            context, requestCode,
            Intent(context, MainActivity::class.java)
                .setAction(action)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
}

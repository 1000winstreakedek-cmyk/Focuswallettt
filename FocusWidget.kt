package app.focuswallet

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** Ana ekran widget-i: kredi, seriya və fokus vəziyyəti. Toxunanda tətbiq açılır. */
class FocusWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        for (id in ids) mgr.updateAppWidget(id, build(context))
    }

    companion object {
        fun build(c: Context): RemoteViews {
            val v = RemoteViews(c.packageName, R.layout.widget_layout)
            v.setTextViewText(R.id.w_credits, "${Wallet.balance(c)} kredit")
            v.setTextViewText(R.id.w_streak, "🔥 ${Wallet.streak(c)} gün seriya")
            v.setTextViewText(
                R.id.w_status,
                if (FocusService.running) "Fokus davam edir" else "Başlamaq üçün toxun"
            )
            val pi = PendingIntent.getActivity(
                c, 0, Intent(c, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            v.setOnClickPendingIntent(R.id.widget_root, pi)
            return v
        }

        fun refresh(c: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(c)
                val ids = mgr.getAppWidgetIds(ComponentName(c, FocusWidget::class.java))
                if (ids.isNotEmpty()) mgr.updateAppWidget(ids, build(c))
            } catch (_: Exception) {
            }
        }
    }
}

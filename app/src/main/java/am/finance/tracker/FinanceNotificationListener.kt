package am.finance.tracker

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import java.util.Locale

/** Reads only AMIO-branded notifications and stores parsed fields locally. */
class FinanceNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        // Package names differ between app versions/regions; this initial filter is intentionally
        // broad for testing. It never parses notifications from unrelated apps.
        val packageName = sbn.packageName.lowercase(Locale.ROOT)
        if (!packageName.contains("amio")) return

        val extras = sbn.notification.extras
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val body = extras.getCharSequence("android.text")?.toString().orEmpty()
        val bigText = extras.getCharSequence("android.bigText")?.toString().orEmpty()
        val combined = listOf(title, body, bigText).filter { it.isNotBlank() }.distinct().joinToString("\n")
        val transaction = AmioParser.parse(combined) ?: run {
            Log.d("FinanceListener", "AMIO notification received but no transaction fields recognized")
            return
        }
        TransactionStore.add(this, transaction)
        Log.d("FinanceListener", "AMIO transaction saved: id=${transaction.id}, amount=${transaction.amount}, direction=${transaction.direction}")
    }
}

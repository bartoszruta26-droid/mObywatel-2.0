// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.app.PendingIntent
import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.RemoteViews
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

internal enum class QuickDestination(val button: Int) {
    QR(R.id.quick_qr), PDF(R.id.quick_pdf), MAIL(R.id.quick_mail),
    RECEIPTS(R.id.quick_receipts), LEDGER(R.id.quick_ledger), READER(R.id.quick_reader);

    val action get() = "pl.gov.obywatel.android.quick.$name"
    fun launch(context: Context) = Intent(context,QuickAccessActivity::class.java)
        .setAction(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    fun pending(context: Context): PendingIntent = PendingIntent.getActivity(
        context,button,launch(context),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
}

internal val LocalQuickDestination = compositionLocalOf<QuickDestination?> { null }

class QuickAccessActivity : MainActivity() {
    internal val destination by lazy { QuickDestination.entries.firstOrNull { it.action == intent.action } }
}

class QuickAccessWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName,R.layout.quick_access_widget)
        QuickDestination.entries.forEach { views.setOnClickPendingIntent(it.button,it.pending(context)) }
        manager.updateAppWidget(ids,views)
    }
}

abstract class QuickAccessTile : TileService() {
    internal abstract val target: QuickDestination
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply { state = Tile.STATE_INACTIVE; updateTile() }
    }

    @Suppress("DEPRECATION")
    override fun onClick() {
        super.onClick()
        val open = Runnable {
            if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(target.pending(this))
            else startActivityAndCollapse(target.launch(this))
        }
        if (isLocked) unlockAndRun(open) else open.run()
    }
}

class QrAccessTile : QuickAccessTile() {
    internal override val target = QuickDestination.QR
}
class ReaderAccessTile : QuickAccessTile() {
    internal override val target = QuickDestination.READER
}

@Composable
internal fun QuickAccessSettings() {
    val context = LocalContext.current
    var notice by remember { mutableStateOf("") }
    Column {
        Text("Widżet zawiera sześć skrótów. Nie wyświetla danych dokumentów ani wiadomości.")
        OutlinedButton(onClick = {
            val manager = AppWidgetManager.getInstance(context)
            val requested = runCatching {
                manager.isRequestPinAppWidgetSupported && manager.requestPinAppWidget(
                    ComponentName(context,QuickAccessWidget::class.java),null,null)
            }.getOrDefault(false)
            notice = if (requested) "Wysłano prośbę do ekranu głównego."
                else "Przytrzymaj wolne miejsce na ekranie głównym i wybierz Widżety → mObywatel."
        }) { Text("Dodaj widżet skrótów") }
        Text("Kafelki znajdziesz też po rozwinięciu szybkich ustawień Androida i wybraniu edycji.")
        if (Build.VERSION.SDK_INT >= 33) {
            for ((type,label,icon) in listOf(
                Triple(QrAccessTile::class.java,"Kody QR",R.drawable.quick_qr),
                Triple(ReaderAccessTile::class.java,"Lektor",R.drawable.quick_reader)
            )) {
                OutlinedButton(onClick = {
                    runCatching {
                        requireNotNull(context.getSystemService(StatusBarManager::class.java))
                            .requestAddTileService(ComponentName(context,type),label,
                                Icon.createWithResource(context,icon),context.mainExecutor) { result ->
                                notice = when (result) {
                                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "Dodano kafelek $label."
                                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "Kafelek $label jest już dostępny."
                                    else -> "Nie dodano kafelka. Możesz go dodać w edycji szybkich ustawień."
                                }
                            }
                    }.onFailure { notice = "Użyj edycji szybkich ustawień Androida." }
                }) { Text("Dodaj kafelek • $label") }
            }
        }
        if (notice.isNotBlank()) Text(notice)
    }
}

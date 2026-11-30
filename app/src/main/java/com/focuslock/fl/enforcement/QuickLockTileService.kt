package com.focuslock.fl.enforcement

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.focuslock.fl.FocusLockApp
import com.focuslock.fl.data.SessionMode
import com.focuslock.fl.ui.focusspace.FocusSpaceActivity
import kotlinx.coroutines.launch

class QuickLockTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTileState()
    }

    override fun onClick() {
        super.onClick()
        val app = FocusLockApp.instance
        val state = app.sessionStore.current

        if (state.isCommitmentLocked) {
            launchFocusSpaceFromTile()
            return
        }

        app.appScope.launch {
            val defaultProfile = app.repository.getProfileOrDefault(1L)
            FocusSessionService.startSession(
                context = this@QuickLockTileService,
                mode = SessionMode.QUICK,
                durationMinutes = 45,
                goalTitle = "Khoá nhanh 45 phút",
                microTasks = emptyList(),
                profileId = defaultProfile.id,
                hardcoreMode = false
            )
            refreshTileState()
            launchFocusSpaceFromTile()
        }
    }

    private fun launchFocusSpaceFromTile() {
        val intent = Intent(this, FocusSpaceActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                77,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun refreshTileState() {
        val tile = qsTile ?: return
        val locked = FocusLockApp.instance.sessionStore.current.isCommitmentLocked
        tile.state = if (locked) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (locked) "FL Đang Khoá" else "FL Khoá 45p"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (locked) "Đang tập trung" else "Chạm để khoá"
        }
        tile.updateTile()
    }
}

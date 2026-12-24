package com.example.announce

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Quick Settings tile to turn announcements on and off. */
class ToggleTile : TileService() {
    override fun onStartListening() = refresh()

    override fun onClick() {
        Prefs.set(this, Prefs.ENABLED, !Prefs.enabled(this))
        refresh()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        tile.state = if (Prefs.enabled(this)) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}

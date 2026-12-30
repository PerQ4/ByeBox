package com.amurcanov.tgwsproxy

import com.perqa.byebox.service.ControlTileService
import com.perqa.byebox.service.QuickTile

// Keep the original Android component so pinned tiles survive a ByeBox upgrade.
class ProxyTileService : ControlTileService(QuickTile.TELEGRAM)

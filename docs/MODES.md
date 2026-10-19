# Automatic BM modes

BM's `brainage_minigames:combat_mode` values are `0` (`26.2`), `1` (`1.8`) and `2` (`1.7`). The current player's resolved active-match mode selects the presentation automatically. Duel overrides game overrides world. Lobbies, spectators and players outside active matches stay modern.

World combat gamerule changes reach existing matches that inherit the world default. BM snapshots per-game overrides when opening a match, so changing a game's stored setting affects its next match; the companion follows that new resolved mode without reconnecting.

The companion receives versioned `brainage_minigames:client_combat` state. Only explicit current-connection permissions can enable attacks during item use or bypass the client minimum-charge check. The server remains authoritative. Reconnects and world replacement clear permissions; unknown protocol/mode fails closed. No server names, chat or brand strings are trusted.

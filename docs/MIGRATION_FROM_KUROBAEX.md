# Migrating from Kuroba-Experimental to Nexoba

Nexoba is designed for zero-friction migration from Kuroba-Experimental (`com.github.k1rakishou.chan`).

## Side-by-Side Installation

Because Nexoba uses its own application ID (`ovh.nixenos.nexoba`, with `.beta` and `.dev` suffixes for non-release builds), you can install Nexoba alongside an existing KurobaEx installation without uninstalling KurobaEx first.

## Importing Settings, Bookmarks, Filters & History

1. In **KurobaEx**, open **Settings → Import/Export → Export settings** and save a backup `.zip` file.
2. Open **Nexoba**, go to **Settings → Import/Export → Import settings**, and select your KurobaEx backup `.zip`.
3. Because Nexoba preserves Room database filenames (`Kuroba.db`, `Kuroba_settings.db`, `Kuroba_logs.db`) and custom JSON v1.2 theme structures, your bookmarks, saved replies, filters, hidden posts, navigation history, sites, and custom themes import directly.

*(Nexoba's own exports are named `Nexoba_v<version>_backup.zip`.)*

## Notable Default Changes in Nexoba

| Area | KurobaEx Default | Nexoba Default | How to Revert |
| --- | --- | --- | --- |
| **Theme Engine** | Static `Kuroneko` dark theme | **Material You** (Android 12+) + **Follow System Dark/Light** | Settings → Appearance → disable *Use Material You* or toggle *Ignore system dark mode* |
| **Thumbnail Long-Press** | Opens image options dialog | **Image Peeking** (press-and-hold preview, `Standard` mode) | Settings → Media → *Image peeking mode* → **Off** (image options remain available in the post menu → *Image options*) |
| **4chan Captcha Solver** | Disabled / legacy | Opt-in cloud solver (`https://captcha.chance.surf`) + local slider aligner | Settings → Captcha solvers (never sends data unless you opt in) |
| **Foldable / Split Mode** | Static at launch | Live `Split` ↔ `Slide` switching + `< 520dp` narrow safety collapse | Settings → Appearance → *Layout mode* |
| **Auto-Update Checks** | Enabled (upstream GitHub) | Disabled by default (`nexoba.autoUpdateEnabled=false`) | Built-in update check points to `nixenos/Nexoba` when enabled |

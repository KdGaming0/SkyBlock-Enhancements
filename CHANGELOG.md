## Update 2.1.0

SkyBlock Enhancements 2.1 introduces **Inventory Buttons** — customizable shortcut buttons around your inventory and container screens, inspired by [Inventory Buttons](https://github.com/afranz29/Inventory-Buttons) (by afranz29) and [NotEnoughUpdates (NEU)](https://github.com/NotEnoughUpdates/NotEnoughUpdates) and built for deeper customization on the latest Minecraft versions — along with performance and reliability improvements.

### **Inventory Buttons**
- **Customizable Shortcut Buttons:** Add shortcut buttons around your inventory and container menus. Disabled by default for new installs; opening the editor (`/sbe buttons`) or switching presets turns them on automatically.
- **5 Click Triggers & 6 Action Types:** Assign independent actions to **Left**, **Right**, **Shift + Left**, **Shift + Right**, and **Middle** click:
  - **Run Command / Chat** (with `{player}`, `{x}`, `{y}`, `{z}`, `{coords}`, and `{island}` placeholders, plus live Tab command suggestions in the editor including server and mod commands)
  - **Copy Text** (with the same placeholders)
  - **Open URL** (with placeholder support and vanilla's link confirmation prompt)
  - **Switch Preset**
  - **Open Screen** (Minecraft options, SBE config, Button Editor, Mod Menu, or any other mod's config screen via Mod Menu)
  - **Toggle Setting** (SBE settings, selected vanilla options, and other mods' MidnightLib settings)
- **Visual Button Editor:** Open with `/sbe buttons`, the configurable keybind, or the config screen:
  - **Docked** edge/row placement (automatically wrapping rows when space is tight and avoiding the Recipe Book, potion effects, and creative tabs) or **Free** corner-anchored placement with optional grid and alignment snapping.
  - Live previews for **Inventory**, **Chest**, **Recipe Book**, and **Potion Effects**.
  - **Vanilla**, **Slot**, **Flat Dark**, **Transparent**, and **Custom Color** button styles with adjustable sizes, plus **Dark**, **Light**, and **Transparent** menu themes (Transparent by default).
  - Full **Undo / Redo**, right-click context menu, keyboard navigation, mouse **Back / Forward** navigation, and unsaved-changes protection.
  - Everything about presets in one place: switch, create, import, rename, share, and delete them from the same card.
- **Rich Icon Picker:** Choose from **SkyBlock items** (via Hypixel's public item list), **Vanilla items**, **Custom PNG images** (drag-and-drop or icons folder), **Base64 player heads**, or **Use Held Item**, with optional enchantment glint and leather armor dye colors.
- **Presets, Islands & Menu Rules:** Create multiple presets, switch with `/sbe buttons preset <name>` or a button, auto-switch presets by **SkyBlock island**, and limit presets or individual buttons to specific SkyBlock islands or container menus (by title, recent menus, or regular expression).
- **Import, Export & Automatic Migration:** Share presets via `SBEBTN` codes, or import codes and configs from **Inventory Buttons**, **NEU**, and **Firmament** with a pre-import action preview. Existing layouts and profiles from the **Inventory Buttons** mod are automatically imported on first start.
- **Matching Icons for Imported Buttons:** Buttons imported from **Firmament** and **NEU** now keep their icons, including pets, enchanted books, NPCs, mobs, and custom heads. Icons that still cannot be found are marked in the import preview, which also has a **Try again** button if a download fails.
- **Named Imports:** You now name each imported preset yourself, so several imports are easy to tell apart.

### **Performance & Reliability**
- **Background Loading:** Per-profile slot lock files and the SkyBlock item catalog now load in the background (slots remain safely protected from accidental drops while your profile loads, and the SkyBlock item list is streamed to reduce memory usage).
- **Lower UI & Frame Overhead:** Isolated GUI rendering strata, reduced per-frame render, tooltip, and tick allocations, and released unused textures, item data, and caches automatically on disconnect.
- **Safer Storage & Filtering:** Added read retries and safeguards so unreadable layout or slot lock files are never overwritten (with a clear notice in the button editor), and added execution timeouts to menu title regular expressions so complex patterns cannot freeze the game.

## Update 2.0.0

SkyBlock Enhancements 2.0 is a ground-up rebuild for **Minecraft 26.3 & 26.4** focused on a smaller, cleaner, and more polished set of quality-of-life features.

### **Platform & Dependencies**
- Updated to **Minecraft 26.3 & 26.4** (Fabric).
- **UI Lib is no longer required** — only Fabric API is needed alongside SkyBlock Enhancements.
- Switched the project license to **GNU GPL v3.0**.

### **What's New & Improved (vs. 1.x)**
- **Slot Locking & Binding:**
  - Automatically migrates your 1.x slot lock files into a new per-profile storage layout.
  - Upgraded binding controls: click or drag in either direction, unbind from either end, and bind multiple inventory slots to the same hotbar slot.
  - Added Straight / Elbow connecting lines, separate line visibility options (including Hover Only), hover-focused dimming, live preview lines while binding, optional locked-slot tint, optional item-rarity color matching, and a sound toggle.
- **Missing & Not-Maxed Enchantments:**
  - Replaced the old Shift toggle with three display modes: **Compact Until Shift**, **Shift Only**, or **Always**.
  - Added a **Not-Maxed Target** setting to compare against **Absolute Max** (including T6/T7 books) or **Enchantment Table Max**.
  - Added separate **exclusion lists** to hide unwanted enchantments from the missing or not-maxed lists.
- **Tooltip Scrolling:**
  - Rebuilt with smooth, frame-rate-independent scrolling (with an option for instant scrolling), soft screen-edge clamping so tooltips can scroll freely without disappearing off-screen, and accurate per-slot scroll resets.
  - Added configurable **Horizontal Scroll Mode** (**Ctrl + Scroll** by default so holding Shift to expand Missing Enchantments still scrolls vertically, plus **Shift + Scroll**, **Native Only**, and **Off**).
  - Made the **Tooltip Scroll Priority** key rebindable in Controls (default Left Alt) to avoid conflicts with other mods.
- **Rarity Drop Guard:**
  - Drop-guard action-bar warnings now stay visible over SkyBlock's stats bar instead of being immediately overwritten.
- **Save Cursor Position:**
  - Added a **"Never Reset"** option to always keep your last cursor position when opening container menus, while keeping Pause and Chat screens centered.
- **Potion & Compactor Overlay:**
  - No longer tints items in your own player inventory slots.
- **Subtle Resource Pack Warning:**
  - Replaced the bright red incompatible resource pack banner and blocking confirmation popup with a subtle translucent row tint and a small corner `!` marker with a hover tooltip.
- **Fullbright:**
  - Rebuilt for the modern lightmap shader with automatic Iris shader gamma fallback, and fixed Minecraft options saving while gamma mode is active.
- **Auto Sprint, No Double Sneak & Hide Item Frames:**
  - Rebuilt cleanly for Minecraft 26.3 & 26.4.
- **Confirm Disconnect:**
  - Added an optional multiplayer disconnect confirmation setting (**Off**, **Confirm Screen**, **Double Click**, or **Triple Click**) to prevent accidentally leaving a server.
- **Mod Toggle & OneConfig Support:**
  - Added an **Enable Mod** master switch in the General config tab, synced with OneConfig's mod toggle so you can temporarily disable all features without losing individual settings.
- **Performance:**
  - Optimized hot render, tooltip, and option hooks, reduced memory allocations for bound slot lines and enchantment tooltips, added conditional caching for enchantment data refreshes on startup, and reduced the mod jar size.

### **Removed from 1.x**
These features may comeback if interest is expressed, but they are not currently planned for 2.x:
- **Reminders** (`/remindme` and its GUI) and **Kat Pet Upgrade Reminders**
- **Item Price Tooltips** (AH / Bazaar)
- **Enter to Confirm Signs**
- **Command Confirmation Disabler**
- **Prevent Weapon Placement** (no longer needed, as those items can no longer be placed)

## Update 1.2.1

### **Auto Sprint**
- Added optional automatic sprinting in SkyBlock, disabled by default.
- Added a separate setting to allow automatic sprinting in water.

## Changelog for 1.2.0

### **Enchant tooltips**
- Fixed enchantment warnings carrying over between items or failing to appear.
- Enchantment warnings now refresh when settings change or updated enchant data arrives.
- Improved tooltip responsiveness by loading enchant data in the background.

### **Minecraft support**
- Updated to Minecraft 26.2; Minecraft 26.1 is no longer supported.

### **Mining**
**Removed**
- Removed the unreliable Ping Offset Mining feature and its settings.
- Removed pickaxe ability notifications and their settings.

### **Cleanup**
**Removed**
- Removed dropped-item glow and its settings.
- Removed the unused Hide Cheap Coins and automatic ground-item debug options.

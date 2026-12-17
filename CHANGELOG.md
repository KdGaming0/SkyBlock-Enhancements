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

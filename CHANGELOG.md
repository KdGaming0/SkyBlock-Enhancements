## Update 2.1.1

### **Slot Layouts**
- **Slot Layouts:** Make several sets of slot locks and binds, such as one for mining and one for dungeons. Switch between them with a keybind, an inventory button (specific layout or next layout), or `/sbe slots layout <name>`, or let them switch automatically by giving them a specific island to activate on.
- **Slot Editor:** Open it with `/sbe slots` or from the config screen to lock and bind slots on a preview of your inventory, with **Undo / Redo**. The settings for how locks and binds look have moved here.
- **Share Layouts:** Export and import layouts with `SBESLOT` codes.
- **New Line Styles:** Lines between bound slots can be curved, dashed, thicker, or fade between two colors.

### **Changes**
- **Enhanced UI:** The Inventory Button Editor, Item Price Editor, and Slot Editor now use Enhanced UI, a shared menu library bundled for all Enhanced mods. Everything should work the same — please report any issues you notice.
- **Bind Lines:** Lines are now only shown for the slot under your mouse by default. To see all of them again, set **Lines for** to **All slots** in the Slot Editor.
- **Swapping Bound Slots:** If several slots are bound to one hotbar slot, swapping from the hotbar now goes back to the slot you last swapped with.
- **Warnings for Broken Files:** If your slot locks, slot layouts, inventory buttons, or item price look cannot be loaded or saved, a chat message now tells you. Damaged files are kept, so nothing is deleted.

## Update 2.1.0

SkyBlock Enhancements 2.1 adds two big features: **Inventory Buttons**, shortcut buttons around your inventory, and **Item Prices**, which shows what your items are worth. Both have their own editor, so you can make them look and work the way you want.

### **Inventory Buttons**
- **Customizable Shortcut Buttons:** Add shortcut buttons around your inventory and container menus. Disabled by default for new installs; opening the editor (`/sbe buttons`) enables them.
- **5 Click Triggers & 6 Action Types:** You can assign independent actions to **Left**, **Right**, **Shift + Left**, **Shift + Right**, and **Middle** click for each button:
  - **Run a Command / send a Chat message** with support for `{player}`, `{x}`, `{y}`, `{z}`, `{coords}`, and `{island}` placeholders in the command.
  - **Copy Text** with support for the same placeholders.
  - **Open URL** with placeholder support and vanilla's link confirmation prompt.
  - **Switch Preset** so you can with the click of one button change what buttons you have available.
  - **Open Screen** Minecraft options, SBE config, Button Editor, Mod Menu, or any other mod's config screen via Mod Menu.
  - **Toggle Setting** SBE settings, selected vanilla options, and other mods' MidnightLib settings.
- **Visual Button Editor:** Open with `/sbe buttons`, the configurable keybind, or the config screen. With support for **Docked** and **Free** buttons, live previews, drag-and-drop placement, and a sidebar for editing button properties:
  - **Docked** edge/row placement (automatically wrapping rows when space is tight and avoiding the Recipe Book, potion effects, and creative tabs) or **Free** corner-anchored placement with optional grid and alignment snapping.
  - **Vanilla**, **Slot**, **Flat Dark**, **Transparent**, and **Custom Color** button styles with adjustable sizes (icons grow with larger buttons), plus **Dark**, **Light**, and **Transparent** menu themes (Transparent by default).
  - Full **Undo / Redo**, right-click context menu, keyboard navigation, mouse **Back / Forward** navigation.
- **Rich Icon Picker:** Choose from **SkyBlock items** (via Hypixel's public item list), **Vanilla items**, **Custom PNG images** (drag-and-drop or icons folder), **player heads** (Base64, texture link, or `/give` command), or **Use Held Item**, with optional enchantment glint and leather armor dye colors.
- **Smart Icon Search:** Type `aotv` for Aspect of the Void or `hpb` for Hot Potato Book, put words in any order, or leave out the space (`darkclaymore`). The best matches come first, and small typos are okay.
- **Presets, Islands & Menu Rules:** Create multiple presets, switch with `/sbe buttons preset <name>` or a button, auto-switch presets by **SkyBlock island**, and limit presets or individual buttons to specific SkyBlock islands or container menus (pick a recently opened menu, type text to match every menu with it in the title, or use a regular expression). The editor tells you when a preset hides a button in some of its menus.
- **Import, Export & Automatic Migration:** Share presets via `SBEBTN` codes, or import codes and configs from **Inventory Buttons**, **NEU**, and **Firmament** with a pre-import action preview. Existing layouts and profiles from the **Inventory Buttons** mod are automatically imported on first start.

### **Item Prices**
- **Item Prices:** See Bazaar buy and sell prices, Lowest BIN with its 7-day average (plus a separate price for level 100 pets), and NPC sell values directly in item tooltips — including pets, runes, enchanted books, attribute shards, and Rift Motes.
- **Best Sell Indicator:** Highlights whether selling to the Bazaar or an NPC pays more right now.
- **Price Spike Warning:** Flags when the Lowest BIN is far above its average.
- **Hold Shift for Details:** View full-stack prices along with Bazaar spread, weekly volume, 30-day average, price trend, George pet sell value, and missing star costs.
- **Hold Ctrl to Compare Amounts:** See the price of a single item, your current amount, and a full stack all at once.
- **Item Price Editor:** Open with `/sbe prices` or the config screen to customize how prices look and behave, complete with a live preview and **Undo / Redo**:
  - Start from **9 built-in styles** or customize colors, formatting, symbols, and number formats yourself.
  - Rename and reorder lines, and set each one to show **Always**, **On Shift**, or **Never**.
  - Choose which amounts are shown normally, with **Shift**, and with **Ctrl**.
  - Export and import setups with `SBEPRICE` codes to share them with friends.

### **Improvements**
- **Background Loading:** Slot locks and SkyBlock items now load in the background while keeping your slots protected the whole time.
- **Better Performance:** Menus and tooltips run more efficiently and use less memory.
- **Safer Slot Locks:** Unreadable slot lock files are never overwritten, and a chat warning lets you know if they fail to load.
- **Tooltip Scrolling:** Tooltips in your inventory scroll again without holding Alt when Devonian is installed.
- **More Reliable Downloads:** Blocked or broken connections fail much sooner, and downloads now use your Windows proxy settings. If prices fail to load, see the FAQ in the [README](https://github.com/KdGaming0/SkyBlock-Enhancements#faq).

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

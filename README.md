<div align="center" style="text-align: center">

[![Available on Modrinth](https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/available/modrinth_vector.svg)](https://modrinth.com/mod/skyblock-enhancements) [![Chat with us on Discord](https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/social/discord-plural_vector.svg)](https://discord.gg/FCPP2WPZ3U) [![Requires Fabric API](https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/requires/fabric-api_vector.svg)](https://modrinth.com/mod/fabric-api)

[![Modrinth Downloads](https://img.shields.io/modrinth/dt/skyblock-enhancements?color=00AF5C&label=downloads&logo=modrinth&style=flat-square)](https://modrinth.com/mod/skyblock-enhancements) [![Join Fluxer](https://img.shields.io/badge/Join-Fluxer-5865F2?style=flat-square)](https://fluxer.gg/3jJy9cp6)

# SkyBlock Enhancements

**Small but meaningful quality-of-life improvements for Hypixel SkyBlock.**

</div>

<div align="center" style="text-align: center">

<img src="https://cdn.modrinth.com/data/cached_images/ea1d22fd7a048f2952455c521f1f3ee106ed156b.webp" alt="SkyBlock Enhancements header">

</div>

## Features

- **[Inventory Buttons](#inventory-buttons):** Add customizable shortcut buttons around inventory and container screens for quick commands, screens, settings, and presets.
- **[Item Prices](#item-prices):** See Bazaar, Auction House, and NPC prices in item tooltips, and customize how they look.
- **[Slot Locking & Binding](#slot-locking--binding):** Lock inventory slots against accidental moves or drops, bind inventory slots to hotbar slots for one-click swapping, and manage multiple slot layouts in the Slot Editor.
- **[Missing & Not-Maxed Enchantments](#missing--not-maxed-enchantments):** See missing and non-maxed enchantments directly in SkyBlock item tooltips.
- **[Tooltip Scrolling](#tooltip-scrolling):** Smooth vertical and horizontal scrolling for long item tooltips.
- **[Rarity Drop Guard](#rarity-drop-guard):** Prevent accidentally dropping valuable SkyBlock items.
- **[Save Cursor Position](#save-cursor-position):** Keep your cursor where you left it when switching between SkyBlock menus.
- **[Potion & Compactor Overlay](#potion--compactor-overlay):** Highlight enabled and disabled slots in Toggle Potion Effects and Personal Compactor menus.
- **[Fullbright](#fullbright):** Adjustable 0–100% fullbright using a custom lightmap shader.
- **[Auto Sprint](#auto-sprint):** Automatic sprinting on SkyBlock following normal vanilla sprint rules.
- **[General Quality-of-Life](#general-quality-of-life):** No Double Sneak, a subtle incompatible resource pack indicator, hidden item frames, and multiplayer disconnect confirmation.

### Inventory Buttons

<img src="https://raw.githubusercontent.com/KdGaming0/SkyBlock-Enhancements/main/docs/images/inventory-buttons-editor.webp" alt="Visual Button Editor showing the Showcase preset with Docked and Free buttons around the inventory, stepping through Left, Right, Shift+L, and Mid click actions for Quick Warps" width="380" align="right" style="float: right; margin-left: 16px">

Add your own shortcut buttons around your inventory and container screens for quick SkyBlock commands and actions. Disabled by default; opening the editor (`/sbe buttons`) enables them.

- **Up to Five Actions per Button:** **Left**, **Right**, **Shift + Left**, **Shift + Right**, and **Middle** click can each do something different:
  - **Run a Command** or send a chat message, with `{player}`, `{x}`, `{y}`, `{z}`, `{coords}`, and `{island}` as placeholders.
  - **Copy Text**, with the same placeholders.
  - **Open URL**, with the same placeholders and Minecraft's usual question before opening a link.
  - **Switch Preset** to change to another set of buttons with one click.
  - **Switch Slot Layout** to switch to a specific slot layout or cycle to the next layout.
  - **Open Screen** (Minecraft options, SBE config, Button Editor, Mod Menu, or any other mod's config screen via Mod Menu).
  - **Toggle Setting** (SBE settings, selected vanilla options, and other mods' MidnightLib settings).
- **Visual Button Editor:** Open with `/sbe buttons`, the configurable keybind, or the config screen. Supports **Docked** (edge/row) and **Free** (corner-anchored) buttons with drag-and-drop placement, optional grid and alignment snapping, live previews, a sidebar for editing button properties, **Undo / Redo**, 5 button styles (**Vanilla**, **Slot**, **Flat Dark**, **Transparent**, and **Custom Color**) with adjustable sizes (icons grow with larger buttons), and **Dark**, **Light**, and **Transparent** menu themes (Transparent by default).
- **Icon Picker:** Pick from **SkyBlock items**, **Vanilla items**, **Custom PNG images** (drag-and-drop or icons folder), **player heads** (Base64, texture link, or `/give` command), or **Use Held Item**, with optional enchantment glint and leather armor dye colors. Includes smart search that understands short names like `aotv` or `hpb`, words in any order, missing spaces (`darkclaymore`), and small typos.
- **Presets, Islands & Menu Rules:** Create multiple presets, switch with `/sbe buttons preset <name>` or a button, assign presets to **SkyBlock islands** so they switch automatically when you warp, and restrict presets or individual buttons to specific SkyBlock islands or container menus (by title, listing recent open menus, with regular expression support).
- **Import, Export & Migration:** Share presets using `SBEBTN` codes, or import presets and configs from **Inventory Buttons**, **NEU**, and **Firmament** with a safety preview before importing. Existing setups from the **Inventory Buttons** mod are imported automatically on first start.

<br clear="right">

### Item Prices

<img src="https://raw.githubusercontent.com/KdGaming0/SkyBlock-Enhancements/main/docs/images/item-price-editor.webp" alt="Item Price Editor showing built-in styles, clicking lines directly in the live preview to edit them, switching layouts, and previewing items with Shift and Ctrl" width="380" align="right" style="float: right; margin-left: 16px">

Shows what an item is worth directly in its tooltip while you are on SkyBlock. Enabled by default.

- **Bazaar & NPC:** Instant buy and sell prices, NPC sell values, and a **Best Sell Indicator** highlighting whichever pays more right now.
- **Auction House:** Lowest BIN with its 7-day average, a **Price Spike Warning** when it is far above average, and a separate price for level 100 pets.
- **Pets, Shards & the Rift:** Also works for pets, runes, enchanted books, and attribute shards, and shows Motes values while you are in the Rift.
- **Instant Totals:** Automatically shows the total value for stacks, sacks, and Bazaar orders.
- **Hold <kbd>Shift</kbd> for Details:** View full-stack prices along with Bazaar spread, weekly volume, 30-day average, price trend, George pet sell value, and missing star costs.
- **Hold <kbd>Ctrl</kbd> to Compare Amounts:** See the price of a single item, your current amount, and a full stack all at once.
- **Item Price Editor:** Open with `/sbe prices` or the config screen, complete with a live preview and **Undo / Redo**. Start from **9 built-in styles** or customize colors, formatting, symbols, and number formats yourself. Rename and reorder lines, set each line to show **Always**, **On Shift**, or **Never**, and choose which amounts appear normally, with <kbd>Shift</kbd>, and with <kbd>Ctrl</kbd>.
- **Import & Export:** Export and import setups with `SBEPRICE` codes to share them with friends.

<br clear="right">

### Slot Locking & Binding

<img src="https://raw.githubusercontent.com/KdGaming0/SkyBlock-Enhancements/main/docs/images/slot-editor.webp" alt="Slot Editor showing locked slots, dashed straight and curved gradient bind lines, and the layout and visual customization sidebar" width="380" align="right" style="float: right; margin-left: 16px">

Keep important items safe, swap gear quickly between your inventory and hotbar, and switch between multiple layouts for different activities. Your **Default** layout is saved per account and per SkyBlock profile so different profiles never overwrite each other, while custom layouts work across profiles (sharing your Default layout's per-profile locks or using their own).

- **Locking Slots:** Tap the Slot Edit key (<kbd>L</kbd> by default) while hovering over a player inventory slot in any container screen to lock or unlock it. Locked slots cannot be clicked or moved, and Q-drop behavior can be set to **Never**, **In Dungeons**, or **Always**.
- **Binding Slots:** Hold the Slot Edit key in your inventory to enter bind mode, then click or drag between an inventory slot and a hotbar slot (in either direction). You can bind multiple inventory slots to the same hotbar slot.
- **Swapping & Unbinding:** <kbd>Shift</kbd> + Left-click a bound slot to swap the items between the inventory and hotbar. When multiple inventory slots are bound to one hotbar slot, swapping from the hotbar returns to the slot you last swapped with. <kbd>Shift</kbd> + Right-click (or Right-click while in bind mode) to unbind from either end.
- **Slot Layouts:** Create multiple sets of locks and binds (such as one for mining and one for dungeons). Switch between them with the **Next Slot Layout** keybind, an Inventory Button, or `/sbe slots layout <name>`, or assign layouts to **SkyBlock islands** so they switch automatically when you warp. Export and import layouts using `SBESLOT` codes.
- **Slot Editor:** Open with `/sbe slots` or the config screen to lock and bind slots on a preview of your inventory, manage layouts, and adjust visual settings, with **Undo / Redo**.
- **Customization:** In the Slot Editor, choose the lock icon corner, optional locked-slot tint, separate outline and line visibility, **Lines for** (**Hovered slot** by default, or **All slots**), **Straight** or **Curved** lines, adjustable line width, optional dashed lines with configurable dash length, color gradients between inventory and hotbar slots, optional item-rarity color matching, custom colors, and UI sound feedback.

<br clear="right">

### Missing & Not-Maxed Enchantments

<img src="https://raw.githubusercontent.com/KdGaming0/SkyBlock-Enhancements/main/docs/images/missing-enchants.webp" alt="Warped Aspect of the Void tooltip with Shift held, showing the expanded Missing enchantments and Not maxed enchantments sections" width="280" align="right" style="float: right; margin-left: 16px">

Appends missing enchantments and enchantments below their target max level directly to the item tooltip.

- **Display Modes:** Choose between **Compact Until Shift** (shows a summary line that expands when holding <kbd>Shift</kbd>), **Shift Only**, or **Always**.
- **Not-Maxed Target:** Compare against **Absolute Max** (including T6/T7 books) or **Enchantment Table Max**.
- **Exclusion Lists:** Hide specific enchantments from the missing list, the not-maxed list, or both.
- Enchantment data is loaded from a local cache and refreshed in the background from the NEU repository.

<br clear="right">

### Tooltip Scrolling

<img src="https://raw.githubusercontent.com/KdGaming0/SkyBlock-Enhancements/main/docs/images/tooltip-scrolling.webp" alt="Scrolling in Enhanced Storage: normal scroll moves storage pages, Left Alt + Scroll scrolls the hovered Archaic Spade tooltip vertically, and Left Alt + Ctrl + Scroll scrolls it sideways" width="380" align="right" style="float: right; margin-left: 16px">

Scroll long item tooltips smoothly with your mouse wheel.

- **Smooth or Instant Scrolling:** Frame-rate-independent smooth scrolling by default (or switch to instant scrolling), with configurable scroll speed, inverted direction, and top-anchoring for tall tooltips.
- **Horizontal Scroll Mode:** Choose between **Ctrl + Scroll** (default, keeping <kbd>Shift</kbd> free for expanding Missing Enchantments), **Shift + Scroll**, **Native Only** (trackpad/tilt-wheel), or **Off**.
- **Scroll Priority Key:** Hold the **Tooltip Scroll Priority** key (<kbd>Left Alt</kbd> by default, rebindable in Controls) to prioritize scrolling the tooltip over scrollable screens (shown here with [Enhanced Storage](https://modrinth.com/mod/skyblock-enhanced-storage)).

<br clear="right">

### Rarity Drop Guard

Stops you from accidentally dropping valuable SkyBlock items. Disabled by default.

- Protects items at or above a rarity you choose (**Rare** by default), both from the drop key and from being dragged out of an inventory screen.
- **Triple-Drop Escape Hatch:** Lets you drop items at or above the minimum rarity by pressing drop three times in a short time window.

### Save Cursor Position

Keeps your cursor where it was when you quickly switch from one menu to the next.

- Configurable timeout window (in milliseconds), or enable **Never Reset** to always restore your last cursor position when opening a container.
- Optional **Whitelist** or **Blacklist** filtering by menu title.

### Potion & Compactor Overlay

Renders configurable colored overlays over toggleable slots in Hypixel's **Toggle Potion Effects** and **Personal Compactor** menus (green for enabled, red for disabled by default).

### Fullbright

Adjustable **0–100%** fullbright without messing up Minecraft's normal brightness slider.

- **Shader Path (Default):** Uses a lightweight lightmap shader override that leaves your vanilla brightness setting untouched.
- **Iris & Gamma Fallback:** Automatically switches to gamma mode when Iris shaders are active (or if you prefer gamma mode in settings).
- Includes an optional keybind toggle (unbound by default).

### Auto Sprint

Automatically supplies sprint input while on Hypixel SkyBlock when no GUI screen is open, with a separate option to allow **Auto Sprint in Water**. Disabled by default.

### General Quality-of-Life

- **No Double Sneak:** Filters stale server pose updates for your player when sneaking and unsneaking rapidly on high ping, preventing camera bounce.
- **Subtle Resource Pack Warning:** Replaces Minecraft's bright red incompatible resource pack banner and blocking confirmation popup with a subtle translucent row tint and a small corner `!` marker whose tooltip shows the version mismatch note.
- **Hide Item Frames:** Optionally hides the item frame model when a frame holds an item, leaving only the displayed item visible.
- **Confirm Disconnect:** Prevents accidentally leaving multiplayer servers with **Confirm Screen**, **Double Click**, or **Triple Click** modes (off by default; singleplayer Save & Quit is unaffected).

## Keybinds and Commands

| Action | Key / Command |
| --- | --- |
| Lock / unlock slot (tap) or bind slots (hold) | <kbd>L</kbd> (rebindable) |
| Swap bound slots | <kbd>Shift</kbd> + Left-click |
| Unbind slot | <kbd>Shift</kbd> + Right-click |
| Next Slot Layout | Unbound by default (set in Controls) |
| Tooltip Scroll Priority | <kbd>Left Alt</kbd> (rebindable) |
| Toggle Fullbright | Unbound by default (set in Controls) |
| Open Inventory Button Editor | Unbound by default (set in Controls) |
| Open settings | `/sbe` or `/skyblockenhancements` |
| Open settings (alias) | `/sbe config` or `/skyblockenhancements config` |
| Open Slot Editor | `/sbe slots` (also `/skyblockenhancements slots`) |
| Switch Slot Layout | `/sbe slots layout <name>` (also `/skyblockenhancements slots layout <name>`) |
| Open Inventory Button Editor | `/sbe buttons` or `/sbe buttons edit` (also `/skyblockenhancements buttons`) |
| Open Item Price Editor | `/sbe prices` (also `/skyblockenhancements prices`) |
| Switch Inventory Buttons preset | `/sbe buttons preset <name>` (also `/skyblockenhancements buttons preset <name>`) |

You can change keybinds in **Options → Controls → Key Binds** under **SkyBlock Enhancements**, and open the settings anytime through `/sbe` or [Mod Menu](https://modrinth.com/mod/modmenu).

## Installation

Client-side only. Putting it on a server does nothing.

You need [Fabric Loader](https://fabricmc.net/use/installer/) and [Fabric API](https://modrinth.com/mod/fabric-api). [Mod Menu](https://modrinth.com/mod/modmenu) is optional (and lets Inventory Buttons open other mods' config screens).

Drop Fabric API and the [latest SkyBlock Enhancements](https://modrinth.com/mod/skyblock-enhancements/versions) into your `mods` folder, and you are ready to play. MidnightLib, Enhanced UI, and HM API are included in the mod, so you don't need to download them separately.

SkyBlock Enhancements 2.1 supports **Minecraft 26.3 & 26.4** (including **26.4.1**) for Fabric. All supported versions are listed on the [versions page](https://modrinth.com/mod/skyblock-enhancements/versions).

If you want a complete modpack for Hypixel SkyBlock, you can use my [SkyBlock Enhanced modpack](https://modrinth.com/modpack/skyblock-enhanced). It includes this mod and many other SkyBlock mods, giving you everything you may need in one download.

## Compatibility

Should work with most Fabric mods, including Sodium and Iris (Fullbright automatically switches to gamma mode while an Iris shader pack is active). Found a conflict? [Report it](https://github.com/KdGaming0/SkyBlock-Enhancements/issues).

## FAQ

**Is this allowed on Hypixel?**

SkyBlock Enhancements is client-side and focuses on visual and quality-of-life improvements without automating gameplay or breaking vanilla rules. As with any mod, use it at your own discretion.

**How do I open the settings?**

Type `/sbe` or `/skyblockenhancements` in-game (or with `config` appended), or open the config screen from Mod Menu.

**I'm updating from 1.x. Will I lose my slot locks?**

No. Your 1.x slot lock files are automatically migrated into the new per-profile storage layout the first time you join SkyBlock. Version 2.0 is a ground-up rebuild for Minecraft 26.3 & 26.4 — UI Lib is no longer required, and some legacy 1.x features were removed. See [CHANGELOG.md](CHANGELOG.md) for the full list of changes.

**Can I bring over my buttons from Inventory Buttons, NEU, or Firmament?**

Yes. If you previously used the Inventory Buttons mod, your buttons and profiles are imported automatically on first start. You can also import share codes and configs from SkyBlock Enhancements, Inventory Buttons, NEU, and Firmament directly in the Button Editor.

**Why do I see every price twice?**

Another mod is also showing item prices. Turn them off in one of the two mods — here, disable **Show Item Prices** in the **Tooltips** settings; in Skyblocker, they are under **General → Item Tooltip**.

**The tooltip says "Prices could not be loaded from". What can I do?**

Your game could not reach the server listed below that line. It may be temporarily down, and the mod will retry automatically. If it never loads, your ISP or firewall may be blocking it (allowing these domains in your firewall, or using a VPN or unblocking tool, can help). These are the domains the mod connects to:

- `api.hypixel.net`: Bazaar, NPC, and Motes prices, and SkyBlock items
- `scamscreener.creepans.net`: Lowest BIN and average prices
- `raw.githubusercontent.com`: Enchantments, attribute shards, George's pet prices, and icons for SkyBlock items

On Windows, downloads automatically use your system proxy settings.

## Support & Community

Found a bug or have a feature request? Come say hi.

- **Chat:** [Discord](https://discord.gg/FCPP2WPZ3U) or [Fluxer](https://fluxer.gg/3jJy9cp6)
- **Bug reports:** [GitHub Issues](https://github.com/KdGaming0/SkyBlock-Enhancements/issues)
- **Source code:** [GitHub](https://github.com/KdGaming0/SkyBlock-Enhancements)

If you'd like to support development, you can do so on [Ko-fi](https://ko-fi.com/kdgaming1). Every contribution is appreciated.

## Need a Minecraft Server?

[![Bisect Hosting Banner](https://www.bisecthosting.com/partners/custom-banners/8a1e1ba8-343f-4e31-a276-a1eba99388f3.webp)](https://www.bisecthosting.com/SBE)

SkyBlock Enhancements is partnered with **Bisect Hosting**. They're great for modded Minecraft, set up fast, and their support actually answers. Use code **SBE** for **25% off** your first month.

👉 [Get a server here](https://www.bisecthosting.com/SBE). Every server bought through this link supports SkyBlock Enhancements' development.

## Credits & Attribution

**Libraries & Data**

- [MidnightLib](https://modrinth.com/mod/midnightlib) by MidnightDust: the settings menu.
- [HM API](https://github.com/AzureAaron/hm-api) by AzureAaron: Hypixel Mod API client, used for SkyBlock, island, and dungeon detection.
- [NotEnoughUpdates (NEU) Repository](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO): enchantment definitions used for Missing & Not-Maxed Enchantments, and the lists of attribute shards and of George's pet prices.
- [Hypixel SkyBlock Wiki](https://hypixelskyblock.minecraft.wiki/w/George/Prices): source of George's pet prices, licensed under [CC BY-NC-SA 3.0](https://creativecommons.org/licenses/by-nc-sa/3.0/). They are downloaded from the NEU repository and not part of the mod.
- [Hypixel Public API](https://api.hypixel.net/): SkyBlock item definitions used in the Inventory Buttons icon picker, and Bazaar, NPC, and Motes prices and star costs. SkyBlock Enhancements is not affiliated with or endorsed by Hypixel.
- [ScamScreener](https://scamscreener.creepans.net/): lowest BIN and average prices, used with permission.

**Inspiration & Acknowledgements**

- [NotEnoughUpdates (NEU)](https://github.com/NotEnoughUpdates/NotEnoughUpdates): created the original Inventory Buttons concept for Hypixel SkyBlock.
- [Inventory Buttons](https://github.com/afranz29/Inventory-Buttons) by afranz29: brought Inventory Buttons to modern Fabric and directly inspired this feature. SkyBlock Enhancements can import buttons from Inventory Buttons, and existing layouts are automatically imported on the first start if you previously used the mod.
- [Firmament](https://github.com/FirmamentMC/Firmament) by nea89o: modern SkyBlock mod inspired by NEU. You can also import buttons from Firmament into SkyBlock Enhancements.

Inventory Buttons in SkyBlock Enhancements was built to offer a more customizable option kept up to date with the latest Minecraft versions, while crediting the mods that inspired it and supporting importing existing layouts from all three.

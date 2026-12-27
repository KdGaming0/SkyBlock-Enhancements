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

- **[Slot Locking & Binding](#slot-locking--binding):** Lock inventory slots against accidental moves or drops, and bind inventory slots to hotbar slots for one-click swapping.
- **[Rarity Drop Guard](#rarity-drop-guard):** Prevent accidentally dropping valuable SkyBlock items.
- **[Save Cursor Position](#save-cursor-position):** Keep your cursor where you left it when switching between SkyBlock menus.
- **[Potion & Compactor Overlay](#potion--compactor-overlay):** Highlight enabled and disabled slots in Toggle Potion Effects and Personal Compactor menus.
- **[Auto Sprint](#auto-sprint):** Automatic sprinting on SkyBlock following normal vanilla sprint rules.
- **[Inventory Buttons](#inventory-buttons):** Add customizable shortcut buttons around inventory and container screens for quick commands, screens, settings, and presets.
- **[Missing & Not-Maxed Enchantments](#missing--not-maxed-enchantments):** See missing and non-maxed enchantments directly in SkyBlock item tooltips.
- **[Tooltip Scrolling](#tooltip-scrolling):** Smooth vertical and horizontal scrolling for long item tooltips.
- **[Fullbright](#fullbright):** Adjustable 0–100% fullbright using a custom lightmap shader.
- **[General Quality-of-Life](#general-quality-of-life):** No Double Sneak, a subtle incompatible resource pack indicator, hidden item frames, and multiplayer disconnect confirmation.

### Slot Locking & Binding

Keep important items safe and swap gear quickly between your inventory and hotbar. All locks and binds are saved per account and per SkyBlock profile so different profiles never overwrite each other.

- **Locking Slots:** Tap the Slot Edit key (<kbd>L</kbd> by default) while hovering over a player inventory slot in any container screen to lock or unlock it. Locked slots cannot be clicked or moved, and Q-drop behavior can be set to **Never**, **In Dungeons Only**, or **Always**.
- **Binding Slots:** Hold the Slot Edit key in your inventory to enter bind mode, then click or drag between an inventory slot and a hotbar slot (in either direction). You can bind multiple inventory slots to the same hotbar slot.
- **Swapping & Unbinding:** <kbd>Shift</kbd> + Left-click a bound slot to swap the items between the inventory and hotbar. <kbd>Shift</kbd> + Right-click (or Right-click while in bind mode) to unbind from either end.
- **Customization:** Choose the lock icon corner, optional locked-slot tint, outline and connecting line visibility (including **Hover Only**), **Straight** or **Elbow** lines, hover-focused dimming, optional item-rarity color matching, custom colors, and UI sound feedback.

### Rarity Drop Guard

Prevent accidentally dropping SkyBlock items over a chosen minimum rarity (default **Rare**).

- Protects items at or above your chosen minimum SkyBlock rarity (default **Rare**), covering both pressing the drop key and dragging items outside an inventory screen.
- **Triple-Drop Escape Hatch:** Lets you drop items at or above the minimum rarity by pressing drop three times in a short time window.

### Save Cursor Position

Saves the cursor position when switching between menus fast.

- Configurable timeout window (in milliseconds), or enable **Never Reset** to always restore your last cursor position when opening a container.
- Optional **Whitelist** or **Blacklist** filtering by menu title.

### Potion & Compactor Overlay

Renders configurable colored overlays over toggleable slots in Hypixel's **Toggle Potion Effects** and **Personal Compactor** menus (green for enabled, red for disabled by default).

### Auto Sprint

Automatically supplies sprint input while on Hypixel SkyBlock when no GUI screen is open, with a separate option to allow **Auto Sprint in Water**. Disabled by default.

### Inventory Buttons

Add customizable shortcut buttons around your inventory and container screens for quick SkyBlock commands and actions. Disabled by default; opening the editor (`/sbe buttons`) enables them.

- **5 Click Triggers & 6 Action Types:** You can assign independent actions to **Left**, **Right**, **Shift + Left**, **Shift + Right**, and **Middle** click for each button with the action types:
  - **Run a Command / send a Chat message** with support for `{player}`, `{x}`, `{y}`, `{z}`, `{coords}`, and `{island}` placeholders in the command.
  - **Copy Text** with support for the same placeholders.
  - **Open URL** with placeholder support and vanilla's link confirmation prompt.
  - **Switch Preset** so you can with the click of one button change what buttons you have available.
  - **Open Screen** (Minecraft options, SBE config, Button Editor, Mod Menu, or any other mod's config screen via Mod Menu).
  - **Toggle Setting** (SBE settings, selected vanilla options, and other mods' MidnightLib settings).
- **Visual Button Editor:** Open with `/sbe buttons`, the configurable keybind, or the config screen. Supports **Docked** (edge/row) and **Free** (corner-anchored) buttons with drag-and-drop placement, optional grid and alignment snapping, live previews, a sidebar for editing button properties, **Undo / Redo**, 5 button styles (**Vanilla**, **Slot**, **Flat Dark**, **Transparent**, and **Custom Color**) with adjustable sizes (icons grow with larger buttons), and **Dark**, **Light**, and **Transparent** menu themes (Transparent by default).
- **Icon Picker:** Pick from **SkyBlock items**, **Vanilla items**, **Custom PNG images** (drag-and-drop or icons folder), **player heads** (Base64, texture link, or `/give` command), or **Use Held Item**, with optional enchantment glint and leather armor dye colors. Includes smart search that understands short names like `aotv` or `hpb`, words in any order, missing spaces (`darkclaymore`), and small typos.
- **Presets, Islands & Menu Rules:** Create multiple presets, switch with `/sbe buttons preset <name>` or a button, assign presets to **SkyBlock islands** so they switch automatically when you warp, and restrict presets or individual buttons to specific SkyBlock islands or container menus (by title, listing recent open menus, with regular expression support).
- **Import, Export & Migration:** Share presets using `SBEBTN` codes, or import presets and configs from **Inventory Buttons**, **NEU**, and **Firmament** with a safety preview before importing. Existing setups from the **Inventory Buttons** mod are imported automatically on first start.

### Missing & Not-Maxed Enchantments

Appends missing enchantments and enchantments below their target max level directly to the item tooltip.

- **Display Modes:** Choose between **Compact Until Shift** (shows a summary line that expands when holding <kbd>Shift</kbd>), **Shift Only**, or **Always**.
- **Not-Maxed Target:** Compare against **Absolute Max** (including T6/T7 books) or **Enchantment Table Max**.
- **Exclusion Lists:** Hide specific enchantments from the missing list, the not-maxed list, or both.
- Enchantment data is loaded from a local cache and refreshed in the background from the NEU repository.

### Tooltip Scrolling

Scroll long item tooltips smoothly with your mouse wheel.

- **Smooth or Instant Scrolling:** Frame-rate-independent smooth scrolling by default (or switch to instant scrolling), with configurable scroll speed, inverted direction, and top-anchoring for tall tooltips.
- **Horizontal Scroll Mode:** Choose between **Ctrl + Scroll** (default, keeping <kbd>Shift</kbd> free for expanding Missing Enchantments), **Shift + Scroll**, **Native Only** (trackpad/tilt-wheel), or **Off**.
- **Scroll Priority Key:** Hold the **Tooltip Scroll Priority** key (<kbd>Left Alt</kbd> by default, rebindable in Controls) to prioritize scrolling the tooltip over scrollable screens.

### Fullbright

Adjustable **0–100%** fullbright without messing up Minecraft's normal brightness slider.

- **Shader Path (Default):** Uses a lightweight lightmap shader override that leaves your vanilla brightness setting untouched.
- **Iris & Gamma Fallback:** Automatically switches to gamma mode when Iris shaders are active (or if you prefer gamma mode in settings).
- Includes an optional keybind toggle (unbound by default).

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
| Tooltip Scroll Priority | <kbd>Left Alt</kbd> (rebindable) |
| Toggle Fullbright | Unbound by default (set in Controls) |
| Open Inventory Button Editor | Unbound by default (set in Controls) |
| Open settings | `/sbe` or `/skyblockenhancements` |
| Open settings (alias) | `/sbe config` or `/skyblockenhancements config` |
| Open Inventory Button Editor | `/sbe buttons` or `/sbe buttons edit` (also `/skyblockenhancements buttons`) |
| Switch Inventory Buttons preset | `/sbe buttons preset <name>` (also `/skyblockenhancements buttons preset <name>`) |

You can change keybinds in **Options → Controls → Key Binds** under **SkyBlock Enhancements**, and open the settings anytime through `/sbe` or [Mod Menu](https://modrinth.com/mod/modmenu).

## Installation

Client-side only. Putting it on a server does nothing.

You need [Fabric Loader](https://fabricmc.net/use/installer/) and [Fabric API](https://modrinth.com/mod/fabric-api). [Mod Menu](https://modrinth.com/mod/modmenu) is optional (and lets Inventory Buttons open other mods' config screens).

Drop Fabric API and the [latest SkyBlock Enhancements](https://modrinth.com/mod/skyblock-enhancements/versions) into your `mods` folder, and you are ready to play. MidnightLib and HM API are included in the mod, so you don't need to download them separately.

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
- [NotEnoughUpdates (NEU) Repository](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO): enchantment definitions used for Missing & Not-Maxed Enchantments.
- [Hypixel Public API](https://api.hypixel.net/): SkyBlock item definitions used in the Inventory Buttons icon picker.

**Inspiration & Acknowledgements**

- [NotEnoughUpdates (NEU)](https://github.com/NotEnoughUpdates/NotEnoughUpdates): created the original Inventory Buttons concept for Hypixel SkyBlock.
- [Inventory Buttons](https://github.com/afranz29/Inventory-Buttons) by afranz29: brought Inventory Buttons to modern Fabric and directly inspired this feature. SkyBlock Enhancements can import buttons from Inventory Buttons, and existing layouts are automatically imported on the first start if you previously used the mod.
- [Firmament](https://github.com/FirmamentMC/Firmament) by nea89o: modern SkyBlock mod inspired by NEU. You can also import buttons from Firmament into SkyBlock Enhancements.

Inventory Buttons in SkyBlock Enhancements was built to offer a more customizable option kept up to date with the latest Minecraft versions, while crediting the mods that inspired it and supporting importing existing layouts from all three.

package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.editor;

import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.LayoutSlots;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotBindVisibility;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotLineRenderer;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotLook;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotOverlayRenderer;
import com.github.kd_gaming1.skyblockenhancements.util.InventoryPlayer;
import com.github.kdgaming0.enhancedui.UiTheme;
import com.github.kdgaming0.enhancedui.widget.UiWidget;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The player's inventory with the locks and binds of the edited layout. A click locks a slot, dragging from one to
 * another binds them, and a right click removes binds.
 */
final class SlotPreview extends UiWidget {

    static final int W = 176;
    static final int H = 166;
    /** Without the part above the inventory slots, for small screens. */
    static final int SHORT_H = H - 76;

    private static final int EDGE = 4;
    private static final int NO_SLOT = -1;
    private static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/gui/container/inventory.png");

    /** What the preview reports. Slots are numbered like in {@link LayoutSlots}. */
    interface Listener {

        void onLock(int slot);

        void onBind(int slot, int other);

        void onUnbind(int slot);
    }

    private final SlotEditorSession session;
    private final Listener listener;
    /** By the number of the slot. */
    private final Map<Integer, Slot> slots = new TreeMap<>();
    private final int cut;
    private int highlighted = NO_SLOT;
    /** Where the mouse button was pressed, until it is released. */
    private int pressed = NO_SLOT;
    private int hovered = NO_SLOT;

    SlotPreview(UiTheme theme, int x, int y, boolean isShort, Component name, SlotEditorSession session, Listener listener) {
        super(theme, x, y, W, isShort ? SHORT_H : H, name);
        this.session = session;
        this.listener = listener;
        this.cut = H - getHeight();
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            for (Slot slot : player.inventoryMenu.slots) {
                int number = slot.getContainerSlot();
                if (slot.container instanceof Inventory && number < LayoutSlots.SLOTS && slot.y >= cut) {
                    slots.put(number, slot);
                }
            }
        }
        setSilent(); // Locks and binds have their own sounds.
        active = !session.isMakingLayout();
    }

    static ItemStack itemIn(int slot) {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null ? player.getInventory().getItem(slot) : ItemStack.EMPTY;
    }

    /** Shows the line of this inventory slot, and fades the others. -1 for none. */
    void highlight(int source) {
        highlighted = source;
    }

    /** Whether the mouse is held and has left the slot it was pressed on. */
    boolean isDragging() {
        return pressed != NO_SLOT && hovered != pressed;
    }

    /** The hotbar slot a bind would be made with if the mouse was released now, or -1. */
    int hotbarSlotToBind() {
        if (!isDragging() || hovered == NO_SLOT || !LayoutSlots.areOpposite(pressed, hovered)) {
            return NO_SLOT;
        }
        return LayoutSlots.isHotbar(pressed) ? pressed : hovered;
    }

    // ── Drawing ────────────────────────────────────────────────────────────────

    @Override
    protected void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        hovered = active && isMouseOver(mouseX, mouseY) ? slotAt(mouseX, mouseY) : NO_SLOT;
        renderInventory(graphics, mouseX, mouseY);

        SlotLook look = session.setup().look();
        LayoutSlots shown = session.shownSlots();
        long locks = session.shownLocks();
        slots.forEach((number, slot) -> {
            int x = x(slot);
            int y = y(slot);
            ItemStack item = slot.getItem();
            graphics.item(item, x, y);
            graphics.itemDecorations(font, item, x, y);
            boolean locked = (locks & (1L << number)) != 0;
            if (locked && look.tint()) {
                graphics.fill(x, y, x + 16, y + 16, look.tintColor());
            }
            renderOutline(graphics, look, shown, number, x, y);
            if (locked) {
                graphics.blitSprite(
                        GuiPipeline.TEXTURED, SlotOverlayRenderer.lockSprite(look.corner()), x, y, 16, 16);
            }
            if (number == hovered) {
                graphics.fill(x, y, x + 16, y + 16, UiTheme.SLOT_HOVER_FILL);
            }
        });
        renderLines(graphics, look, shown);
        renderDrag(graphics, look, mouseX, mouseY);
    }

    private void renderInventory(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int x = getX();
        int y = getY();
        blit(graphics, x, y, 0, EDGE);
        blit(graphics, x, y + EDGE, cut + EDGE, getHeight() - EDGE);
        if (cut == 0) {
            InventoryPlayer.draw(graphics, x, y, mouseX, mouseY);
        }
    }

    private static void blit(GuiGraphicsExtractor graphics, int x, int y, int v, int h) {
        graphics.blit(GuiPipeline.TEXTURED, TEXTURE, x, y, 0f, (float) v, W, h, 256, 256);
    }

    private void renderOutline(
            GuiGraphicsExtractor graphics, SlotLook look, LayoutSlots shown, int number, int x, int y) {
        if (number == pressed) {
            graphics.outline(x, y, 16, 16, argb(SlotOverlayRenderer.LINE_ALPHA_FULL, SlotOverlayRenderer.PENDING_RGB));
            return;
        }
        if (number == hovered && hotbarSlotToBind() != NO_SLOT) {
            graphics.outline(
                    x, y, 16, 16, argb(SlotOverlayRenderer.LINE_ALPHA_FULL, SlotOverlayRenderer.VALID_TARGET_RGB));
            return;
        }
        boolean isSource = shown.binds().containsKey(number);
        if (isSource || shown.binds().containsValue(number)) {
            // Still there if it is off in the game, so that the binds can be edited.
            int color = SlotOverlayRenderer.withRarity(
                    isSource ? look.sourceColor() : look.targetColor(), itemIn(number), look.matchRarity());
            boolean faded = look.outlines() == SlotBindVisibility.HIDDEN;
            graphics.outline(x, y, 16, 16, faded ? SlotOverlayRenderer.dimmed(color) : color);
        }
    }

    private void renderLines(GuiGraphicsExtractor graphics, SlotLook look, LayoutSlots shown) {
        int focus = highlighted != NO_SLOT ? highlighted : hovered;
        boolean hasFocus = shown.binds().containsKey(focus) || shown.binds().containsValue(focus);
        for (boolean focused : new boolean[] {false, true}) { // Those in focus are drawn last.
            shown.binds().forEach((source, hotbar) -> {
                boolean inFocus = source == focus || hotbar == focus;
                Slot from = slots.get(source);
                Slot to = slots.get(hotbar);
                if (inFocus != focused || from == null || to == null) {
                    return;
                }
                boolean faded = isDragging()
                        || (hasFocus ? !inFocus : look.lines() == SlotBindVisibility.HIDDEN);
                boolean match = look.matchRarity();
                int fromColor = look.gradient()
                        ? SlotOverlayRenderer.withRarity(look.sourceColor(), from.getItem(), match)
                        : SlotOverlayRenderer.lineColor(look.lineColor(), from.getItem(), to.getItem(), match);
                int toColor = look.gradient()
                        ? SlotOverlayRenderer.withRarity(look.targetColor(), to.getItem(), match)
                        : fromColor;
                SlotLineRenderer.drawSlotToSlot(graphics, x(from), y(from), x(to), y(to),
                        faded ? SlotOverlayRenderer.dimmed(fromColor) : fromColor,
                        faded ? SlotOverlayRenderer.dimmed(toColor) : toColor,
                        look.lineShape());
            });
        }
    }

    private void renderDrag(GuiGraphicsExtractor graphics, SlotLook look, int mouseX, int mouseY) {
        Slot from = slots.get(pressed);
        if (from == null || !isDragging()) {
            return;
        }
        if (hotbarSlotToBind() != NO_SLOT) {
            Slot to = slots.get(hovered);
            int color = argb(SlotOverlayRenderer.LINE_ALPHA_FULL, SlotOverlayRenderer.VALID_TARGET_RGB);
            SlotLineRenderer.drawSlotToSlot(
                    graphics, x(from), y(from), x(to), y(to), color, color, look.lineShape());
        } else {
            SlotLineRenderer.drawSlotToPoint(graphics, x(from), y(from), mouseX, mouseY,
                    argb(SlotOverlayRenderer.LINE_ALPHA_FULL, SlotOverlayRenderer.PENDING_RGB), look.lineShape());
        }
    }

    private static int argb(int alpha, int rgb) {
        return alpha << 24 | rgb & 0xFFFFFF;
    }

    private int x(Slot slot) {
        return getX() + slot.x;
    }

    private int y(Slot slot) {
        return getY() + slot.y - cut;
    }

    // ── Input ──────────────────────────────────────────────────────────────────

    private int slotAt(double mouseX, double mouseY) {
        for (Map.Entry<Integer, Slot> entry : slots.entrySet()) {
            double x = mouseX - x(entry.getValue());
            double y = mouseY - y(entry.getValue());
            if (x >= -1 && x < 17 && y >= -1 && y < 17) {
                return entry.getKey();
            }
        }
        return NO_SLOT;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (active && event.button() == InputConstants.MOUSE_BUTTON_RIGHT && isMouseOver(event.x(), event.y())) {
            int slot = slotAt(event.x(), event.y());
            if (pressed == NO_SLOT && slot != NO_SLOT) {
                listener.onUnbind(slot);
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        pressed = slotAt(event.x(), event.y());
        hovered = pressed;
    }

    @Override
    public void onRelease(MouseButtonEvent event) {
        int from = pressed;
        pressed = NO_SLOT; // First, since the listener rebuilds the widgets.
        if (from == NO_SLOT) {
            return;
        }
        int to = slotAt(event.x(), event.y());
        if (to == from) {
            listener.onLock(from);
        } else if (to != NO_SLOT) {
            listener.onBind(from, to);
        }
    }

    @Override
    public boolean cancelDrag() {
        boolean wasPressed = pressed != NO_SLOT;
        pressed = NO_SLOT;
        return wasPressed;
    }

    /** Only a focused widget is told that the mouse was released. */
    @Override
    public boolean shouldTakeFocusAfterInteraction() {
        return true;
    }

    /** It only works with the mouse, so Tab goes past it. In the inventory the Slot Edit key does the same. */
    @Override
    public ComponentPath nextFocusPath(FocusNavigationEvent event) {
        return null;
    }
}

package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotLinePath.Section;
import com.github.kd_gaming1.skyblockenhancements.mixin.slotmanage.GuiGraphicsAccessor;
import com.mojang.blaze3d.vertex.VertexConsumer;
//? if <26.4 {
/*import com.mojang.renderpearl.api.pipeline.RenderPipeline;
*///?}
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

/**
 * Draws the lines between slots with a slight shadow, so that they can also be seen on bright items. They end at the
 * edges of the slots, to not cover the items in them.
 */
public final class SlotLineRenderer {

    private static final float MAX_SHADOW_OFFSET = 1f;

    private SlotLineRenderer() {}

    /** Between two slots at these positions, which are those of their items. The color fades if there are two. */
    public static void drawSlotToSlot(
            GuiGraphicsExtractor graphics,
            int srcX, int srcY,
            int dstX, int dstY,
            int srcColor, int dstColor,
            SlotLineShape shape) {
        SlotLinePath path = SlotLinePath.between(srcX, srcY, dstX, dstY, shape, srcColor != dstColor);
        draw(graphics, path, srcColor, dstColor, shape);
    }

    /** From a slot to any point, such as the mouse. */
    public static void drawSlotToPoint(
            GuiGraphicsExtractor graphics,
            int srcX, int srcY,
            int targetX, int targetY,
            int color,
            SlotLineShape shape) {
        draw(graphics, SlotLinePath.toPoint(srcX, srcY, targetX, targetY), color, color, shape);
    }

    private static void draw(
            GuiGraphicsExtractor graphics, SlotLinePath path, int srcColor, int dstColor, SlotLineShape shape) {
        // Anything thinner than a pixel of the screen would have holes.
        float width = Math.max(shape.width(), 1f / Minecraft.getInstance().getWindow().getGuiScale());
        List<List<Section>> strips = path.strips(shape, width);
        if (strips.isEmpty()) {
            return;
        }
        Matrix3x2f pose = new Matrix3x2f(graphics.pose());
        float shadowOffset = Math.min(MAX_SHADOW_OFFSET, width); // Without a gap next to a thin line.
        ((GuiGraphicsAccessor) graphics).sbe$getGuiRenderState().addGuiElement(
                new Line(pose, strips, srcColor, dstColor, shadowOffset, boundsOf(strips).transformMaxBounds(pose)));
    }

    private static ScreenRectangle boundsOf(List<List<Section>> strips) {
        float minX = Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        for (List<Section> strip : strips) {
            for (Section section : strip) {
                minX = Math.min(minX, Math.min(section.leftX(), section.rightX()));
                minY = Math.min(minY, Math.min(section.leftY(), section.rightY()));
                maxX = Math.max(maxX, Math.max(section.leftX(), section.rightX()));
                maxY = Math.max(maxY, Math.max(section.leftY(), section.rightY()));
            }
        }
        int x = (int) Math.floor(minX);
        int y = (int) Math.floor(minY);
        return new ScreenRectangle(
                x,
                y,
                (int) Math.ceil(maxX + MAX_SHADOW_OFFSET) - x,
                (int) Math.ceil(maxY + MAX_SHADOW_OFFSET) - y);
    }

    /** The color between two others. Mixed by brightness, as the middle would be too dark otherwise. */
    static int mix(int from, int to, float progress) {
        if (from == to) {
            return from;
        }
        int alpha = Math.round((from >>> 24) + ((to >>> 24) - (from >>> 24)) * progress);
        return alpha << 24
                | mixChannel(from >> 16 & 0xFF, to >> 16 & 0xFF, progress) << 16
                | mixChannel(from >> 8 & 0xFF, to >> 8 & 0xFF, progress) << 8
                | mixChannel(from & 0xFF, to & 0xFF, progress);
    }

    private static int mixChannel(int from, int to, float progress) {
        return (int) Math.round(Math.sqrt(from * from + (to * to - from * from) * (double) progress));
    }

    private static int shadowOf(int argb) {
        return (argb >>> 24) * 70 / 255 << 24;
    }

    /** One line as a single element, since separate pieces would overlap where they meet. */
    private record Line(
            Matrix3x2fc pose,
            List<List<Section>> strips,
            int srcColor,
            int dstColor,
            float shadowOffset,
            ScreenRectangle bounds)
            implements GuiElementRenderState {

        @Override
        public void buildVertices(VertexConsumer vertices) {
            for (List<Section> strip : strips) {
                addStrip(vertices, strip, true);
            }
            for (List<Section> strip : strips) {
                addStrip(vertices, strip, false);
            }
        }

        private void addStrip(VertexConsumer vertices, List<Section> strip, boolean shadow) {
            for (int i = 1; i < strip.size(); i++) {
                Section from = strip.get(i - 1);
                Section to = strip.get(i);
                // The same way around as vanilla's rectangles.
                addVertex(vertices, from.leftX(), from.leftY(), from.progress(), shadow);
                addVertex(vertices, from.rightX(), from.rightY(), from.progress(), shadow);
                addVertex(vertices, to.rightX(), to.rightY(), to.progress(), shadow);
                addVertex(vertices, to.leftX(), to.leftY(), to.progress(), shadow);
            }
        }

        private void addVertex(VertexConsumer vertices, float x, float y, float progress, boolean shadow) {
            int color = mix(srcColor, dstColor, progress);
            float offset = shadow ? shadowOffset : 0;
            vertices.addVertexWith2DPose(pose, x + offset, y + offset).setColor(shadow ? shadowOf(color) : color);
        }

        //? if >=26.4 {
        @Override
        public GuiPipeline pipeline() {
            return GuiPipeline.DEFAULT;
        }
        //?} else {
        /*@Override
        public RenderPipeline pipeline() {
            return RenderPipelines.GUI;
        }
        *///?}

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.noTexture();
        }

        @Override
        public ScreenRectangle scissorArea() {
            return null;
        }
    }
}

package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

import java.util.ArrayList;
import java.util.List;

/** Where a line between two slots goes, and the strips to draw for it. Has nothing from Minecraft, for the tests. */
final class SlotLinePath {

    private static final float HALF_SLOT = 8f;
    /** Enough for a curve to look round, and for a gradient to be smooth. Anything else is a single piece. */
    private static final int STEPS = 24;
    private static final float MIN_LENGTH = 0.5f;

    record Point(float x, float y) {}

    /** Both sides of the line at one place. {@code progress} is 0 at the start of the line and 1 at its end. */
    record Section(float leftX, float leftY, float rightX, float rightY, float progress) {}

    private final List<Point> points;
    private final float[] distances;

    private SlotLinePath(List<Point> points) {
        this.points = points;
        this.distances = new float[points.size()];
        for (int i = 1; i < distances.length; i++) {
            Point from = points.get(i - 1);
            Point to = points.get(i);
            distances[i] = distances[i - 1] + (float) Math.hypot(to.x() - from.x(), to.y() - from.y());
        }
    }

    /** Between the edges of two slots, from their top left corners. {@code fades} is for a line with two colors. */
    static SlotLinePath between(float x0, float y0, float x1, float y1, SlotLineShape shape, boolean fades) {
        float centerX0 = x0 + HALF_SLOT;
        float centerX1 = x1 + HALF_SLOT;
        if (shape.style() == SlotBindLineStyle.CURVED && Math.abs(y1 - y0) >= 2 * HALF_SLOT) {
            float down = Math.signum(y1 - y0);
            return curve(
                    new Point(centerX0, y0 + HALF_SLOT + down * HALF_SLOT),
                    new Point(centerX1, y1 + HALF_SLOT - down * HALF_SLOT));
        }
        Point from = new Point(centerX0, y0 + HALF_SLOT);
        Point to = new Point(centerX1, y1 + HALF_SLOT);
        return straight(edgeTowards(from, to), edgeTowards(to, from), fades ? STEPS : 1);
    }

    /** Straight from the edge of a slot to a point outside it. */
    static SlotLinePath toPoint(float x0, float y0, float x1, float y1) {
        Point from = new Point(x0 + HALF_SLOT, y0 + HALF_SLOT);
        Point to = new Point(x1, y1);
        if (Math.abs(to.x() - from.x()) <= HALF_SLOT && Math.abs(to.y() - from.y()) <= HALF_SLOT) {
            return new SlotLinePath(List.of(from));
        }
        return straight(edgeTowards(from, to), to, 1);
    }

    private static Point edgeTowards(Point center, Point other) {
        float dx = other.x() - center.x();
        float dy = other.y() - center.y();
        float longest = Math.max(Math.abs(dx), Math.abs(dy));
        float scale = longest > 0 ? HALF_SLOT / longest : 0;
        return new Point(center.x() + dx * scale, center.y() + dy * scale);
    }

    private static SlotLinePath straight(Point from, Point to, int steps) {
        List<Point> points = new ArrayList<>();
        for (int i = 0; i <= steps; i++) {
            float t = (float) i / steps;
            points.add(new Point(mix(from.x(), to.x(), t), mix(from.y(), to.y(), t)));
        }
        return new SlotLinePath(points);
    }

    /** Leaves and arrives vertically. */
    private static SlotLinePath curve(Point from, Point to) {
        float height = to.y() - from.y();
        // Between rows that are next to each other there is little room to turn, so it bends into the slots a bit.
        float room = Math.min(HALF_SLOT, Math.abs(to.x() - from.x()) / 4);
        float bend = Math.signum(height) * Math.max(Math.abs(height) * 0.6f, room);
        List<Point> points = new ArrayList<>();
        for (int i = 0; i <= STEPS; i++) {
            float t = (float) i / STEPS;
            float u = 1 - t;
            float atStart = u * u * (1 + 2 * t); // The weight of the start and its handle, which have the same x.
            points.add(new Point(
                    from.x() * atStart + to.x() * (1 - atStart),
                    from.y() * atStart + to.y() * (1 - atStart) + 3 * bend * (u * u * t - u * t * t)));
        }
        return new SlotLinePath(points);
    }

    private float length() {
        return distances[distances.length - 1];
    }

    /**
     * One strip for the whole line, or for each dash. Both ends of the line always have a whole dash. {@code width} can
     * be more than that of the shape.
     */
    List<List<Section>> strips(SlotLineShape shape, float width) {
        float length = length();
        if (length < MIN_LENGTH) {
            return List.of();
        }
        if (!shape.dashed()) {
            return List.of(strip(0, length, width));
        }
        float dash = shape.dashLength();
        float gap = Math.max(2f, dash * 0.6f);
        int count = Math.max(1, Math.round((length + gap) / (dash + gap)));
        float scale = length / (count * dash + (count - 1) * gap);
        List<List<Section>> strips = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            float start = i * (dash + gap) * scale;
            strips.add(strip(start, Math.min(length, start + dash * scale), width));
        }
        return strips;
    }

    private List<Section> strip(float start, float end, float width) {
        List<Section> sections = new ArrayList<>();
        sections.add(sectionAt(start, width));
        for (float distance : distances) {
            if (distance > start && distance < end) {
                sections.add(sectionAt(distance, width));
            }
        }
        sections.add(sectionAt(end, width));
        return sections;
    }

    private Section sectionAt(float distance, float width) {
        int next = 1;
        while (next < distances.length - 1 && distances[next] < distance) {
            next++;
        }
        float step = distances[next] - distances[next - 1];
        float t = step > 0 ? Math.clamp((distance - distances[next - 1]) / step, 0f, 1f) : 0;
        Point from = points.get(next - 1);
        Point to = points.get(next);
        Point before = directionAt(next - 1);
        Point after = directionAt(next);
        float dirX = mix(before.x(), after.x(), t);
        float dirY = mix(before.y(), after.y(), t);
        float half = width / 2 / Math.max(1e-4f, (float) Math.hypot(dirX, dirY));
        float x = mix(from.x(), to.x(), t);
        float y = mix(from.y(), to.y(), t);
        return new Section(
                x + dirY * half, y - dirX * half, x - dirY * half, y + dirX * half, distance / length());
    }

    /** Of both pieces that meet at this point, so that the strip has no gaps there. */
    private Point directionAt(int index) {
        Point from = points.get(Math.max(0, index - 1));
        Point to = points.get(Math.min(points.size() - 1, index + 1));
        float dx = to.x() - from.x();
        float dy = to.y() - from.y();
        float length = Math.max(1e-4f, (float) Math.hypot(dx, dy));
        return new Point(dx / length, dy / length);
    }

    private static float mix(float from, float to, float t) {
        return from + (to - from) * t;
    }
}

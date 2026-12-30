package vorga.phazeclient.util;

import com.sun.management.ThreadMXBean;
import vorga.phazeclient.util.HitboxStyleCache.DrawStyle;
import net.minecraft.client.render.*;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import vorga.phazeclient.api.system.render.Render3DUtil;
import net.minecraft.util.math.Box;

import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.Locale;

public final class HitboxPerformanceBench {
    private static volatile long sink;
    private static final int FRAMES = Integer.getInteger("phaze.bench.frames", 10_000);

    public static void main(String[] args) {
        System.out.println("Current CPU path only; cached styles and native primary-box buffered geometry. No full entity draw, GPU or FPS claim.");
        HitboxRenderStats.setEnabled(false);
        for (int count : new int[]{1, 10, 50}) {
            for (boolean filled : new boolean[]{false, true}) {
                try (Work work = new Work(count, filled)) {
                    benchmark(count + " entities, " + (filled ? "fill+outline" : "outline") + ", style lookup", work::styles);
                    benchmark(count + " entities, " + (filled ? "fill+outline" : "outline") + ", native buffered box", work::boxes);
                }
            }
        }
        if (sink == 0) throw new AssertionError("Benchmark output must be consumed");
    }

    private static void benchmark(String name, Runnable work) {
        for (int i = 0; i < FRAMES; i++) work.run();
        double[] nanos = new double[7], bytes = new double[7];
        var bean = ManagementFactory.getThreadMXBean();
        ThreadMXBean memory = bean instanceof ThreadMXBean supported && supported.isThreadAllocatedMemorySupported() ? supported : null;
        if (memory != null && !memory.isThreadAllocatedMemoryEnabled()) memory.setThreadAllocatedMemoryEnabled(true);
        long thread = Thread.currentThread().threadId();
        for (int round = 0; round < nanos.length; round++) {
            long allocated = memory == null ? 0 : memory.getThreadAllocatedBytes(thread);
            long start = System.nanoTime();
            for (int i = 0; i < FRAMES; i++) work.run();
            nanos[round] = (System.nanoTime() - start) / (double) FRAMES;
            bytes[round] = memory == null ? Double.NaN : (memory.getThreadAllocatedBytes(thread) - allocated) / (double) FRAMES;
        }
        Arrays.sort(nanos);
        Arrays.sort(bytes);
        System.out.printf(Locale.ROOT, "%s: %.1f ns/frame, %.1f B/frame%n", name, nanos[3], bytes[3]);
    }

    private static final class Work implements AutoCloseable {
        private final HitboxStyleCache styles = new HitboxStyleCache();
        private final Box[] boxes;
        private final DrawStyle[] retainedStyles;
        private final boolean filled;
        private final BufferAllocator fills = new BufferAllocator(65536), lines = new BufferAllocator(65536);
        private final MatrixStack matrices = new MatrixStack();
        Work(int count, boolean filled) {
            this.filled = filled; boxes = new Box[count]; retainedStyles = new DrawStyle[count];
            for (int i = 0; i < count; i++) boxes[i] = new Box(i - .3, 64, -12.3, i + .3, 65.8, -11.7);
        }
        void styles() {
            for (int i = 0; i < boxes.length; i++) retainedStyles[i] = style(i);
            sink += retainedStyles[0].stroke();
        }
        void boxes() {
            BufferBuilder outline = new BufferBuilder(lines, VertexFormat.DrawMode.LINES, VertexFormats.LINES);
            BufferBuilder fill = filled ? new BufferBuilder(fills, VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR) : null;
            try {
                for (int i = 0; i < boxes.length; i++) {
                    DrawStyle style = style(i);
                    if (fill != null) Render3DUtil.vertexBoxFill(matrices, fill, boxes[i], style.stroke(), .3F);
                    Render3DUtil.vertexBoxOutline(matrices.peek().getPositionMatrix(), outline, (float) boxes[i].minX, (float) boxes[i].minY, (float) boxes[i].minZ, (float) boxes[i].maxX, (float) boxes[i].maxY, (float) boxes[i].maxZ, style.stroke(), style.strokeWidth());
                }
                try (BuiltBuffer built = outline.end()) { sink += built.getDrawParameters().vertexCount(); }
                if (fill != null) try (BuiltBuffer built = fill.end()) { sink += built.getDrawParameters().vertexCount(); }
            } finally { fills.clear(); lines.clear(); }
        }
        private DrawStyle style(int entity) { return styles.get(entity == 0, entity == 0 ? 0xFFFF3030 : -1, 1.5F, filled, .3F); }
        @Override public void close() { fills.close(); lines.close(); }
    }
}

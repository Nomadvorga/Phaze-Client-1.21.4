package vorga.phazeclient.implement.features.modules.trajectory;

import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormatElement;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteOrder;

final class PredictionLineBuffer {
    private static final VertexFormat FORMAT = VertexFormats.LINES;
    private static final int STRIDE = FORMAT.getVertexSizeByte();
    private static final int COLOR = FORMAT.getOffset(VertexFormatElement.COLOR);
    private static final int NORMAL = FORMAT.getOffset(VertexFormatElement.NORMAL);
    
    private static final boolean LITTLE_ENDIAN = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN;
    private final BufferAllocator allocator;
    private int vertices;

    static {
        if (STRIDE != 20 || FORMAT.getOffset(VertexFormatElement.POSITION) != 0 || COLOR != 12 || NORMAL != 16)
            throw new IllegalStateException("Unexpected vanilla prediction line vertex layout");
    }

    PredictionLineBuffer(BufferAllocator allocator) { this.allocator = allocator; }

    void segment(float x, float y, float z, float ex, float ey, float ez,
                 int startColor, int endColor, float nx, float ny, float nz, float width) {
        long start = allocator.allocate(STRIDE * 4);
        byte normalX = normal(nx), normalY = normal(ny), normalZ = normal(nz);
        vertex(start, x, y, z, startColor, normalX, normalY, normalZ, width);
        MemoryUtil.memCopy(start, start + STRIDE, STRIDE);
        long end = start + STRIDE * 2L;
        vertex(end, ex, ey, ez, endColor, normalX, normalY, normalZ, width);
        MemoryUtil.memCopy(end, end + STRIDE, STRIDE);
        vertices += 4;
    }

    private static void vertex(long address, float x, float y, float z, int color, byte nx, byte ny, byte nz, float width) {
        MemoryUtil.memPutFloat(address, x);
        MemoryUtil.memPutFloat(address + 4, y);
        MemoryUtil.memPutFloat(address + 8, z);
        int rgba = ColorHelper.toAbgr(color);
        MemoryUtil.memPutInt(address + COLOR, LITTLE_ENDIAN ? rgba : Integer.reverseBytes(rgba));
        MemoryUtil.memPutByte(address + NORMAL, nx);
        MemoryUtil.memPutByte(address + NORMAL + 1, ny);
        MemoryUtil.memPutByte(address + NORMAL + 2, nz);
        MemoryUtil.memPutByte(address + 19, (byte) 0);
    }

    private static byte normal(float value) {
        return (byte) ((int) (MathHelper.clamp(value, -1, 1) * 127) & 255);
    }

    BuiltBuffer end() {
        if (vertices == 0) return null;
        var allocated = allocator.getAllocated();
        if (allocated == null) return null;
        return new BuiltBuffer(allocated, new BuiltBuffer.DrawParameters(FORMAT, vertices,
                VertexFormat.DrawMode.LINES.getIndexCount(vertices), VertexFormat.DrawMode.LINES,
                VertexFormat.IndexType.smallestFor(vertices)));
    }
}

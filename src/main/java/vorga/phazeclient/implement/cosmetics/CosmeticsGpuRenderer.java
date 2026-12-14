package vorga.phazeclient.implement.cosmetics;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Defines;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.ShaderProgramKey;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormatElement;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.ColorHelper;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.lwjgl.opengl.ARBInstancedArrays;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL13C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL31C;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.opengl.GL42C;
import org.lwjgl.system.MemoryUtil;
import vorga.phazeclient.api.system.render.IrisCompat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One immutable mesh per model/material and one shared stream of independent bone matrices. */
final class CosmeticsGpuRenderer {
    private static final String[] ATTRIBUTES = {"Position", "UV0", "Normal", "BoneIndex",
            "InstanceColor", "InstanceLight", "InstanceOverlay", "PaletteOffset"};
    private static final ShaderProgramKey SHADER = new ShaderProgramKey(
            Identifier.of("phaze", "core/cosmetics_instanced"), attributeFormat(), Defines.EMPTY);
    private static final int INSTANCE_BYTES = 16;
    private static final int BONE_BYTES = 96;
    private static final int VERTEX_BYTES = 36;
    private static final Map<RenderLayer, Consumer> CONSUMERS = new LinkedHashMap<>();
    private static final Map<Object, Mesh> MESHES = new IdentityHashMap<>();
    private static final Map<MeshKey, Mesh> SHARED = new HashMap<>();
    private static final int RING_SIZE = 3;
    private static final BoneStream BONES = new BoneStream();
    private static final InstanceStream INSTANCES = new InstanceStream();
    private static boolean baseInstance;
    private static boolean enabled = !Boolean.getBoolean("phaze.cosmetics.cpu");
    private static boolean available;
    private static ShaderProgram paletteShader;
    private static int paletteUniform, paletteLimit;
    private static long instances, draws, uploadBytes, uploads;
    private static final boolean PROFILE = Boolean.getBoolean("phaze.cosmetics.performance");
    private static long uploadNanos;

    private CosmeticsGpuRenderer() { }

    private static VertexFormat attributeFormat() {
        var builder = VertexFormat.builder();
        for (String name : ATTRIBUTES) builder.add(name, VertexFormatElement.POSITION);
        return builder.build();
    }

    static void begin() {
        available = false;
        if (!enabled || IrisCompat.isShaderPackInUse()) return;
        var caps = GL.getCapabilities();
        if (!caps.OpenGL31 || (!caps.OpenGL33 && !caps.GL_ARB_instanced_arrays)) return;
        // Minecraft can request an older context even on drivers exposing base-instance draws.
        baseInstance = caps.OpenGL42 || caps.GL_ARB_base_instance;
        if (paletteLimit == 0) paletteLimit = (int) Math.min(8L * 1024 * 1024,
                (long) GL11C.glGetInteger(GL31C.GL_MAX_TEXTURE_BUFFER_SIZE) * 16);
        ShaderProgram previous = RenderSystem.getShader();
        try {
            available = RenderSystem.setShader(SHADER) != null;
        } finally {
            RenderSystem.setShader(previous);
        }
    }

    static VertexConsumer consumer(RenderLayer layer) {
        return available && (long) BONES.used + BONE_BYTES <= paletteLimit
                ? CONSUMERS.computeIfAbsent(layer, Consumer::new) : null;
    }

    static void draw() {
        available = false;
        if (BONES.used == 0) return;
        ShaderProgram previous = RenderSystem.getShader();
        int activeTexture = GL11C.glGetInteger(GL13C.GL_ACTIVE_TEXTURE);
        int previousBoneBuffer = GL11C.glGetInteger(GL31C.GL_TEXTURE_BUFFER);
        GlStateManager._activeTexture(GL13C.GL_TEXTURE3);
        int previousBoneTexture = GL11C.glGetInteger(GL31C.GL_TEXTURE_BINDING_BUFFER);
        GlStateManager._activeTexture(activeTexture);
        try {
            long started = PROFILE ? System.nanoTime() : 0;
            BONES.upload();
            if (baseInstance) INSTANCES.upload();
            if (PROFILE) uploadNanos += System.nanoTime() - started;
            for (Consumer consumer : CONSUMERS.values()) {
                if (!consumer.pending) continue;
                consumer.layer.startDrawing();
                ShaderProgram shader = RenderSystem.setShader(SHADER);
                try {
                    BufferRenderer.resetCurrentVertexBuffer();
                    shader.initializeUniforms(VertexFormat.DrawMode.QUADS, RenderSystem.getModelViewMatrix(),
                            RenderSystem.getProjectionMatrix(), MinecraftClient.getInstance().getWindow());
                    shader.bind();
                    GlStateManager._activeTexture(GL13C.GL_TEXTURE3);
                    GL11C.glBindTexture(GL31C.GL_TEXTURE_BUFFER, BONES.texture);
                    if (paletteShader != shader) {
                        paletteShader = shader;
                        paletteUniform = GL20C.glGetUniformLocation(shader.getGlRef(), "BoneData");
                    }
                    GL20C.glUniform1i(paletteUniform, 3);
                    for (int i = 0; i < consumer.meshes.size(); i++) {
                        Mesh mesh = consumer.meshes.get(i);
                        if (mesh.count == 0) continue;
                        GlStateManager._glBindVertexArray(mesh.vao);
                        if (baseInstance) {
                            GL42C.glDrawElementsInstancedBaseInstance(GL11C.GL_TRIANGLES, mesh.indices,
                                    mesh.indexType, 0L, mesh.count, mesh.firstInstance);
                        } else {
                            uploadInstances(mesh.instanceBuffer, mesh.data, mesh.count);
                            GL31C.glDrawElementsInstanced(GL11C.GL_TRIANGLES, mesh.indices, mesh.indexType, 0L, mesh.count);
                        }
                        draws++;
                    }
                    shader.unbind();
                } finally {
                    GlStateManager._glBindVertexArray(0);
                    consumer.layer.endDrawing();
                }
            }
        } finally {
            BONES.used = 0;
            BONES.instanceCount = 0;
            for (Consumer consumer : CONSUMERS.values()) if (consumer.pending) {
                consumer.pending = false;
                for (int i = 0; i < consumer.meshes.size(); i++) consumer.meshes.get(i).count = 0;
            }
            GlStateManager._glBindBuffer(GL31C.GL_TEXTURE_BUFFER, previousBoneBuffer);
            GlStateManager._activeTexture(GL13C.GL_TEXTURE3);
            GL11C.glBindTexture(GL31C.GL_TEXTURE_BUFFER, previousBoneTexture);
            GlStateManager._activeTexture(activeTexture);
            RenderSystem.setShader(previous);
        }
    }

    static void release(Object geometry) {
        // Prewarmed CPU models may be discarded by their worker and never own GL resources.
        if (!RenderSystem.isOnRenderThread()) return;
        Mesh mesh = MESHES.remove(geometry);
        if (mesh != null) {
            Consumer consumer = CONSUMERS.get(mesh.layer);
            if (--mesh.references != 0) return;
            if (mesh.key != null) SHARED.remove(mesh.key);
            consumer.meshes.remove(mesh);
            if (consumer.meshes.isEmpty()) CONSUMERS.remove(mesh.layer);
            mesh.close();
        }
    }

    static void clear() {
        available = false;
        for (Consumer consumer : CONSUMERS.values()) for (Mesh mesh : consumer.meshes) mesh.close();
        SHARED.clear();
        MESHES.clear();
        CONSUMERS.clear();
        BONES.close();
        INSTANCES.close();
        paletteShader = null;
        paletteLimit = 0;
    }

    static final class Consumer implements VertexConsumer, CosmeticsBatchWriter {
        private final RenderLayer layer;
        private final List<Mesh> meshes = new ArrayList<>();
        private boolean pending;
        private Consumer(RenderLayer layer) { this.layer = layer; }

        Mesh beginModel(List<BlockbenchWingModel.GeometryBatch> batches, int light, int color) {
            if ((long) BONES.used + BONE_BYTES > paletteLimit) return null;
            Mesh mesh = MESHES.get(batches);
            if (mesh == null) {
                // Identity lookup stays O(1) on hot frames. Only compare contents on first use.
                MeshKey key = new MeshKey(layer, batches);
                mesh = SHARED.get(key);
                if (mesh == null) {
                    mesh = new Mesh(layer, batches);
                    mesh.key = key;
                    SHARED.put(key, mesh);
                    meshes.add(mesh);
                } else mesh.references++;
                MESHES.put(batches, mesh);
            }
            if ((long) BONES.used + (long) mesh.bones.size() * BONE_BYTES > paletteLimit) return null;
            mesh.begin(light, color);
            pending = true;
            return mesh;
        }

        @Override public boolean phaze$writeCosmetics(float[] quads, MatrixStack.Entry transform, int light, int color) {
            if ((long) BONES.used + BONE_BYTES > paletteLimit) return false;
            Mesh mesh = MESHES.get(quads);
            if (mesh == null) {
                mesh = new Mesh(layer, List.of(new BlockbenchWingModel.GeometryBatch(List.of(), 0, quads)));
                MESHES.put(quads, mesh);
                meshes.add(mesh);
            }
            mesh.begin(light, color);
            pending = true;
            mesh.bone(0, transform, 0);
            return true;
        }
        @Override public VertexConsumer vertex(float x, float y, float z) { throw new UnsupportedOperationException(); }
        @Override public VertexConsumer color(int r, int g, int b, int a) { throw new UnsupportedOperationException(); }
        @Override public VertexConsumer texture(float u, float v) { throw new UnsupportedOperationException(); }
        @Override public VertexConsumer overlay(int u, int v) { throw new UnsupportedOperationException(); }
        @Override public VertexConsumer light(int u, int v) { throw new UnsupportedOperationException(); }
        @Override public VertexConsumer normal(float x, float y, float z) { throw new UnsupportedOperationException(); }
    }

    private record MeshKey(RenderLayer layer, List<BlockbenchWingModel.GeometryBatch> parts) {
        @Override public int hashCode() {
            int hash = layer.hashCode();
            for (var part : parts) hash = 31 * hash + java.util.Arrays.hashCode(part.vertices());
            return hash;
        }

        @Override public boolean equals(Object other) {
            if (!(other instanceof MeshKey key) || key.layer != layer || key.parts.size() != parts.size()) return false;
            for (int i = 0; i < parts.size(); i++) {
                var a = parts.get(i);
                var b = key.parts.get(i);
                if (a.detailSize() != b.detailSize() || !a.parents().equals(b.parents())
                        || !java.util.Arrays.equals(a.vertices(), b.vertices())) return false;
            }
            return true;
        }
    }

    static final class Mesh {
        private MeshKey key;
        private int references = 1;
        final int[] boneParts;
        private final RenderLayer layer;
        private final int vao, vertices, elements, instanceBuffer, indices, indexType;
        final List<BlockbenchWingModel.GeometryBatch> bones;
        private long data;
        private int paletteStart;
        private int capacity, count, firstInstance;

        private Mesh(RenderLayer layer, List<BlockbenchWingModel.GeometryBatch> batches) {
            this.layer = layer;
            var boneIds = new HashMap<List<?>, Integer>();
            List<BlockbenchWingModel.GeometryBatch> uniqueBones = new ArrayList<>();
            int[] vertexBones = new int[batches.size()];
            for (int batch = 0; batch < batches.size(); batch++) {
                var geometry = batches.get(batch);
                Integer bone = boneIds.get(geometry.parents());
                if (bone == null) {
                    bone = uniqueBones.size();
                    boneIds.put(geometry.parents(), bone);
                    uniqueBones.add(geometry);
                }
                vertexBones[batch] = bone;
            }
            bones = List.copyOf(uniqueBones);
            boneParts = new int[bones.size()];
            for (int i = vertexBones.length - 1; i >= 0; i--) boneParts[vertexBones[i]] = i;
            int quads = 0;
            for (var batch : batches) quads += batch.vertices().length / 23;
            indices = quads * 6;
            indexType = quads * 4 <= 65536 ? GL11C.GL_UNSIGNED_SHORT : GL11C.GL_UNSIGNED_INT;
            vao = GlStateManager._glGenVertexArrays();
            vertices = GlStateManager._glGenBuffers();
            elements = GlStateManager._glGenBuffers();
            instanceBuffer = baseInstance ? 0 : GlStateManager._glGenBuffers();
            BufferRenderer.resetCurrentVertexBuffer();
            GlStateManager._glBindVertexArray(vao);
            java.nio.ByteBuffer geometry = null;
            try {
                geometry = MemoryUtil.memAlloc(quads * 4 * VERTEX_BYTES);
                var index = MemoryUtil.memAlloc(indices * (indexType == GL11C.GL_UNSIGNED_SHORT ? 2 : 4));
                try {
                    int base = 0;
                    for (int batch = 0; batch < batches.size(); batch++) {
                        var part = batches.get(batch);
                        float[] vertices = part.vertices();
                        // The lower three bits retain the original power-of-two LOD bucket;
                        // one palette entry is then shared by every detail group of the same bone.
                        int lod = 0;
                        float bucket = .015625F;
                        if (part.detailSize() > 0) {
                            lod = 1;
                            while (bucket < part.detailSize()) { bucket *= 2; lod++; }
                        }
                        int boneAndDetail = vertexBones[batch] * 8 + lod;
                        for (int offset = 0; offset < vertices.length; offset += 23, base += 4) {
                            for (int vertex = 0; vertex < 20; vertex += 5) {
                                for (int i = 0; i < 5; i++) geometry.putFloat(vertices[offset + vertex + i]);
                                for (int i = 20; i < 23; i++) geometry.putFloat(vertices[offset + i]);
                                geometry.putInt(boneAndDetail);
                            }
                            if (indexType == GL11C.GL_UNSIGNED_SHORT) {
                                index.putShort((short) base).putShort((short) (base + 1)).putShort((short) (base + 2))
                                        .putShort((short) (base + 2)).putShort((short) (base + 3)).putShort((short) base);
                            } else {
                                index.putInt(base).putInt(base + 1).putInt(base + 2)
                                        .putInt(base + 2).putInt(base + 3).putInt(base);
                            }
                        }
                    }
                    geometry.flip(); index.flip();
                    GlStateManager._glBindBuffer(GL15C.GL_ARRAY_BUFFER, vertices);
                    GL15C.glBufferData(GL15C.GL_ARRAY_BUFFER, geometry, GL15C.GL_STATIC_DRAW);
                    attribute(0, 3, VERTEX_BYTES, 0, 0);
                    attribute(1, 2, VERTEX_BYTES, 12, 0);
                    attribute(2, 3, VERTEX_BYTES, 20, 0);
                    GL20C.glEnableVertexAttribArray(3);
                    GL30C.glVertexAttribIPointer(3, 1, GL11C.GL_UNSIGNED_INT, VERTEX_BYTES, 32L);
                    GlStateManager._glBindBuffer(GL15C.GL_ELEMENT_ARRAY_BUFFER, elements);
                    GL15C.glBufferData(GL15C.GL_ELEMENT_ARRAY_BUFFER, index, GL15C.GL_STATIC_DRAW);
                    GlStateManager._glBindBuffer(GL15C.GL_ARRAY_BUFFER, baseInstance ? INSTANCES.buffer() : instanceBuffer);
                    GL20C.glEnableVertexAttribArray(4);
                    GL20C.glVertexAttribPointer(4, 4, GL11C.GL_UNSIGNED_BYTE, true, INSTANCE_BYTES, 0L);
                    divisor(4, 1);
                    for (int i = 0; i < 2; i++) {
                        GL20C.glEnableVertexAttribArray(5 + i);
                        GL30C.glVertexAttribIPointer(5 + i, 2, GL11C.GL_SHORT, INSTANCE_BYTES, 4L + i * 4);
                        divisor(5 + i, 1);
                    }
                    GL20C.glEnableVertexAttribArray(7);
                    GL30C.glVertexAttribIPointer(7, 1, GL11C.GL_UNSIGNED_INT, INSTANCE_BYTES, 12L);
                    divisor(7, 1);
                } finally {
                    MemoryUtil.memFree(index);
                }
            } catch (RuntimeException | Error error) {
                GlStateManager._glDeleteVertexArrays(vao);
                GlStateManager._glDeleteBuffers(vertices);
                GlStateManager._glDeleteBuffers(elements);
                if (instanceBuffer != 0) GlStateManager._glDeleteBuffers(instanceBuffer);
                throw error;
            } finally {
                MemoryUtil.memFree(geometry);
                GlStateManager._glBindVertexArray(0);
            }
        }

        private void begin(int light, int color) {
            if (count == capacity) {
                int next = Math.max(16, capacity * 2);
                long allocated = data == 0 ? MemoryUtil.nmemAlloc((long) next * INSTANCE_BYTES)
                        : MemoryUtil.nmemRealloc(data, (long) next * INSTANCE_BYTES);
                if (allocated == 0) throw new OutOfMemoryError("Cosmetic instance buffer");
                data = allocated;
                capacity = next;
            }
            paletteStart = BONES.reserve(bones.size());
            long p = data + (long) count++ * INSTANCE_BYTES;
            MemoryUtil.memPutByte(p, (byte) ColorHelper.getRed(color));
            MemoryUtil.memPutByte(p + 1, (byte) ColorHelper.getGreen(color));
            MemoryUtil.memPutByte(p + 2, (byte) ColorHelper.getBlue(color));
            MemoryUtil.memPutByte(p + 3, (byte) ColorHelper.getAlpha(color));
            MemoryUtil.memPutShort(p + 4, (short) light);
            MemoryUtil.memPutShort(p + 6, (short) (light >>> 16));
            MemoryUtil.memPutShort(p + 8, (short) OverlayTexture.DEFAULT_UV);
            MemoryUtil.memPutShort(p + 10, (short) (OverlayTexture.DEFAULT_UV >>> 16));
            MemoryUtil.memPutInt(p + 12, paletteStart / 16);
            instances++;
        }

        void bone(int bone, MatrixStack.Entry transform, float detailThreshold) {
            bone(bone, transform.getPositionMatrix(), transform.getNormalMatrix(), detailThreshold);
        }

        void bone(int bone, Matrix4f m, Matrix3f n, float detailThreshold) {
            long p = BONES.data + paletteStart + (long) bone * BONE_BYTES;
            put4(p, m.m00(), m.m10(), m.m20(), m.m30());
            put4(p + 16, m.m01(), m.m11(), m.m21(), m.m31());
            put4(p + 32, m.m02(), m.m12(), m.m22(), m.m32());
            put3(p + 48, n.m00, n.m10, n.m20);
            MemoryUtil.memPutFloat(p + 60, 0);
            put3(p + 64, n.m01, n.m11, n.m21);
            MemoryUtil.memPutFloat(p + 76, 0);
            put3(p + 80, n.m02, n.m12, n.m22);
            MemoryUtil.memPutFloat(p + 92, detailThreshold);
        }

        private void close() {
            GlStateManager._glDeleteVertexArrays(vao);
            GlStateManager._glDeleteBuffers(vertices);
            GlStateManager._glDeleteBuffers(elements);
            if (instanceBuffer != 0) GlStateManager._glDeleteBuffers(instanceBuffer);
            if (data != 0) MemoryUtil.nmemFree(data);
        }
    }

    private static void uploadInstances(int buffer, long data, int count) {
        GlStateManager._glBindBuffer(GL15C.GL_ARRAY_BUFFER, buffer);
        long bytes = (long) count * INSTANCE_BYTES;
        GL15C.nglBufferData(GL15C.GL_ARRAY_BUFFER, bytes, data, GL15C.GL_STREAM_DRAW);
        uploadBytes += bytes;
        uploads++;
    }

    /** All VAOs reference one buffer. Each draw selects its contiguous instance range. */
    private static final class InstanceStream {
        private int buffer, capacity, slot;
        private long data;

        int buffer() {
            if (buffer == 0) buffer = GlStateManager._glGenBuffers();
            return buffer;
        }

        void upload() {
            int limit = BONES.instanceCount;
            GlStateManager._glBindBuffer(GL15C.GL_ARRAY_BUFFER, buffer());
            if (limit > capacity) {
                int next = Math.max(64, Math.max(limit, capacity * 2));
                long bytes = (long) next * INSTANCE_BYTES;
                long ptr = data == 0 ? MemoryUtil.nmemAlloc(bytes) : MemoryUtil.nmemRealloc(data, bytes);
                if (ptr == 0) throw new OutOfMemoryError("Cosmetic instance stream");
                data = ptr;
                capacity = next;
                GL15C.glBufferData(GL15C.GL_ARRAY_BUFFER, bytes * RING_SIZE, GL15C.GL_STREAM_DRAW);
            }
            // SubData keeps wraparound synchronized even when the GPU is more than three frames behind.
            int start = slot * capacity;
            slot = (slot + 1) % RING_SIZE;
            int count = 0;
            for (Consumer consumer : CONSUMERS.values()) if (consumer.pending) {
                for (int i = 0; i < consumer.meshes.size(); i++) {
                    Mesh mesh = consumer.meshes.get(i);
                    if (mesh.count == 0) continue;
                    mesh.firstInstance = start + count;
                    MemoryUtil.memCopy(mesh.data, data + (long) count * INSTANCE_BYTES, (long) mesh.count * INSTANCE_BYTES);
                    count += mesh.count;
                }
            }
            if (count > 0) {
                long bytes = (long) count * INSTANCE_BYTES;
                GL15C.nglBufferSubData(GL15C.GL_ARRAY_BUFFER, (long) start * INSTANCE_BYTES, bytes, data);
                uploadBytes += bytes;
                uploads++;
            }
        }

        void close() {
            if (buffer != 0) GlStateManager._glDeleteBuffers(buffer);
            if (data != 0) MemoryUtil.nmemFree(data);
            buffer = capacity = slot = 0;
            data = 0;
        }
    }

    private static final class BoneStream {
        private long data;
        private int used, capacity, instanceCount, slot, texture;
        private final int[] buffers = new int[RING_SIZE], textures = new int[RING_SIZE], sizes = new int[RING_SIZE];

        private int reserve(int bones) {
            int start = used;
            int required = Math.addExact(start, Math.multiplyExact(bones, BONE_BYTES));
            if (required > capacity) {
                int next = Math.min(paletteLimit, Math.max(required, Math.max(16384, capacity * 2)));
                long allocated = data == 0 ? MemoryUtil.nmemAlloc(next) : MemoryUtil.nmemRealloc(data, next);
                if (allocated == 0) throw new OutOfMemoryError("Cosmetic bone stream");
                data = allocated;
                capacity = next;
            }
            used = required;
            instanceCount++;
            return start;
        }

        private void upload() {
            slot = (slot + 1) % RING_SIZE;
            boolean created = buffers[slot] == 0;
            if (created) {
                buffers[slot] = GlStateManager._glGenBuffers();
                textures[slot] = GL11C.glGenTextures();
            }
            texture = textures[slot];
            GlStateManager._glBindBuffer(GL31C.GL_TEXTURE_BUFFER, buffers[slot]);
            if (sizes[slot] < used) {
                GL15C.glBufferData(GL31C.GL_TEXTURE_BUFFER, (long) capacity, GL15C.GL_STREAM_DRAW);
                sizes[slot] = capacity;
            }
            GL15C.nglBufferSubData(GL31C.GL_TEXTURE_BUFFER, 0L, used, data);
            uploadBytes += used;
            uploads++;
            if (created) {
                int active = GL11C.glGetInteger(GL13C.GL_ACTIVE_TEXTURE);
                GlStateManager._activeTexture(GL13C.GL_TEXTURE3);
                GL11C.glBindTexture(GL31C.GL_TEXTURE_BUFFER, texture);
                GL31C.glTexBuffer(GL31C.GL_TEXTURE_BUFFER, GL30C.GL_RGBA32F, buffers[slot]);
                GlStateManager._activeTexture(active);
            }
            GlStateManager._glBindBuffer(GL31C.GL_TEXTURE_BUFFER, 0);
        }

        private void close() {
            for (int i = 0; i < RING_SIZE; i++) {
                if (buffers[i] != 0) GlStateManager._glDeleteBuffers(buffers[i]);
                if (textures[i] != 0) GL11C.glDeleteTextures(textures[i]);
                buffers[i] = textures[i] = sizes[i] = 0;
            }
            if (data != 0) MemoryUtil.nmemFree(data);
            data = 0;
            used = capacity = instanceCount = slot = texture = 0;
        }
    }

    private static void attribute(int location, int size, int stride, long offset, int divisor) {
        GL20C.glEnableVertexAttribArray(location);
        GL20C.glVertexAttribPointer(location, size, GL11C.GL_FLOAT, false, stride, offset);
        divisor(location, divisor);
    }

    private static void divisor(int location, int divisor) {
        if (GL.getCapabilities().OpenGL33) GL33C.glVertexAttribDivisor(location, divisor);
        else ARBInstancedArrays.glVertexAttribDivisorARB(location, divisor);
    }

    private static void put3(long p, float x, float y, float z) {
        MemoryUtil.memPutFloat(p, x); MemoryUtil.memPutFloat(p + 4, y); MemoryUtil.memPutFloat(p + 8, z);
    }

    private static void put4(long p, float x, float y, float z, float w) {
        put3(p, x, y, z); MemoryUtil.memPutFloat(p + 12, w);
    }
}

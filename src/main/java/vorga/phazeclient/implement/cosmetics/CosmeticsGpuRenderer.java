package vorga.phazeclient.implement.cosmetics;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.VertexFormat;
import vorga.phazeclient.api.system.render.IrisCompat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.*;
import net.minecraft.client.render.*;
import org.lwjgl.opengl.*;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.*;

import static vorga.phazeclient.implement.cosmetics.BlockbenchWingModel.GeometryBatch;

final class CosmeticsGpuRenderer {
    private static final int MAX_BONES = 170, BYTES = MAX_BONES * 96;
    private static final boolean ENABLED = !Boolean.getBoolean("phaze.cosmetics.cpu");
    private static boolean compatible;

    private static final ShaderProgramKey SHADER = new ShaderProgramKey(Identifier.of("phaze", "core/cosmetics_instanced"),
            VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, Defines.EMPTY);
    static void beginFrame() { compatible = ENABLED && !IrisCompat.isShaderPackInUse() && GL.getCapabilities().OpenGL32; }

    private static final Map<List<GeometryBatch>, Mesh> meshes = new IdentityHashMap<>();
    private static final List<Mesh> active = new ArrayList<>();
    private static final List<TrailRun> trailRuns = new ArrayList<>();
    private static final List<TrailDraw> trailDraws = new ArrayList<>();
    private static int trailRunCount;
    private static Boolean ready;
    static long draws, instances;

    static Mesh begin(List<GeometryBatch> parts, Identifier texture, int light, boolean trail) {
        return begin(parts, texture, light, trail, parts);
    }

    static Mesh begin(List<GeometryBatch> parts, Identifier texture, int light, boolean trail,
                      List<GeometryBatch> visible) {
        if (!compatible) return null;
        if (ready == null) {
            ShaderProgram previous = RenderSystem.getShader();
            try { ready = RenderSystem.setShader(SHADER) != null; }
            finally { RenderSystem.setShader(previous); }
        }
        if (!ready) return null;
        Mesh mesh = meshes.get(parts);
        if (mesh == null) {
            for (Mesh candidate : meshes.values()) {
                if(candidate.texture.equals(texture)&&candidate.trail==trail&&BlockbenchGeometry.sameGeometry(candidate.parts,parts)){mesh=candidate;break;}
            }
            if(mesh==null)mesh = new Mesh(parts, texture, trail);
            meshes.put(parts, mesh);
        }
        if (mesh.capacity == 0) return null;
        if (mesh.count == 0) active.add(mesh);
        int instance = mesh.count++;
        int page = instance / mesh.capacity;
        if (page == mesh.pages.size()) mesh.pages.add(new Page());
        mesh.target = mesh.pages.get(page).data;
        mesh.light = light;
        if (trail) {
            if (mesh.selections.size() == instance) mesh.selections.add(null);
            mesh.selections.set(instance, mesh.selection(parts, visible));
            TrailRun last = trailRunCount == 0 ? null : trailRuns.get(trailRunCount - 1);
            if (last != null && last.mesh == mesh && last.first + last.count == instance) last.count++;
            else {
                if (trailRunCount == trailRuns.size()) trailRuns.add(new TrailRun());
                TrailRun run = trailRuns.get(trailRunCount++);
                run.mesh = mesh;
                run.first = instance;
                run.count = 1;
            }
        }
        return mesh;
    }

    private static final class TrailRun {
        Mesh mesh;
        int first, count;
    }

    private static final class TrailDraw {
        Mesh mesh;
        int page, firstIndex, indexCount, instances;
    }

    private static final class Page {
        final ByteBuffer data = MemoryUtil.memAlloc(BYTES);
        final int buffer = GL15C.glGenBuffers();
        final int texture = GL11C.glGenTextures();
    }

    static final class Mesh {
        private record BoneKey(List<?> parents, boolean emissive) {}
        final List<GeometryBatch> parts;
        final List<GeometryBatch> bones = new ArrayList<>();
        final List<Page> pages = new ArrayList<>();
        final List<int[]> selections = new ArrayList<>();
        final Map<List<GeometryBatch>, int[]> selectionCache = new IdentityHashMap<>();
        final Map<GeometryBatch, Integer> quadStarts = new IdentityHashMap<>();
        final Identifier texture;
        final int capacity;
        int vertices, vao, baseIndices;
        int indices, light, count;
        final boolean trail;
        float[] centers;
        int[] centerBones;
        int[] depthKeys = new int[0];
        int[] order = new int[0];
        int[] sortWork = new int[0], quadIds = new int[0];
        final int[] radixCounts = new int[256];
        ByteBuffer indexData;
        int sortedIndices;
        ByteBuffer target;

        Mesh(List<GeometryBatch> parts, Identifier texture, boolean trail) {
            this.parts = parts;
            this.texture = texture;
            this.trail = trail;
            Map<BoneKey,Integer> ids = new HashMap<>();
            for (GeometryBatch part : parts) {
                BoneKey key = new BoneKey(part.parents(), part.emissive());
                if (!ids.containsKey(key)) {
                    ids.put(key, bones.size());
                    bones.add(part);
                }
                quadStarts.put(part, indices / 6);
                indices += part.vertices().length / 23 * 6;
            }
            capacity = bones.isEmpty() ? 0 : MAX_BONES / bones.size();
            if (capacity == 0) return;
            int copies = trail ? capacity : 1;
            var data = MemoryUtil.memAlloc(indices / 6 * 4 * 36 * copies);
            if (trail) {
                centers = new float[indices / 6 * 6];
                centerBones = new int[indices / 6];
                int q = 0;
                for (GeometryBatch part : parts) {
                    float[] v = part.vertices();
                    for (int i = 0; i < v.length; i += 23, q++) {
                        centers[q * 6] = v[i];
                        centers[q * 6 + 1] = v[i + 1];
                        centers[q * 6 + 2] = v[i + 2];
                        centers[q * 6 + 3] = v[i + 10];
                        centers[q * 6 + 4] = v[i + 11];
                        centers[q * 6 + 5] = v[i + 12];
                        centerBones[q] = ids.get(new BoneKey(part.parents(), part.emissive()));
                    }
                }
            }
            int savedVao=GL11C.glGetInteger(GL30C.GL_VERTEX_ARRAY_BINDING);
            int savedArray=GL11C.glGetInteger(GL15C.GL_ARRAY_BUFFER_BINDING);
            try {
              for (int instance = 0; instance < copies; instance++) {
                for (GeometryBatch part : parts) {
                    int bone = instance * bones.size() + ids.get(new BoneKey(part.parents(), part.emissive()));
                    float[] v = part.vertices();
                    for (int i = 0; i < v.length; i += 23) {
                        for (int k = i; k < i + 20; k += 5) {
                            data.putFloat(v[k]).putFloat(v[k+1]).putFloat(v[k+2]).putInt(-1);
                            data.putFloat(v[k+3]).putFloat(v[k+4]);
                            data.putShort((short)bone).putShort((short)bones.size());
                            data.putShort((short)Math.round(part.detailSize()*4096)).putShort((short)0);
                            for (int n = 20; n < 23; n++) data.put((byte)Math.round(v[i+n]*127));
                            data.put((byte)0);
                        }
                    }
                }
              }
                vertices = GL15C.glGenBuffers();
                vao = GL30C.glGenVertexArrays();
                GL30C.glBindVertexArray(vao);
                GL15C.glBindBuffer(GL15C.GL_ARRAY_BUFFER, vertices);
                GL15C.glBufferData(GL15C.GL_ARRAY_BUFFER, data.flip(), GL15C.GL_STATIC_DRAW);
                attribute(0, 3, GL11C.GL_FLOAT, false, 0, false);
                attribute(1, 4, GL11C.GL_UNSIGNED_BYTE, true, 12, false);
                attribute(2, 2, GL11C.GL_FLOAT, false, 16, false);
                attribute(3, 2, GL11C.GL_SHORT, false, 24, true);
                attribute(4, 2, GL11C.GL_SHORT, false, 28, true);
                attribute(5, 3, GL11C.GL_BYTE, true, 32, false);
                baseIndices = GL15C.glGenBuffers();
                var indexData = MemoryUtil.memAlloc(indices * 4);
                try {
                    for (int q = 0; q < indices / 6; q++) {
                        int v = q * 4;
                        indexData.putInt(v).putInt(v+1).putInt(v+2).putInt(v+2).putInt(v+3).putInt(v);
                    }
                    GL15C.glBindBuffer(GL15C.GL_ELEMENT_ARRAY_BUFFER, baseIndices);
                    GL15C.glBufferData(GL15C.GL_ELEMENT_ARRAY_BUFFER, indexData.flip(), GL15C.GL_STATIC_DRAW);
                } finally { MemoryUtil.memFree(indexData); }
                GL30C.glBindVertexArray(0);
            } finally {
                GL30C.glBindVertexArray(savedVao);GL15C.glBindBuffer(GL15C.GL_ARRAY_BUFFER,savedArray);
                MemoryUtil.memFree(data);
            }
        }

        int[] selection(List<GeometryBatch> parts, List<GeometryBatch> visible) {
            if (parts == visible) return null;
            int[] cached = selectionCache.get(visible);
            if (cached != null) return cached;
            int size = 0;
            for (GeometryBatch part : visible) size += part.vertices().length / 23;
            int[] selected = new int[size];
            int i = 0;
            for (GeometryBatch part : visible) {
                Integer first = quadStarts.get(part);
                if (first == null) {
                    // Independently decoded owners share this mesh by content, so their batch objects differ.
                    int offset = 0;
                    for (GeometryBatch alias : parts) {
                        if (alias == part) { first = offset; break; }
                        offset += alias.vertices().length / 23;
                    }
                    if (first == null) throw new IllegalArgumentException("Visible trail batch is outside its mesh");
                }
                for (int q = 0, n = part.vertices().length / 23; q < n; q++) selected[i++] = first + q;
            }
            selectionCache.put(visible, selected);
            return selected;
        }

        void prepareIndices() {
            int bytes = Math.multiplyExact(count * indices, Integer.BYTES);
            if (indexData == null || indexData.capacity() < bytes) {
                if (indexData != null) MemoryUtil.memFree(indexData);
                if (sortedIndices != 0) GL15C.glDeleteBuffers(sortedIndices);
                indexData = MemoryUtil.memAlloc(Integer.highestOneBit(Math.max(256, bytes - 1)) << 1);
                sortedIndices = GL15C.glGenBuffers();
            }
            indexData.clear();
        }

        int sortIndices(int first, int instances) {
            int quads = centers.length / 6, maximum = quads * instances;
            if (order.length < maximum) {
                order = new int[maximum]; depthKeys = new int[maximum];
                sortWork = new int[maximum]; quadIds = new int[maximum];
            }
            boolean perspective = Math.abs(RenderSystem.getProjectionMatrix().m33()) < .5F;
            ByteBuffer palette = pages.get(first / capacity).data;
            int slot = first % capacity;
            int size = 0;
            for (int instance = 0; instance < instances; instance++) {
              int[] selected = selections.get(first + instance);
              int selectedSize = selected == null ? quads : selected.length;
              for (int j = 0; j < selectedSize; j++) {
                int i = size++, q = selected == null ? j : selected[j];
                int p = ((slot + instance) * bones.size() + centerBones[q]) * 96;
                float x = centers[q * 6], y = centers[q * 6 + 1], z = centers[q * 6 + 2];
                float x2 = centers[q * 6 + 3], y2 = centers[q * 6 + 4], z2 = centers[q * 6 + 5];
                float px = (palette.getFloat(p) * x + palette.getFloat(p + 4) * y + palette.getFloat(p + 8) * z + palette.getFloat(p + 12)
                        + (palette.getFloat(p) * x2 + palette.getFloat(p + 4) * y2 + palette.getFloat(p + 8) * z2 + palette.getFloat(p + 12))) * .5f;
                float py = (palette.getFloat(p + 16) * x + palette.getFloat(p + 20) * y + palette.getFloat(p + 24) * z + palette.getFloat(p + 28)
                        + (palette.getFloat(p + 16) * x2 + palette.getFloat(p + 20) * y2 + palette.getFloat(p + 24) * z2 + palette.getFloat(p + 28))) * .5f;
                float pz = (palette.getFloat(p + 32) * x + palette.getFloat(p + 36) * y + palette.getFloat(p + 40) * z + palette.getFloat(p + 44)
                        + (palette.getFloat(p + 32) * x2 + palette.getFloat(p + 36) * y2 + palette.getFloat(p + 40) * z2 + palette.getFloat(p + 44))) * .5f;
                depthKeys[i] = CosmeticsDepthSort.key(perspective ? px * px + py * py + pz * pz : -pz);
                order[i] = i;
                quadIds[i] = (slot + instance) * quads + q;
              }
            }
            CosmeticsDepthSort.sort(depthKeys, order, sortWork, radixCounts, size);
            for (int i = 0; i < size; i++) {
                int vertex = quadIds[order[i]] * 4;
                indexData.putInt(vertex).putInt(vertex + 1).putInt(vertex + 2);
                indexData.putInt(vertex + 2).putInt(vertex + 3).putInt(vertex);
            }
            return size * 6;
        }

        void bone(Matrix4f p, Matrix3f n, float threshold, float brightness, float opacity) {
            target.putFloat(p.m00()).putFloat(p.m10()).putFloat(p.m20()).putFloat(p.m30());
            target.putFloat(p.m01()).putFloat(p.m11()).putFloat(p.m21()).putFloat(p.m31());
            target.putFloat(p.m02()).putFloat(p.m12()).putFloat(p.m22()).putFloat(p.m32());
            // Native21 lights the supplied normal once; winding does not select a back-face normal.
            target.putFloat(n.m00).putFloat(n.m10).putFloat(n.m20).putFloat(trail ? -brightness : brightness);
            // Packed light is at most 0xF000F0 (<2^24), exactly representable without GLSL330 bit encoding.
            target.putFloat(n.m01).putFloat(n.m11).putFloat(n.m21).putFloat(trail ? opacity : light);
            target.putFloat(n.m02).putFloat(n.m12).putFloat(n.m22).putFloat(threshold);
        }

        void close() {
            if (vertices != 0) GL15C.glDeleteBuffers(vertices);
            if (vao != 0) GL30C.glDeleteVertexArrays(vao);
            if (baseIndices != 0) GL15C.glDeleteBuffers(baseIndices);
            if (indexData != null) MemoryUtil.memFree(indexData);
            if (sortedIndices != 0) GL15C.glDeleteBuffers(sortedIndices);
            for (Page page : pages) {
                MemoryUtil.memFree(page.data);
                GL15C.glDeleteBuffers(page.buffer);
                GL11C.glDeleteTextures(page.texture);
            }
        }
    }

    private static void attribute(int index, int size, int type, boolean normalized, int offset, boolean integer) {
        GL20C.glEnableVertexAttribArray(index);
        if (integer) GL30C.glVertexAttribIPointer(index, size, type, 36, offset);
        else GL20C.glVertexAttribPointer(index, size, type, normalized, 36, offset);
    }

    private static void palette(Page page) {
        GlStateManager._activeTexture(GL13C.GL_TEXTURE3);
        GL11C.glBindTexture(GL31C.GL_TEXTURE_BUFFER, page.texture);
        GL31C.glTexBuffer(GL31C.GL_TEXTURE_BUFFER, GL30C.GL_RGBA32F, page.buffer);
    }

    private static void bind(Mesh mesh, boolean trail) {
        RenderLayer layer = trail ? RenderLayer.getEntityTranslucentEmissive(mesh.texture, false)
                : RenderLayer.getEntityCutoutNoCull(mesh.texture);
        layer.startDrawing();
        ShaderProgram shader = RenderSystem.setShader(SHADER);
        BufferRenderer.resetCurrentVertexBuffer();
        shader.initializeUniforms(VertexFormat.DrawMode.QUADS, RenderSystem.getModelViewMatrix(),
                RenderSystem.getProjectionMatrix(), MinecraftClient.getInstance().getWindow());
        shader.bind();
        GL20C.glUniform1i(GL20C.glGetUniformLocation(shader.getGlRef(), "BoneData"), 3);
        GL30C.glBindVertexArray(mesh.vao);
    }

    private static void unbind(Mesh mesh, boolean trail) {
        GL30C.glBindVertexArray(0);
        RenderSystem.getShader().unbind();
        (trail ? RenderLayer.getEntityTranslucentEmissive(mesh.texture, false)
                : RenderLayer.getEntityCutoutNoCull(mesh.texture)).endDrawing();
    }

    static void draw(boolean trail) {
        if (active.isEmpty()) return;
        ShaderProgram previous = RenderSystem.getShader();
        int previousVao=GL11C.glGetInteger(GL30C.GL_VERTEX_ARRAY_BINDING);
        int previousArray=GL11C.glGetInteger(GL15C.GL_ARRAY_BUFFER_BINDING);
        int previousProgram=GL11C.glGetInteger(GL20C.GL_CURRENT_PROGRAM);
        int activeTexture = GL11C.glGetInteger(GL13C.GL_ACTIVE_TEXTURE);
        int previousBuffer = GL11C.glGetInteger(GL31C.GL_TEXTURE_BUFFER);
        GlStateManager._activeTexture(GL13C.GL_TEXTURE3);
        int previousTexture = GL11C.glGetInteger(GL31C.GL_TEXTURE_BINDING_BUFFER);
        try {
            for (Mesh mesh : active) {
                for (Page page : mesh.pages) {
                    if (page.data.position() == 0) break;
                    GL15C.glBindBuffer(GL31C.GL_TEXTURE_BUFFER, page.buffer);
                    GL15C.glBufferData(GL31C.GL_TEXTURE_BUFFER, page.data.flip(), GL15C.GL_STREAM_DRAW);
                }
            }
            int preparedDraws = 0;
            if (trail) {
                for (Mesh mesh : active) mesh.prepareIndices();
                for (int r = 0; r < trailRunCount; r++) {
                    TrailRun run = trailRuns.get(r);
                    Mesh mesh = run.mesh;
                    for (int i = run.first, end = i + run.count; i < end;) {
                        int n = Math.min(mesh.capacity - i % mesh.capacity, end - i);
                        if (preparedDraws == trailDraws.size()) trailDraws.add(new TrailDraw());
                        TrailDraw draw = trailDraws.get(preparedDraws++);
                        draw.mesh = mesh; draw.page = i / mesh.capacity;
                        draw.firstIndex = mesh.indexData.position() / Integer.BYTES;
                        draw.indexCount = mesh.sortIndices(i, n); draw.instances = n;
                        i += n;
                    }
                }
                for (Mesh mesh : active) {
                    GL15C.glBindBuffer(GL15C.GL_ARRAY_BUFFER, mesh.sortedIndices);
                    GL15C.glBufferData(GL15C.GL_ARRAY_BUFFER, mesh.indexData.flip(), GL15C.GL_STREAM_DRAW);
                }
                Mesh bound = null;
                try {
                    for (int r = 0; r < preparedDraws; r++) {
                        TrailDraw draw = trailDraws.get(r); Mesh mesh = draw.mesh;
                        if (bound != mesh) {
                            if (bound != null) unbind(bound, true);
                            bind(mesh, true); bound = mesh;
                            GL15C.glBindBuffer(GL15C.GL_ELEMENT_ARRAY_BUFFER, mesh.sortedIndices);
                        }
                        palette(mesh.pages.get(draw.page));
                        GL11C.glDrawElements(GL11C.GL_TRIANGLES, draw.indexCount, GL11C.GL_UNSIGNED_INT,
                                (long)draw.firstIndex * Integer.BYTES);
                        instances += draw.instances; draws++;
                    }
                } finally { if (bound != null) unbind(bound, true); }
            } else for (Mesh mesh : active) {
                bind(mesh, false);
                try {
                    GL15C.glBindBuffer(GL15C.GL_ELEMENT_ARRAY_BUFFER, mesh.baseIndices);
                    for (int i = 0; i < mesh.count; i += mesh.capacity) {
                        int n = Math.min(mesh.capacity, mesh.count-i);
                        palette(mesh.pages.get(i / mesh.capacity));
                        GL31C.glDrawElementsInstanced(GL11C.GL_TRIANGLES, mesh.indices, GL11C.GL_UNSIGNED_INT, 0L, n);
                        instances += n; draws++;
                    }
                } finally { unbind(mesh, false); }
            }
        } finally {
            resetFrame();
            GL15C.glBindBuffer(GL31C.GL_TEXTURE_BUFFER, previousBuffer);
            GlStateManager._activeTexture(GL13C.GL_TEXTURE3);
            GL11C.glBindTexture(GL31C.GL_TEXTURE_BUFFER, previousTexture);
            GlStateManager._activeTexture(activeTexture);
            GL30C.glBindVertexArray(previousVao);GL15C.glBindBuffer(GL15C.GL_ARRAY_BUFFER,previousArray);
            RenderSystem.setShader(previous);GlStateManager._glUseProgram(previousProgram);
        }
    }

    static void resetFrame() {
        for (Mesh mesh : active) {
            mesh.count = 0;
            for (Page page : mesh.pages) page.data.clear();
        }
        active.clear();
        trailRunCount = 0;
    }

    /** Model replacement runs between frames. Parts shared by static and animated poses are released once. */
    static void release(List<GeometryBatch> parts) {
        Mesh mesh = meshes.remove(parts);
        if (mesh == null || meshes.containsValue(mesh)) return;
        assert !active.contains(mesh) : "Cannot retire a mesh during a draw";
        if (mesh.trail) {
            for (TrailRun run : trailRuns) if (run.mesh == mesh) run.mesh = null;
            for (TrailDraw draw : trailDraws) if (draw.mesh == mesh) draw.mesh = null;
        }
        mesh.close();
    }

    static void clear() {
        resetFrame();
        new java.util.HashSet<>(meshes.values()).forEach(Mesh::close);
        meshes.clear();
        trailRuns.clear();
        trailDraws.clear();
        ready = null;
    }
}

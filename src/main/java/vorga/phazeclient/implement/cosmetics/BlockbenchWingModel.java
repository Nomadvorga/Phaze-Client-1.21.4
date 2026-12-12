package vorga.phazeclient.implement.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import vorga.phazeclient.api.system.snapshot.CardSnapshotCache;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Loads the embedded-PNG, cube-and-group subset used by the bundled bbmodels. */
final class BlockbenchWingModel {
    private static final float PIXEL = 1.0F / 16.0F;
    private static final float HEADWEAR_INFLATION_PIXELS = 0.01F;
    private static final Matrix3f NORMAL_SCRATCH = new Matrix3f();
    // Rendering is client-thread confined; reuse this per-quad normal scratch without allocation.
    private static final Vector3f NORMAL_VECTOR_SCRATCH = new Vector3f();
    private static final Vector3f POSITION_VECTOR_SCRATCH = new Vector3f();
    private static final int BAKED_QUAD_STRIDE = 23; // 4 * (xyz + uv), then one local normal.
    private static final FaceSpec[] FACE_SPECS = {
            new FaceSpec("north", new float[]{1, 0, 0, 0, 0, 0, 0, 1, 0, 1, 1, 0}, 0, 0, -1),
            new FaceSpec("south", new float[]{0, 0, 1, 1, 0, 1, 1, 1, 1, 0, 1, 1}, 0, 0, 1),
            new FaceSpec("west", new float[]{0, 0, 0, 0, 0, 1, 0, 1, 1, 0, 1, 0}, -1, 0, 0),
            new FaceSpec("east", new float[]{1, 0, 1, 1, 0, 0, 1, 1, 0, 1, 1, 1}, 1, 0, 0),
            new FaceSpec("up", new float[]{0, 1, 0, 0, 1, 1, 1, 1, 1, 1, 1, 0}, 0, 1, 0),
            new FaceSpec("down", new float[]{0, 0, 1, 0, 0, 0, 1, 0, 0, 1, 0, 1}, 0, -1, 0)
    };

    private final List<Texture> textures;
    private final List<List<GeometryBatch>> animatedBatchesByTexture;
    private final List<List<GeometryBatch>> staticBatchesByTexture;
    private final Bounds bounds;
    private final Map<String, List<Transform>> markerPaths;
    private final Vector3f attachmentPivot;
    private final BlockbenchAnimation animations;
    private BlockbenchAnimation.Clip animation;
    private double animationTime;
    private final Map<Transform, GroupPose> groupPoses = new java.util.IdentityHashMap<>();
    private final List<CatalogBuffer> catalogBuffers = new ArrayList<>();
    private final Map<String, List<MarkedBatch>> markerBatches;
    private int poseStamp;

    private BlockbenchWingModel(List<Cube> cubes, List<Texture> textures,
                                Map<String, List<Transform>> markerPaths,
                                String attachmentGroup,
                                CosmeticsState.CosmeticType type,
                                BlockbenchAnimation animations) {
        this.textures = List.copyOf(textures);
        this.animations = animations;
        this.animation = animations.select("idle");
        this.markerPaths = Map.copyOf(markerPaths);
        this.bounds = calculateBounds(cubes);
        this.attachmentPivot = findAttachmentPivot(
                markerPaths, attachmentGroup, type, bounds, cubes
        );
        float inflation = type == CosmeticsState.CosmeticType.HAT ? HEADWEAR_INFLATION_PIXELS : 0.0F;
        this.animatedBatchesByTexture = buildGeometryBatches(cubes, textures, false, animations, inflation);
        boolean hasAnimatedGroups = cubes.stream()
                .flatMap(cube -> cube.parents.stream())
                .anyMatch(transform -> transform.depthFlex() != 0.0F);
        this.staticBatchesByTexture = hasAnimatedGroups
                ? buildGeometryBatches(cubes, textures, true, animations, inflation)
                : animatedBatchesByTexture;
        for (Cube cube : cubes) {
            for (Transform transform : cube.parents) groupPoses.computeIfAbsent(transform, GroupPose::new);
        }
        this.markerBatches = buildMarkerBatches(this.markerPaths.keySet(), this.textures, this.staticBatchesByTexture);
    }

    private record MarkedBatch(Texture texture, GeometryBatch batch) {}

    private static Map<String, List<MarkedBatch>> buildMarkerBatches(
            java.util.Set<String> markers, List<Texture> textures, List<List<GeometryBatch>> batchesByTexture) {
        if (markers.isEmpty()) return Map.of();
        Map<String, List<MarkedBatch>> map = new java.util.HashMap<>(markers.size() * 2);
        for (String marker : markers) {
            List<MarkedBatch> list = new ArrayList<>();
            for (int ti = 0; ti < batchesByTexture.size(); ti++) {
                Texture tex = textures.get(ti);
                for (GeometryBatch batch : batchesByTexture.get(ti)) {
                    for (int p = 0, pn = batch.parents.size(); p < pn; p++) {
                        if (batch.parents.get(p).name.equals(marker)) {
                            list.add(new MarkedBatch(tex, batch));
                            break;
                        }
                    }
                }
            }
            map.put(marker, List.copyOf(list));
        }
        return Map.copyOf(map);
    }

    static BlockbenchWingModel load(Path file) throws IOException {
        return load(file, "", CosmeticsState.CosmeticType.WING, "");
    }

    static BlockbenchWingModel load(Path file, String textureVariant) throws IOException {
        return load(file, textureVariant, CosmeticsState.CosmeticType.WING, "");
    }

    static BlockbenchWingModel load(Path file, String textureVariant,
                                    CosmeticsState.CosmeticType type) throws IOException {
        return load(file, textureVariant, type, "");
    }

    static BlockbenchWingModel load(Path file, String textureVariant,
                                    CosmeticsState.CosmeticType type,
                                    String attachmentGroup) throws IOException {
        if (!file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".bbmodel")) {
            throw new IOException("Cosmetics must be Blockbench .bbmodel files");
        }
        JsonObject source = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        BlockbenchAnimation animations = BlockbenchAnimation.read(source);
        for (String warning : animations.warnings()) {
            org.slf4j.LoggerFactory.getLogger("PhazeCosmetics").warn(
                    "Unsupported Blockbench animation in {}: {}", file.getFileName(), warning);
        }
        List<Texture> textures = readTextures(source.getAsJsonArray("textures"));
        if (textures.isEmpty()) {
            throw new IOException("Blockbench model has no embedded PNG texture");
        }

        Map<String, Integer> textureIndices = new HashMap<>();
        for (int index = 0; index < textures.size(); index++) {
            Texture texture = textures.get(index);
            textureIndices.put(Integer.toString(index), index);
            textureIndices.put(texture.uuid, index);
            textureIndices.put(Integer.toString(texture.fileId), index);
        }

        List<Cube> cubes = new ArrayList<>();
        Map<String, Cube> cubesByUuid = new HashMap<>();
        JsonArray elements = source.getAsJsonArray("elements");
        if (elements != null) {
            for (JsonElement element : elements) {
                if (!element.isJsonObject()) continue;
                JsonObject object = element.getAsJsonObject();
                Cube cube = Cube.read(object, textureIndices);
                if (cube == null) continue;
                cubes.add(cube);
                String uuid = string(object, "uuid");
                if (!uuid.isEmpty()) cubesByUuid.put(uuid, cube);
            }
        }
        if (cubes.isEmpty()) {
            closeDecodedTextures(textures);
            throw new IOException("Blockbench model has no textured cubes");
        }

        Map<String, Transform> definitions = readGroupDefinitions(source.getAsJsonArray("groups"));
        Map<String, List<Transform>> markerPaths = new HashMap<>();
        JsonArray outliner = source.getAsJsonArray("outliner");
        if (outliner != null) {
            for (JsonElement node : outliner) {
                assignParentTransforms(node, List.of(), cubesByUuid, definitions, markerPaths);
            }
        }
        return new BlockbenchWingModel(cubes, textures, markerPaths,
                attachmentGroup, type, animations);
    }

    private static List<Texture> readTextures(JsonArray source) throws IOException {
        List<Texture> result = new ArrayList<>();
        if (source == null) return result;
        int fallbackId = 0;
        try {
            for (JsonElement element : source) {
                if (!element.isJsonObject()) continue;
                JsonObject object = element.getAsJsonObject();
                String data = string(object, "source");
                String uuid = string(object, "uuid");
                if (uuid.isEmpty() || !data.startsWith("data:image/png;base64,")) continue;
                byte[] png;
                try {
                    png = java.util.Base64.getDecoder().decode(data.substring(data.indexOf(',') + 1));
                } catch (IllegalArgumentException malformed) {
                    throw new IOException("Invalid embedded Blockbench PNG", malformed);
                }
                NativeImage image = NativeImage.read(new ByteArrayInputStream(png));
                String renderMode = string(object, "render_mode");
                boolean emissive = string(object, "name").endsWith("_emissive.png")
                        || "emissive".equalsIgnoreCase(renderMode)
                        || "additive".equalsIgnoreCase(renderMode);
                result.add(new Texture(
                        integer(object, "id", fallbackId++), uuid,
                        integer(object, "width", image.getWidth()),
                        integer(object, "height", image.getHeight()), image,
                        emissive
                ));
            }
            return result;
        } catch (Throwable error) {
            closeDecodedTextures(result);
            if (error instanceof IOException io) throw io;
            throw new IOException("Could not decode embedded Blockbench texture", error);
        }
    }

    private static void closeDecodedTextures(List<Texture> textures) {
        for (Texture texture : textures) {
            if (texture.image != null) {
                texture.image.close();
                texture.image = null;
            }
        }
    }

    private static Map<String, Transform> readGroupDefinitions(JsonArray groups) {
        Map<String, Transform> definitions = new HashMap<>();
        if (groups == null) return definitions;
        for (JsonElement element : groups) {
            if (!element.isJsonObject()) continue;
            JsonObject group = element.getAsJsonObject();
            String uuid = string(group, "uuid");
            if (uuid.isEmpty()) continue;
            float[] origin = numbersOrDefault(group.getAsJsonArray("origin"), 3, 0.0F);
            float[] rotation = numbersOrDefault(group.getAsJsonArray("rotation"), 3, 0.0F);
            definitions.put(uuid, new Transform(uuid, string(group, "name"),
                    origin[0], origin[1], origin[2],
                    rotation[0], rotation[1], rotation[2], 0));
        }
        return definitions;
    }

    private static void assignParentTransforms(JsonElement node,
                                               List<Transform> parents,
                                               Map<String, Cube> cubesByUuid,
                                               Map<String, Transform> definitions,
                                               Map<String, List<Transform>> markerPaths) {
        if (node.isJsonPrimitive()) {
            Cube cube = cubesByUuid.get(node.getAsString());
            if (cube != null) cube.parents = List.copyOf(parents);
            return;
        }
        if (!node.isJsonObject()) return;
        JsonObject group = node.getAsJsonObject();
        String uuid = string(group, "uuid");
        Transform transform = definitions.get(uuid);
        if (transform == null && group.has("origin")) {
            float[] origin = numbersOrDefault(group.getAsJsonArray("origin"), 3, 0.0F);
            float[] rotation = numbersOrDefault(group.getAsJsonArray("rotation"), 3, 0.0F);
            transform = new Transform(uuid, string(group, "name"),
                    origin[0], origin[1], origin[2],
                    rotation[0], rotation[1], rotation[2], 0);
        }
        List<Transform> nestedParents = parents;
        if (transform != null) {
            transform = transform.atDepth(parents.size());
            nestedParents = new ArrayList<>(parents.size() + 1);
            nestedParents.addAll(parents);
            nestedParents.add(transform);
            if (!transform.name.isBlank()) {
                markerPaths.put(transform.name.toLowerCase(Locale.ROOT), List.copyOf(nestedParents));
            }
        }
        JsonArray children = group.getAsJsonArray("children");
        if (children != null) {
            for (JsonElement child : children) {
                assignParentTransforms(child, nestedParents, cubesByUuid, definitions, markerPaths);
            }
        }
    }

    private static Vector3f findAttachmentPivot(Map<String, List<Transform>> paths,
                                                String requestedGroup,
                                                CosmeticsState.CosmeticType type,
                                                Bounds bounds,
                                                List<Cube> cubes) {
        if (requestedGroup != null && !requestedGroup.isBlank()) {
            List<Transform> requested = paths.get(requestedGroup.toLowerCase(Locale.ROOT));
            if (requested != null && !requested.isEmpty()) return groupPivotInModelSpace(requested);
        }

        if (type == CosmeticsState.CosmeticType.WING) {
            Transform explicit = firstRootMatching(paths, "back_attachment");
            if (explicit != null && !nearZero(explicit.ox, explicit.oy, explicit.oz)) {
                return new Vector3f(explicit.ox, explicit.oy, explicit.oz);
            }
            Vector3f paired = pairedWingPivot(paths);
            if (paired != null) return paired;
            if (explicit != null && looksLikePlayerSpace(bounds)) {
                Vector3f central = centralGeometryPivot(cubes, bounds);
                if (central != null) return central;
            }
        } else {
            for (String preferred : new String[]{"head_attachment", "head", "base"}) {
                Transform root = firstRootMatching(paths, preferred);
                if (root != null) return new Vector3f(root.ox, root.oy, root.oz);
            }
        }
        return new Vector3f(bounds.centerX() / PIXEL, bounds.centerY() / PIXEL, bounds.centerZ() / PIXEL);
    }

    /** Uses the torso-width portion of world-space geometry for origin-local back groups. */
    private static Vector3f centralGeometryPivot(List<Cube> cubes, Bounds bounds) {
        float centralBand = Math.min(0.5F, Math.max(0.18F, bounds.width() * 0.12F));
        List<Float> ys = new ArrayList<>();
        List<Float> zs = new ArrayList<>();
        for (Cube cube : cubes) {
            Matrix4f transform = new Matrix4f();
            for (Transform parent : cube.parents) parent.applyStatic(transform);
            transform.mul(cube.localTransform());
            Vector3f center = transform.transformPosition(new Vector3f(
                    (cube.x1 + cube.x2) * 0.5F * PIXEL,
                    (cube.y1 + cube.y2) * 0.5F * PIXEL,
                    (cube.z1 + cube.z2) * 0.5F * PIXEL
            ));
            if (Math.abs(center.x - bounds.centerX()) > centralBand) continue;
            ys.add(center.y / PIXEL);
            zs.add(center.z / PIXEL);
        }
        if (ys.isEmpty()) return null;
        return new Vector3f(bounds.centerX() / PIXEL, median(ys), median(zs));
    }

    private static float median(List<Float> values) {
        values.sort(Float::compare);
        int middle = values.size() / 2;
        return (values.size() & 1) == 0
                ? (values.get(middle - 1) + values.get(middle)) * 0.5F
                : values.get(middle);
    }

    private static Transform firstRootMatching(Map<String, List<Transform>> paths, String fragment) {
        for (Map.Entry<String, List<Transform>> entry : paths.entrySet()) {
            if (entry.getValue().size() == 1 && entry.getKey().contains(fragment)) {
                return entry.getValue().getFirst();
            }
        }
        return null;
    }

    /** A bilateral group pair is a reliable authored hinge even when no root bone is named. */
    private static Vector3f pairedWingPivot(Map<String, List<Transform>> paths) {
        Transform left = null;
        Transform right = null;
        for (Map.Entry<String, List<Transform>> entry : paths.entrySet()) {
            if (entry.getValue().size() != 1 || !entry.getKey().contains("wing")) continue;
            String name = entry.getKey();
            if (name.contains("left") || name.endsWith("_l") || name.endsWith(".l")) {
                left = entry.getValue().getFirst();
            } else if (name.contains("right") || name.endsWith("_r") || name.endsWith(".r")) {
                right = entry.getValue().getFirst();
            }
        }
        if (left == null || right == null) return null;
        return new Vector3f((left.ox + right.ox) * 0.5F,
                (left.oy + right.oy) * 0.5F,
                (left.oz + right.oz) * 0.5F);
    }

    private static boolean nearZero(float x, float y, float z) {
        return Math.abs(x) < 0.001F && Math.abs(y) < 0.001F && Math.abs(z) < 0.001F;
    }

    private static boolean looksLikePlayerSpace(Bounds bounds) {
        return bounds.minY() > 8.0F * PIXEL || bounds.maxY() > 16.0F * PIXEL;
    }

    private static Transform lastTransform(List<Transform> path) {
        return path == null || path.isEmpty() ? null : path.getLast();
    }

    private static Vector3f groupPivotInModelSpace(List<Transform> path) {
        Matrix4f parentTransform = new Matrix4f();
        for (int index = 0; index < path.size() - 1; index++) {
            path.get(index).applyStatic(parentTransform);
        }
        Transform group = path.getLast();
        return parentTransform.transformPosition(new Vector3f(
                group.ox * PIXEL, group.oy * PIXEL, group.oz * PIXEL
        )).mul(1.0F / PIXEL);
    }

    Bounds bounds() {
        return bounds;
    }

    /** Bounds after the same attachment transform used on the vanilla head. */
    Bounds headAttachedBounds() {
        return attachedBounds(-0.5F, 0.0F);
    }

    /** Bounds in the standing player's model space, shared by catalog fitting and attachments. */
    Bounds attachedBounds(float targetY, float targetZ) {
        float pivotX = attachmentPivot.x * PIXEL;
        float pivotY = attachmentPivot.y * PIXEL;
        float pivotZ = attachmentPivot.z * PIXEL;
        return new Bounds(bounds.minX - pivotX, targetY - bounds.maxY + pivotY,
                targetZ + bounds.minZ - pivotZ, bounds.maxX - pivotX,
                targetY - bounds.minY + pivotY, targetZ + bounds.maxZ - pivotZ);
    }

    /**
     * Keeps wings with differently authored root pivots centered on the same
     * upper-back point. Without this adjustment, bottom-heavy meshes can hang
     * to the waist while top-heavy pairs can intersect the head.
     */
    float attachmentYForVisualCenter(float targetY) {
        return targetY + bounds.centerY() - attachmentPivot.y * PIXEL;
    }

    void transformToAttachment(MatrixStack matrices, float targetX, float targetY,
                               float targetZ, float scale, boolean flipY,
                               float yawDegrees) {
        matrices.translate(targetX, targetY, targetZ);
        if (yawDegrees != 0.0F) {
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yawDegrees));
        }
        matrices.scale(scale, flipY ? -scale : scale, scale);
        matrices.translate(-attachmentPivot.x * PIXEL,
                -attachmentPivot.y * PIXEL, -attachmentPivot.z * PIXEL);
    }

    void translateAttachmentTo(MatrixStack matrices, float targetX, float targetY, float targetZ) {
        matrices.translate(targetX - attachmentPivot.x * PIXEL,
                targetY - attachmentPivot.y * PIXEL,
                targetZ - attachmentPivot.z * PIXEL);
    }

    void rotateAroundRootX(MatrixStack matrices, float degrees) {
        rotateAroundAttachment(matrices, RotationAxis.POSITIVE_X, degrees);
    }

    void rotateAroundRootY(MatrixStack matrices, float degrees) {
        rotateAroundAttachment(matrices, RotationAxis.POSITIVE_Y, degrees);
    }

    void rotateAroundRootZ(MatrixStack matrices, float degrees) {
        rotateAroundAttachment(matrices, RotationAxis.POSITIVE_Z, degrees);
    }

    private void rotateAroundAttachment(MatrixStack matrices, RotationAxis axis, float degrees) {
        if (degrees == 0.0F) return;
        matrices.translate(attachmentPivot.x * PIXEL, attachmentPivot.y * PIXEL, attachmentPivot.z * PIXEL);
        matrices.multiply(axis.rotationDegrees(degrees));
        matrices.translate(-attachmentPivot.x * PIXEL, -attachmentPivot.y * PIXEL, -attachmentPivot.z * PIXEL);
    }

    void render(MatrixStack matrices, VertexConsumerProvider consumers, int light,
                CosmeticsPhysics.Pose physics, MatrixStack.Entry stableLightingEntry) {
        render(matrices, consumers, light, physics, stableLightingEntry, true);
    }

    void render(MatrixStack matrices, VertexConsumerProvider consumers, int light,
                CosmeticsPhysics.Pose physics, MatrixStack.Entry stableLightingEntry, boolean includeDetail) {
        boolean flattenHierarchy = physics == CosmeticsRenderer.STATIC_POSE;
        renderInternal(matrices, consumers, light, physics, -1, flattenHierarchy, null, includeDetail);
    }

    /** Called once per cosmetic draw; outline reuses the exact same animation time. */
    void animate(String clip, double elapsedSeconds) {
        if (animations.isEmpty()) return;
        animation = animations.select(clip);
        animationTime = elapsedSeconds;
    }

    void renderCatalog(MatrixStack matrices, VertexConsumerProvider consumers, int light,
                       MatrixStack.Entry stableLightingEntry) {
        renderInternal(matrices, consumers, light, CosmeticsRenderer.STATIC_POSE,
                -1, true);
    }

    /** Render only the authored subtree attached to this live vanilla limb. */
    void renderLimb(String marker, MatrixStack matrices, VertexConsumerProvider consumers, int light,
                    boolean slimArm) {
        List<Transform> path = markerPaths.get(marker);
        if (path == null || path.isEmpty()) return;
        Vector3f pivot = groupPivotInModelSpace(path);
        matrices.push();
        try {
            // Blockbench +X is anatomical right; vanilla's right limb uses -X.
            if (slimArm) matrices.translate(marker.startsWith("right") ? PIXEL * 0.25F : -PIXEL * 0.25F, 0, 0);
            matrices.scale(slimArm ? -0.75F : -1.0F, -1.0F, 1.0F);
            matrices.translate(-pivot.x * PIXEL, -pivot.y * PIXEL, -pivot.z * PIXEL);
            renderInternal(matrices, consumers, light, CosmeticsRenderer.STATIC_POSE,
                    -1, true, marker);
        } finally {
            matrices.pop();
        }
    }

    /** Render only the authored subtree attached to the vanilla torso without limb X-mirroring. */
    void renderBodyAttachment(String marker, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
        List<Transform> path = markerPaths.get(marker);
        if (path == null || path.isEmpty()) return;
        Vector3f pivot = groupPivotInModelSpace(path);
        matrices.push();
        try {
            matrices.scale(1.0F, -1.0F, 1.0F);
            matrices.translate(-pivot.x * PIXEL, -pivot.y * PIXEL, -pivot.z * PIXEL);
            renderInternal(matrices, consumers, light, CosmeticsRenderer.STATIC_POSE,
                    -1, true, marker);
        } finally {
            matrices.pop();
        }
    }

    /** Preview-only geometry edges, using the same pose chains as the textured cosmetic. */
    void renderOutline(MatrixStack matrices, VertexConsumerProvider consumers,
                       CosmeticsPhysics.Pose physics, int color) {
        poseStamp++;
        VertexConsumer lines = consumers.getBuffer(RenderLayer.getLines());
        List<List<GeometryBatch>> batches = physics == CosmeticsRenderer.STATIC_POSE
                ? staticBatchesByTexture : animatedBatchesByTexture;
        for (List<GeometryBatch> textureBatches : batches) {
            for (GeometryBatch batch : textureBatches) {
                Matrix4f chain = batch.parents.isEmpty() ? null : groupChain(batch.parents, physics);
                if (chain != null) {
                    matrices.push();
                    multiplyPose(matrices.peek(), chain);
                }
                try {
                    float[] vertices = batch.vertices;
                    for (int quad = 0; quad < vertices.length; quad += BAKED_QUAD_STRIDE) {
                        for (int edge = 0; edge < 4; edge++) {
                            int from = quad + edge * 5;
                            int to = quad + ((edge + 1) & 3) * 5;
                            float dx = vertices[to] - vertices[from];
                            float dy = vertices[to + 1] - vertices[from + 1];
                            float dz = vertices[to + 2] - vertices[from + 2];
                            float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                            if (length < 0.00001F) continue;
                            MatrixStack.Entry position = matrices.peek();
                            position.getPositionMatrix().transformDirection(dx, dy, dz, NORMAL_VECTOR_SCRATCH).normalize();
                            float nx = NORMAL_VECTOR_SCRATCH.x;
                            float ny = NORMAL_VECTOR_SCRATCH.y;
                            float nz = NORMAL_VECTOR_SCRATCH.z;
                            lines.vertex(position, vertices[from], vertices[from + 1], vertices[from + 2])
                                    .color(color).normal(nx, ny, nz);
                            lines.vertex(position, vertices[to], vertices[to + 1], vertices[to + 2])
                                    .color(color).normal(nx, ny, nz);
                        }
                    }
                } finally {
                    if (chain != null) matrices.pop();
                }
            }
        }
    }

    private void renderInternal(MatrixStack matrices, VertexConsumerProvider consumers,
                                 int light, CosmeticsPhysics.Pose physics,
                                 int targetTexture, boolean flattenHierarchy) {
        renderInternal(matrices, consumers, light, physics, targetTexture, flattenHierarchy, null, true);
    }

    private void renderInternal(MatrixStack matrices, VertexConsumerProvider consumers,
                                int light, CosmeticsPhysics.Pose physics,
                                int targetTexture, boolean flattenHierarchy, String marker) {
        renderInternal(matrices, consumers, light, physics, targetTexture, flattenHierarchy, marker, true);
    }

    private void renderInternal(MatrixStack matrices, VertexConsumerProvider consumers,
                                int light, CosmeticsPhysics.Pose physics,
                                int targetTexture, boolean flattenHierarchy, String marker, boolean includeDetail) {
        poseStamp++;
        if (marker != null && targetTexture < 0 && flattenHierarchy) {
            List<MarkedBatch> marked = markerBatches.get(marker);
            if (marked == null || marked.isEmpty()) return;
            for (int i = 0, n = marked.size(); i < n; i++) {
                MarkedBatch entry = marked.get(i);
                if (entry.texture.id == null || (!includeDetail && entry.batch.detail)) continue;
                renderSingleBatch(entry.batch, entry.texture, matrices, consumers, light, physics);
            }
            return;
        }
        List<List<GeometryBatch>> batchesByTexture = flattenHierarchy
                ? staticBatchesByTexture : animatedBatchesByTexture;
        for (int textureIndex = 0; textureIndex < batchesByTexture.size(); textureIndex++) {
            if (targetTexture >= 0 && targetTexture != textureIndex) continue;
            Texture texture = textures.get(textureIndex);
            if (texture.id == null) continue;
            List<GeometryBatch> batches = batchesByTexture.get(textureIndex);
            if (batches.isEmpty()) continue;
            VertexConsumer out = null;
            for (int i = 0, n = batches.size(); i < n; i++) {
                GeometryBatch batch = batches.get(i);
                if (!includeDetail && batch.detail) continue;
                if (marker != null) {
                    boolean matched = false;
                    for (int p = 0, pn = batch.parents.size(); p < pn; p++) {
                        if (batch.parents.get(p).name.equals(marker)) {
                            matched = true;
                            break;
                        }
                    }
                    if (!matched) continue;
                }
                if (out == null) out = consumers.getBuffer(texture.layer);
                renderSingleBatch(batch, texture, out, matrices, light, physics);
            }
        }
    }

    private void renderSingleBatch(GeometryBatch batch, Texture texture, VertexConsumer out,
                                   MatrixStack matrices, int light, CosmeticsPhysics.Pose physics) {
        Matrix4f chain = batch.parents.isEmpty() ? null : groupChain(batch.parents, physics);
        boolean pushed = chain != null;
        if (pushed) {
            matrices.push();
            multiplyPose(matrices.peek(), chain);
        }
        try {
            int tint = 0xFFFFFFFF;
            if (texture.emissive) {
                int phase = batch.parents.isEmpty() ? 0 : batch.parents.get(batch.parents.size() - 1).name.hashCode();
                double period = animation == null ? 3 : Math.max(.001, animation.length());
                double wave = 0.5 + 0.5 * Math.sin((animationTime % period) / period * Math.PI * 2 + (phase & 15) * Math.PI / 8);
                int brightness = (int) (175 + 80 * wave);
                tint = 0xFF000000 | brightness << 16 | brightness << 8 | brightness;
            }
            tint = ((int) (255 * CosmeticsRenderer.previewAlpha()) << 24) | (tint & 0x00FFFFFF);
            emitBatch(batch, out, matrices.peek(), texture.emissive ? 0x00F000F0 : light, tint);
        } finally {
            if (pushed) matrices.pop();
        }
    }

    private void renderSingleBatch(GeometryBatch batch, Texture texture, MatrixStack matrices,
                                   VertexConsumerProvider consumers, int light, CosmeticsPhysics.Pose physics) {
        renderSingleBatch(batch, texture, consumers.getBuffer(texture.layer), matrices, light, physics);
    }

    private static void emitBatch(GeometryBatch batch, VertexConsumer out,
                                  MatrixStack.Entry position, int light, int color) {
        Matrix4f posMat = position.getPositionMatrix();
        float m00 = posMat.m00(), m01 = posMat.m01(), m02 = posMat.m02();
        float m10 = posMat.m10(), m11 = posMat.m11(), m12 = posMat.m12();
        float m20 = posMat.m20(), m21 = posMat.m21(), m22 = posMat.m22();
        float m30 = posMat.m30(), m31 = posMat.m31(), m32 = posMat.m32();
        var normMat = position.getNormalMatrix();
        float n00 = normMat.m00, n01 = normMat.m01, n02 = normMat.m02;
        float n10 = normMat.m10, n11 = normMat.m11, n12 = normMat.m12;
        float n20 = normMat.m20, n21 = normMat.m21, n22 = normMat.m22;
        float[] data = batch.vertices;
        for (int offset = 0; offset < data.length; offset += BAKED_QUAD_STRIDE) {
            float dnx = data[offset + 20], dny = data[offset + 21], dnz = data[offset + 22];
            float nx = n00 * dnx + n10 * dny + n20 * dnz;
            float ny = n01 * dnx + n11 * dny + n21 * dnz;
            float nz = n02 * dnx + n12 * dny + n22 * dnz;
            float lenSq = nx * nx + ny * ny + nz * nz;
            if (Math.abs(lenSq - 1.0F) > 1.0E-3F && lenSq > 1.0E-10F) {
                float inv = (float) (1.0 / Math.sqrt(lenSq));
                nx *= inv;
                ny *= inv;
                nz *= inv;
            }
            for (int v = 0; v < 20; v += 5) {
                int o = offset + v;
                float x = data[o], y = data[o + 1], z = data[o + 2];
                out.vertex(
                        m00 * x + m10 * y + m20 * z + m30,
                        m01 * x + m11 * y + m21 * z + m31,
                        m02 * x + m12 * y + m22 * z + m32,
                        color, data[o + 3], data[o + 4], OverlayTexture.DEFAULT_UV,
                        light, nx, ny, nz);
            }
        }
    }

    private static boolean isFaceFullyTransparent(Texture texture, Face face) {
        NativeImage image = texture.image;
        if (image == null || texture.width <= 0 || texture.height <= 0
                || image.getWidth() != texture.width || image.getHeight() != texture.height) {
            return false;
        }
        int x0 = Math.max(0, (int) Math.floor(Math.min(face.uv[0], face.uv[2])));
        int x1 = Math.min(texture.width, (int) Math.ceil(Math.max(face.uv[0], face.uv[2])));
        int y0 = Math.max(0, (int) Math.floor(Math.min(face.uv[1], face.uv[3])));
        int y1 = Math.min(texture.height, (int) Math.ceil(Math.max(face.uv[1], face.uv[3])));
        if (x1 <= x0 || y1 <= y0) return false;
        for (int py = y0; py < y1; py++) {
            for (int px = x0; px < x1; px++) {
                if (((image.getColorArgb(px, py) >>> 24) & 0xFF) != 0) return false;
            }
        }
        return true;
    }

    /** Bakes cube transforms, face vertices, normals and UVs into texture/pose-chain batches. */
    private static List<List<GeometryBatch>> buildGeometryBatches(
            List<Cube> cubes, List<Texture> textures, boolean flattenHierarchy,
            BlockbenchAnimation animations, float inflation) {
        List<Map<BatchKey, FloatBuilder>> buildersByTexture = new ArrayList<>(textures.size());
        for (int index = 0; index < textures.size(); index++) {
            buildersByTexture.add(new LinkedHashMap<>());
        }

        Vector3f vertex = new Vector3f();
        Vector3f normal = new Vector3f();
        for (Cube cube : cubes) {
            boolean hasDynamicParent = cube.parents.stream()
                    .anyMatch(transform -> transform.depthFlex() != 0.0F);
            boolean hasAuthoredAnimation = cube.parents.stream()
                     .anyMatch(transform -> animations.animates(transform.uuid));
            boolean limbAttachment = cube.parents.stream().anyMatch(transform -> transform.name.endsWith("_attachment"));
            List<Transform> runtimeParents = !limbAttachment && !hasAuthoredAnimation && (flattenHierarchy || !hasDynamicParent)
                    ? List.of() : cube.parents;
            float maxDim = Math.max(Math.abs(cube.x2 - cube.x1),
                    Math.max(Math.abs(cube.y2 - cube.y1), Math.abs(cube.z2 - cube.z1)));
            boolean smallCube = maxDim < 1.15F;
            Matrix4f local = new Matrix4f();
            if (runtimeParents.isEmpty()) {
                for (Transform parent : cube.parents) parent.applyStatic(local);
            }
            local.mul(cube.localTransform());
            Matrix3f normalTransform = local.get3x3(new Matrix3f());

            for (FaceSpec spec : FACE_SPECS) {
                Face face = cube.faces.get(spec.name);
                if (face == null || face.textureIndex < 0
                        || face.textureIndex >= textures.size()) continue;
                Texture texture = textures.get(face.textureIndex);
                if (texture.width <= 0 || texture.height <= 0) continue;
                if (isFaceFullyTransparent(texture, face)) continue;

                boolean detailBatch = smallCube && !texture.emissive;
                Map<BatchKey, FloatBuilder> textureBuilders =
                        buildersByTexture.get(face.textureIndex);
                FloatBuilder builder = textureBuilders.computeIfAbsent(
                        new BatchKey(runtimeParents, detailBatch), ignored -> new FloatBuilder());
                float u0 = face.uv[0] / texture.width;
                float v0 = face.uv[1] / texture.height;
                float u1 = face.uv[2] / texture.width;
                float v1 = face.uv[3] / texture.height;
                int uvShift = Math.floorMod(face.rotation / 90, 4);

                for (int vertexIndex = 0; vertexIndex < 4; vertexIndex++) {
                    int coordinates = vertexIndex * 3;
                    vertex.set((spec.vertices[coordinates] == 0.0F ? cube.x1 - inflation : cube.x2 + inflation) * PIXEL,
                            (spec.vertices[coordinates + 1] == 0.0F ? cube.y1 - inflation : cube.y2 + inflation) * PIXEL,
                            (spec.vertices[coordinates + 2] == 0.0F ? cube.z1 - inflation : cube.z2 + inflation) * PIXEL);
                    local.transformPosition(vertex);
                    int uvIndex = (vertexIndex - uvShift) & 3;
                    builder.add(vertex.x);
                    builder.add(vertex.y);
                    builder.add(vertex.z);
                    builder.add((uvIndex == 0 || uvIndex == 3) ? u0 : u1);
                    builder.add(uvIndex < 2 ? v1 : v0);
                }

                normal.set(spec.nx, spec.ny, spec.nz).mul(normalTransform).normalize();
                builder.add(normal.x);
                builder.add(normal.y);
                builder.add(normal.z);
            }
        }

        List<List<GeometryBatch>> result = new ArrayList<>(textures.size());
        for (int textureIndex = 0; textureIndex < textures.size(); textureIndex++) {
            List<GeometryBatch> textureBatches = new ArrayList<>();
            for (Map.Entry<BatchKey, FloatBuilder> entry
                    : buildersByTexture.get(textureIndex).entrySet()) {
                float[] data = entry.getValue().toArray();
                if (data.length > 0) {
                    textureBatches.add(new GeometryBatch(entry.getKey().parents, entry.getKey().detail, data));
                }
            }
            result.add(List.copyOf(textureBatches));
        }
        return List.copyOf(result);
    }

    private Matrix4f groupChain(List<Transform> parents, CosmeticsPhysics.Pose physics) {
        Matrix4f previous = null;
        for (Transform transform : parents) {
            GroupPose pose = groupPoses.get(transform);
            if (pose.stamp != poseStamp) {
                float flex = transform.depthFlex();
                if (animation != null && animation.bones().containsKey(transform.uuid)) {
                    animation.sample(transform.uuid, animationTime, pose.animationValues);
                    if (previous == null) pose.chain.identity();
                    else pose.chain.set(previous);
                    BlockbenchAnimation.apply(pose.chain, transform.ox, transform.oy, transform.oz,
                            transform.rx, transform.ry, transform.rz, pose.animationValues,
                            physics.segmentYaw() * flex * pose.side, physics.segmentPitch() * flex);
                } else {
                    if (previous == null) pose.chain.set(pose.pivotRotation);
                    else pose.chain.set(previous).mul(pose.pivotRotation);
                    if (flex != 0.0F) {
                        pose.chain.rotateY((float) Math.toRadians(physics.segmentYaw() * flex * pose.side));
                        pose.chain.rotateX((float) Math.toRadians(physics.segmentPitch() * flex));
                    }
                }
                pose.chain.translate(-transform.ox * PIXEL, -transform.oy * PIXEL, -transform.oz * PIXEL);
                pose.stamp = poseStamp;
            }
            previous = pose.chain;
        }
        return previous;
    }

    private static void multiplyPose(MatrixStack.Entry entry, Matrix4f transform) {
        entry.getPositionMatrix().mul(transform);
        // Authored scale can be nonuniform (frog blinks); normals need inverse transpose.
        entry.getNormalMatrix().mul(transform.normal(NORMAL_SCRATCH));
    }

    private static final class GroupPose {
        private final Matrix4f pivotRotation = new Matrix4f();
        private final Matrix4f chain = new Matrix4f();
        private final float[] animationValues = new float[9];
        private final float side;
        private int stamp = Integer.MIN_VALUE;

        private GroupPose(Transform transform) {
            pivotRotation.translation(transform.ox * PIXEL, transform.oy * PIXEL, transform.oz * PIXEL)
                    .rotateZ((float) Math.toRadians(transform.rz))
                    .rotateY((float) Math.toRadians(transform.ry))
                    .rotateX((float) Math.toRadians(transform.rx));
            side = transform.sideSign();
        }
    }

    private static Bounds calculateBounds(List<Cube> cubes) {
        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY, minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;
        for (Cube cube : cubes) {
            Matrix4f transform = new Matrix4f();
            for (Transform parent : cube.parents) parent.applyStatic(transform);
            transform.mul(cube.localTransform());
            for (float x : new float[]{cube.x1, cube.x2}) {
                for (float y : new float[]{cube.y1, cube.y2}) {
                    for (float z : new float[]{cube.z1, cube.z2}) {
                        Vector3f point = transform.transformPosition(new Vector3f(x * PIXEL, y * PIXEL, z * PIXEL));
                        minX = Math.min(minX, point.x);
                        minY = Math.min(minY, point.y);
                        minZ = Math.min(minZ, point.z);
                        maxX = Math.max(maxX, point.x);
                        maxY = Math.max(maxY, point.y);
                        maxZ = Math.max(maxZ, point.z);
                    }
                }
            }
        }
        if (!Float.isFinite(minX)) return new Bounds(-0.5F, -0.5F, -0.5F, 0.5F, 0.5F, 0.5F);
        return new Bounds(minX, minY, minZ, maxX, maxY, maxZ);
    }

    void registerTextures(String modelKey) throws IOException {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) throw new IOException("Minecraft client is not ready");
        for (int index = 0; index < textures.size(); index++) {
            Texture texture = textures.get(index);
            if (texture.image == null) throw new IOException("Texture was already uploaded or released");
            Identifier id = Identifier.of("phaze", "dynamic/cosmetics/" + modelKey + "/" + index);
            client.getTextureManager().destroyTexture(id);
            NativeImage image = texture.image;
            texture.image = null;
            client.getTextureManager().registerTexture(id, new NativeImageBackedTexture(image));
            texture.id = id;
            texture.layer = texture.emissive ? RenderLayer.getEntityTranslucent(id) : RenderLayer.getEntityCutoutNoCull(id);
        }
        buildCatalogBuffers();
    }

    private void buildCatalogBuffers() {
        closeCatalogBuffers();
        // A static VBO would freeze authored curves. Dynamic cards still use the existing
        // texture/pose batches and the UI's 15 FPS snapshot cache, with no geometry rebuild.
        if (!animations.isEmpty()) return;
        for (int textureIndex = 0; textureIndex < textures.size(); textureIndex++) {
            Texture texture = textures.get(textureIndex);
            if (texture.id == null) continue;
            if (staticBatchesByTexture.get(textureIndex).isEmpty()) continue;
            RenderLayer layer = texture.layer;
            int targetTexture = textureIndex;
            VertexBuffer buffer = VertexBuffer.createAndUpload(
                    VertexFormat.DrawMode.QUADS,
                    VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,
                    out -> {
                        MatrixStack baked = new MatrixStack();
                        VertexConsumerProvider provider = requested ->
                                requested == layer || requested.equals(layer)
                                        ? out : DiscardingVertexConsumer.INSTANCE;
                        renderInternal(baked, provider, 0x00F000F0,
                                CosmeticsRenderer.STATIC_POSE, targetTexture, true);
                    }
            );
            catalogBuffers.add(new CatalogBuffer(layer, buffer));
        }
    }

    boolean renderCatalogBuffers(MatrixStack matrices) {
        if (catalogBuffers.isEmpty()) return false;
        Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix())
                .mul(matrices.peek().getPositionMatrix());
        for (CatalogBuffer catalogBuffer : catalogBuffers) {
            catalogBuffer.layer.startDrawing();
            CardSnapshotCache.rebindActiveCaptureTarget();
            catalogBuffer.buffer.bind();
            catalogBuffer.buffer.draw(modelView, RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
            VertexBuffer.unbind();
            catalogBuffer.layer.endDrawing();
        }
        return true;
    }

    private void closeCatalogBuffers() {
        for (CatalogBuffer buffer : catalogBuffers) buffer.buffer.close();
        catalogBuffers.clear();
    }

    void close() {
        closeCatalogBuffers();
        closeDecodedTextures(textures);
    }

    private static final class Texture {
        private final int fileId;
        private final String uuid;
        private final int width;
        private final int height;
        private final boolean emissive;
        private NativeImage image;
        private Identifier id;
        private RenderLayer layer;

        private Texture(int fileId, String uuid, int width, int height, NativeImage image, boolean emissive) {
            this.fileId = fileId;
            this.uuid = uuid;
            this.width = width;
            this.height = height;
            this.image = image;
            this.emissive = emissive;
        }
    }

    private record CatalogBuffer(RenderLayer layer, VertexBuffer buffer) { }

    private enum DiscardingVertexConsumer implements VertexConsumer {
        INSTANCE;
        @Override public VertexConsumer vertex(float x, float y, float z) { return this; }
        @Override public VertexConsumer color(int red, int green, int blue, int alpha) { return this; }
        @Override public VertexConsumer texture(float u, float v) { return this; }
        @Override public VertexConsumer overlay(int u, int v) { return this; }
        @Override public VertexConsumer light(int u, int v) { return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { return this; }
    }

    private static final class Cube {
        private final float x1, y1, z1, x2, y2, z2;
        private final float ox, oy, oz, rx, ry, rz;
        private final Map<String, Face> faces;
        private Matrix4f localTransform;
        private List<Transform> parents = List.of();

        private Cube(float x1, float y1, float z1, float x2, float y2, float z2,
                     float ox, float oy, float oz, float rx, float ry, float rz,
                     Map<String, Face> faces) {
            this.x1 = x1; this.y1 = y1; this.z1 = z1;
            this.x2 = x2; this.y2 = y2; this.z2 = z2;
            this.ox = ox; this.oy = oy; this.oz = oz;
            this.rx = rx; this.ry = ry; this.rz = rz;
            this.faces = faces;
        }

        static Cube read(JsonObject object, Map<String, Integer> textureIndices) {
            if (!"cube".equalsIgnoreCase(string(object, "type"))) return null;
            float[] from = numbers(object.getAsJsonArray("from"), 3);
            float[] to = numbers(object.getAsJsonArray("to"), 3);
            if (from == null || to == null) return null;
            float[] origin = numbersOrDefault(object.getAsJsonArray("origin"), 3, 0.0F);
            float[] rotation = numbersOrDefault(object.getAsJsonArray("rotation"), 3, 0.0F);
            Map<String, Face> faces = new HashMap<>();
            JsonObject rawFaces = object.getAsJsonObject("faces");
            if (rawFaces != null) {
                for (Map.Entry<String, JsonElement> entry : rawFaces.entrySet()) {
                    if (!entry.getValue().isJsonObject()) continue;
                    JsonObject raw = entry.getValue().getAsJsonObject();
                    float[] uv = numbers(raw.getAsJsonArray("uv"), 4);
                    String textureKey = string(raw, "texture");
                    Integer texture = textureIndices.get(textureKey);
                    if (uv != null && texture != null && texture >= 0) {
                        faces.put(entry.getKey().toLowerCase(Locale.ROOT),
                                new Face(uv, texture, integer(raw, "rotation", 0)));
                    }
                }
            }
            return faces.isEmpty() ? null : new Cube(
                    from[0], from[1], from[2], to[0], to[1], to[2],
                    origin[0], origin[1], origin[2], rotation[0], rotation[1], rotation[2], faces);
        }

        private Matrix4f localTransform() {
            if (localTransform == null) {
                localTransform = new Matrix4f()
                        .translation(ox * PIXEL, oy * PIXEL, oz * PIXEL)
                        .rotateZ((float) Math.toRadians(rz))
                        .rotateY((float) Math.toRadians(ry))
                        .rotateX((float) Math.toRadians(rx))
                        .translate(-ox * PIXEL, -oy * PIXEL, -oz * PIXEL);
            }
            return localTransform;
        }
    }

    private record Face(float[] uv, int textureIndex, int rotation) { }

    private record FaceSpec(String name, float[] vertices, float nx, float ny, float nz) { }

    private record BatchKey(List<Transform> parents, boolean detail) { }

    private record GeometryBatch(List<Transform> parents, boolean detail, float[] vertices) { }

    private static final class FloatBuilder {
        private float[] values = new float[BAKED_QUAD_STRIDE * 16];
        private int size;

        void add(float value) {
            if (size == values.length) {
                values = java.util.Arrays.copyOf(values, values.length * 2);
            }
            values[size++] = value;
        }

        float[] toArray() {
            return java.util.Arrays.copyOf(values, size);
        }
    }

    private record Transform(String uuid, String name,
                             float ox, float oy, float oz,
                             float rx, float ry, float rz, int depth) {
        Transform atDepth(int value) {
            return new Transform(uuid, name, ox, oy, oz, rx, ry, rz, value);
        }

        void applyStatic(Matrix4f matrix) {
            matrix.translate(ox * PIXEL, oy * PIXEL, oz * PIXEL)
                    .rotateZ((float) Math.toRadians(rz))
                    .rotateY((float) Math.toRadians(ry))
                    .rotateX((float) Math.toRadians(rx))
                    .translate(-ox * PIXEL, -oy * PIXEL, -oz * PIXEL);
        }

        float depthFlex() {
            return switch (depth) {
                case 0 -> 0.0F;
                case 1 -> 0.08F;
                case 2 -> 0.24F;
                case 3 -> 0.48F;
                case 4 -> 0.74F;
                default -> 1.0F;
            };
        }

        float sideSign() {
            return name.toLowerCase(Locale.ROOT).contains("left")
                    || name.toLowerCase(Locale.ROOT).endsWith("_l") ? -1.0F : 1.0F;
        }
    }

    record Bounds(float minX, float minY, float minZ,
                  float maxX, float maxY, float maxZ) {
        float width() { return Math.max(0.001F, maxX - minX); }
        float height() { return Math.max(0.001F, maxY - minY); }
        float depth() { return Math.max(0.001F, maxZ - minZ); }
        float centerX() { return (minX + maxX) * 0.5F; }
        float centerY() { return (minY + maxY) * 0.5F; }
        float centerZ() { return (minZ + maxZ) * 0.5F; }
        boolean frontIsXAxis() { return width() < depth(); }
    }

    private static String string(JsonObject object, String key) {
        return object.has(key) && object.get(key).isJsonPrimitive()
                ? object.get(key).getAsString() : "";
    }

    private static int integer(JsonObject object, String key, int fallback) {
        if (!object.has(key) || !object.get(key).isJsonPrimitive()) return fallback;
        try {
            return object.get(key).getAsInt();
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static float[] numbers(JsonArray array, int expected) {
        if (array == null || array.size() != expected) return null;
        float[] values = new float[expected];
        for (int index = 0; index < expected; index++) values[index] = array.get(index).getAsFloat();
        return values;
    }

    private static float[] numbersOrDefault(JsonArray array, int expected, float fallback) {
        float[] values = numbers(array, expected);
        if (values != null) return values;
        values = new float[expected];
        java.util.Arrays.fill(values, fallback);
        return values;
    }
}

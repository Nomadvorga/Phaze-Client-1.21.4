package vorga.phazeclient.implement.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Exercises the production geometry parser and pose-chain caches without decoding PNGs or using GL. */
public final class BlockbenchModelAnimationChecks {
    private static final Path MODELS = Path.of("src/main/resources/assets/phaze/cosmetics/models");
    private static final CosmeticsPhysics.Pose NO_PHYSICS = new CosmeticsPhysics.Pose(0, 0, 0, 0);
    private static int assertions;

    public static void main(String[] args) throws Exception {
        int count = 0;
        try (var files = Files.list(MODELS)) {
            for (Path path : files.filter(file -> file.toString().endsWith(".bbmodel")).toList()) {
                JsonObject source = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
                BlockbenchAnimation animations = BlockbenchAnimation.read(source);
                BlockbenchWingModel model = geometry(source, animations);
                for (var clip : animations.clips().values()) {
                    for (String uuid : clip.bones().keySet()) {
                        require(findParents(model, "animatedBatchesByTexture", uuid) != null,
                                path + " world batches retain animated bone " + uuid);
                        require(findParents(model, "staticBatchesByTexture", uuid) != null,
                                path + " catalog batches retain animated bone " + uuid);
                    }
                }
                if (path.getFileName().toString().equals("angel.bbmodel")) haloMoves(model);
                if (path.getFileName().toString().equals("frog.bbmodel")) blinkScales(model);
                if (path.getFileName().toString().equals("angel_wings.bbmodel")) wingClipsMove(model);
                if (source.has("phaze")) limbLoops(model, source, animations);
                if (List.of("frog.bbmodel", "gold_crown.bbmodel", "angel.bbmodel").contains(path.getFileName().toString())) {
                    headwearClearance(model, geometry(source, animations, CosmeticsState.CosmeticType.HAT));
                }
                count++;
            }
        }
        require(count == 54, "complete geometry catalog checked");
        System.out.println("Blockbench model integration: " + assertions + " checks passed across " + count + " models");
    }

    private static void haloMoves(BlockbenchWingModel model) throws Exception {
        String uuid = "63135ecd-3504-429a-a202-baba4c8753df";
        for (String batches : List.of("animatedBatchesByTexture", "staticBatchesByTexture")) {
            List<?> parents = findParents(model, batches, uuid);
            Vector3f first = firstVertex(model, batches, uuid);
            Vector3f rest = pose(model, parents, "idle", 0).transformPosition(new Vector3f(first));
            Vector3f moved = pose(model, parents, "idle", 0.5).transformPosition(new Vector3f(first));
            near(rest.x, moved.x, "halo x stays attached in " + batches);
            near(rest.y + 0.4F / 16, moved.y, "real halo vertex moves by authored 0.4 pixels in " + batches);
            near(rest.z, moved.z, "halo z stays attached in " + batches);
        }
    }

    private static void limbLoops(BlockbenchWingModel model, JsonObject source,
                                  BlockbenchAnimation animations) throws Exception {
        var clip = animations.select("idle");
        require(clip.length() >= 1.5 && clip.length() <= 3.0, "decorative animation lasts 1.5-3 seconds");
        Map<?, ?> markers = (Map<?, ?>) field(model, "markerPaths");
        for (JsonElement marker : source.getAsJsonObject("phaze").getAsJsonArray("attachment_markers")) {
            String name = marker.getAsString();
            List<?> path = (List<?>) markers.get(name);
            require(path != null && path.size() == 1, "independent limb attachment " + name);
            Object root = path.getFirst();
            float x = ((Number) field(root, "ox")).floatValue();
            if (name.contains("arm") || name.contains("leg")) {
                near(Math.abs(x), name.contains("arm") ? 5 : 1.9F, "vanilla limb pivot x");
                near(((Number) field(root, "oy")).floatValue(), name.contains("arm") ? 22 : 12, "vanilla limb pivot y");
                require(name.startsWith("right") ? x > 0 : x < 0, "anatomical attachment side");
            } else if ("body_attachment".equals(name)) {
                near(x, 0, "torso attachment x");
                near(((Number) field(root, "oy")).floatValue(), 24, "torso attachment y");
            } else {
                near(x, 0, "origin-local attachment x");
                near(((Number) field(root, "oy")).floatValue(), 0, "origin-local attachment y");
            }
        }
        for (String batches : List.of("animatedBatchesByTexture", "staticBatchesByTexture")) {
            for (Object texture : (List<?>) field(model, batches)) for (Object batch : (List<?>) texture) {
                List<?> parents = (List<?>) field(batch, "parents");
                long roots = parents.stream().filter(parent -> {
                    try { return ((String) field(parent, "name")).endsWith("_attachment"); }
                    catch (Exception error) { throw new RuntimeException(error); }
                }).count();
                require(roots == 1, "each mesh batch retains exactly its own limb attachment");
                Matrix4f start = new Matrix4f(pose(model, parents, "idle", .1875));
                require(start.equals(pose(model, parents, "idle", 1000 * clip.length() + .1875), .00001F), "no drift after thousand loops");
                require(new Matrix4f(pose(model, parents, "idle", 0)).equals(
                        pose(model, parents, "idle", clip.length() - 0.000001), .001F), "pose closes at the loop seam");
            }
        }
    }

    private static void blinkScales(BlockbenchWingModel model) throws Exception {
        String uuid = "dddd3db6-c8cf-4926-a8cd-f3823b7ba587";
        for (String batches : List.of("animatedBatchesByTexture", "staticBatchesByTexture")) {
            List<?> parents = findParents(model, batches, uuid);
            Object eye = parents.getLast();
            float pivotY = ((Number) field(eye, "oy")).floatValue() / 16;
            Vector3f first = firstVertex(model, batches, uuid);
            Vector3f open = pose(model, parents, "idle", 0).transformPosition(new Vector3f(first));
            Vector3f closed = pose(model, parents, "idle", 1.48).transformPosition(new Vector3f(first));
            near(open.x, closed.x, "blink leaves real vertex width intact in " + batches);
            near(pivotY + (open.y - pivotY) * 0.1F, closed.y, "real eye scales around its parsed pivot in " + batches);
            near(open.z, closed.z, "blink leaves real vertex depth intact in " + batches);
        }
    }

    private static void wingClipsMove(BlockbenchWingModel model) throws Exception {
        String uuid = "34f6c83e-07de-4ee1-a17b-3f04a3f1f782";
        for (String batches : List.of("animatedBatchesByTexture", "staticBatchesByTexture")) {
            List<?> parents = findParents(model, batches, uuid);
            Vector3f first = firstVertex(model, batches, uuid);
            Vector3f idle = pose(model, parents, "idle", 0).transformPosition(new Vector3f(first));
            Vector3f flap = pose(model, parents, "flap", 0).transformPosition(new Vector3f(first));
            Vector3f glide = pose(model, parents, "glide", 0).transformPosition(new Vector3f(first));
            require(idle.distance(flap) > 0.001F, "flap selects a distinct authored vertex pose in " + batches);
            require(idle.distance(glide) > 0.001F, "glide selects a distinct authored vertex pose in " + batches);
            Matrix4f held = new Matrix4f(pose(model, parents, "fold", 100));
            require(held.equals(pose(model, parents, "fold", 1), 0.00001F), "fold holds in actual pose chain");
            Matrix4f firstLoop = new Matrix4f(pose(model, parents, "idle", 0.1875));
            require(firstLoop.equals(pose(model, parents, "idle", 3.1875), 0.00001F), "loop repeats in actual pose chain");
        }
    }

    private static Matrix4f pose(BlockbenchWingModel model, List<?> parents, String clip, double time) throws Exception {
        model.animate(clip, time);
        Field stamp = BlockbenchWingModel.class.getDeclaredField("poseStamp");
        stamp.setAccessible(true);
        stamp.setInt(model, stamp.getInt(model) + 1);
        Method chain = BlockbenchWingModel.class.getDeclaredMethod("groupChain", List.class, CosmeticsPhysics.Pose.class);
        chain.setAccessible(true);
        return (Matrix4f) chain.invoke(model, parents, NO_PHYSICS);
    }

    private static List<?> findParents(BlockbenchWingModel model, String field, String uuid) throws Exception {
        for (Object texture : (List<?>) field(model, field)) {
            for (Object batch : (List<?>) texture) {
                List<?> parents = (List<?>) field(batch, "parents");
                for (Object transform : parents) if (uuid.equals(field(transform, "uuid"))) return parents;
            }
        }
        return null;
    }

    private static Vector3f firstVertex(BlockbenchWingModel model, String field, String uuid) throws Exception {
        for (Object texture : (List<?>) field(model, field)) {
            for (Object batch : (List<?>) texture) {
                List<?> parents = (List<?>) field(batch, "parents");
                if (!parents.isEmpty() && uuid.equals(field(parents.getLast(), "uuid"))) {
                    float[] data = (float[]) field(batch, "vertices");
                    return new Vector3f(data[0], data[1], data[2]);
                }
            }
        }
        throw new AssertionError("No direct geometry for bone " + uuid);
    }

    private static Object field(Object object, String name) throws Exception {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(object);
    }

    private static void headwearClearance(BlockbenchWingModel original, BlockbenchWingModel headwear) throws Exception {
        for (String batches : List.of("animatedBatchesByTexture", "staticBatchesByTexture")) {
            List<?> beforeTextures = (List<?>) field(original, batches);
            List<?> afterTextures = (List<?>) field(headwear, batches);
            float largestDelta = 0;
            for (int texture = 0; texture < beforeTextures.size(); texture++) {
                List<?> beforeBatches = (List<?>) beforeTextures.get(texture);
                List<?> afterBatches = (List<?>) afterTextures.get(texture);
                require(beforeBatches.size() == afterBatches.size(), "clearance preserves geometry batches");
                for (int batch = 0; batch < beforeBatches.size(); batch++) {
                    float[] before = (float[]) field(beforeBatches.get(batch), "vertices");
                    float[] after = (float[]) field(afterBatches.get(batch), "vertices");
                    require(before.length == after.length, "clearance preserves mesh complexity");
                    for (int quad = 0; quad < before.length; quad += 23) {
                        for (int vertex = 0; vertex < 4; vertex++) {
                            int offset = quad + vertex * 5;
                            for (int axis = 0; axis < 3; axis++) {
                                float delta = Math.abs(after[offset + axis] - before[offset + axis]);
                                require(Float.isFinite(delta) && delta < 0.002F, "headwear clearance stays subpixel");
                                largestDelta = Math.max(largestDelta, delta);
                            }
                            require(before[offset + 3] == after[offset + 3] && before[offset + 4] == after[offset + 4],
                                    "clearance preserves original texture coordinates");
                        }
                    }
                }
            }
            require(largestDelta > 0.0001F, "headwear and head accessories receive actual geometric clearance");
        }
    }

    private static BlockbenchWingModel geometry(JsonObject source, BlockbenchAnimation animations) throws Exception {
        return geometry(source, animations, CosmeticsState.CosmeticType.WING);
    }

    private static BlockbenchWingModel geometry(JsonObject source, BlockbenchAnimation animations,
                                                CosmeticsState.CosmeticType type) throws Exception {
        // Reuse the production parser; only native texture decoding/upload is replaced with metadata.
        Class<?> textureClass = Class.forName(BlockbenchWingModel.class.getName() + "$Texture");
        Constructor<?> textureConstructor = textureClass.getDeclaredConstructors()[0];
        textureConstructor.setAccessible(true);
        List<Object> textures = new ArrayList<>();
        Map<String, Integer> indices = new HashMap<>();
        for (JsonElement element : source.getAsJsonArray("textures")) {
            JsonObject texture = element.getAsJsonObject();
            int index = textures.size();
            String uuid = texture.get("uuid").getAsString();
            int id = texture.has("id") ? texture.get("id").getAsInt() : index;
            String pngSource = texture.get("source").getAsString();
            byte[] png = java.util.Base64.getDecoder().decode(pngSource.substring(pngSource.indexOf(',') + 1));
            var header = java.nio.ByteBuffer.wrap(png);
            int width = texture.has("width") ? texture.get("width").getAsInt() : header.getInt(16);
            int height = texture.has("height") ? texture.get("height").getAsInt() : header.getInt(20);
            textures.add(textureConstructor.newInstance(id, uuid, width, height, null,
                    texture.has("name") && texture.get("name").getAsString().endsWith("_emissive.png")));
            indices.put(Integer.toString(index), index);
            indices.put(Integer.toString(id), index);
            indices.put(uuid, index);
        }
        Class<?> cubeClass = Class.forName(BlockbenchWingModel.class.getName() + "$Cube");
        Method read = cubeClass.getDeclaredMethod("read", JsonObject.class, Map.class);
        read.setAccessible(true);
        List<Object> cubes = new ArrayList<>();
        Map<String, Object> cubesByUuid = new HashMap<>();
        for (JsonElement element : source.getAsJsonArray("elements")) {
            JsonObject cubeSource = element.getAsJsonObject();
            Object cube = read.invoke(null, cubeSource, indices);
            if (cube == null) continue;
            cubes.add(cube);
            cubesByUuid.put(cubeSource.get("uuid").getAsString(), cube);
        }
        Method definitions = BlockbenchWingModel.class.getDeclaredMethod("readGroupDefinitions", JsonArray.class);
        definitions.setAccessible(true);
        Object groups = definitions.invoke(null, source.getAsJsonArray("groups"));
        Map<String, Object> paths = new HashMap<>();
        Method assign = BlockbenchWingModel.class.getDeclaredMethod("assignParentTransforms", JsonElement.class,
                List.class, Map.class, Map.class, Map.class);
        assign.setAccessible(true);
        for (JsonElement node : source.getAsJsonArray("outliner")) {
            assign.invoke(null, node, List.of(), cubesByUuid, groups, paths);
        }
        Constructor<BlockbenchWingModel> constructor = BlockbenchWingModel.class.getDeclaredConstructor(List.class,
                List.class, Map.class, String.class, CosmeticsState.CosmeticType.class, BlockbenchAnimation.class);
        constructor.setAccessible(true);
        return constructor.newInstance(cubes, textures, paths, "", type, animations);
    }

    private static void near(float expected, float actual, String message) {
        require(Float.isFinite(actual) && Math.abs(expected - actual) < 0.0001F,
                message + ": expected " + expected + ", got " + actual);
    }

    private static void require(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }
}

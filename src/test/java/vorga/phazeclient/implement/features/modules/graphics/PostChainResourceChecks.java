package vorga.phazeclient.implement.features.modules.graphics;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.gl.PostEffectPipeline;
import net.minecraft.client.gl.ShaderProgramDefinition;
import net.minecraft.util.Identifier;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Parses the shipped resources using the actual Minecraft1.21.4 codecs, without a GPU. */
public final class PostChainResourceChecks {
    private static int checks;
    private static final Identifier MAIN = Identifier.ofVanilla("main");

    public static void main(String[] args) throws Exception {
        verify("color_correction", Set.of("Brightness", "Contrast", "Saturation", "Hue", "Gamma", "Temperature", "Vibrance"));
        verify("motion_blur", Set.of("mvInverse", "projInverse", "prevModelView", "prevProjection", "cameraPos",
                "prevCameraPos", "view_res", "BlendFactor", "inverseSamples", "handDepthThreshold",
                "motionBlurSamples", "halfSamples", "blurAlgorithm"));
        rejectsCopiedSchema();
        System.out.println("PostChainResourceChecks: " + checks + " checks passed (actual native codecs)");
    }

    private static void verify(String name, Set<String> settings) throws Exception {
        JsonElement json = json("assets/phazeclient/post_effect/" + name + ".json");
        var decoded = PostEffectPipeline.CODEC.parse(JsonOps.INSTANCE, json);
        check(decoded.error().isEmpty(), name + " native post-chain codec: " + decoded.error());
        PostEffectPipeline chain = decoded.getOrThrow();
        check(chain.passes().size() == 2, name + " keeps effect and blit passes");
        check(chain.internalTargets().size() == 1, name + " owns its intermediate framebuffer");
        Set<Identifier> declared = new HashSet<>(chain.internalTargets().keySet());
        declared.add(MAIN);
        Set<Identifier> written = new HashSet<>(Set.of(MAIN));
        for (var pass : chain.passes()) {
            check(declared.contains(pass.outputTarget()), name + " output is declared: " + pass.outputTarget());
            var program = definition(pass.programId());
            Set<String> samplers = new HashSet<>();
            for (var sampler : program.samplers()) samplers.add(sampler.name());
            for (var input : pass.inputs()) {
                check(samplers.contains(input.samplerName() + "Sampler"), name + " input binds a real sampler: " + input.samplerName());
                for (Identifier target : input.getTargetId()) {
                    check(declared.contains(target) && written.contains(target), name + " input is available before this pass: " + target);
                    check(!target.equals(pass.outputTarget()), name + " never samples its own output framebuffer");
                }
            }
            Map<String, ShaderProgramDefinition.Uniform> uniforms = new HashMap<>();
            for (var uniform : program.uniforms()) {
                check(uniforms.put(uniform.name(), uniform) == null, "unique native uniform " + uniform.name());
                check(uniform.values().size() == uniform.count() || uniform.values().size() == 1,
                        "native uniform defaults have the declared count: " + uniform.name());
            }
            for (var override : pass.uniforms()) {
                var declaration = uniforms.get(override.name());
                check(declaration != null, name + " override names a program uniform: " + override.name());
                check(override.values().size() == declaration.count() || override.values().size() == 1,
                        name + " override matches the native uniform size: " + override.name());
            }
            if (pass == chain.passes().getFirst()) {
                check(uniforms.keySet().containsAll(settings), name + " retains every configurable shader input");
                // Native PostEffectPass reapplies pass overrides immediately before draw, after runtime setters.
                for (String setting : settings) {
                    check(preservesRuntimeUniform(pass, setting),
                            name + " keeps runtime ownership of " + setting + " until the actual draw");
                }
                check(!pass.outputTarget().equals(MAIN), name + " effect writes the intermediate target");
                check(pass.inputs().stream().anyMatch(input -> input instanceof PostEffectPipeline.TargetSampler target
                                && target.targetId().equals(MAIN) && !target.useDepthBuffer()),
                        name + " reads the original main color");
                if (name.equals("motion_blur")) {
                    check(pass.inputs().stream().anyMatch(input -> input instanceof PostEffectPipeline.TargetSampler target
                                    && target.targetId().equals(MAIN) && target.useDepthBuffer()),
                            "motion blur keeps the actual main depth input");
                    for (String matrix : Set.of("mvInverse", "projInverse", "prevModelView", "prevProjection")) {
                        check(uniforms.get(matrix).count() == 16 && uniforms.get(matrix).type().equals("matrix4x4"),
                                matrix + " remains a native matrix uniform updated by motion history");
                    }
                }
            }
            written.add(pass.outputTarget());
        }
        check(chain.passes().getLast().programId().equals(Identifier.ofVanilla("post/blit")), name + " uses the real native blit program");
        check(chain.passes().getLast().outputTarget().equals(MAIN), name + " publishes the effect back to main");
    }

    private static ShaderProgramDefinition definition(Identifier id) throws Exception {
        var result = ShaderProgramDefinition.CODEC.parse(JsonOps.INSTANCE,
                json("assets/" + id.getNamespace() + "/shaders/" + id.getPath() + ".json"));
        check(result.error().isEmpty(), id + " native shader-program codec: " + result.error());
        var program = result.getOrThrow();
        check(!text("assets/" + program.vertex().getNamespace() + "/shaders/" + program.vertex().getPath() + ".vsh").isBlank(),
                id + " vertex source exists");
        check(!text("assets/" + program.fragment().getNamespace() + "/shaders/" + program.fragment().getPath() + ".fsh").isBlank(),
                id + " fragment source exists");
        return program;
    }

    private static void rejectsCopiedSchema() throws Exception {
        JsonObject copied = JsonParser.parseString("""
                {"targets":{},"passes":[{"vertex_shader":"minecraft:core/screenquad",
                "fragment_shader":"phazeclient:core/post/colorcorrection/color_correction",
                "output":"phazeclient:color_output","uniforms":{"ColorCorrectionConfig":[
                {"name":"Brightness","type":"float","value":0.0}]}}]}
                """).getAsJsonObject();
        check(PostEffectPipeline.CODEC.parse(JsonOps.INSTANCE, copied).error().isPresent(),
                "actual native codec rejects the copied1.21.11 schema that broke startup");
        JsonObject reset = json("assets/phazeclient/post_effect/color_correction.json").deepCopy().getAsJsonObject();
        reset.getAsJsonArray("passes").get(0).getAsJsonObject().add("uniforms", JsonParser.parseString(
                "[{\"name\":\"Brightness\",\"values\":[0.0]}]"));
        var resetsBrightness = PostEffectPipeline.CODEC.parse(JsonOps.INSTANCE, reset).getOrThrow();
        check(!preservesRuntimeUniform(resetsBrightness.passes().getFirst(), "Brightness"),
                "ownership regression rejects the codec-valid override that would overwrite runtime Brightness");
        JsonObject resetMotion = json("assets/phazeclient/post_effect/motion_blur.json").deepCopy().getAsJsonObject();
        resetMotion.getAsJsonArray("passes").get(0).getAsJsonObject().add("uniforms", JsonParser.parseString(
                "[{\"name\":\"BlendFactor\",\"values\":[0.0]}]"));
        var resetsBlend = PostEffectPipeline.CODEC.parse(JsonOps.INSTANCE, resetMotion).getOrThrow();
        check(!preservesRuntimeUniform(resetsBlend.passes().getFirst(), "BlendFactor"),
                "ownership regression rejects the codec-valid override that would overwrite runtime motion strength");
        JsonObject oversized = json("assets/phazeclient/post_effect/motion_blur.json").deepCopy().getAsJsonObject();
        var override = JsonParser.parseString("""
                [{"name":"mvInverse","values":[1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1]}]
                """);
        oversized.getAsJsonArray("passes").get(0).getAsJsonObject().add("uniforms", override);
        check(PostEffectPipeline.CODEC.parse(JsonOps.INSTANCE, oversized).error().isPresent(),
                "native pass codec rejects16-value matrix overrides; matrices belong to program definitions/history");
    }

    private static boolean preservesRuntimeUniform(PostEffectPipeline.Pass pass, String name) {
        return pass.uniforms().stream().noneMatch(override -> override.name().equals(name));
    }

    private static JsonElement json(String resource) throws Exception { return JsonParser.parseString(text(resource)); }
    private static String text(String resource) throws Exception {
        try (InputStream input = PostChainResourceChecks.class.getClassLoader().getResourceAsStream(resource)) {
            if (input == null) throw new AssertionError("Missing actual native resource " + resource);
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
    private static void check(boolean value, String message) {
        checks++;
        if (!value) throw new AssertionError(message);
    }
}

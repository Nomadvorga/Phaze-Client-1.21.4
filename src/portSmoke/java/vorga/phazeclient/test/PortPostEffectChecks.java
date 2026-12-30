package vorga.phazeclient.test;

import net.minecraft.util.Identifier;
import vorga.phazeclient.api.system.motionblur.PostEffectShader;

/** Deliberately not registered as a reload listener. A frame can race the Fabric callback. */
final class PortPostEffectChecks {
    private int bindings;
    private final PostEffectShader effect = new PostEffectShader(
            Identifier.of("phazeclient", "color_correction"), ignored -> bindings++);

    PortPostEffectChecks() {
        effect.setUniformValue("Contrast", 1f);
        effect.setUniformValue("Saturation", 1f);
        effect.setUniformValue("Gamma", 1f);
        verify(0);
    }

    void verify(int reloads) {
        // Toggle one input to force a real uniform write across cache lifetimes.
        effect.setUniformValue("Brightness", (reloads & 1) == 0 ? 0f : 0.01f);
        effect.render(0);
        effect.render(0);
        verifyNativeUniforms();
        if (!effect.isInitialized() || bindings != reloads + 1) {
            throw new AssertionError("Expected one post-effect binding per shader cache, got "
                    + bindings + " after " + reloads + " reloads");
        }
    }
    private void verifyNativeUniforms() {
        try {
            var field = PostEffectShader.class.getDeclaredField("processor");
            field.setAccessible(true);
            var processor = (net.minecraft.client.gl.PostEffectProcessor) field.get(effect);
            var passes = ((vorga.phazeclient.mixins.PostEffectProcessorAccessor) processor).getPasses();
            for (String name : new String[]{"Brightness", "Contrast", "Saturation", "Hue", "Gamma", "Temperature", "Vibrance"})
                if (passes.stream().noneMatch(pass -> pass.getProgram().getUniform(name) != null))
                    throw new AssertionError("Missing native post-effect uniform " + name);
        } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
}

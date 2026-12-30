package vorga.phazeclient.api.system.shape.implement;

import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL12C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL33C;

/** Source blur uses a linear clamp sampler independently of the input texture's filtering. */
final class BlurSampler implements AutoCloseable {
    private static final int[] PARAMETERS = { GL11C.GL_TEXTURE_MIN_FILTER, GL11C.GL_TEXTURE_MAG_FILTER,
            GL11C.GL_TEXTURE_WRAP_S, GL11C.GL_TEXTURE_WRAP_T };
    private static final int[] LINEAR_CLAMP = { GL11C.GL_LINEAR, GL11C.GL_LINEAR,
            GL12C.GL_CLAMP_TO_EDGE, GL12C.GL_CLAMP_TO_EDGE };
    private int sampler;

    Binding bind(int... textures) {
        var capabilities = GL.getCapabilities();
        if (!capabilities.OpenGL33 && !capabilities.GL_ARB_sampler_objects) return bindTextures(textures);
        if (sampler == 0) {
            sampler = GL33C.glGenSamplers();
            for (int index = 0; index < PARAMETERS.length; index++) {
                GL33C.glSamplerParameteri(sampler, PARAMETERS[index], LINEAR_CLAMP[index]);
            }
        }
        int[] previous = new int[textures.length];
        for (int unit = 0; unit < previous.length; unit++) {
            previous[unit] = GL30C.glGetIntegeri(GL33C.GL_SAMPLER_BINDING, unit);
            GL33C.glBindSampler(unit, sampler);
        }
        return () -> {
            for (int unit = 0; unit < previous.length; unit++) GL33C.glBindSampler(unit, previous[unit]);
        };
    }

    static Binding bindTextures(int... textures) {
        int[] previous = new int[textures.length * PARAMETERS.length];
        int bound = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
        try {
            for (int unit = 0; unit < textures.length; unit++) {
                GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, textures[unit]);
                for (int index = 0; index < PARAMETERS.length; index++) {
                    int parameter = PARAMETERS[index];
                    previous[unit * PARAMETERS.length + index] = GL11C.glGetTexParameteri(GL11C.GL_TEXTURE_2D, parameter);
                    GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, parameter, LINEAR_CLAMP[index]);
                }
            }
        } finally {
            GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, bound);
        }
        return () -> {
            int current = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
            try {
                for (int unit = textures.length - 1; unit >= 0; unit--) {
                    GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, textures[unit]);
                    for (int index = 0; index < PARAMETERS.length; index++) {
                        GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, PARAMETERS[index], previous[unit * PARAMETERS.length + index]);
                    }
                }
            } finally {
                GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, current);
            }
        };
    }

    @Override public void close() {
        int old = sampler;
        sampler = 0;
        if (old != 0) GL33C.glDeleteSamplers(old);
    }

    interface Binding extends AutoCloseable {
        @Override void close();
    }
}

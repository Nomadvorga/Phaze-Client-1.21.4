package vorga.phazeclient.api.system.render;

import net.fabricmc.loader.api.FabricLoader;
import net.irisshaders.iris.api.v0.IrisApi;

public final class IrisCompat {
    private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("iris");

    private IrisCompat() {}

    public static boolean isShadowPass() {
        return LOADED && Api.isShadowPass();
    }

    public static boolean isShaderPackInUse() {
        return LOADED && Api.isShaderPackInUse();
    }

    public static boolean isUnshadedEntityConsumer(Object consumers) {
        if (!LOADED || Api.isShaderPackInUse()) return false;
        String name = consumers.getClass().getName();
        return name.equals("net.irisshaders.batchedentityrendering.impl.FullyBufferedMultiBufferSource")
                || name.equals("net.irisshaders.batchedentityrendering.impl.FullyBufferedMultiBufferSource$UnflushableWrapper");
    }

    private static final class Api {
        private static boolean isShadowPass() {
            return IrisApi.getInstance().isRenderingShadowPass();
        }

        private static boolean isShaderPackInUse() {
            return IrisApi.getInstance().isShaderPackInUse();
        }
    }
}

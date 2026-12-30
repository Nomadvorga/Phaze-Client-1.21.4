package vorga.phazeclient.mixins.test;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.text.Text;
import org.joml.Matrix4f;
import vorga.phazeclient.implement.features.modules.overlay.TntCountdown;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.gui.DrawContext;
import vorga.phazeclient.api.system.nametag.NametagBatchRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vorga.phazeclient.benchmark.world.WorldRenderBenchmarkProbe;
import vorga.phazeclient.implement.features.modules.trajectory.PredictionsRenderer;
import vorga.phazeclient.implement.features.modules.inventory.ShulkerPreview;
import vorga.phazeclient.implement.hitrange.HitRangeCircleRenderer;
import vorga.phazeclient.api.system.render.WorldOverlayRenderer;
import vorga.phazeclient.api.system.hud.BatchedHudBuffer;
import vorga.phazeclient.implement.features.modules.overlay.HitRange;

public final class WorldRenderBenchmarkTestMixins {
    private WorldRenderBenchmarkTestMixins() { }

    @Mixin(value = TntCountdown.class, remap = false)
    public abstract static class Timers {
        @Inject(method = "renderTimer", at = @At("RETURN"))
        private static void count(CallbackInfo ci) {
            if (WorldRenderBenchmarkProbe.diagnostic) WorldRenderBenchmarkProbe.timers++;
        }
    }

    @Mixin(TextRenderer.class)
    public abstract static class Names {
        @Inject(method = "draw(Lnet/minecraft/text/Text;FFIZLorg/joml/Matrix4f;Lnet/minecraft/client/render/VertexConsumerProvider;Lnet/minecraft/client/font/TextRenderer$TextLayerType;II)I", at = @At("HEAD"))
        private void count(Text text, float x, float y, int color, boolean shadow, Matrix4f matrix,
                           VertexConsumerProvider consumers, TextRenderer.TextLayerType layer, int background, int light, CallbackInfoReturnable<Integer> ci) {
            if (WorldRenderBenchmarkProbe.diagnostic && layer == TextRenderer.TextLayerType.NORMAL
                    && text.getString().startsWith("Bench")) WorldRenderBenchmarkProbe.names++;
        }
    }

    @Mixin(MinecraftClient.class)
    public abstract static class ClientLoop {
        @Inject(method = "render(Z)V", at = @At("HEAD"))
        private void frameStart(boolean tick, CallbackInfo ci) { WorldRenderBenchmarkProbe.frameStart(); }
        @Inject(method = "render(Z)V", at = @At("RETURN"))
        private void frameEnd(boolean tick, CallbackInfo ci) {
            WorldRenderBenchmarkProbe.frameEnd((MinecraftClient) (Object) this);
        }
        @Inject(method = "tick()V", at = @At("HEAD"))
        private void fixtureTick(CallbackInfo ci) { WorldRenderBenchmarkProbe.tick(); }
    }

    @Mixin(value = PredictionsRenderer.class, remap = false)
    public abstract static class Predictions {
        @Inject(method = "render", at = @At("HEAD"))
        private static void enter(CallbackInfo ci) {
            if (WorldRenderBenchmarkProbe.diagnostic) {
                WorldRenderBenchmarkProbe.predictionCalls++;
                WorldRenderBenchmarkProbe.scope = WorldRenderBenchmarkProbe.PREDICTIONS;
            }
        }
        @Inject(method = "render", at = @At("RETURN"))
        private static void leave(CallbackInfo ci) { WorldRenderBenchmarkProbe.scope = WorldRenderBenchmarkProbe.NONE; }
    }

    @Mixin(value = vorga.phazeclient.base.util.PhazeBadgeUtil.class, remap = false)
    public abstract static class BadgeFixture {
        @Inject(method = "isCodeBadgeUser", at = @At("HEAD"), cancellable = true)
        private static void code(String name, CallbackInfoReturnable<Boolean> result) {
            if (WorldRenderBenchmarkProbe.codeBadgeFixture && "Bench0".equalsIgnoreCase(name)) result.setReturnValue(true);
        }

        @Inject(method = "isPhazeUser", at = @At("HEAD"), cancellable = true)
        private static void fixture(String name, CallbackInfoReturnable<Boolean> result) {
            if (WorldRenderBenchmarkProbe.badgeFixture && "Bench0".equalsIgnoreCase(name)) result.setReturnValue(true);
        }
    }

    @Mixin(value = WorldOverlayRenderer.class, remap = false)
    public abstract static class PredictionGeometry {
        @Inject(method = "drawBuffer(Lvorga/phazeclient/api/system/render/WorldOverlayRenderer$Key;Lnet/minecraft/client/render/BuiltBuffer;)V", at = @At("RETURN"))
        private static void geometry(CallbackInfo ci, @Local(argsOnly = true) BuiltBuffer built) {
            WorldRenderBenchmarkProbe.submittedWorldBuffer(built);
        }
        @Inject(method = "captureLabelDepth", at = @At("HEAD"))
        private static void obstruction(CallbackInfo ci) { phaze$cover(-1); }
        @Inject(method = "captureLabelDepth", at = @At("RETURN"))
        private static void accessory(CallbackInfo ci) { phaze$cover(1); }
        @Unique private static void phaze$cover(int phase) {
            if (WorldRenderBenchmarkProbe.depthFixture != phase) return;
            // Synthetic occluder at the near plane. No changes to the colour attachment or models.
            try (var ignored = vorga.phazeclient.api.system.hud.Render2DState.capture()) {
                MinecraftClient.getInstance().getFramebuffer().beginWrite(false);
                com.mojang.blaze3d.systems.RenderSystem.depthMask(true);
                com.mojang.blaze3d.systems.RenderSystem.clearDepth(0.0);
                com.mojang.blaze3d.systems.RenderSystem.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT);
                com.mojang.blaze3d.systems.RenderSystem.clearDepth(1.0);
            }
            WorldRenderBenchmarkProbe.depthWrites++;
        }

        @Inject(method = "flush()V", at = @At("HEAD"))
        private static void enter(CallbackInfo ci) {
            if (WorldRenderBenchmarkProbe.diagnostic && WorldRenderBenchmarkProbe.hitRangeCase) WorldRenderBenchmarkProbe.scope = WorldRenderBenchmarkProbe.HIT_RANGE;
        }
        @Inject(method = "flush()V", at = @At("RETURN"))
        private static void leave(CallbackInfo ci) { WorldRenderBenchmarkProbe.scope = WorldRenderBenchmarkProbe.NONE; }
    }

    @Mixin(value = NametagBatchRenderer.class, remap = false)
    public abstract static class GpuSubmissions {
        @Inject(method = "submit", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/BufferRenderer;drawWithGlobalProgram(Lnet/minecraft/client/render/BuiltBuffer;)V", shift = At.Shift.AFTER))
        private static void submitted(BuiltBuffer built, boolean depth, CallbackInfo ci) {
            if (WorldRenderBenchmarkProbe.diagnostic && built.getDrawParameters().format() != net.minecraft.client.render.VertexFormats.POSITION_COLOR) {
                WorldRenderBenchmarkProbe.backdropDraws++;
                WorldRenderBenchmarkProbe.backdropVertices += built.getDrawParameters().vertexCount();
            }
        }
    }

    @Mixin(targets = "vorga.phazeclient.implement.features.modules.trajectory.PredictionRenderBatch", remap = false)
    public abstract static class PredictionOutputs {
        @Unique private int phaze$emittedVertices;
        @Unique private int phaze$beforeLines, phaze$beforeSpheres;
        @Inject(method = "vertex", at = @At("RETURN"))
        private void emittedVertex(CallbackInfoReturnable<net.minecraft.client.render.BufferBuilder> cir) {
            if (WorldRenderBenchmarkProbe.diagnostic) phaze$emittedVertices++;
        }
        @Inject(method = "emitSegment", at = @At("RETURN"), require = 0)
        private void emittedPackedLine(CallbackInfo ci) {
            if (WorldRenderBenchmarkProbe.diagnostic) phaze$emittedVertices += 2;
        }
        @Inject(method = "trail", at = @At("HEAD"))
        private void beforeTrail(CallbackInfo ci) { if (WorldRenderBenchmarkProbe.diagnostic) phaze$beforeLines = phaze$emittedVertices; }
        @Inject(method = "trail", at = @At("RETURN"))
        private void trail(CallbackInfo ci) {
            if (WorldRenderBenchmarkProbe.diagnostic && phaze$emittedVertices > phaze$beforeLines) WorldRenderBenchmarkProbe.predictionTrails++;
        }
        @Inject(method = "sphere", at = @At("HEAD"))
        private void beforeMarker(CallbackInfo ci) { if (WorldRenderBenchmarkProbe.diagnostic) phaze$beforeSpheres = phaze$emittedVertices; }
        @Inject(method = "sphere", at = @At("RETURN"))
        private void marker(CallbackInfo ci) {
            if (WorldRenderBenchmarkProbe.diagnostic && phaze$emittedVertices > phaze$beforeSpheres) WorldRenderBenchmarkProbe.predictionMarkers++;
        }
    }

    @Mixin(value = HitRangeCircleRenderer.class, remap = false)
    public abstract static class Circles {
        @Inject(method = "drawCircle(Lnet/minecraft/client/util/math/MatrixStack;DDDILjava/lang/String;F)V", at = @At("RETURN"))
        private static void circle(MatrixStack matrices, double x, double y, double z, int id, String name,
                                   float offset, CallbackInfo ci) {
            if (WorldRenderBenchmarkProbe.diagnostic && WorldOverlayRenderer.isRecording()
                    && MinecraftClient.getInstance().player != null && (HitRange.getInstance().color.getColor() >>> 24) != 0) {
                WorldRenderBenchmarkProbe.circle(id);
            }
        }
    }

    @Mixin(EntityRenderDispatcher.class)
    public abstract static class Hitboxes {
        @Inject(method = "renderHitbox", at = @At("RETURN"))
        private static void hitbox(MatrixStack matrices, VertexConsumer vertices, Entity entity, float delta, float red, float green, float blue, CallbackInfo ci) {
            WorldRenderBenchmarkProbe.hitbox(entity.getId());
        }
    }

    @Mixin(EntityRenderDispatcher.class)
    public abstract static class VisibleEntities {
        @Inject(method = "render(Lnet/minecraft/entity/Entity;DDDFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V", at = @At("RETURN"))
        private void entity(Entity entity, double x, double y, double z, float delta, MatrixStack matrices, VertexConsumerProvider consumers, int light, CallbackInfo ci) {
            if (!vorga.phazeclient.implement.hud.PaperDollRenderer.isDrawing()) WorldRenderBenchmarkProbe.rendered(entity.getId());
        }
    }

    @Mixin(InventoryScreen.class)
    public abstract static class VanillaInventory {
        @ModifyExpressionValue(method = {"init", "handledScreenTick"}, at = @At(value = "INVOKE",
                target = "Lnet/minecraft/client/network/ClientPlayerInteractionManager;hasCreativeInventory()Z"))
        private boolean retainVanillaScreen(boolean creative) {
            return WorldRenderBenchmarkProbe.forceVanillaInventory ? false : creative;
        }
    }

    private static final String RENDER_INVENTORY = "renderInventoryHud(Lnet/minecraft/client/gui/DrawContext;"
            + "Lnet/minecraft/client/MinecraftClient;Lvorga/phazeclient/implement/features/modules/hud/InventoryHud;"
            + "Lvorga/phazeclient/implement/hud/HudFrame;)V";

    @Mixin(targets = "vorga.phazeclient.implement.hud.HudPanelPainter", remap = false)
    public abstract static class Inventory {
        @Inject(method = RENDER_INVENTORY, at = @At("HEAD"))
        private static void enter(CallbackInfo ci) {
            if (WorldRenderBenchmarkProbe.diagnostic) {
                WorldRenderBenchmarkProbe.inventoryCalls++;
                WorldRenderBenchmarkProbe.scope = WorldRenderBenchmarkProbe.INVENTORY;
            }
        }
        @Inject(method = RENDER_INVENTORY, at = @At("RETURN"))
        private static void leave(CallbackInfo ci) { WorldRenderBenchmarkProbe.scope = WorldRenderBenchmarkProbe.NONE; }
    }

    @Mixin(targets = "vorga.phazeclient.api.system.hud.HudBlit", remap = false)
    public abstract static class InventoryDisplay {
        @Inject(method = "drawRegions", at = @At("RETURN"))
        private static void displayed(CallbackInfoReturnable<Boolean> result) {
            if (Boolean.TRUE.equals(result.getReturnValue()) && WorldRenderBenchmarkProbe.diagnostic && WorldRenderBenchmarkProbe.inventoryCase) WorldRenderBenchmarkProbe.cachedHudBlits++;
        }
    }

    @Mixin(value = ShulkerPreview.class, remap = false)
    public abstract static class Shulker {
        @Inject(method = "renderPreview(Lnet/minecraft/client/gui/DrawContext;IILnet/minecraft/component/type/ContainerComponent;Lnet/minecraft/item/ItemStack;)V", at = @At("HEAD"))
        private void enter(CallbackInfo ci) {
            if (WorldRenderBenchmarkProbe.diagnostic) {
                WorldRenderBenchmarkProbe.shulkerCalls++;
                WorldRenderBenchmarkProbe.scope = WorldRenderBenchmarkProbe.SHULKER;
            }
        }
        @Inject(method = "renderPreview(Lnet/minecraft/client/gui/DrawContext;IILnet/minecraft/component/type/ContainerComponent;Lnet/minecraft/item/ItemStack;)V", at = @At("RETURN"))
        private void leave(CallbackInfo ci) { WorldRenderBenchmarkProbe.scope = WorldRenderBenchmarkProbe.NONE; }
    }

    @Mixin(DrawContext.class)
    public abstract static class GuiSubmissions {
        @Inject(method = "drawItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/world/World;Lnet/minecraft/item/ItemStack;IIII)V", at = @At("RETURN"))
        private void item(net.minecraft.entity.LivingEntity entity, net.minecraft.world.World world, net.minecraft.item.ItemStack stack, int x, int y, int seed, int z, CallbackInfo ci) {
            if (!WorldRenderBenchmarkProbe.diagnostic || stack.isEmpty()) return;
            WorldRenderBenchmarkProbe.guiItems++;
            if (WorldRenderBenchmarkProbe.scope == WorldRenderBenchmarkProbe.INVENTORY) WorldRenderBenchmarkProbe.inventoryItems++;
            if (WorldRenderBenchmarkProbe.scope == WorldRenderBenchmarkProbe.SHULKER) WorldRenderBenchmarkProbe.shulkerItems++;
        }
    }

    @Mixin(targets = "vorga.phazeclient.implement.hud.PaperDollRenderer", remap = false)
    public abstract static class PaperDollOutput {
        @Inject(method = "renderAll", at = @At("RETURN"))
        private static void special(CallbackInfo ci) {
            if (WorldRenderBenchmarkProbe.diagnostic) WorldRenderBenchmarkProbe.dollElements++;
        }
    }
}

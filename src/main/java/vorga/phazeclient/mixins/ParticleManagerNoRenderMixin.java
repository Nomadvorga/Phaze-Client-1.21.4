package vorga.phazeclient.mixins;

import net.minecraft.block.BlockState;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vorga.phazeclient.implement.features.modules.graphics.NoRender;

@Mixin(ParticleManager.class)
public abstract class ParticleManagerNoRenderMixin {

    @Inject(method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;",
            at = @At("HEAD"),
            cancellable = true,
            require = 0)
    private void phaze$cancelAdd7(ParticleEffect parameters,
                                  double x, double y, double z,
                                  double velocityX, double velocityY, double velocityZ,
                                  CallbackInfoReturnable<Particle> cir) {
        if (phaze$shouldCancel(parameters)) {
            cir.setReturnValue(null);
        }
    }

    private static boolean phaze$shouldCancel(ParticleEffect parameters) {
        NoRender mod = NoRender.getInstance();
        if (mod == null || !mod.isEnabled() || parameters == null) {
            return false;
        }
        if (mod.particles.isValue()) {
            return true;
        }
        ParticleType<?> type = parameters.getType();
        if (mod.hitParticles.isValue()) {
            if (type == ParticleTypes.DAMAGE_INDICATOR
                    || type == ParticleTypes.CRIT
                    || type == ParticleTypes.ENCHANTED_HIT
                    || type == ParticleTypes.SWEEP_ATTACK) {
                return true;
            }
        }
        if (mod.potionParticles.isValue()) {
            if (type == ParticleTypes.ENTITY_EFFECT) {
                return true;
            }
        }
        if (mod.splashPotionParticles.isValue()) {
            if (type == ParticleTypes.EFFECT
                    || type == ParticleTypes.INSTANT_EFFECT) {
                return true;
            }
        }
        if (mod.foodParticles.isValue()) {
            if (type == ParticleTypes.ITEM) {
                return true;
            }
        }
        if (mod.maceParticles.isValue()) {
            var id = Registries.PARTICLE_TYPE.getId(type);
            if (id != null) {
                String path = id.getPath();
                if (path.contains("gust") || path.contains("wind")) {
                    return true;
                }
            }
        }
        return false;
    }

    @Inject(method = "addBlockBreakParticles(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0)
    private void phaze$cancelBreakParticles(BlockPos pos, BlockState state, CallbackInfo ci) {
        NoRender mod = NoRender.getInstance();
        if (mod == null || !mod.isEnabled()) {
            return;
        }
        if (mod.breakBlockParticles.isValue() || mod.particles.isValue()) {
            ci.cancel();
        }
    }

    @Inject(method = "addBlockBreakingParticles(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/Direction;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0)
    private void phaze$cancelBreakingParticles(BlockPos pos, Direction direction, CallbackInfo ci) {
        NoRender mod = NoRender.getInstance();
        if (mod == null || !mod.isEnabled()) {
            return;
        }
        if (mod.breakBlockParticles.isValue() || mod.particles.isValue()) {
            ci.cancel();
        }
    }
}

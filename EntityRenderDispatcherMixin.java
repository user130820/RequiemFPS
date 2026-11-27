package dev.requiemfps.mixin;

import dev.requiemfps.OcclusionCuller;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
    @Inject(method = "shouldRender", at = @At("RETURN"), cancellable = true)
    private <E extends Entity> void requiemfps$cullHiddenEntities(E entity, Frustum frustum,
                                                                  double cameraX, double cameraY, double cameraZ,
                                                                  CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()
                && OcclusionCuller.shouldCullEntity(entity, cameraX, cameraY, cameraZ)) {
            cir.setReturnValue(false);
        }
    }
}

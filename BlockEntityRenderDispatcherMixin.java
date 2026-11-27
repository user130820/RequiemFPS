package dev.requiemfps.mixin;

import dev.requiemfps.OcclusionCuller;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderDispatcher;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityRenderDispatcherMixin {
    @Shadow
    public abstract <E extends BlockEntity> BlockEntityRenderer<E> get(E blockEntity);

    @Inject(
            method = "render(Lnet/minecraft/block/entity/BlockEntity;FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;)V",
            at = @At("HEAD"), cancellable = true)
    private <E extends BlockEntity> void requiemfps$cullHiddenBlockEntities(E blockEntity, float tickDelta,
                                                                             MatrixStack matrices,
                                                                             VertexConsumerProvider consumers,
                                                                             CallbackInfo ci) {
        BlockEntityRenderer<E> renderer = this.get(blockEntity);
        if (renderer != null && !renderer.rendersOutsideBoundingBox(blockEntity)
                && OcclusionCuller.shouldCullBlockEntity(blockEntity)) {
            ci.cancel();
        }
    }
}

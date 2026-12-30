package org.academy.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.academy.api.client.render.AvatarBackPose;
import org.academy.internal.client.animation.EntityRenderContext;
import org.academy.internal.client.render.overlay.WorldLineOverlayPass;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.util.RenderUtil;

@Pseudo
@Mixin(targets = "com.dragonminez.client.render.DMZPlayerRenderer", remap = false)
public abstract class MixinDragonMineZPlayerRenderer {
    @Inject(method = "renderRecursively(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/player/AbstractClientPlayer;Lsoftware/bernie/geckolib/cache/object/GeoBone;Lnet/minecraft/client/renderer/RenderType;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZFIII)V",
            at = @At("HEAD"), require = 0)
    private void academy$captureBody(PoseStack poses, AbstractClientPlayer player, GeoBone bone, RenderType type,
                                     MultiBufferSource buffers, VertexConsumer buffer, boolean reRender,
                                     float partialTick, int light, int overlay, int color, CallbackInfo ci) {
        if (reRender || !"body".equals(bone.getName()) || !WorldLineOverlayPass.collectingEntities()
                || EntityRenderContext.isInventoryPreview(player)) return;
        poses.pushPose();
        try {
            RenderUtil.prepMatrixForBone(poses, bone);
            var torso = new Matrix4f(poses.last().pose()).translate(0, bone.getPivotY() / 16, 0).scale(-1, -1, 1);
            AvatarBackPose.captureTorso(player.getId(), torso);
        } finally {
            poses.popPose();
        }
    }
}

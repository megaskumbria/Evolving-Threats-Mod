package com.example.client.mixin;

import com.example.client.revive.ReviveClient;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws a downed player lying on its back instead of standing.
 * Step 1 (extract): mark the render state of a body that lies down.
 * Step 2 (setupRotations): after the normal placement, turn the model flat.
 */
@Mixin(AvatarRenderer.class)
public class AvatarRendererLyingMixin {

	// Lift the body so it lies on the ground, not half inside it. Bigger = higher.
	private static final float LYING_UP = 0.2f;
	// Slide the body along itself so its centre is on the player's spot. Half the body length.
	// Negative, because after the turn the head points backwards.
	private static final float LYING_SHIFT = -0.9f;
	// Rotation around the X axis in degrees. 90 lays the body on its back.
	// If the body lies face down, change this to -90 and LYING_SHIFT to 0.9.
	private static final float LYING_ANGLE_DEGREES = 90.0f;

	// The exact AvatarRenderer methods. The ones taking LivingEntity are bridges the game never calls.
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
			at = @At("TAIL"))
	private void evolvingthreats$markLying(Avatar entity, AvatarRenderState state, float partialTick, CallbackInfo ci) {
		if (ReviveClient.isLyingBody(entity.getId())) {
			ReviveClient.markLying(state);
			// Switch off the vanilla crawl (face down, moving arms); only the turn below is wanted.
			state.swimAmount = 0.0f;
			state.isVisuallySwimming = false;
			state.isCrouching = false;
			state.walkAnimationSpeed = 0.0f;
			state.xRot = 0.0f;
			state.yRot = 0.0f;
			// Arms lie still: no "breathing" sway (it runs on ageInTicks), no swing,
			// and no raised bow or shield pose from the held item.
			state.ageInTicks = 0.0f;
			state.swingAnimation = 0.0f;
			state.leftArmPose = HumanoidModel.ArmPose.EMPTY;
			state.rightArmPose = HumanoidModel.ArmPose.EMPTY;
		} else {
			// Render states are reused, so a stood-up player must lose the mark.
			ReviveClient.unmarkLying(state);
		}
	}

	@Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V",
			at = @At("TAIL"))
	private void evolvingthreats$lieDown(AvatarRenderState state, PoseStack poseStack, float bob, float bodyRot, CallbackInfo ci) {
		if (!ReviveClient.isLying(state)) {
			return;
		}
		poseStack.translate(0.0f, LYING_UP, LYING_SHIFT);
		poseStack.mulPose(new Matrix4f().rotationX((float) Math.toRadians(LYING_ANGLE_DEGREES)));
	}
}

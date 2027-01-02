package com.example.mixin;

import com.example.entity.BasiliskSkeletonEntity;
import com.example.entity.CorrosionSkeletonEntity;
import com.example.entity.ExplosiveSkeletonEntity;
import com.example.entity.FastBowSkeletonEntity;
import com.example.entity.SniperSkeletonEntity;
import com.example.skeleton.BasiliskSkeleton;
import com.example.skeleton.CorrosionArrowSkeleton;
import com.example.skeleton.ExplosiveArrowSkeleton;
import com.example.skeleton.FastBowSkeleton;
import com.example.skeleton.SniperSkeleton;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 After the game has set the usual shooting, the distant skeleton gets its range and pause.
 The speed of the arrow in the vanilla is always 1.6 - here it is higher to fly.
 */
@Mixin(AbstractSkeleton.class)
public abstract class AbstractSkeletonFastBowMixin {

	@Shadow
	@Final
	private RangedBowAttackGoal<AbstractSkeleton> bowGoal;

	@Inject(method = "reassessWeaponGoal", at = @At("RETURN"))
	private void evolvingthreats$applyFastBow(CallbackInfo ci) {
		AbstractSkeleton skeleton = (AbstractSkeleton) (Object) this;
		// First fast bow, then sniper: range 30 should not wipe 128.
		FastBowSkeleton.apply(skeleton, bowGoal);
		SniperSkeleton.apply(skeleton, bowGoal);
		CorrosionArrowSkeleton.apply(skeleton, bowGoal);
		ExplosiveArrowSkeleton.apply(skeleton, bowGoal);
	}

	@ModifyArg(
			method = "performRangedAttack",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/projectile/Projectile;spawnProjectileUsingShoot(Lnet/minecraft/world/entity/projectile/Projectile;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;DDDFF)Lnet/minecraft/world/entity/projectile/Projectile;"
			),
			index = 6
	)
	private float evolvingthreats$arrowSpeed(float speed) {
		if (isBasilisk()) {
			return BasiliskSkeleton.ARROW_SPEED;
		}
		if (isSniper()) {
			return SniperSkeleton.ARROW_SPEED;
		}
		if (isCorrosion()) {
			return CorrosionArrowSkeleton.ARROW_SPEED;
		}
		if (isExplosive()) {
			return ExplosiveArrowSkeleton.ARROW_SPEED;
		}
		if (isFastBow()) {
			return FastBowSkeleton.ARROW_SPEED;
		}
		return speed;
	}

	/**
	 Upward lift of the arrow. In Minecraft 26.4.1 this is no longer the number 0.2:
	 the game asks the arrow for getTrajectoryCorrectionFactor(), which is still 0.2
	 for a normal arrow (gravity 0.05 times 4). A faster basilisk or fast-bow arrow
	 must lift less, otherwise it flies over the player. The 1/3 in this method is
	 only the aim height on the target and must stay unchanged.
	 */
	@Redirect(
			method = "performRangedAttack",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/projectile/arrow/AbstractArrow;getTrajectoryCorrectionFactor()D"
			)
	)
	private double evolvingthreats$arrowArc(AbstractArrow arrow) {
		if (isBasilisk()) {
			return BasiliskSkeleton.arrowArc();
		}
		if (isCorrosion()) {
			return CorrosionArrowSkeleton.arrowArc();
		}
		if (isExplosive()) {
			return ExplosiveArrowSkeleton.arrowArc();
		}
		if (isFastBow()) {
			return FastBowSkeleton.arrowArc();
		}
		return arrow.getTrajectoryCorrectionFactor();
	}

	/**
	 Sniper sight. One bully number at a distance raises an arrow over his head.
	 * Therefore, the direction is counted again at the current distance.
	 */
	@ModifyArg(
			method = "performRangedAttack",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/projectile/Projectile;spawnProjectileUsingShoot(Lnet/minecraft/world/entity/projectile/Projectile;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;DDDFF)Lnet/minecraft/world/entity/projectile/Projectile;"
			),
			index = 4
	)
	private double evolvingthreats$sniperAim(double directionY) {
		if (!isSniper()) {
			return directionY;
		}
		AbstractSkeleton skeleton = (AbstractSkeleton) (Object) this;
		LivingEntity target = skeleton.getTarget();
		if (target == null) {
			return directionY;
		}
		return SniperSkeleton.launchDirectionY(skeleton, target);
	}

	/*Damage does not increase with the speed of flight: otherwise, a fast arrow kills even in nezerite. */
	@ModifyArg(
			method = "performRangedAttack",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/projectile/Projectile;spawnProjectileUsingShoot(Lnet/minecraft/world/entity/projectile/Projectile;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;DDDFF)Lnet/minecraft/world/entity/projectile/Projectile;"
			),
			index = 0
	)
	private Projectile evolvingthreats$sniperDamage(Projectile projectile) {
		if (isSniper() && projectile instanceof AbstractArrow arrow) {
			arrow.setBaseDamage(SniperSkeleton.baseDamage());
		}
		// The blast is the hit. A normal arrow poke on top would hurt more than half of TNT.
		if (isExplosive() && projectile instanceof AbstractArrow arrow) {
			arrow.setBaseDamage(0.0);
		}
		return projectile;
	}

	/** Scatter. The sniper has his own: vanilla on 128 blocks misses. */
	@ModifyArg(
			method = "performRangedAttack",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/projectile/Projectile;spawnProjectileUsingShoot(Lnet/minecraft/world/entity/projectile/Projectile;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;DDDFF)Lnet/minecraft/world/entity/projectile/Projectile;"
			),
			index = 7
	)
	private float evolvingthreats$sniperInaccuracy(float inaccuracy) {
		if (isSniper()) {
			return Math.max(0.0f, SniperSkeleton.INACCURACY);
		}
		if (isCorrosion()) {
			return Math.max(0.0f, CorrosionArrowSkeleton.INACCURACY);
		}
		return inaccuracy;
	}

	private boolean isBasilisk() {
		AbstractSkeleton skeleton = (AbstractSkeleton) (Object) this;
		return skeleton instanceof BasiliskSkeletonEntity data && data.evolvingthreats$isBasilisk();
	}

	private boolean isFastBow() {
		AbstractSkeleton skeleton = (AbstractSkeleton) (Object) this;
		return skeleton instanceof FastBowSkeletonEntity data && data.evolvingthreats$isFastBow();
	}

	private boolean isSniper() {
		AbstractSkeleton skeleton = (AbstractSkeleton) (Object) this;
		return skeleton instanceof SniperSkeletonEntity data && data.evolvingthreats$isSniper();
	}

	private boolean isCorrosion() {
		AbstractSkeleton skeleton = (AbstractSkeleton) (Object) this;
		return skeleton instanceof CorrosionSkeletonEntity data && data.evolvingthreats$getCorrosionLevel() > 0
				&& CorrosionArrowSkeleton.ENABLED;
	}

	private boolean isExplosive() {
		AbstractSkeleton skeleton = (AbstractSkeleton) (Object) this;
		return skeleton instanceof ExplosiveSkeletonEntity data && data.evolvingthreats$isExplosive()
				&& ExplosiveArrowSkeleton.ENABLED;
	}
}

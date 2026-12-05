package com.example.mixin;

import com.example.entity.NetherBandMember;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Remembers which mobs belong to the Nether band, and where they are walking.
 * Saved so a chunk unload does not wipe the trip to the bed.
 * The persistence flag is the game's own "do not despawn" switch. The band turns it off
 * after a player has stood close, so a leftover hoglin can leave later.
 */
@Mixin(Mob.class)
public class NetherBandMobMixin implements NetherBandMember {

	@Shadow
	private boolean persistenceRequired;

	@Unique
	private boolean evolvingthreats$netherBand;

	@Unique
	@Nullable
	private BlockPos evolvingthreats$bandDestination;

	@Override
	public boolean evolvingthreats$isNetherBand() {
		return this.evolvingthreats$netherBand;
	}

	@Override
	public void evolvingthreats$setNetherBand(boolean member) {
		this.evolvingthreats$netherBand = member;
	}

	@Override
	@Nullable
	public BlockPos evolvingthreats$getBandDestination() {
		return this.evolvingthreats$bandDestination;
	}

	@Override
	public void evolvingthreats$setBandDestination(@Nullable BlockPos pos) {
		this.evolvingthreats$bandDestination = pos;
	}

	@Override
	public void evolvingthreats$setBandPersist(boolean persist) {
		this.persistenceRequired = persist;
	}

	@Inject(method = "addAdditionalSaveData", at = @At("RETURN"))
	private void evolvingthreats$saveNetherBand(ValueOutput output, CallbackInfo ci) {
		if (!this.evolvingthreats$netherBand) {
			return;
		}
		output.putBoolean("EvolvingThreatsNetherBand", true);
		BlockPos pos = this.evolvingthreats$bandDestination;
		if (pos == null) {
			return;
		}
		output.putInt("EvolvingThreatsNetherBandX", pos.getX());
		output.putInt("EvolvingThreatsNetherBandY", pos.getY());
		output.putInt("EvolvingThreatsNetherBandZ", pos.getZ());
	}

	@Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
	private void evolvingthreats$loadNetherBand(ValueInput input, CallbackInfo ci) {
		if (!input.getBooleanOr("EvolvingThreatsNetherBand", false)) {
			return;
		}
		this.evolvingthreats$netherBand = true;
		if (input.getInt("EvolvingThreatsNetherBandX").isEmpty()) {
			return;
		}
		this.evolvingthreats$bandDestination = new BlockPos(
				input.getIntOr("EvolvingThreatsNetherBandX", 0),
				input.getIntOr("EvolvingThreatsNetherBandY", 0),
				input.getIntOr("EvolvingThreatsNetherBandZ", 0));
	}
}

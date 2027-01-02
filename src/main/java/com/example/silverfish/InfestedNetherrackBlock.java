package com.example.silverfish;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Looks like netherrack. Breaking it, or a bed blast, lets one nether silverfish out.
 * Silk Touch drops netherrack and keeps the silverfish inside, same as vanilla infested stone.
 */
public class InfestedNetherrackBlock extends Block {

	public InfestedNetherrackBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected void spawnAfterBreak(
			BlockState state,
			ServerLevel level,
			BlockPos pos,
			ItemStack tool,
			boolean dropExperience,
			Entity breaker
	) {
		super.spawnAfterBreak(state, level, pos, tool, dropExperience, breaker);
		if (!NetherSilverfish.ENABLED) {
			return;
		}
		if (!level.getGameRules().get(GameRules.BLOCK_DROPS)) {
			return;
		}
		if (EnchantmentHelper.hasTag(tool, EnchantmentTags.PREVENTS_INFESTED_SPAWNS)) {
			return;
		}
		NetherSilverfish.spawnFromBlock(level, pos);
	}
}

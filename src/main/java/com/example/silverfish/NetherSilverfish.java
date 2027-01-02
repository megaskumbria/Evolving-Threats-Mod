package com.example.silverfish;

import com.example.EvolvingThreats;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Nether silverfish. Same body as a silverfish, dark red and a bit bigger.
 * Hides in netherrack. Breaking that block, or a bed blast, lets one out.
 * Picture: client/silverfish/NetherSilverfishRenderer.
 */
public class NetherSilverfish extends Silverfish {

	// ===================== SETTINGS (change these numbers) =====================

	/** false — no new nether silverfish, infested netherrack stays quiet, the command does not spawn them. */
	public static final boolean ENABLED = true;

	/**
	 * Share of netherrack in the Nether that hides one (0.0–1.0).
	 * 0.002 = 0.2%, one block in five hundred. Raise this to meet them more often while mining debris.
	 * FIXED from day 0: days and the moon do not change it.
	 */
	public static final float INFEST_CHANCE = 0.002f;

	/** Size compared with a normal silverfish. 1.3 = a bit bigger. 1.0 = same size. */
	public static final double SIZE = 1.3;

	/** Health. 24 = 12 hearts. A normal silverfish has 8 health, 4 hearts. */
	public static final double MAX_HEALTH = 24.0;

	/** Damage of one bite. 8 = 4 hearts. A normal silverfish hits for 1, half a heart. */
	public static final double ATTACK_DAMAGE = 8.0;

	/** Walk speed. 0.25 is a normal silverfish. */
	public static final double MOVE_SPEED = 0.25;

	/**
	 * When hurt, how far it looks for friends still inside netherrack, sideways, in blocks.
	 * 10 is the vanilla silverfish call. Raise this to pull more of them out of the walls.
	 */
	public static final int WAKE_RANGE_XZ = 10;

	/** Same call, up and down. 5 is vanilla. */
	public static final int WAKE_RANGE_Y = 5;

	// ========================================================================

	public static EntityType<NetherSilverfish> TYPE;
	public static Block INFESTED_NETHERRACK;
	public static Item INFESTED_NETHERRACK_ITEM;

	/** Set in registerGoals. The Mob constructor calls that before subclass fields exist. */
	private WakeFriendsGoal wakeFriends;

	public NetherSilverfish(EntityType<? extends NetherSilverfish> type, Level level) {
		super(type, level);
	}

	public static void register() {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, EvolvingThreats.id("infested_netherrack"));
		ResourceKey<LootTable> lootKey = ResourceKey.create(
				Registries.LOOT_TABLE,
				EvolvingThreats.id("blocks/infested_netherrack")
		);
		INFESTED_NETHERRACK = Registry.register(
				BuiltInRegistries.BLOCK,
				blockKey,
				new InfestedNetherrackBlock(
						BlockBehaviour.Properties.ofFullCopy(Blocks.NETHERRACK)
								.setId(blockKey)
								.overrideLootTable(Optional.of(lootKey))
				)
		);
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, EvolvingThreats.id("infested_netherrack"));
		INFESTED_NETHERRACK_ITEM = Registry.register(
				BuiltInRegistries.ITEM,
				itemKey,
				new BlockItem(
						INFESTED_NETHERRACK,
						new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()
				)
		);

		ResourceKey<EntityType<?>> entityKey = ResourceKey.create(
				Registries.ENTITY_TYPE,
				EvolvingThreats.id("nether_silverfish")
		);
		TYPE = Registry.register(
				BuiltInRegistries.ENTITY_TYPE,
				entityKey,
				EntityType.Builder.of(NetherSilverfish::new, MobCategory.MONSTER)
						.sized(0.4f, 0.3f)
						.clientTrackingRange(8)
						.fireImmune()
						.notInPeaceful()
						.noLootTable()
						.build(entityKey)
		);
		FabricDefaultAttributeRegistry.register(TYPE, createAttributes());
		ServerChunkEvents.CHUNK_LOAD.register(NetherSilverfish::onChunkLoad);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Silverfish.createAttributes()
				.add(Attributes.MAX_HEALTH, MAX_HEALTH)
				.add(Attributes.MOVEMENT_SPEED, MOVE_SPEED)
				.add(Attributes.ATTACK_DAMAGE, ATTACK_DAMAGE)
				.add(Attributes.SCALE, SIZE);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		this.wakeFriends = new WakeFriendsGoal(this);
		this.goalSelector.addGoal(1, this.wakeFriends);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && this.wakeFriends != null) {
			this.wakeFriends.notifyHurt();
		}
		return hurt;
	}

	/** One silverfish in the broken block. Used by the block and by the hurt call. */
	public static void spawnFromBlock(ServerLevel level, BlockPos pos) {
		if (!ENABLED || TYPE == null || !com.example.extended.ExtendedFeatures.enabled(level)) {
			return;
		}
		NetherSilverfish silverfish = TYPE.create(level, EntitySpawnReason.TRIGGERED);
		if (silverfish == null) {
			return;
		}
		silverfish.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0f, 0.0f);
		level.addFreshEntity(silverfish);
		silverfish.spawnAnim();
	}

	/** Test command. Null when the mob is off or cannot be created. */
	public static @Nullable NetherSilverfish spawn(ServerLevel level, Vec3 pos, @Nullable LivingEntity lookAt) {
		if (!ENABLED || TYPE == null) {
			return null;
		}
		NetherSilverfish silverfish = TYPE.create(level, EntitySpawnReason.COMMAND);
		if (silverfish == null) {
			return null;
		}
		float yaw = lookAt == null
				? level.getRandom().nextFloat() * 360.0f
				: (float) (Mth.atan2(lookAt.getZ() - pos.z, lookAt.getX() - pos.x) * Mth.RAD_TO_DEG) - 90.0f;
		silverfish.snapTo(pos.x, pos.y, pos.z, yaw, 0.0f);
		silverfish.finalizeSpawn(
				level,
				level.getCurrentDifficultyAt(silverfish.blockPosition()),
				EntitySpawnReason.COMMAND,
				null
		);
		if (lookAt != null) {
			silverfish.setTarget(lookAt);
		}
		level.addFreshEntity(silverfish);
		return silverfish;
	}

	/**
	 * Turns a fixed share of netherrack into the hidden block when a Nether chunk loads.
	 * The same coordinates always get the same roll, so a reload does not infest more blocks.
	 * shortcut: netherrack placed later on a marked coordinate becomes infested when the chunk reloads; save a per-chunk flag if nether building needs plain netherrack.
	 */
	private static void onChunkLoad(ServerLevel level, LevelChunk chunk, boolean generated) {
		if (!ENABLED || INFEST_CHANCE <= 0.0f || INFESTED_NETHERRACK == null) {
			return;
		}
		if (!com.example.extended.ExtendedFeatures.enabled(level)) {
			return;
		}
		if (level.dimension() != Level.NETHER) {
			return;
		}
		int minX = chunk.getPos().getMinBlockX();
		int minZ = chunk.getPos().getMinBlockZ();
		int minY = chunk.getMinY();
		int maxY = minY + chunk.getHeight();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = minX; x < minX + 16; x++) {
			for (int z = minZ; z < minZ + 16; z++) {
				for (int y = minY; y < maxY; y++) {
					pos.set(x, y, z);
					boolean netherrack = chunk.getBlockState(pos).is(Blocks.NETHERRACK);
					boolean infested = chunk.getBlockState(pos).is(INFESTED_NETHERRACK);
					if (!netherrack && !infested) {
						continue;
					}
					if (marked(pos)) {
						if (netherrack) {
							chunk.setBlockState(pos, INFESTED_NETHERRACK.defaultBlockState(), 0);
						}
					} else if (infested) {
						// Old worlds still hold the previous denser roll. Put extras back to netherrack.
						chunk.setBlockState(pos, Blocks.NETHERRACK.defaultBlockState(), 0);
					}
				}
			}
		}
	}

	/** True when this coordinate is one of the infested ones. Same spot, same answer every load. */
	private static boolean marked(BlockPos pos) {
		long seed = Mth.getSeed(pos.getX(), pos.getY(), pos.getZ());
		double roll = (seed & 0xFFFFFFL) / (double) 0x1000000L;
		return roll < INFEST_CHANCE;
	}

	/** After a hit, break nearby infested netherrack so more of them come out. */
	private static final class WakeFriendsGoal extends Goal {

		private final NetherSilverfish silverfish;
		private int lookForFriends;

		private WakeFriendsGoal(NetherSilverfish silverfish) {
			this.silverfish = silverfish;
		}

		private void notifyHurt() {
			if (this.lookForFriends == 0) {
				this.lookForFriends = this.adjustedTickDelay(20);
			}
		}

		@Override
		public boolean canUse() {
			return this.lookForFriends > 0;
		}

		@Override
		public void tick() {
			this.lookForFriends--;
			if (this.lookForFriends > 0) {
				return;
			}
			if (!(this.silverfish.level() instanceof ServerLevel level) || INFESTED_NETHERRACK == null) {
				return;
			}
			BlockPos origin = this.silverfish.blockPosition();
			boolean grief = level.getGameRules().get(GameRules.MOB_GRIEFING);
			for (int y = 0; y <= WAKE_RANGE_Y && y >= -WAKE_RANGE_Y; y = y > 0 ? -y : 1 - y) {
				for (int x = 0; x <= WAKE_RANGE_XZ && x >= -WAKE_RANGE_XZ; x = x > 0 ? -x : 1 - x) {
					for (int z = 0; z <= WAKE_RANGE_XZ && z >= -WAKE_RANGE_XZ; z = z > 0 ? -z : 1 - z) {
						BlockPos pos = origin.offset(x, y, z);
						if (!level.getBlockState(pos).is(INFESTED_NETHERRACK)) {
							continue;
						}
						if (grief) {
							level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
							spawnFromBlock(level, pos);
						} else {
							level.setBlockAndUpdate(pos, Blocks.NETHERRACK.defaultBlockState());
						}
						if (this.silverfish.getRandom().nextBoolean()) {
							return;
						}
					}
				}
			}
		}
	}
}

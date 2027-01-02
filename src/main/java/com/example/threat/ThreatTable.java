package com.example.threat;

/**
 * Single threat-scale table: which day turns what on, and starting values at day 0.
 * Edit here without opening mob classes. FIXED/GROWING tags come from mobs.txt.
 *
 * <p>How to read:
 * <ul>
 *   <li><b>"From day N"</b> — mechanic is off before N. FIXED then uses the class chance; moon ignored.
 *       GROWING then rises from the start chance on day N to the end chance on day 100; moon shifts it.</li>
 *   <li><b>"Start value"</b> — chance at world day 0. By day 100 it reaches the number in the mob class
 *       (now labeled "end of scale"). Along the way, moon shifts the chance (see {@link ThreatScale}).</li>
 * </ul>
 */
public final class ThreatTable {

	// ===================== FROM-DAY THRESHOLDS =====================

	/** First siege. Gap until the next — in {@code SiegeNight}. */
	public static final int SIEGE_FIRST_DAY = 25;

	/**
	 * From this day a siege may be illager-themed (vindicators, pillagers, evokers, ravagers).
	 * Before that, all sieges are undead and monsters. Illager siege chance — in {@code SiegeComposition}.
	 */
	public static final int SIEGE_ILLAGER_DAY = 40;

	/** Zombies seek light and break it. */
	public static final int LIGHT_SEEK_DAY = 40;

	/** Zombies break blocks toward the player. Break speed does not scale by day. Siege zombies too from this day. */
	public static final int BLOCK_BREAK_DAY = 40;

	/**
	 * Hostile mob limit in the Overworld at night ({@code HostileSpawnCap}).
	 * Before this day the night holds the usual number. From this day the limit grows,
	 * and by day 100 at full moon it is about twice vanilla. Moon still shifts it.
	 */
	public static final int HOSTILE_SPAWN_CAP_DAY = 40;

	/** Zombie sorcerer. */
	public static final int SORCERER_DAY = 20;

	/** Zombie Excalibur: sword with Sharpness 20. Chance in {@code ZombieExcalibur}, does not grow by day. */
	public static final int EXCALIBUR_DAY = 20;

	/**
	 * Spawner on a zombie's head only. Skeletons and wither skeletons can have one from day 0.
	 * Before this day no zombie carriers appear. From this day the zombie chance grows
	 * (see {@code SpawnerHeadMob.CARRIER_SPAWN_CHANCE}).
	 */
	public static final int SPAWNER_HEAD_DAY = 20;

	/**
	 * Magnet creeper: pulls the player in once it notices them.
	 * Chance in {@code MagnetCreeper}, does not grow by day. None before this day — too lethal early.
	 */
	public static final int MAGNET_CREEPER_DAY = 40;

	/**
	 * Super-fast creeper: twice the speed, long chase, half-second fuse.
	 * Chance in {@code FastCreeper}, does not grow by day. None before this day.
	 */
	public static final int FAST_CREEPER_DAY = 60;

	/**
	 * Feint creeper: walks like a normal creeper, then sprints once the player is 6–7 blocks away.
	 * Chance in {@code FeintCreeper}, does not grow by day. None before this day.
	 */
	public static final int FEINT_CREEPER_DAY = 40;

	/**
	 * Spiky: normal zombie or skeleton, one armor piece deals 7–8 hearts through armor.
	 * Chance in {@code Spiky}, does not grow by day.
	 */
	public static final int SPIKY_DAY = 20;

	/** Rotten overseer. */
	public static final int OVERSEER_DAY = 40;

	/** Skeleton captain with escort. Chance in {@code SkeletonCaptain}, does not grow by day. */
	public static final int SKELETON_CAPTAIN_DAY = 40;

	/**
	 * Day when the second threat phase advancement is granted and the HUD skull changes
	 * to the red-eye icon. Kept at 60 even though the captain now appears from day 40.
	 */
	public static final int PHASE_TWO_DAY = 60;

	/**
	 * Explosive-arrow skeleton. Chance grows in {@code ExplosiveArrowSkeleton}.
	 * None before this day.
	 */
	public static final int EXPLOSIVE_ARROW_DAY = 20;

	/**
	 * Corrosion-arrow skeleton. Chance grows in {@code CorrosionArrowSkeleton}.
	 * None before this day.
	 */
	public static final int CORROSION_ARROW_DAY = 20;

	/** Bastion: normal zombie or skeleton with high health pool. Chance in {@code Bastion}, FIXED by day. */
	public static final int BASTION_DAY = 20;

	/** Raid anchor: from this day it can spawn naturally (chance and cooldown in RaidAnchorNatural). */
	public static final int RAID_ANCHOR_DAY = 40;

	/** Basilisk skeleton. */
	public static final int BASILISK_DAY = 80;

	/**
	 * White Eyes arrives on this scale night, then again every same number of scale days
	 * (100, 200, 300…). Not a spawn chance. The bar on screen stops at 100; this counter does not.
	 */
	public static final int WHITE_EYES_DAY = 100;

	// ===================== DAY-0 START VALUES =====================

	/**
	 * "Dangerous abilities" (spawner head, tactician, fast bow, TNT, pumpkin, dispenser, harmful arrows,
	 * punch bow): at start, chance = max × this ratio. 0.10 = one tenth of max at day 100.
	 * 0 = no dangerous abilities at game start.
	 */
	public static final float DANGEROUS_START_RATIO = 0.10f;

	/** Any weapon in hand: at start, chance = max × this ratio. 0.25 = one quarter of max. */
	public static final float WEAPON_START_RATIO = 0.25f;

	/** Shield: at start, chance = max × this ratio. 0.10 = one tenth of max. */
	public static final float SHIELD_START_RATIO = 0.10f;

	/** Totem of undying: at start, chance = max × this ratio. 0.05 = one twentieth of max. */
	public static final float TOTEM_START_RATIO = 0.05f;

	/** Per-slot armor piece chance at game start. 0.08 = 8%. End of scale — in {@code RandomArmor}. */
	public static final float ARMOR_PIECE_CHANCE_START = 0.08f;

	/**
	 * Pillager and vindicator full armor set at day 0. 0.12 = 12%.
	 * By day 100 it reaches {@code PillagerArmor.WEAR_CHANCE_END}. Moon shifts it along the way.
	 * Material (leather, iron, chain, copper, rare diamond) does not change with the day.
	 */
	public static final float ILLAGER_ARMOR_CHANCE_START = 0.12f;

	/**
	 * Full armor set chance at game start. 0 = no full-set mobs on day one.
	 * End of scale — {@code RandomArmor.FULL_SET_CHANCE}. Grows with scale and moon.
	 */
	public static final float FULL_ARMOR_SET_CHANCE_START = 0.0f;

	/** Main-hand weapon enchant chance at game start. 0.01 = 1%. End — in {@code MobEnchantments}. */
	public static final float WEAPON_ENCHANT_CHANCE_START = 0.01f;

	/** Armor piece enchant chance at game start. 0.01 = 1%. */
	public static final float ARMOR_ENCHANT_CHANCE_START = 0.01f;

	/**
	 * How much enchant level rolls favor low values at start. 3.0 = high levels almost never roll.
	 * 0.0 = all levels equally likely; below 0 — high levels more common. End — in {@code MobEnchantments}.
	 */
	public static final double ENCHANT_LEVEL_BIAS_START = 3.0;

	/** Weapon enchant count weights at start (one, two, three, four, five enchants). End — {@code COUNT_WEIGHTS}. */
	public static final double[] ENCHANT_COUNT_WEIGHTS_START = { 85, 11, 3, 1, 0 };

	/** Armor enchant count weights at start (one, two, three, four). */
	public static final double[] ARMOR_ENCHANT_COUNT_WEIGHTS_START = { 90, 8, 2, 0 };

	/**
	 * Potion buff count weights at start (none, one, two, three, four, five).
	 * End — {@code MobPotionBuffs.COUNT_WEIGHTS}.
	 */
	public static final double[] POTION_COUNT_WEIGHTS_START = { 96, 3, 1, 0, 0, 0 };

	/**
	 * Armor material weights at start: leather, gold, chain, copper, iron, diamond.
	 * Diamond 0.3 of 100 ≈ vanilla diamond zombie rarity. End — {@code RandomArmor.MATERIAL_WEIGHTS}.
	 */
	public static final double[] ARMOR_MATERIAL_WEIGHTS_START = { 60, 20, 9, 6, 4.7, 0.3 };

	/**
	 * Weapon material weights at start: wood, stone, gold, copper, iron, diamond.
	 * Wood and stone in zombie hands are not that rare early. End — {@code RandomWeapons.MATERIAL_WEIGHTS}.
	 */
	public static final double[] WEAPON_MATERIAL_WEIGHTS_START = { 50, 30, 10, 6, 3.7, 0.3 };

	/**
	 * Zombie and skeleton max health at game start. Minimum always 20 (vanilla);
	 * maximum smoothly rises to {@code MobHealth.ZOMBIE_SKELETON_MAX} by day 100.
	 */
	public static final int ZOMBIE_SKELETON_HEALTH_MAX_START = 20;

	// ===================== HUD ICON STAGES =====================

	/**
	 * Day when each skull icon appears right of the bar (4 values, ascending):
	 * 0 — sleeping zombie, then helmet zombie, red-eye skull, crowned skull.
	 * Defaults tie to milestones: first siege, day 60, basilisk. Captain spawn uses SKELETON_CAPTAIN_DAY.
	 */
	public static final int[] STAGE_ICON_FROM_DAY = { 0, SIEGE_FIRST_DAY, PHASE_TWO_DAY, BASILISK_DAY };

	private ThreatTable() {
	}
}

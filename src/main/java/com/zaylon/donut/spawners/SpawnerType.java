package com.zaylon.donut.spawners;

import java.util.List;

import org.bukkit.Material;
import org.bukkit.entity.EntityType;

public enum SpawnerType {
	PIG("pig", "Pig", EntityType.PIG, Material.PLAYER_HEAD, "MHF_Pig", List.of(new Loot("porkchop", Material.PORKCHOP, 2, 3))),
	COW("cow", "Cow", EntityType.COW, Material.PLAYER_HEAD, "MHF_Cow", List.of(new Loot("beef", Material.BEEF, 2, 3))),
	ZOMBIE("zombie", "Zombie", EntityType.ZOMBIE, Material.ZOMBIE_HEAD, null, List.of(new Loot("rotten_flesh", Material.ROTTEN_FLESH, 2, 1))),
	SPIDER("spider", "Spider", EntityType.SPIDER, Material.PLAYER_HEAD, "MHF_Spider",
		List.of(new Loot("string", Material.STRING, 5, 2), new Loot("spider_eye", Material.SPIDER_EYE, 1, 3))),
	SKELETON("skeleton", "Skeleton", EntityType.SKELETON, Material.SKELETON_SKULL, null,
		List.of(new Loot("bone", Material.BONE, 1, 3, 5), new Loot("arrow", Material.ARROW, 2, 5, 3))),
	CREEPER("creeper", "Creeper", EntityType.CREEPER, Material.CREEPER_HEAD, null, List.of(new Loot("gunpowder", Material.GUNPOWDER, 2, 5))),
	ZOMBIFIED_PIGLIN("zombified piglin", "Zombified Piglin", EntityType.ZOMBIFIED_PIGLIN, Material.PIGLIN_HEAD, null,
		List.of(new Loot("gold_nugget", Material.GOLD_NUGGET, 2, 3), new Loot("rotten_flesh", Material.ROTTEN_FLESH, 5, 1))),
	BLAZE("blaze", "Blaze", EntityType.BLAZE, Material.PLAYER_HEAD, "MHF_Blaze", List.of(new Loot("blaze_powder", Material.BLAZE_POWDER, 10, 3))),
	IRON_GOLEM("iron golem", "Iron Golem", EntityType.IRON_GOLEM, Material.PLAYER_HEAD, "MHF_Golem", List.of(new Loot("iron_ingot", Material.IRON_INGOT, 1, 15)));

	public record Loot(String key, Material item, int min, int max, double value) {
		Loot(String key, Material item, int rate, double value) {
			this(key, item, rate, rate, value);
		}
	}

	public final String id;
	public final String display;
	public final EntityType entity;
	public final Material head;
	public final String headOwner;
	public final List<Loot> loot;

	SpawnerType(String id, String display, EntityType entity, Material head, String headOwner, List<Loot> loot) {
		this.id = id;
		this.display = display;
		this.entity = entity;
		this.head = head;
		this.headOwner = headOwner;
		this.loot = loot;
	}

	public Loot loot(String key) {
		for (Loot l : loot) if (l.key().equals(key)) return l;
		return null;
	}

	public static SpawnerType byId(String id) {
		if (id == null) return null;
		String s = id.toLowerCase().replace('_', ' ');
		for (SpawnerType t : values()) if (t.id.equals(s)) return t;
		return null;
	}

	public static SpawnerType byEntity(EntityType e) {
		for (SpawnerType t : values()) if (t.entity == e) return t;
		return null;
	}
}

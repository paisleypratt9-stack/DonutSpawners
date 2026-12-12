package com.zaylon.donut.spawners;

import java.util.LinkedHashMap;
import java.util.Map;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;

public final class Stack {
	public static final long CAPACITY_PER_SPAWNER = 2880;

	public final String key;
	public final String world;
	public final int x, y, z;
	public final SpawnerType type;
	public long stack;
	public final Map<String, Long> loot = new LinkedHashMap<>();

	public Stack(String world, int x, int y, int z, SpawnerType type, long stack) {
		this.key = key(world, x, y, z);
		this.world = world;
		this.x = x;
		this.y = y;
		this.z = z;
		this.type = type;
		this.stack = stack;
	}

	public static String key(String world, int x, int y, int z) {
		return world + "_" + x + "_" + y + "_" + z;
	}

	public static String key(Block b) {
		return key(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
	}

	public World bukkitWorld() {
		return Bukkit.getWorld(world);
	}

	public Location location() {
		World w = bukkitWorld();
		return w == null ? null : new Location(w, x, y, z);
	}

	public boolean loaded() {
		World w = bukkitWorld();
		return w != null && w.isChunkLoaded(x >> 4, z >> 4);
	}

	public long get(String lootKey) {
		return loot.getOrDefault(lootKey, 0L);
	}

	public void set(String lootKey, long v) {
		if (v <= 0) loot.remove(lootKey);
		else loot.put(lootKey, v);
	}

	public long total() {
		long t = 0;
		for (long v : loot.values()) t += v;
		return t;
	}

	public long capacity() {
		return stack * CAPACITY_PER_SPAWNER;
	}

	public String locText() {
		return world + " " + x + " " + y + " " + z;
	}

	public void tick() {
		long cap = capacity();
		long total = total();
		for (SpawnerType.Loot l : type.loot) {
			long add = Math.min(DonutSpawners.get().rollLoot(type, l, stack), cap - total);
			if (add > 0) {
				set(l.key(), get(l.key()) + add);
				total += add;
			}
		}
	}
}

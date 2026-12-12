package com.zaylon.donut.spawners;

import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class Inv {
	private Inv() {}

	public static int spaceFor(Player p, ItemStack it) {
		int max = it.getMaxStackSize();
		int free = 0;
		ItemStack[] st = p.getInventory().getStorageContents();
		for (ItemStack s : st) {
			if (s == null || s.getType().isAir()) free += max;
			else if (s.isSimilar(it)) free += Math.max(0, max - s.getAmount());
		}
		return free;
	}

	public static boolean hasSpace(Player p, ItemStack it, int amount) {
		return spaceFor(p, it) >= amount;
	}

	public static void give(Player p, ItemStack it, int amount) {
		int max = it.getMaxStackSize();
		while (amount > 0) {
			int n = Math.min(max, amount);
			ItemStack s = it.clone();
			s.setAmount(n);
			for (ItemStack left : p.getInventory().addItem(s).values()) dropAtFeet(p, left);
			amount -= n;
		}
	}

	public static void dropAtFeet(Player p, ItemStack it) {
		Item e = p.getWorld().dropItem(p.getLocation(), it);
		e.setVelocity(new org.bukkit.util.Vector());
	}
}

package com.zaylon.donut.spawners;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.inventory.meta.ItemMeta;

public final class Wipe {
	private Wipe() {}

	private static boolean isSpawner(ItemStack it) {
		return it != null && it.getType() == Material.SPAWNER;
	}

	static int stripNested(ItemStack it) {
		if (it == null || it.getType().isAir() || !it.hasItemMeta()) return 0;
		ItemMeta meta = it.getItemMeta();
		int removed = 0;
		if (meta instanceof BlockStateMeta bsm && bsm.hasBlockState() && bsm.getBlockState() instanceof ShulkerBox box) {
			int n = stripInventory(box.getInventory());
			if (n > 0) {
				bsm.setBlockState(box);
				it.setItemMeta(bsm);
				removed += n;
			}
		} else if (meta instanceof BundleMeta bundle && bundle.hasItems()) {
			List<ItemStack> kept = new ArrayList<>();
			int n = 0;
			for (ItemStack in : bundle.getItems()) {
				if (isSpawner(in)) {
					n += in.getAmount();
					continue;
				}
				n += stripNested(in);
				kept.add(in);
			}
			if (n > 0) {
				bundle.setItems(kept);
				it.setItemMeta(bundle);
				removed += n;
			}
		}
		return removed;
	}

	static int stripInventory(Inventory inv) {
		int removed = 0;
		ItemStack[] contents = inv.getContents();
		for (int i = 0; i < contents.length; i++) {
			ItemStack it = contents[i];
			if (it == null) continue;
			if (isSpawner(it)) {
				removed += it.getAmount();
				inv.setItem(i, null);
				continue;
			}
			int n = stripNested(it);
			if (n > 0) {
				removed += n;
				inv.setItem(i, it);
			}
		}
		return removed;
	}

	static int wipePlayer(Player p) {
		int n = stripInventory(p.getInventory()) + stripInventory(p.getEnderChest());
		ItemStack cursor = p.getItemOnCursor();
		if (isSpawner(cursor)) {
			n += cursor.getAmount();
			p.setItemOnCursor(null);
		} else if (stripNested(cursor) > 0) {
			p.setItemOnCursor(cursor);
		}
		if (n > 0) p.updateInventory();
		return n;
	}

	static int[] wipeLoaded() {
		int removed = 0, chunks = 0;
		for (World w : Bukkit.getWorlds()) {
			for (Chunk c : w.getLoadedChunks()) {
				chunks++;
				for (BlockState st : c.getTileEntities()) {
					if (st instanceof Container con) removed += stripInventory(con.getInventory());
				}
				for (Entity e : c.getEntities()) {
					if (e instanceof Player) continue;
					if (e instanceof InventoryHolder h) removed += stripInventory(h.getInventory());
					if (e instanceof Item drop) {
						ItemStack it = drop.getItemStack();
						if (isSpawner(it)) {
							removed += it.getAmount();
							drop.remove();
						} else {
							int n = stripNested(it);
							if (n > 0) {
								removed += n;
								drop.setItemStack(it);
							}
						}
					} else if (e instanceof ItemFrame frame) {
						ItemStack it = frame.getItem();
						if (isSpawner(it)) {
							removed += it.getAmount();
							frame.setItem(null);
						} else {
							int n = stripNested(it);
							if (n > 0) {
								removed += n;
								frame.setItem(it);
							}
						}
					}
				}
			}
		}
		return new int[] {removed, chunks};
	}
}

package com.zaylon.donut.spawners;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;


final class AdminGui implements Listener {
	static final class Screen implements InventoryHolder {
		final String state;
		Inventory inv;

		Screen(String state) {
			this.state = state;
		}

		@Override
		public Inventory getInventory() {
			return inv;
		}
	}

	private final DonutSpawners pl;
	private final Map<UUID, String> confirmWhat = new HashMap<>();
	private final Map<UUID, Long> confirmAt = new HashMap<>();

	AdminGui(DonutSpawners pl) {
		this.pl = pl;
	}

	private Inventory make(String state, int rows, String title) {
		Screen s = new Screen(state);
		s.inv = Bukkit.createInventory(s, rows * 9, Txt.c(title));
		return s.inv;
	}

	private boolean confirm(Player p, String what) {
		UUID u = p.getUniqueId();
		if (what.equals(confirmWhat.get(u)) && System.currentTimeMillis() - confirmAt.getOrDefault(u, 0L) < 5000) {
			confirmWhat.remove(u);
			return true;
		}
		confirmWhat.put(u, what);
		confirmAt.put(u, System.currentTimeMillis());
		p.sendMessage(Txt.c("&eClick again within 5 seconds to confirm."));
		p.playSound(p.getLocation(), "block.note_block.pling", 1, 0.6f);
		return false;
	}

	private List<Stack> list() {
		return new ArrayList<>(pl.stacks.values());
	}

	void main(Player p, int page) {
		List<Stack> all = list();
		int pages = Math.max((all.size() + 44) / 45, 1);
		page = Math.min(Math.max(page, 1), pages);
		Inventory inv = make("main|" + page, 6, "&8Spawner Admin - " + page + "/" + pages);
		long spawners = 0, stored = 0;
		for (Stack s : all) {
			spawners += s.stack;
			stored += s.total();
		}
		int start = (page - 1) * 45;
		for (int i = 0; i < 45 && start + i < all.size(); i++) {
			Stack s = all.get(start + i);
			inv.setItem(i, Txt.named(pl.head(s.type), "&#60FF9B" + Txt.sc(s.type.id) + " &fx" + s.stack,
				"&7" + s.locText(), "&7Stored: &f" + s.total() + " &7items (&a" + Txt.money(pl.lootValue(s)) + "&7)", "",
				"&eLeft-click &7teleport", "&eRight-click &7manage", "&cShift-right-click &7delete"));
		}
		if (page > 1) inv.setItem(45, Txt.item(Material.ARROW, 1, "&f" + Txt.sc("previous page")));
		inv.setItem(47, Txt.item(Material.TNT, 1, "&c" + Txt.sc("wipe tools"), "&7Delete spawners everywhere"));
		inv.setItem(49, Txt.item(Material.BOOK, 1, "&f" + Txt.sc("overview"), "&7Placed stacks: &f" + all.size(), "&7Spawners in stacks: &f" + spawners, "&7Loot stored: &f" + stored));
		inv.setItem(51, Txt.item(Material.CLOCK, 1, "&f" + Txt.sc("refresh")));
		if (page < pages) inv.setItem(53, Txt.item(Material.ARROW, 1, "&f" + Txt.sc("next page")));
		p.openInventory(inv);
	}

	private void manage(Player p, Stack s, int page) {
		if (!pl.stacks.containsKey(s.key)) {
			main(p, page);
			return;
		}
		Inventory inv = make("manage|" + s.key + "|" + page, 3, "&8Manage " + Txt.sc(s.type.id) + " x" + s.stack);
		inv.setItem(10, Txt.item(Material.ENDER_PEARL, 1, "&b" + Txt.sc("teleport"), "&7" + s.locText()));
		inv.setItem(11, Txt.item(Material.CHEST, 1, "&6" + Txt.sc("open storage"), "&7" + s.total() + " items"));
		inv.setItem(12, Txt.item(Material.LIME_DYE, 1, "&a" + Txt.sc("add spawners"), "&eLeft &7+1", "&eRight &7+10", "&eShift-left &7+100", "&eShift-right &7+1000"));
		inv.setItem(13, Txt.named(pl.head(s.type), "&#60FF9B" + Txt.sc(s.type.id) + " &fx" + s.stack, "&7" + s.locText(), "&7Stored: &f" + s.total() + " &7items", "&7Worth: &a" + Txt.money(pl.lootValue(s))));
		inv.setItem(14, Txt.item(Material.RED_DYE, 1, "&c" + Txt.sc("remove spawners"), "&eLeft &7-1", "&eRight &7-10", "&eShift-left &7-100", "&eShift-right &7-1000", "&7Never goes below 1"));
		inv.setItem(15, Txt.item(Material.LAVA_BUCKET, 1, "&6" + Txt.sc("clear loot"), "&7Deletes stored loot (no money)", "&7Click twice to confirm"));
		inv.setItem(16, Txt.item(Material.BARRIER, 1, "&c" + Txt.sc("delete stack"), "&7Removes the block and all data", "&7Click twice to confirm"));
		inv.setItem(22, Txt.item(Material.ARROW, 1, "&f" + Txt.sc("back")));
		p.openInventory(inv);
	}

	private void wipe(Player p) {
		Inventory inv = make("wipe", 3, "&8Wipe Tools");
		inv.setItem(10, Txt.item(Material.SPAWNER, 1, "&c" + Txt.sc("delete placed spawners"), "&7Removes every placed stack", "&7Click twice to confirm"));
		inv.setItem(12, Txt.item(Material.PLAYER_HEAD, 1, "&c" + Txt.sc("wipe players"), "&7Inventories + ender chests, inside", "&7shulkers and bundles too. Offline", "&7players get wiped when they join.", "&7Click twice to confirm"));
		inv.setItem(14, Txt.item(Material.CHEST, 1, "&c" + Txt.sc("wipe containers"), "&7Every container, minecart, item frame", "&7and dropped item in loaded chunks", "&7Click twice to confirm"));
		inv.setItem(16, Txt.item(Material.TNT, 1, "&4" + Txt.sc("wipe everything"), "&7All three at once", "&7Click twice to confirm"));
		inv.setItem(22, Txt.item(Material.ARROW, 1, "&f" + Txt.sc("back")));
		p.openInventory(inv);
	}

	int deleteAll() {
		List<Stack> all = list();
		for (Stack s : all) pl.delete(s);
		pl.save();
		return all.size();
	}

	int wipePlayers() {
		pl.wipeStamp++;
		int n = 0;
		for (Player o : Bukkit.getOnlinePlayers()) {
			n += Wipe.wipePlayer(o);
			pl.wiped.put(o.getUniqueId(), pl.wipeStamp);
		}
		pl.save();
		return n;
	}

	private void wipeContainers(Player p) {
		int[] r = Wipe.wipeLoaded();
		p.sendMessage(Txt.c("&cRemoved &f" + r[0] + " &cspawner items from containers, minecarts, item frames and dropped items in &f" + r[1] + " &cloaded chunks."));
	}

	private void tp(Player p, Stack s) {
		Location l = s.location();
		if (l == null) {
			p.sendMessage(Txt.c("&cThat world isn't loaded."));
			return;
		}
		p.closeInventory();
		p.teleport(l.add(0.5, 1, 0.5));
		p.sendMessage(Txt.c("&bTeleported to " + s.locText() + "."));
	}

	private void later(Runnable r) {
		Bukkit.getScheduler().runTask(pl, r);
	}

	@EventHandler
	public void onClick(InventoryClickEvent e) {
		if (!(e.getView().getTopInventory().getHolder() instanceof Screen sc) || !(e.getWhoClicked() instanceof Player p)) return;
		e.setCancelled(true);
		if (e.getClickedInventory() != e.getView().getTopInventory()) return;
		int slot = e.getSlot();
		ClickType click = e.getClick();
		String[] st = sc.state.split("\\|");
		switch (st[0]) {
			case "main" -> {
				int page = Integer.parseInt(st[1]);
				if (slot < 45) {
					List<Stack> all = list();
					int idx = (page - 1) * 45 + slot;
					if (idx >= all.size()) return;
					Stack s = all.get(idx);
					if (click == ClickType.SHIFT_RIGHT) {
						if (confirm(p, "del|" + s.key)) {
							pl.delete(s);
							p.sendMessage(Txt.c("&cDeleted the stack at " + s.locText() + "."));
							later(() -> main(p, page));
						}
					} else if (click == ClickType.RIGHT) later(() -> manage(p, s, page));
					else if (click == ClickType.LEFT) later(() -> tp(p, s));
				} else if (slot == 45) later(() -> main(p, page - 1));
				else if (slot == 53) later(() -> main(p, page + 1));
				else if (slot == 47) later(() -> wipe(p));
				else if (slot == 51) later(() -> main(p, page));
			}
			case "manage" -> {
				Stack s = pl.stacks.get(st[1]);
				int page = Integer.parseInt(st[2]);
				if (s == null) {
					later(() -> main(p, page));
					return;
				}
				switch (slot) {
					case 10 -> later(() -> tp(p, s));
					case 11 -> {
						if (pl.inUse(s.key, p)) {
							p.sendMessage(Txt.c("&cSomeone else is using this spawner."));
							return;
						}
						later(() -> pl.storage.open(p, s, 1, true));
					}
					case 12, 14 -> {
						int n = switch (click) {
							case RIGHT -> 10;
							case SHIFT_LEFT -> 100;
							case SHIFT_RIGHT -> 1000;
							default -> 1;
						};
						if (slot == 12) s.stack += n;
						else s.stack = Math.max(s.stack - n, 1);
						p.playSound(p.getLocation(), "ui.button.click", 0.6f, 1.4f);
						later(() -> manage(p, s, page));
					}
					case 15 -> {
						if (confirm(p, "clear|" + s.key)) {
							s.loot.clear();
							p.sendMessage(Txt.c("&6Cleared the loot."));
							later(() -> manage(p, s, page));
						}
					}
					case 16 -> {
						if (confirm(p, "del|" + s.key)) {
							pl.delete(s);
							p.sendMessage(Txt.c("&cDeleted the stack."));
							later(() -> main(p, page));
						}
					}
					case 22 -> later(() -> main(p, page));
					default -> {}
				}
			}
			case "wipe" -> {
				switch (slot) {
					case 10 -> {
						if (confirm(p, "wipe-placed")) p.sendMessage(Txt.c("&cDeleted &f" + deleteAll() + " &cplaced spawner stacks."));
					}
					case 12 -> {
						if (confirm(p, "wipe-players")) p.sendMessage(Txt.c("&cRemoved &f" + wipePlayers() + " &cspawner items from online players. Offline players get wiped when they join."));
					}
					case 14 -> {
						if (confirm(p, "wipe-containers")) wipeContainers(p);
					}
					case 16 -> {
						if (confirm(p, "wipe-all")) {
							p.sendMessage(Txt.c("&cDeleted &f" + deleteAll() + " &cplaced stacks."));
							p.sendMessage(Txt.c("&cRemoved &f" + wipePlayers() + " &cspawner items from online players (offline ones on join)."));
							wipeContainers(p);
						}
					}
					case 22 -> later(() -> main(p, 1));
					default -> {}
				}
			}
			default -> {}
		}
	}

	@EventHandler
	public void onDrag(InventoryDragEvent e) {
		if (e.getView().getTopInventory().getHolder() instanceof Screen) e.setCancelled(true);
	}

	@EventHandler
	public void onQuit(PlayerQuitEvent e) {
		confirmWhat.remove(e.getPlayer().getUniqueId());
		confirmAt.remove(e.getPlayer().getUniqueId());
	}
}

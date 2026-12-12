package com.zaylon.donut.spawners;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;


final class StorageGui implements Listener {
	static final class Screen implements InventoryHolder {
		final String mode;
		final String key;
		final int page;
		Inventory inv;

		Screen(String mode, String key, int page) {
			this.mode = mode;
			this.key = key;
			this.page = page;
		}

		@Override
		public Inventory getInventory() {
			return inv;
		}
	}

	private static final class Session {
		String key;
		final List<String> keys = new ArrayList<>();
		final List<Integer> amts = new ArrayList<>();
		boolean switching;
	}

	private static final Set<InventoryAction> TAKE = EnumSet.of(InventoryAction.PICKUP_ALL, InventoryAction.PICKUP_HALF,
		InventoryAction.PICKUP_ONE, InventoryAction.PICKUP_SOME, InventoryAction.MOVE_TO_OTHER_INVENTORY,
		InventoryAction.DROP_ALL_SLOT, InventoryAction.DROP_ONE_SLOT, InventoryAction.COLLECT_TO_CURSOR);

	private final DonutSpawners pl;
	private final Map<UUID, Session> sessions = new HashMap<>();

	StorageGui(DonutSpawners pl) {
		this.pl = pl;
	}

	private void layout(Session ss, Stack s) {
		ss.key = s.key;
		ss.keys.clear();
		ss.amts.clear();
		for (SpawnerType.Loot l : s.type.loot) {
			long c = s.get(l.key());
			while (c > 0) {
				int amt = (int) Math.min(c, 64);
				ss.keys.add(l.key());
				ss.amts.add(amt);
				c -= amt;
			}
		}
	}

	void open(Player p, Stack s, int page, boolean fresh) {
		Session ss = sessions.computeIfAbsent(p.getUniqueId(), u -> new Session());
		if (fresh || !s.key.equals(ss.key)) layout(ss, s);
		int pages = Math.max((ss.keys.size() + 44) / 45, 1);
		page = Math.min(Math.max(page, 1), pages);
		String title = Txt.sc(s.stack + " " + s.type.id + " spawners");
		if (pages > 1) title += " - " + page + "/" + pages;
		Screen sc = new Screen("s", s.key, page);
		Inventory inv = Bukkit.createInventory(sc, 54, Txt.c("&8" + title));
		sc.inv = inv;
		int start = (page - 1) * 45;
		for (int i = 0; i < 45; i++) {
			int pos = start + i;
			if (pos >= ss.keys.size() || ss.keys.get(pos) == null) continue;
			SpawnerType.Loot l = s.type.loot(ss.keys.get(pos));
			if (l != null) inv.setItem(i, new ItemStack(l.item(), ss.amts.get(pos)));
		}
		if (page > 1) inv.setItem(45, Txt.item(Material.ARROW, 1, "&f" + Txt.sc("previous page")));
		inv.setItem(48, Txt.item(Material.GOLD_INGOT, 1, "&#D70607Sell All", "&fClick to sell all mob drops!"));
		double fill = Math.floor((double) s.total() / s.capacity() * 1000) / 10;
		inv.setItem(49, Txt.named(pl.head(s.type), "&#60FF9B" + Txt.sc(s.stack + " " + s.type.id + " spawners"), "&#60FF9B(" + Txt.num(fill) + "% filled)"));
		inv.setItem(50, Txt.item(Material.DROPPER, 1, "&#60FF9B" + Txt.sc("drop loot"), "&fClick to drop all loot on the page"));
		if (page < pages) inv.setItem(53, Txt.item(Material.ARROW, 1, "&f" + Txt.sc("next page")));
		show(p, ss, inv);
		pl.users.put(s.key, p.getUniqueId());
	}

	private void openConfirm(Player p, Stack s, int page) {
		Session ss = sessions.computeIfAbsent(p.getUniqueId(), u -> new Session());
		double v = pl.lootValue(s);
		Screen sc = new Screen("c", s.key, page);
		Inventory inv = Bukkit.createInventory(sc, 27, Txt.c("&8Sell all loot?"));
		sc.inv = inv;
		inv.setItem(11, Txt.item(Material.RED_STAINED_GLASS_PANE, 1, "&c" + Txt.sc("cancel")));
		inv.setItem(13, Txt.named(pl.head(s.type), "&c" + Txt.sc("sell all")));
		inv.setItem(15, Txt.item(Material.LIME_STAINED_GLASS_PANE, 1, "&#60FF9B" + Txt.sc("confirm"), "&fSell everything for &a" + Txt.money(v)));
		show(p, ss, inv);
		pl.users.put(s.key, p.getUniqueId());
	}

	private void show(Player p, Session ss, Inventory inv) {
		ss.switching = true;
		p.openInventory(inv);
		ss.switching = false;
	}

	void sync(Player p) {
		Session ss = sessions.get(p.getUniqueId());
		if (ss == null || !(p.getOpenInventory().getTopInventory().getHolder() instanceof Screen sc) || !sc.mode.equals("s")) return;
		Stack s = pl.stacks.get(sc.key);
		if (s == null || !sc.key.equals(ss.key)) return;
		Inventory inv = sc.inv;
		int start = (sc.page - 1) * 45;
		for (int i = 0; i < 45; i++) {
			int pos = start + i;
			if (pos >= ss.keys.size() || ss.keys.get(pos) == null) continue;
			String key = ss.keys.get(pos);
			SpawnerType.Loot l = s.type.loot(key);
			int was = ss.amts.get(pos);
			ItemStack it = inv.getItem(i);
			int is = it != null && l != null && it.getType() == l.item() ? it.getAmount() : 0;
			if (is < was) {
				s.set(key, Math.max(s.get(key) - (was - is), 0));
				ss.amts.set(pos, is);
				if (is == 0) ss.keys.set(pos, null);
			}
		}
	}

	void end(Player p) {
		Session ss = sessions.remove(p.getUniqueId());
		if (ss != null && ss.key != null && p.getUniqueId().equals(pl.users.get(ss.key))) pl.users.remove(ss.key);
	}

	private void later(Runnable r) {
		Bukkit.getScheduler().runTask(pl, r);
	}

	@EventHandler
	public void onClick(InventoryClickEvent e) {
		if (!(e.getView().getTopInventory().getHolder() instanceof Screen sc) || !(e.getWhoClicked() instanceof Player p)) return;
		Stack s = pl.stacks.get(sc.key);
		if (s == null) {
			e.setCancelled(true);
			later(p::closeInventory);
			return;
		}
		Inventory top = e.getView().getTopInventory();
		int slot = e.getSlot();
		if (sc.mode.equals("c")) {
			e.setCancelled(true);
			if (e.getClickedInventory() != top) return;
			if (slot == 15) {
				double v = pl.lootValue(s);
				if (v > 0 && pl.bank != null) {
					s.loot.clear();
					pl.bank.deposit(p, v);
					p.sendMessage(Txt.c("&fSold spawner loot for &a" + Txt.money(v) + "&f."));
					p.playSound(p.getLocation(), "entity.experience_orb.pickup", 1, 1.2f);
				}
				later(() -> open(p, s, sc.page, true));
			} else if (slot == 11) {
				later(() -> open(p, s, sc.page, false));
			}
			return;
		}
		if (e.getClickedInventory() != top) {
			if (e.getClickedInventory() == null) return;
			if (e.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY) e.setCancelled(true);
			else if (e.getAction() == InventoryAction.COLLECT_TO_CURSOR) later(() -> sync(p));
			return;
		}
		if (slot < 45) {
			boolean ok;
			if (e.getClick() == ClickType.SWAP_OFFHAND) {
				ItemStack off = p.getInventory().getItemInOffHand();
				ok = off == null || off.getType().isAir();
			} else if (e.getClick() == ClickType.NUMBER_KEY) {
				ItemStack hb = p.getInventory().getItem(e.getHotbarButton());
				ok = hb == null || hb.getType().isAir();
			} else ok = TAKE.contains(e.getAction());
			if (!ok) {
				e.setCancelled(true);
				return;
			}
			later(() -> sync(p));
			return;
		}
		e.setCancelled(true);
		ItemStack cursor = e.getView().getCursor();
		if (cursor != null && !cursor.getType().isAir()) return;
		switch (slot) {
			case 45 -> later(() -> open(p, s, sc.page - 1, false));
			case 53 -> later(() -> open(p, s, sc.page + 1, false));
			case 48 -> {
				if (pl.bank == null) {
					p.sendMessage(Txt.c("&cSelling is turned off on this server."));
					return;
				}
				if (pl.lootValue(s) <= 0) {
					p.sendMessage(Txt.c("&cNothing to sell."));
					return;
				}
				later(() -> openConfirm(p, s, sc.page));
			}
			case 50 -> {
				List<ItemStack> drops = new ArrayList<>();
				for (int i = 0; i < 45; i++) {
					ItemStack it = top.getItem(i);
					if (it != null && !it.getType().isAir()) {
						drops.add(it.clone());
						top.setItem(i, null);
					}
				}
				if (drops.isEmpty()) return;
				sync(p);
				spew(p, drops);
			}
			default -> {}
		}
	}

	private void spew(Player p, List<ItemStack> drops) {
		int[] idx = {0};
		Location[] last = {p.getEyeLocation()};
		Bukkit.getScheduler().runTaskTimer(pl, task -> {
			for (int n = 0; n < 5 && idx[0] < drops.size(); n++) {
				ItemStack it = drops.get(idx[0]++);
				if (p.isOnline()) {
					Location eye = p.getEyeLocation();
					last[0] = eye;
					Vector v = eye.getDirection().multiply(0.4).add(new Vector(0, 0.1, 0));
					Item e = p.getWorld().dropItem(eye.clone().add(0, -0.3, 0), it);
					e.setVelocity(v);
					e.setPickupDelay(10);
					p.playSound(p.getLocation(), "entity.item.pickup", 0.5f, 0.7f + (float) Math.random() * 0.6f);
				} else {
					Item e = last[0].getWorld().dropItem(last[0], it);
					e.setVelocity(new Vector());
				}
			}
			if (idx[0] >= drops.size()) task.cancel();
		}, 0, 1);
	}

	@EventHandler
	public void onDrag(InventoryDragEvent e) {
		if (!(e.getView().getTopInventory().getHolder() instanceof Screen)) return;
		int size = e.getView().getTopInventory().getSize();
		for (int raw : e.getRawSlots()) {
			if (raw < size) {
				e.setCancelled(true);
				return;
			}
		}
	}

	@EventHandler
	public void onClose(InventoryCloseEvent e) {
		if (!(e.getInventory().getHolder() instanceof Screen sc) || !(e.getPlayer() instanceof Player p)) return;
		Session ss = sessions.get(p.getUniqueId());
		if (sc.mode.equals("s") && ss != null && sc.key.equals(ss.key)) {
			Stack s = pl.stacks.get(sc.key);
			if (s != null) {
				int start = (sc.page - 1) * 45;
				for (int i = 0; i < 45; i++) {
					int pos = start + i;
					if (pos >= ss.keys.size() || ss.keys.get(pos) == null) continue;
					String key = ss.keys.get(pos);
					SpawnerType.Loot l = s.type.loot(key);
					int was = ss.amts.get(pos);
					ItemStack it = sc.inv.getItem(i);
					int is = it != null && l != null && it.getType() == l.item() ? it.getAmount() : 0;
					if (is < was) {
						s.set(key, Math.max(s.get(key) - (was - is), 0));
						ss.amts.set(pos, is);
						if (is == 0) ss.keys.set(pos, null);
					}
				}
			}
		}
		if (ss != null && ss.switching) return;
		end(p);
	}
}

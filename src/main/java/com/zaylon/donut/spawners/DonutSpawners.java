package com.zaylon.donut.spawners;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.SpawnerSpawnEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import com.destroystokyo.paper.profile.PlayerProfile;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

public final class DonutSpawners extends JavaPlugin implements Listener {
	private static DonutSpawners instance;

	public static DonutSpawners get() {
		return instance;
	}

	final Map<String, Stack> stacks = new LinkedHashMap<>();
	long wipeStamp;
	final Map<UUID, Long> wiped = new HashMap<>();
	private File dataFile;
	private NamespacedKey typeKey;
	private final Map<SpawnerType, PlayerProfile> heads = new EnumMap<>(SpawnerType.class);
	StorageGui storage;
	AdminGui admin;
	Bank bank;

	private void hookEconomy() {
		String mode = getConfig().getString("economy", "auto").toLowerCase(java.util.Locale.ROOT);
		var pm = getServer().getPluginManager();
		if ((mode.equals("auto") || mode.equals("donut")) && pm.isPluginEnabled("DonutEconomy")) bank = new DonutBank(this);
		else if ((mode.equals("auto") || mode.equals("vault")) && pm.isPluginEnabled("Vault")) bank = VaultBank.find(this);
		if (bank != null) getLogger().info("Selling through " + bank.name() + ".");
		else getLogger().warning("No economy found (economy: " + mode + "). Sell All is turned off.");
	}

	double configPrice(SpawnerType.Loot l) {
		return getConfig().getDouble("sell-prices." + l.key(), l.value());
	}

	private static String lootPath(SpawnerType t, SpawnerType.Loot l) {
		return "loot-per-spawner." + t.id.replace(' ', '_') + "." + l.key();
	}

	long rollLoot(SpawnerType t, SpawnerType.Loot l, long spawners) {
		int min = l.min(), max = l.max();
		String raw = getConfig().getString(lootPath(t, l), "").trim();
		try {
			int dash = raw.indexOf('-', 1);
			if (dash > 0) {
				min = Integer.parseInt(raw.substring(0, dash).trim());
				max = Integer.parseInt(raw.substring(dash + 1).trim());
			} else if (!raw.isEmpty()) {
				min = max = Integer.parseInt(raw);
			}
		} catch (NumberFormatException e) {
			min = l.min();
			max = l.max();
		}
		if (max < min) {
			int swap = min;
			min = max;
			max = swap;
		}
		min = Math.max(0, min);
		max = Math.max(0, max);
		if (min == max) return (long) min * spawners;
		var rnd = java.util.concurrent.ThreadLocalRandom.current();
		long sum = 0;
		for (long i = 0; i < spawners; i++) sum += rnd.nextInt(min, max + 1);
		return sum;
	}

	@Override
	public void onEnable() {
		instance = this;
		typeKey = new NamespacedKey(this, "spawner_type");
		getDataFolder().mkdirs();
		dataFile = new File(getDataFolder(), "spawners.yml");
		if (dataFile.exists()) load();
		else importSkript();
		storage = new StorageGui(this);
		admin = new AdminGui(this);
		getServer().getPluginManager().registerEvents(this, this);
		getServer().getPluginManager().registerEvents(storage, this);
		getServer().getPluginManager().registerEvents(admin, this);

		getConfig().addDefault("economy", "auto");
		for (SpawnerType t : SpawnerType.values()) {
			for (SpawnerType.Loot l : t.loot) {
				getConfig().addDefault("sell-prices." + l.key(), l.value());
				getConfig().addDefault(lootPath(t, l), l.min() == l.max() ? String.valueOf(l.min()) : l.min() + "-" + l.max());
			}
		}
		getConfig().options().copyDefaults(true);
		saveConfig();
		Bukkit.getScheduler().runTask(this, this::hookEconomy);
		for (SpawnerType t : SpawnerType.values()) {
			if (t.headOwner == null) continue;
			Bukkit.createProfile(t.headOwner).update().thenAccept(p -> heads.put(t, p));
		}
		Bukkit.getScheduler().runTaskTimer(this, () -> {
			for (Stack s : stacks.values()) if (s.loaded()) s.tick();
		}, 600, 600);
		Bukkit.getScheduler().runTaskTimer(this, this::save, 1200, 1200);
	}

	@Override
	public void onDisable() {
		for (Player p : Bukkit.getOnlinePlayers()) {
			if (p.getOpenInventory().getTopInventory().getHolder() instanceof StorageGui.Screen) {
				storage.sync(p);
				p.closeInventory();
			}
		}
		save();
	}

	private void load() {
		YamlConfiguration y = YamlConfiguration.loadConfiguration(dataFile);
		ConfigurationSection sec = y.getConfigurationSection("stacks");
		if (sec != null) {
			for (String k : sec.getKeys(false)) {
				ConfigurationSection c = sec.getConfigurationSection(k);
				SpawnerType t = SpawnerType.byId(c.getString("type"));
				if (t == null) continue;
				Stack s = new Stack(c.getString("world"), c.getInt("x"), c.getInt("y"), c.getInt("z"), t, c.getLong("stack", 1));
				ConfigurationSection l = c.getConfigurationSection("loot");
				if (l != null) for (String lk : l.getKeys(false)) s.set(lk, l.getLong(lk));
				stacks.put(s.key, s);
			}
		}
		wipeStamp = y.getLong("wipestamp");
		ConfigurationSection w = y.getConfigurationSection("wiped");
		if (w != null) for (String u : w.getKeys(false)) wiped.put(UUID.fromString(u), w.getLong(u));
	}

	void save() {
		YamlConfiguration y = new YamlConfiguration();
		for (Stack s : stacks.values()) {
			String p = "stacks." + s.key.replace('.', '_') + ".";
			y.set(p + "world", s.world);
			y.set(p + "x", s.x);
			y.set(p + "y", s.y);
			y.set(p + "z", s.z);
			y.set(p + "type", s.type.id);
			y.set(p + "stack", s.stack);
			s.loot.forEach((k, v) -> y.set(p + "loot." + k, v));
		}
		y.set("wipestamp", wipeStamp);
		wiped.forEach((u, v) -> y.set("wiped." + u, v));
		try {
			y.save(dataFile);
		} catch (IOException e) {
			getLogger().warning("Could not save spawners: " + e.getMessage());
		}
	}

	private void importSkript() {
		var vars = SkriptVars.read(new File(getDataFolder().getParentFile(), "Skript/variables.csv"));
		int n = 0;
		for (String name : vars.keySet()) {
			if (!name.startsWith("spawnerlist::")) continue;
			String k = name.substring("spawnerlist::".length());
			String[] parts = k.split("_");
			if (parts.length < 4) continue;
			try {
				int x = Integer.parseInt(parts[parts.length - 3]);
				int y = Integer.parseInt(parts[parts.length - 2]);
				int z = Integer.parseInt(parts[parts.length - 1]);
				String world = k.substring(0, k.length() - (parts[parts.length - 3] + parts[parts.length - 2] + parts[parts.length - 1]).length() - 3);
				SpawnerType t = SpawnerType.byId(SkriptVars.string(vars.get("spawners::" + k + "::type")));
				if (t == null) continue;
				double st = SkriptVars.number(vars.get("spawners::" + k + "::stack"));
				Stack s = new Stack(world, x, y, z, t, Double.isNaN(st) ? 1 : (long) st);
				for (SpawnerType.Loot l : t.loot) {
					double v = SkriptVars.number(vars.get("spawners::" + k + "::loot::" + l.key()));
					if (!Double.isNaN(v)) s.set(l.key(), (long) v);
				}
				stacks.put(s.key, s);
				n++;
			} catch (NumberFormatException ignored) {
			}
		}
		double ws = SkriptVars.number(vars.get("spadmin::wipestamp"));
		if (!Double.isNaN(ws)) wipeStamp = (long) ws;
		for (var e : vars.entrySet()) {
			if (!e.getKey().startsWith("spadmin::wiped::")) continue;
			try {
				wiped.put(UUID.fromString(e.getKey().substring("spadmin::wiped::".length())), (long) SkriptVars.number(e.getValue()));
			} catch (IllegalArgumentException ignored) {
			}
		}
		getLogger().info("Imported " + n + " spawner stacks from Skript.");
		save();
	}

	public ItemStack spawnerItem(SpawnerType t) {
		ItemStack it = new ItemStack(Material.SPAWNER);
		ItemMeta m = it.getItemMeta();
		m.displayName(Txt.c("&dSpawner"));
		m.lore(Txt.lore("", "&7Interact with Spawn Egg:", "&9 Sets Mob Type", "&e" + t.display));
		m.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
		m.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, t.id);
		it.setItemMeta(m);
		return it;
	}

	public SpawnerType typeOf(ItemStack it) {
		if (it == null || it.getType() != Material.SPAWNER || !it.hasItemMeta()) return null;
		ItemMeta m = it.getItemMeta();
		String id = m.getPersistentDataContainer().get(typeKey, PersistentDataType.STRING);
		if (id != null) return SpawnerType.byId(id);
		List<String> lines = new ArrayList<>();
		if (m.lore() != null) for (Component c : m.lore()) lines.add(PlainTextComponentSerializer.plainText().serialize(c));
		String name = m.displayName() == null ? "" : PlainTextComponentSerializer.plainText().serialize(m.displayName());
		for (SpawnerType t : SpawnerType.values()) {
			if (lines.contains(t.display)) return t;
			if (name.equals(Txt.sc(t.id + " spawner"))) return t;
		}
		return null;
	}

	public ItemStack head(SpawnerType t) {
		ItemStack it = new ItemStack(t.head);
		PlayerProfile p = heads.get(t);
		if (p != null && it.getItemMeta() instanceof SkullMeta sm) {
			sm.setPlayerProfile(p);
			it.setItemMeta(sm);
		}
		return it;
	}

	public double lootValue(Stack s) {
		double v = 0;
		for (SpawnerType.Loot l : s.type.loot) v += s.get(l.key()) * (bank != null ? bank.price(l) : configPrice(l));
		return v;
	}

	final Map<String, UUID> users = new HashMap<>();

	boolean inUse(String key, Player p) {
		UUID u = users.get(key);
		if (u == null || u.equals(p.getUniqueId())) return false;
		Player o = Bukkit.getPlayer(u);
		if (o != null && o.getOpenInventory().getTopInventory().getHolder() instanceof StorageGui.Screen sc && sc.key.equals(key)) return true;
		users.remove(key);
		return false;
	}

	Stack register(Block b, SpawnerType t) {
		Stack s = new Stack(b.getWorld().getName(), b.getX(), b.getY(), b.getZ(), t, 1);
		stacks.put(s.key, s);
		return s;
	}

	void delete(Stack s) {
		UUID u = users.remove(s.key);
		if (u != null) {
			Player o = Bukkit.getPlayer(u);
			if (o != null && o.getOpenInventory().getTopInventory().getHolder() instanceof StorageGui.Screen sc && sc.key.equals(s.key)) o.closeInventory();
		}
		Location l = s.location();
		if (l != null && l.getBlock().getType() == Material.SPAWNER) l.getBlock().setType(Material.AIR);
		stacks.remove(s.key);
	}

	@EventHandler(ignoreCancelled = true)
	public void onPlace(BlockPlaceEvent e) {
		SpawnerType t = typeOf(e.getItemInHand());
		if (t == null) return;
		Block b = e.getBlockPlaced();
		register(b, t);
		Bukkit.getScheduler().runTask(this, () -> {
			if (b.getState() instanceof CreatureSpawner cs) {
				cs.setSpawnedType(t.entity);
				cs.update();
			}
		});
	}

	@EventHandler(priority = EventPriority.HIGH)
	public void onInteract(PlayerInteractEvent e) {
		if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND) return;
		Block b = e.getClickedBlock();
		if (b == null || b.getType() != Material.SPAWNER) return;
		Player p = e.getPlayer();
		Stack s = stacks.get(Stack.key(b));
		if (s == null) {
			if (!(b.getState() instanceof CreatureSpawner cs)) return;
			SpawnerType t = SpawnerType.byEntity(cs.getSpawnedType());
			if (t == null) return;
			s = register(b, t);
		}
		e.setCancelled(true);
		ItemStack hand = p.getInventory().getItemInMainHand();
		SpawnerType held = typeOf(hand);
		if (held != null) {
			if (held != s.type) {
				p.sendMessage(Txt.c("&cYou can only stack the same spawner type."));
				return;
			}
			int have = hand.getAmount();
			int n = p.isSneaking() ? have : 1;
			s.stack += n;
			if (n >= have) p.getInventory().setItemInMainHand(null);
			else hand.setAmount(have - n);
			p.sendMessage(Txt.c("&#D40D0DYou just added another spawner! There are now " + s.stack + " spawners in the stack."));
			p.playSound(p.getLocation(), "block.stone.place", 1, 1);
			return;
		}
		if (inUse(s.key, p)) {
			p.sendMessage(Txt.c("&cSomeone else is using this spawner."));
			p.playSound(p.getLocation(), "block.note_block.bass", 1, 0.8f);
			return;
		}
		storage.open(p, s, 1, true);
	}

	@EventHandler(ignoreCancelled = true)
	public void onBreak(BlockBreakEvent e) {
		Stack s = stacks.get(Stack.key(e.getBlock()));
		if (s == null) return;
		Player p = e.getPlayer();
		if (inUse(s.key, p)) {
			e.setCancelled(true);
			p.sendMessage(Txt.c("&cSomeone else is using this spawner."));
			return;
		}
		if (!p.getInventory().getItemInMainHand().containsEnchantment(Enchantment.SILK_TOUCH)) {
			e.setCancelled(true);
			p.sendMessage(Txt.c("&cYou need a silk touch pickaxe to mine spawners."));
			return;
		}
		int take = p.isSneaking() ? (int) Math.min(s.stack, 64) : 1;
		ItemStack item = spawnerItem(s.type);
		if (Inv.hasSpace(p, item, take)) Inv.give(p, item, take);
		else {
			item.setAmount(take);
			Inv.dropAtFeet(p, item);
		}
		s.stack -= take;
		if (s.stack > 0) {
			e.setCancelled(true);
			return;
		}
		e.setDropItems(false);
		e.setExpToDrop(0);
		stacks.remove(s.key);
		users.remove(s.key);
	}

	@EventHandler(ignoreCancelled = true)
	public void onExplode(EntityExplodeEvent e) {
		e.blockList().removeIf(b -> stacks.containsKey(Stack.key(b)));
	}

	@EventHandler(ignoreCancelled = true)
	public void onBlockExplode(BlockExplodeEvent e) {
		e.blockList().removeIf(b -> stacks.containsKey(Stack.key(b)));
	}

	@EventHandler(ignoreCancelled = true)
	public void onSpawnerSpawn(SpawnerSpawnEvent e) {
		if (e.getSpawner() != null && stacks.containsKey(Stack.key(e.getSpawner().getBlock()))) e.setCancelled(true);
	}

	@EventHandler
	public void onJoin(PlayerJoinEvent e) {
		Player p = e.getPlayer();
		if (wipeStamp > 0 && wiped.getOrDefault(p.getUniqueId(), 0L) < wipeStamp) {
			Wipe.wipePlayer(p);
			wiped.put(p.getUniqueId(), wipeStamp);
		}
	}

	@EventHandler
	public void onQuit(PlayerQuitEvent e) {
		storage.end(e.getPlayer());
	}

	@Override
	public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
		switch (cmd.getName()) {
			case "givespawner" -> {
				if (args.length < 2) return false;
				Player t = Bukkit.getPlayerExact(args[0]);
				SpawnerType type = SpawnerType.byId(args[1]);
				if (t == null) {
					sender.sendMessage(Txt.c("&cPlayer not online."));
					return true;
				}
				if (type == null) {
					sender.sendMessage(Txt.c("&cUnknown spawner type."));
					return true;
				}
				int amt = 1;
				if (args.length > 2) {
					try {
						amt = Math.max(1, Integer.parseInt(args[2]));
					} catch (NumberFormatException e) {
						return false;
					}
				}
				Inv.give(t, spawnerItem(type), amt);
				sender.sendMessage(Txt.c("&fGave &7" + amt + " " + type.id + " &fspawners to &7" + t.getName() + "&f."));
			}
			case "spawneradmin" -> {
				if (!(sender instanceof Player p)) return true;
				int page = 1;
				if (args.length > 0) {
					try {
						page = Integer.parseInt(args[0]);
					} catch (NumberFormatException ignored) {
					}
				}
				admin.main(p, page);
			}
			case "spawnerwipe" -> {
				if (args.length == 0) return false;
				switch (args[0].toLowerCase()) {
					case "players" -> sender.sendMessage(Txt.c("&cRemoved &f" + admin.wipePlayers() + " &cspawner items from online players. Offline players get wiped when they join."));
					case "containers" -> {
						int[] r = Wipe.wipeLoaded();
						sender.sendMessage(Txt.c("&cRemoved &f" + r[0] + " &cspawner items from containers, minecarts, item frames and dropped items in &f" + r[1] + " &cloaded chunks."));
					}
					case "placed" -> sender.sendMessage(Txt.c("&cDeleted &f" + admin.deleteAll() + " &cplaced spawner stacks."));
					default -> {
						return false;
					}
				}
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	@Override
	public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
		if (cmd.getName().equals("givespawner") && args.length == 2) {
			List<String> out = new ArrayList<>();
			for (SpawnerType t : SpawnerType.values()) if (t.id.replace(' ', '_').startsWith(args[1].toLowerCase())) out.add(t.id.replace(' ', '_'));
			return out;
		}
		if (cmd.getName().equals("spawnerwipe") && args.length == 1) return List.of("players", "containers", "placed");
		return null;
	}
}

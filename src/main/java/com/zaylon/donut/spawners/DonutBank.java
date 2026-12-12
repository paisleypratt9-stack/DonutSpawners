package com.zaylon.donut.spawners;

import com.zaylon.donut.economy.DonutEconomy;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

final class DonutBank implements Bank {
	private final DonutEconomy eco = DonutEconomy.get();

	DonutBank(DonutSpawners pl) {
		for (SpawnerType t : SpawnerType.values()) {
			for (SpawnerType.Loot l : t.loot) eco.registerSellPrice(l.item(), pl.configPrice(l));
			eco.addShopItem("shard", new DonutEconomy.ShopItem(Material.SPAWNER, 1, 1500, t.id + " spawner", true, () -> pl.spawnerItem(t)));
		}
	}

	@Override
	public String name() {
		return "DonutEconomy";
	}

	@Override
	public double price(SpawnerType.Loot loot) {
		return eco.sellPrice(new ItemStack(loot.item()));
	}

	@Override
	public void deposit(Player p, double amount) {
		eco.addMoney(p.getUniqueId(), amount);
	}
}

package com.zaylon.donut.spawners;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

final class VaultBank implements Bank {
	private final DonutSpawners pl;
	private final Economy eco;

	private VaultBank(DonutSpawners pl, Economy eco) {
		this.pl = pl;
		this.eco = eco;
	}

	static VaultBank find(DonutSpawners pl) {
		RegisteredServiceProvider<Economy> rsp = Bukkit.getServicesManager().getRegistration(Economy.class);
		return rsp == null ? null : new VaultBank(pl, rsp.getProvider());
	}

	@Override
	public String name() {
		return eco.getName() + " (Vault)";
	}

	@Override
	public double price(SpawnerType.Loot loot) {
		return pl.configPrice(loot);
	}

	@Override
	public void deposit(Player p, double amount) {
		eco.depositPlayer(p, amount);
	}
}

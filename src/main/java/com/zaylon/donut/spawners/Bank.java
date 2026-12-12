package com.zaylon.donut.spawners;

import org.bukkit.entity.Player;

public interface Bank {
	String name();

	double price(SpawnerType.Loot loot);

	void deposit(Player p, double amount);
}

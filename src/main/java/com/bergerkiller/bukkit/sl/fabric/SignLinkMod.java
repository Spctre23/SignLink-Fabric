package com.bergerkiller.bukkit.sl.fabric;

import org.bukkit.plugin.java.JavaPlugin;

import com.bergerkiller.bukkit.sl.SignLink;
import com.bergerkiller.bukkit.tc.fabric.TrainCartsAddon;

/** Entrypoint of the mod. TrainCarts loads and enables the plugin when the server starts. */
public final class SignLinkMod implements TrainCartsAddon {
    @Override
    public JavaPlugin createPlugin() {
        return new SignLink();
    }
}

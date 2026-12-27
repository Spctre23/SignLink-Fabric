package com.bergerkiller.bukkit.sl.PAPI;

import java.util.HashSet;
import java.util.Set;
import java.util.logging.Level;

import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.util.CraftChatMessage;
import org.bukkit.entity.Player;

import com.bergerkiller.bukkit.common.ModuleLogger;
import com.bergerkiller.bukkit.sl.SignLink;
import com.bergerkiller.bukkit.sl.API.Variable;
import com.bergerkiller.bukkit.sl.API.Variables;

import eu.pb4.placeholders.api.PlaceholderResult;
import eu.pb4.placeholders.api.Placeholders;
import eu.pb4.placeholders.api.ServerPlaceholderContext;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * Uses the (Text) Placeholder API mod by Patbox. Placeholders are shown on signs using their id as the variable name,
 * for example %player:name%. An argument can be added after a slash, because signs can't have variables with spaces.
 * The names used by the PlaceholderAPI plugin, such as %player_name%, are supported if the mod has the same placeholder.<br>
 * <br>
 * Other mods can use the variables of SignLink with %signlink:var name% or %sl:var name%.
 */
public final class TextPlaceholderAPIHandler implements PlaceholderAPIHandler {
    private static boolean registered = false;
    private final ModuleLogger logger;
    private final Set<String> failed = new HashSet<>();
    private boolean showOnSigns;

    public TextPlaceholderAPIHandler(SignLink plugin) {
        this.logger = new ModuleLogger(plugin.getLogger(), "PlaceholderAPI");
    }

    @Override
    public void enable() {
        // These can't be unregistered
        if (!registered) {
            registered = true;
            Placeholders.registerServer(Identifier.fromNamespaceAndPath("signlink", "var"), TextPlaceholderAPIHandler::getVariable);
            Placeholders.registerServer(Identifier.fromNamespaceAndPath("sl", "var"), TextPlaceholderAPIHandler::getVariable);
        }
    }

    @Override
    public void disable() {
    }

    private static PlaceholderResult getVariable(ServerPlaceholderContext context, String name) {
        if (SignLink.plugin == null || !SignLink.plugin.isEnabled() || name == null) {
            return PlaceholderResult.invalid("No variable");
        }
        Variable variable = Variables.getIfExists(name);
        if (variable == null) {
            return PlaceholderResult.invalid("Unknown variable");
        }
        ServerPlayer player = context.hasServerPlayer() ? context.serverPlayer() : null;
        String value = player == null ? variable.getDefault() : variable.get(player.getGameProfile().name());
        return PlaceholderResult.value(CraftChatMessage.fromStringOrEmpty(value));
    }

    @Override
    public void setShowOnSigns(boolean showOnSigns) {
        this.showOnSigns = showOnSigns;
    }

    @Override
    public void refreshVariables(Player player) {
        if (this.showOnSigns) {
            for (Variable variable : Variables.getAll()) {
                refresh(player, variable);
            }
        }
    }

    @Override
    public void refreshVariableForAll(Variable variable) {
        if (this.showOnSigns && isHookedVariable(variable.getName())) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                refresh(player, variable);
            }
        }
    }

    private void refresh(Player player, Variable variable) {
        String value = getVariableValue(player, variable.getName());
        if (value != null) {
            variable.forPlayer(player).set(value);
        }
    }

    @Override
    public boolean isHookedVariable(String variableName) {
        return parse(variableName) != null;
    }

    @Override
    public String getVariableValue(Player player, String variableName) {
        Request request = parse(variableName);
        if (request == null || player == null) {
            return null;
        }
        try {
            ServerPlayer handle = ((CraftPlayer) player).getHandle();
            PlaceholderResult result = Placeholders.parseServerPlaceholder(request.id(), request.argument(), ServerPlaceholderContext.of(handle));
            return result.isValid() ? CraftChatMessage.fromComponent(result.component()) : null;
        } catch (Throwable t) {
            // Could be updated every tick
            if (this.failed.add(variableName)) {
                this.logger.log(Level.SEVERE, "Failed to get placeholder " + variableName + " for player " + player.getName(), t);
            }
            return "ERROR";
        }
    }

    private record Request(Identifier id, String argument) {
    }

    private static Request parse(String name) {
        int separator = name.indexOf(':');
        if (separator == -1) {
            separator = name.indexOf('_');
        }
        if (separator <= 0) {
            return null;
        }
        String namespace = name.substring(0, separator);
        String path = name.substring(separator + 1);

        // The path can have slashes in it as well
        Request request = find(namespace, path, null);
        int slash = path.indexOf('/');
        return request != null || slash == -1 ? request : find(namespace, path.substring(0, slash), path.substring(slash + 1));
    }

    private static Request find(String namespace, String path, String argument) {
        Identifier id = Identifier.tryBuild(namespace, path);
        return id != null && Placeholders.getServerPlaceholder(id) != null ? new Request(id, argument) : null;
    }
}

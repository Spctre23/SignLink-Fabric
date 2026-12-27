package com.bergerkiller.bukkit.sl.fabric;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import com.bergerkiller.bukkit.sl.SignLink;
import com.bergerkiller.bukkit.sl.API.Variable;
import com.bergerkiller.bukkit.sl.API.Variables;
import com.bergerkiller.bukkit.sl.API.events.SignVariablesDetectEvent;
import com.bergerkiller.bukkit.tc.ArrivalSigns;
import com.bergerkiller.bukkit.tc.SignActionHeader;
import com.bergerkiller.bukkit.tc.TrainCarts;

/**
 * Makes the arrival times, train names and destinations of TrainCarts available as variables, and
 * fills in variables in the messages that TrainCarts sends to players.
 */
public final class TrainCartsIntegration implements Listener {
    private TrainCartsIntegration() {
    }

    public static void enable(SignLink plugin) {
        if (TrainCarts.plugin == null || !TrainCarts.plugin.isEnabled()) {
            return;
        }
        plugin.register(new TrainCartsIntegration());
        ArrivalSigns.setVariableSetter((name, value) -> {
            // Is null if the name has unsupported characters
            Variable variable = Variables.get(name);
            if (variable != null) {
                variable.set(value);
            }
        });
        TrainCarts.plugin.setMessageFormatter(TrainCartsIntegration::fillVariables);
    }

    public static void disable() {
        if (TrainCarts.plugin != null && TrainCarts.plugin.isEnabled()) {
            ArrivalSigns.setVariableSetter(null);
            TrainCarts.plugin.setMessageFormatter(null);
        }
    }

    /** Signs of TrainCarts use the % character for other things, such as the chance of the spawn sign */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onSignVariablesDetected(SignVariablesDetectEvent event) {
        if (SignActionHeader.parse(event.getLine(0)).isValid()) {
            event.setCancelled(true);
        }
    }

    /** Replaces %name% with the value of the variable, and %% with a single % */
    static String fillVariables(Player player, String text) {
        StringBuilder result = new StringBuilder();
        int position = 0;
        int start, end;
        while ((start = text.indexOf('%', position)) != -1 && (end = text.indexOf('%', start + 1)) != -1) {
            String name = text.substring(start + 1, end);
            if (name.isEmpty()) {
                result.append(text, position, start).append('%');
            } else if (name.indexOf(' ') != -1) {
                // Not a variable, such as in "50% or 60%". The second % can still be the start of one.
                result.append(text, position, end);
                position = end;
                continue;
            } else {
                result.append(text, position, start).append(Variables.get(name).get(player.getName()));
            }
            position = end + 1;
        }
        return result.append(text, position, text.length()).toString();
    }
}

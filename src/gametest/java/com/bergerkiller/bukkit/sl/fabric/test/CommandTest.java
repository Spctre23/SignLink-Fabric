package com.bergerkiller.bukkit.sl.fabric.test;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.List;

import com.bergerkiller.bukkit.sl.SignLink;
import com.bergerkiller.bukkit.sl.API.TickMode;
import com.bergerkiller.bukkit.sl.API.Variable;
import com.bergerkiller.bukkit.sl.API.Variables;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;

public class CommandTest {

    /** Runs a command and returns the reply */
    private static String run(TestPlayer player, String command) {
        player.packets().clear();
        player.handle.level().getServer().getCommands().performPrefixedCommand(player.handle.createCommandSourceStack(), command);
        return String.join("\n", player.packets(ClientboundSystemChatPacket.class).stream().map(p -> p.content().getString()).toList());
    }

    private static void check(GameTestHelper helper, TestPlayer player, String command, String expected) {
        String reply = run(player, command);
        helper.assertTrue(reply.contains(expected), "Reply of /" + command + " must have '" + expected + "': " + reply);
    }

    private static String readValues() {
        try {
            return Files.readString(new File(SignLink.plugin.getDataFolder(), "values.yml").toPath());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // Reloads and deletes variables, so is not run together with other tests
    @GameTest(maxTicks = 60, environment = "signlink-gametest:commands")
    public void commands(GameTestHelper helper) {
        Errors.track();
        TestPlayer guest = new TestPlayer(helper, "nobody", 4.5, 2, 3.5);
        for (String command : List.of("variable edit cmd set no", "togglesignupdate", "reloadsignlink", "variable deleteall", "variable saveall")) {
            run(guest, command);
        }
        helper.assertTrue(SignLink.updateSigns && Variables.getIfExists("cmd") == null && Variables.getIfExists("time") != null,
                "Commands must require permission");

        TestPlayer player = SignTest.operator(helper, "commander");
        check(helper, player, "variable", "specify a sub-command");
        check(helper, player, "variable help", "/variable setticker");
        check(helper, player, "variable get", "edit a variable first");
        check(helper, player, "var edit cmd", "now editing variable 'cmd'");
        check(helper, player, "variable set &cHello  %sender%", "Variable value set to 'Hello  commander'");
        Variable variable = Variables.get("cmd");
        helper.assertTrue(variable.getDefault().equals("\u00a7cHello  commander"), "The value must be set: " + variable.getDefault());
        check(helper, player, "variable get", "Current value is: Hello  commander");
        check(helper, player, "signlink:variable list", "cmd");
        check(helper, player, "variable setticker left 5", "'left' ticker ticking every 5 ticks");
        check(helper, player, "variable addpause 10 20", "pause added");
        check(helper, player, "variable clearpauses", "pauses cleared");
        check(helper, player, "variable forplayers someone", "for the selected players");
        check(helper, player, "variable set private", "Variable value set");
        helper.assertTrue(variable.get("someone").equals("private") && !variable.get("other").equals("private"), "Must be set for one player");
        check(helper, player, "variable forplayers", "for all players");
        check(helper, player, "variable papiautoupdate true", "now automatically updated");
        check(helper, player, "variable papiautoupdate false", "no longer automatically updated");
        check(helper, player, "variable refreshpapi", "have been updated");
        check(helper, player, "variable nonsense", "Unknown sub-command");
        check(helper, player, "togglesignupdate", "no longer being updated");
        check(helper, player, "togglesignupdate", "now being updated");

        check(helper, player, "variable saveall", "saved all");
        variable.set("not saved");
        check(helper, player, "reloadsignlink", "reloaded");
        variable = Variables.getIfExists("cmd");
        helper.assertTrue(variable != null && variable.getDefault().equals("\u00a7cHello  commander") && variable.get("someone").equals("private")
                && variable.getDefaultTicker().getMode() == TickMode.LEFT && variable.getDefaultTicker().getInterval() == 5, "The saved values must be loaded");

        check(helper, player, "variable edit cmd delete", "Deleted variable");
        helper.assertTrue(Variables.getIfExists("cmd") == null, "The variable must be deleted");
        Variables.get("cmd_unused");
        check(helper, player, "variable deleteunused", "deleted");
        helper.assertTrue(Variables.getIfExists("cmd_unused") == null, "Unused variables must be deleted");

        // Is written in the background
        Variables.get("cmd_saved").set("on disk");
        check(helper, player, "variable saveall", "saved all");
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(readValues().contains("cmd_saved:") && readValues().contains("on disk"), "The variable must be saved: " + readValues());
            Variables.remove("cmd_saved");
            SignTest.finish(helper, player, guest);
        });
    }
}

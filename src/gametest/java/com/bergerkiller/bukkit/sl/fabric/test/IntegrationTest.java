package com.bergerkiller.bukkit.sl.fabric.test;

import com.bergerkiller.bukkit.sl.API.Variables;
import com.bergerkiller.bukkit.tc.TrainCarts;
import com.bergerkiller.bukkit.tc.controller.MinecartGroup;
import com.bergerkiller.bukkit.tc.controller.MinecartGroupStore;
import com.bergerkiller.bukkit.tc.controller.spawnable.SpawnableGroup;
import eu.pb4.placeholders.api.Placeholders;
import eu.pb4.placeholders.api.ServerPlaceholderContext;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.RailShape;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.util.Vector;

/** Tests what is shared with TrainCarts and the Placeholder API */
public class IntegrationTest {
    private static final SignTextSlot FRONT = SignTextSlot.FRONT;

    @GameTest(maxTicks = 120)
    public void trainIsAnnouncedOnSign(GameTestHelper helper) {
        Errors.track();
        for (int x = 0; x < 8; x++) {
            helper.setBlock(new BlockPos(x, 2, 2), Blocks.STONE);
            helper.setBlock(new BlockPos(x, 3, 2), Blocks.RAIL.defaultBlockState().setValue(BlockStateProperties.RAIL_SHAPE, RailShape.EAST_WEST));
        }
        SignBlockEntity trigger = Signs.placeWall(helper, new BlockPos(4, 2, 3), Direction.SOUTH);
        TestPlayer player = SignTest.operator(helper, "passenger");
        SignBlockEntity display = Signs.place(helper, new BlockPos(6, 2, 5));
        helper.runAfterDelay(5, () -> {
            Signs.edit(player, trigger, FRONT, "[+train]", "trigger", "sltest", "5:00");
            Signs.edit(player, display, FRONT, "%sltestN%", "%sltestD%", "%sltest%");
        });
        MinecartGroup[] group = {null};
        helper.runAfterDelay(15, () -> {
            BlockPos start = helper.absolutePos(new BlockPos(1, 3, 2));
            SpawnableGroup spawnable = SpawnableGroup.parse(TrainCarts.plugin, "m");
            var locations = spawnable.findSpawnLocations(new Location(CraftWorld.of(helper.getLevel()), start.getX() + 0.5, start.getY(), start.getZ() + 0.5),
                    new Vector(1, 0, 0), SpawnableGroup.SpawnMode.DEFAULT);
            group[0] = MinecartGroupStore.spawn(spawnable, locations, 0.2);
            group[0].getProperties().setDisplayName("Express");
            group[0].getProperties().setDestination("harbor");
        });
        helper.runAfterDelay(70, () -> {
            Signs.assertShown(helper, player, display, FRONT, 0, "Express");
            Signs.assertShown(helper, player, display, FRONT, 1, "harbor");
            String time = Signs.lastShown(player, display, FRONT, 2);
            helper.assertTrue(time != null && time.startsWith("00:04:5"), "The arrival time must count down: " + time);
            group[0].destroy();
            SignTest.finish(helper, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void trainSignsHaveNoVariables(GameTestHelper helper) {
        Errors.track();
        TestPlayer player = SignTest.operator(helper, "builder");
        SignBlockEntity sign = Signs.place(helper, new BlockPos(3, 2, 3));
        helper.runAfterDelay(5, () -> Signs.edit(player, sign, FRONT, "[train]", "spawn", "%sl_train%"));
        helper.runAfterDelay(15, () -> {
            helper.assertTrue(Signs.actual(sign, FRONT, 2).equals("%sl_train%"), "The sign must not change");
            helper.assertTrue(Variables.getIfExists("sl_train") == null, "Signs of TrainCarts must not have variables");
            SignTest.finish(helper, player);
        });
    }

    @GameTest(maxTicks = 40)
    public void messagesHaveVariables(GameTestHelper helper) {
        Errors.track();
        TestPlayer player = new TestPlayer(helper, "listener", 3.5, 2, 3.5);
        Variables.get("sl_message").forPlayer(player.bukkit()).set("you");
        player.packets().clear();
        TrainCarts.sendMessage(player.bukkit(), "Hi %sl_message%, 50% or 60% is less than 100%%");
        String message = player.packets(ClientboundSystemChatPacket.class).getLast().content().getString();
        helper.assertTrue(message.equals("Hi you, 50% or 60% is less than 100%"), "The message must have the variable filled in: " + message);
        SignTest.finish(helper, player);
    }

    @GameTest(maxTicks = 60)
    public void placeholdersAreShown(GameTestHelper helper) {
        Errors.track();
        TestPlayer first = SignTest.operator(helper, "holder1");
        TestPlayer second = new TestPlayer(helper, "holder2", 4.5, 2, 5.5);
        SignBlockEntity sign = Signs.place(helper, new BlockPos(3, 2, 3));
        Variables.get("sl_papi").set("shared");
        Variables.get("sl_papi").forPlayer(second.bukkit()).set("personal");
        helper.runAfterDelay(5, () -> Signs.edit(first, sign, FRONT, "%player:name%", "%player_name%", "%sl:var/sl_papi%"));
        helper.runAfterDelay(20, () -> {
            for (int line = 0; line < 2; line++) {
                Signs.assertShown(helper, first, sign, FRONT, line, "holder1");
                Signs.assertShown(helper, second, sign, FRONT, line, "holder2");
            }
            Signs.assertShown(helper, first, sign, FRONT, 2, "shared");
            Signs.assertShown(helper, second, sign, FRONT, 2, "personal");
            Identifier id = Identifier.fromNamespaceAndPath("signlink", "var");
            helper.assertTrue(Placeholders.parseServerPlaceholder(id, "sl_papi", ServerPlaceholderContext.of(second.handle)).component().getString().equals("personal"),
                    "Other mods must get the value of the player");
            helper.assertTrue(!Placeholders.parseServerPlaceholder(id, "sl_missing", ServerPlaceholderContext.of(second.handle)).isValid(),
                    "Variables that don't exist must be invalid");
            SignTest.finish(helper, first, second);
        });
    }
}

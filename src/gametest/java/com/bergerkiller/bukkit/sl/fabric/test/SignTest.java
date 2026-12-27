package com.bergerkiller.bukkit.sl.fabric.test;

import java.util.List;

import com.bergerkiller.bukkit.sl.API.TickMode;
import com.bergerkiller.bukkit.sl.API.Variable;
import com.bergerkiller.bukkit.sl.API.Variables;
import com.bergerkiller.bukkit.sl.VirtualSign;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.bukkit.craftbukkit.block.CraftBlock;

public class SignTest {
    private static final BlockPos SIGN = new BlockPos(3, 2, 3);
    private static final SignTextSlot FRONT = SignTextSlot.FRONT;
    private static final SignTextSlot BACK = SignTextSlot.BACK;

    static TestPlayer operator(GameTestHelper helper, String name) {
        TestPlayer player = new TestPlayer(helper, name, 3.5, 2, 5.5);
        helper.getLevel().getServer().getPlayerList().op(player.handle.nameAndId());
        return player;
    }

    static void finish(GameTestHelper helper, TestPlayer... players) {
        for (TestPlayer player : players) {
            helper.getLevel().getServer().getPlayerList().deop(player.handle.nameAndId());
            player.close();
        }
        Errors.assertNone(helper);
        helper.succeed();
    }

    @GameTest(maxTicks = 100)
    public void variableIsShownPerPlayer(GameTestHelper helper) {
        Errors.track();
        TestPlayer first = operator(helper, "first");
        TestPlayer second = new TestPlayer(helper, "second", 4.5, 2, 5.5);
        SignBlockEntity sign = Signs.place(helper, SIGN);
        Variable variable = Variables.get("sl_shown");
        variable.set("everyone");
        helper.runAfterDelay(5, () -> {
            Signs.edit(first, sign, FRONT, "Hello", "%sl_shown%");
            Signs.edit(first, sign, BACK, "", "", "%sl_back%");
        });
        helper.runAfterDelay(15, () -> {
            Signs.edit(first, sign, BACK, "", "", "%sl_back%");
        });
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(variable.getSigns().length == 1, "The variable must have a sign");
            Signs.assertShown(helper, first, sign, FRONT, 0, "Hello");
            Signs.assertShown(helper, first, sign, FRONT, 1, "everyone");
            Signs.assertShown(helper, second, sign, FRONT, 1, "everyone");
            variable.forPlayer(second.bukkit()).set("\u00a7csecond only");
            Variables.get("sl_back").set("behind");
        });
        helper.runAfterDelay(35, () -> {
            Signs.assertShown(helper, first, sign, FRONT, 1, "everyone");
            Signs.assertShown(helper, second, sign, FRONT, 1, "second only");
            Signs.assertShown(helper, first, sign, BACK, 2, "behind");
            helper.assertTrue(Signs.actual(sign, FRONT, 1).equals("%sl_shown%"), "The sign itself must not change");
        });
        // The text is also in the chunk that is sent to players that join
        TestPlayer[] third = {null};
        helper.runAfterDelay(40, () -> third[0] = new TestPlayer(helper, "third", 3.5, 2, 4.5));
        helper.runAfterDelay(60, () -> {
            List<String> shown = Signs.shown(third[0], sign, FRONT, 1);
            helper.assertTrue(!shown.isEmpty() && shown.stream().allMatch("everyone"::equals), "Must only see the value when joining: " + shown);
            finish(helper, first, second, third[0]);
        });
    }

    @GameTest(maxTicks = 60)
    public void longTextContinuesOnNextSign(GameTestHelper helper) {
        Errors.track();
        TestPlayer player = operator(helper, "reader");
        SignBlockEntity left = Signs.placeWall(helper, new BlockPos(2, 2, 3), Direction.SOUTH);
        SignBlockEntity right = Signs.placeWall(helper, new BlockPos(3, 2, 3), Direction.SOUTH);
        Variables.get("sl_long").set("ABCDEFGHIJKLMNOPQRSTUVWXYZ");
        helper.runAfterDelay(5, () -> {
            // The % at the end of the name or start of the other sign is left out, so that the text continues
            Signs.edit(player, left, FRONT, "%sl_long");
            Signs.edit(player, right, FRONT, "%");
        });
        helper.runAfterDelay(20, () -> {
            String text = Signs.lastShown(player, left, FRONT, 0) + "|" + Signs.lastShown(player, right, FRONT, 0);
            helper.assertTrue(text.replace("|", "").trim().equals("ABCDEFGHIJKLMNOPQRSTUVWXYZ") && !text.startsWith("|") && !text.endsWith("|"),
                    "The text must be divided over the signs: " + text);
            finish(helper, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void longTextContinuesAroundCorner(GameTestHelper helper) {
        Errors.track();
        TestPlayer player = operator(helper, "walker");
        // Both are attached to the block at 3, 2, 2. Not made of oak, because the plugin only looked for the material of one type.
        helper.setBlock(new BlockPos(3, 2, 2), Blocks.STONE);
        for (Direction facing : new Direction[] { Direction.SOUTH, Direction.EAST }) {
            helper.setBlock(new BlockPos(3, 2, 2).relative(facing), Signs.block("birch_wall_sign").defaultBlockState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, facing));
        }
        SignBlockEntity left = Signs.get(helper, new BlockPos(3, 2, 3));
        SignBlockEntity right = Signs.get(helper, new BlockPos(4, 2, 2));
        Variables.get("sl_corner").set("ABCDEFGHIJKLMNOPQRSTUVWXYZ");
        helper.runAfterDelay(5, () -> {
            Signs.edit(player, left, FRONT, "%sl_corner");
            Signs.edit(player, right, FRONT, "%");
        });
        helper.runAfterDelay(20, () -> {
            String text = Signs.lastShown(player, left, FRONT, 0) + "|" + Signs.lastShown(player, right, FRONT, 0);
            helper.assertTrue(text.replace("|", "").trim().equals("ABCDEFGHIJKLMNOPQRSTUVWXYZ") && !text.startsWith("|") && !text.endsWith("|"),
                    "The text must be divided over the signs: " + text);
            finish(helper, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void tickerMovesText(GameTestHelper helper) {
        Errors.track();
        TestPlayer player = operator(helper, "watcher");
        SignBlockEntity sign = Signs.place(helper, SIGN);
        Variable variable = Variables.get("sl_ticker");
        variable.set("Some moving text that does not fit ");
        variable.getTicker().setMode(TickMode.LEFT);
        variable.getTicker().setInterval(2);
        helper.runAfterDelay(5, () -> Signs.edit(player, sign, FRONT, "%sl_ticker%"));
        helper.runAfterDelay(35, () -> {
            long different = Signs.shown(player, sign, FRONT, 0).stream().distinct().count();
            helper.assertTrue(different >= 8, "The text must move every 2 ticks, there were " + different + " different texts");
            finish(helper, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void permissionIsRequired(GameTestHelper helper) {
        Errors.track();
        TestPlayer player = new TestPlayer(helper, "guest", 3.5, 2, 5.5);
        SignBlockEntity sign = Signs.place(helper, SIGN);
        helper.runAfterDelay(5, () -> Signs.edit(player, sign, FRONT, "%sl_denied%"));
        helper.runAfterDelay(15, () -> {
            helper.assertTrue(Signs.actual(sign, FRONT, 0).equals(" sl_denied "), "The variable must be removed: " + Signs.actual(sign, FRONT, 0));
            helper.assertTrue(Variables.getIfExists("sl_denied") == null, "The variable must not be created");
            finish(helper, player);
        });
    }

    @GameTest(maxTicks = 80)
    public void originalTextIsShownInEditor(GameTestHelper helper) {
        Errors.track();
        TestPlayer player = operator(helper, "editor");
        SignBlockEntity sign = Signs.place(helper, SIGN);
        Variables.get("sl_editor").set("value");
        helper.runAfterDelay(5, () -> Signs.edit(player, sign, FRONT, "%sl_editor%"));
        helper.runAfterDelay(20, () -> {
            Signs.assertShown(helper, player, sign, FRONT, 0, "value");
            player.packets().clear();
            player.handle.gameMode.useItemOn(player.handle, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(sign.getBlockPos()), Direction.SOUTH, sign.getBlockPos(), false));
        });
        helper.runAfterDelay(25, () -> {
            List<String> shown = Signs.shown(player, sign, FRONT, 0);
            helper.assertTrue(shown.size() >= 2 && shown.getFirst().equals("%sl_editor%") && shown.getLast().equals("value"),
                    "The variable must be shown to edit it, and then the value again: " + shown);
            finish(helper, player);
        });
    }

    @GameTest(maxTicks = 80)
    public void removedSignIsForgotten(GameTestHelper helper) {
        Errors.track();
        TestPlayer player = operator(helper, "remover");
        BlockPos other = SIGN.east(2);
        SignBlockEntity sign = Signs.place(helper, SIGN);
        SignBlockEntity otherSign = Signs.place(helper, other);
        Variable variable = Variables.get("sl_removed");
        helper.runAfterDelay(5, () -> {
            Signs.edit(player, sign, FRONT, "%sl_removed%");
            Signs.edit(player, otherSign, FRONT, "%sl_removed%");
        });
        helper.runAfterDelay(15, () -> {
            helper.assertTrue(variable.getSigns().length == 2, "Both signs must be found");
            player.handle.gameMode.destroyBlock(sign.getBlockPos());
            helper.assertTrue(variable.getSigns().length == 1, "The sign broken by the player must be removed");
            // Changed without a player, which is only noticed later
            Signs.setText(otherSign, "nothing");
        });
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(variable.getSigns().length == 0, "The sign without the variable must be removed");
            Signs.assertShown(helper, player, otherSign, FRONT, 0, "nothing");
            helper.setBlock(other, Blocks.AIR);
            finish(helper, player);
        });
    }

    @GameTest(maxTicks = 1200)
    public void signIsFoundWhenChunkLoads(GameTestHelper helper) {
        Errors.track();
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(BlockPos.ZERO).offset(1600, 20, 1600);
        int x = pos.getX() >> 4, z = pos.getZ() >> 4;
        level.setChunkForced(x, z, true);
        level.getChunk(x, z);
        level.setBlockAndUpdate(pos, Signs.block("oak_sign").defaultBlockState());
        Signs.setText((SignBlockEntity) level.getBlockEntity(pos), "%sl_chunk%");
        helper.assertTrue(Variables.getIfExists("sl_chunk") == null, "The sign must not be known yet");
        level.setChunkForced(x, z, false);
        int[] ticksLoaded = {-1};
        helper.onEachTick(() -> {
            if (ticksLoaded[0] >= 0) {
                if (++ticksLoaded[0] == 5) {
                    Variable variable = Variables.getIfExists("sl_chunk");
                    helper.assertTrue(variable != null && variable.getSigns().length == 1, "The sign must be found when the chunk loads");
                    level.setChunkForced(x, z, false);
                    finish(helper);
                }
            } else if (level.getChunkSource().getChunkNow(x, z) == null) {
                ticksLoaded[0] = 0;
                helper.assertTrue(!VirtualSign.exists(CraftBlock.at(level, pos)), "The sign must be unloaded");
                level.setChunkForced(x, z, true);
                level.getChunk(x, z);
            }
        });
    }
}

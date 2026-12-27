package com.bergerkiller.bukkit.sl.fabric.test;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ServerboundSignUpdatePacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Places signs, and checks what text of them is sent to players */
final class Signs {
    private Signs() {
    }

    static Block block(String name) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(name));
    }

    static SignBlockEntity place(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos.below(), Blocks.STONE);
        helper.setBlock(pos, block("oak_sign"));
        return get(helper, pos);
    }

    static SignBlockEntity placeWall(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos.relative(facing.getOpposite()), Blocks.STONE);
        helper.setBlock(pos, block("oak_wall_sign").defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
        return get(helper, pos);
    }

    static SignBlockEntity get(GameTestHelper helper, BlockPos pos) {
        return (SignBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
    }

    /** Changes the text without a player, like a structure or data command does */
    static void setText(SignBlockEntity sign, String... lines) {
        SignText.Mutable text = SignText.EMPTY.asMutable();
        for (int i = 0; i < lines.length; i++) {
            text.setLine(i, Component.literal(lines[i]));
        }
        sign.setText(text.asImmutable(), SignTextSlot.FRONT);
    }

    /** Sends the text entered by a player in the editor of the sign */
    static void edit(TestPlayer player, SignBlockEntity sign, SignTextSlot slot, String... lines) {
        List<String> all = new ArrayList<>(List.of(lines));
        while (all.size() < SignText.LINES) {
            all.add("");
        }
        sign.setAllowedPlayerEditor(player.handle.getUUID());
        player.send(new ServerboundSignUpdatePacket(sign.getBlockPos(), all, slot));
    }

    static String actual(SignBlockEntity sign, SignTextSlot slot, int line) {
        return sign.getText(slot).getMessages(false).get(line).getString();
    }

    /** All versions of a line that were shown to the player, in order. Parsed like the client does. */
    static List<String> shown(TestPlayer player, SignBlockEntity sign, SignTextSlot slot, int line) {
        List<String> result = new ArrayList<>();
        BlockPos pos = sign.getBlockPos();
        for (Packet<?> packet : player.packets()) {
            if (packet instanceof ClientboundBlockEntityDataPacket data && data.getPos().equals(pos)) {
                result.add(parse(sign, data.getTag(), slot, line));
            } else if (packet instanceof ClientboundLevelChunkWithLightPacket chunk && chunk.x() == pos.getX() >> 4 && chunk.z() == pos.getZ() >> 4) {
                chunk.chunkData().forEachBlockEntityTag(chunk.x(), chunk.z(), (tagPos, type, tag) -> {
                    if (tagPos.equals(pos) && tag != null) {
                        result.add(parse(sign, tag, slot, line));
                    }
                });
            }
        }
        return result;
    }

    static String lastShown(TestPlayer player, SignBlockEntity sign, SignTextSlot slot, int line) {
        List<String> shown = shown(player, sign, slot, line);
        return shown.isEmpty() ? null : shown.getLast();
    }

    private static String parse(SignBlockEntity sign, CompoundTag tag, SignTextSlot slot, int line) {
        var ops = sign.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        String key = slot == SignTextSlot.FRONT ? "front_text" : "back_text";
        return SignText.CODEC.parse(ops, tag.get(key)).getOrThrow().getMessages(false).get(line).getString();
    }

    static void assertShown(GameTestHelper helper, TestPlayer player, SignBlockEntity sign, SignTextSlot slot, int line, String expected) {
        String shown = lastShown(player, sign, slot, line);
        helper.assertTrue(expected.equals(shown), "Sign must show '" + expected + "' to " + player.handle.getPlainTextName() + ", but shows '" + shown + "'");
    }
}

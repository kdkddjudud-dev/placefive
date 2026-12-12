package com.cutz.bambooauto;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Client-only helper for singleplayer worlds.
 *
 * The player must have four additional bamboo items and four clear Mud
 * planting positions beside the center Mud block. Vanilla bamboo itself
 * has no horizontal facing property; this mod creates the left/right layout
 * relative to the direction the player is facing.
 */
public final class BambooAutoFormationClient implements ClientModInitializer {
    private static BlockPos pendingMud;
    private static InteractionHand pendingHand;
    private static int waitTicks = 0;
    private static boolean placingExtras = false;

    @Override
    public void onInitializeClient() {
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (placingExtras || !level.isClientSide()) {
                return InteractionResult.PASS;
            }

            if (!player.getItemInHand(hand).is(Items.BAMBOO)) {
                return InteractionResult.PASS;
            }

            BlockPos clicked = hit.getBlockPos();
            if (level.getBlockState(clicked).is(Blocks.MUD)
                    && hit.getDirection() == Direction.UP) {
                pendingMud = clicked.immutable();
                pendingHand = hand;
                waitTicks = 0;
            }

            return InteractionResult.PASS;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (pendingMud == null || client.player == null
                    || client.level == null || client.gameMode == null) {
                return;
            }

            BlockPos centerMud = pendingMud;
            InteractionHand hand = pendingHand;

            // Wait (up to 10 ticks) until the center bamboo has been placed.
            BlockPos centerPlant = centerMud.above();
            if (!isBamboo(client.level, centerPlant)) {
                if (++waitTicks > 10) {
                    pendingMud = null;
                    pendingHand = null;
                }
                return;
            }
            pendingMud = null;
            pendingHand = null;

            Direction forward = client.player.getDirection();
            Direction left = forward.getCounterClockWise();
            Direction right = forward.getClockWise();

            placingExtras = true;
            try {
                // Near-to-far placement on each side: 2 left + 2 right.
                placeOnMud(client, centerMud.relative(left), hand);
                placeOnMud(client, centerMud.relative(left, 2), hand);
                placeOnMud(client, centerMud.relative(right), hand);
                placeOnMud(client, centerMud.relative(right, 2), hand);
            } finally {
                placingExtras = false;
            }
        });
    }

    private static boolean isBamboo(Level level, BlockPos pos) {
        return level.getBlockState(pos).is(Blocks.BAMBOO)
                || level.getBlockState(pos).is(Blocks.BAMBOO_SAPLING);
    }

    private static void placeOnMud(Minecraft client, BlockPos mudPos, InteractionHand hand) {
        if (client.level == null || client.player == null || client.gameMode == null) {
            return;
        }

        if (!client.level.getBlockState(mudPos).is(Blocks.MUD)) {
            return;
        }

        if (!client.level.getBlockState(mudPos.above()).canBeReplaced()) {
            return;
        }

        if (!client.player.getItemInHand(hand).is(Items.BAMBOO)) {
            return;
        }

        Vec3 hitLocation = Vec3.atCenterOf(mudPos).add(0.0, 0.5, 0.0);
        BlockHitResult hit = new BlockHitResult(
                hitLocation, Direction.UP, mudPos, false
        );

        client.gameMode.useItemOn(client.player, hand, hit);
    }
}

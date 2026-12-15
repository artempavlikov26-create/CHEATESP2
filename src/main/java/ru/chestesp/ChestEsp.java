package ru.chestesp;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.DrawStyle;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.debug.gizmo.GizmoDrawing;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class ChestEsp implements ClientModInitializer {
    // Цвета в формате ARGB: контур и полупрозрачная заливка.
    private static final DrawStyle STYLE =
            DrawStyle.filledAndStroked(0xFFFF0000, 2.5f, 0x60FF0000);

    private final List<Box> chests = new ArrayList<>();
    private boolean enabled = true;
    private int timer = 0;

    @Override
    public void onInitializeClient() {
        KeyBinding toggle = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.chestesp.toggle", InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_J, KeyBinding.Category.MISC));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggle.wasPressed()) {
                enabled = !enabled;
                if (client.player != null) {
                    client.player.sendMessage(Text.literal(
                            enabled ? "§aПодсветка сундуков включена"
                                    : "§cПодсветка сундуков выключена"), true);
                }
            }

            if (client.world == null || client.player == null) {
                chests.clear();
                timer = 0;
                return;
            }
            if (!enabled) return;

            // Поиск раз в полсекунды, чтобы не нагружать игру.
            if (timer-- <= 0) {
                timer = 10;
                scan(client);
            }

            try (var scope = client.newGizmoScope()) {
                for (Box box : chests) {
                    GizmoDrawing.box(box, STYLE).ignoreOcclusion();
                }
            }
        });
    }

    private void scan(MinecraftClient client) {
        chests.clear();
        int centerX = client.player.getBlockPos().getX() >> 4;
        int centerZ = client.player.getBlockPos().getZ() >> 4;
        // Все чанки, которые сервер реально прислал (до 32 чанков = 512 блоков).
        int range = client.options.getClampedViewDistance() + 1;

        for (int cx = centerX - range; cx <= centerX + range; cx++) {
            for (int cz = centerZ - range; cz <= centerZ + range; cz++) {
                WorldChunk chunk = client.world.getChunkManager().getWorldChunk(cx, cz);
                if (chunk == null) continue;

                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof ChestBlockEntity) && !(be instanceof EnderChestBlockEntity)) {
                        continue;
                    }
                    BlockPos p = be.getPos();
                    chests.add(new Box(
                            p.getX() + 0.0625, p.getY(), p.getZ() + 0.0625,
                            p.getX() + 0.9375, p.getY() + 0.875, p.getZ() + 0.9375));
                }
            }
        }
    }
}

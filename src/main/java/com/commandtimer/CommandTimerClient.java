package com.commandtimer;

import com.mojang.brigadier.Command;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class CommandTimerClient implements ClientModInitializer {
    public static final List<TimerTask> TASKS = new ArrayList<>();

    public static class TimerTask {
        public final String text;
        public final int intervalTicks;
        public final boolean repeat;
        public int ticksLeft;

        public TimerTask(String text, int intervalTicks, boolean repeat) {
            this.text = text;
            this.intervalTicks = intervalTicks;
            this.repeat = repeat;
            this.ticksLeft = intervalTicks;
        }
    }

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(CommandTimerClient::tick);

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("ctimer").executes(ctx -> {
                    MinecraftClient mc = ctx.getSource().getClient();
                    mc.send(() -> mc.setScreen(new TimerScreen()));
                    return Command.SINGLE_SUCCESS;
                })));
    }

    private static void tick(MinecraftClient client) {
        ClientPlayNetworkHandler handler = client.getNetworkHandler();
        if (client.player == null || handler == null || TASKS.isEmpty()) {
            return;
        }
        Iterator<TimerTask> it = TASKS.iterator();
        while (it.hasNext()) {
            TimerTask t = it.next();
            t.ticksLeft--;
            if (t.ticksLeft > 0) {
                continue;
            }
            send(handler, t.text);
            if (t.repeat) {
                t.ticksLeft = t.intervalTicks;
            } else {
                it.remove();
            }
        }
    }

    private static void send(ClientPlayNetworkHandler handler, String text) {
        if (text.startsWith("/")) {
            handler.sendChatCommand(text.substring(1));
        } else {
            handler.sendChatMessage(text);
        }
    }
}

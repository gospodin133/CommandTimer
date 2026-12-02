package com.commandtimer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.mojang.brigadier.Command;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class CommandTimerClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("commandtimer");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static final List<TimerTask> TASKS = new ArrayList<>();

    public static class TimerTask {
        public String name;
        public String text;
        public int intervalTicks;
        public boolean repeat;
        public int ticksLeft;

        public TimerTask(String name, String text, int intervalTicks, boolean repeat) {
            this.name = name;
            this.text = text;
            this.intervalTicks = intervalTicks;
            this.repeat = repeat;
            this.ticksLeft = intervalTicks;
        }

        public String displayName() {
            return (name != null && !name.isBlank()) ? name : text;
        }
    }

    @Override
    public void onInitializeClient() {
        load();

        ClientTickEvents.END_CLIENT_TICK.register(CommandTimerClient::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> save());
        HudRenderCallback.EVENT.register((context, tickCounter) -> TimerHud.render(context));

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
        boolean changed = false;
        Iterator<TimerTask> it = TASKS.iterator();
        while (it.hasNext()) {
            TimerTask t = it.next();
            t.ticksLeft--;
            if 

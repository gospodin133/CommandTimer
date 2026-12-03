package com.commandtimer;

import com.commandtimer.CommandTimerClient.TimerTask;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.List;

public class TimerScreen extends Screen {
    private static final int TOP = 28;
    private static final int MAX_ROWS = 5;

    private TextFieldWidget commandField;
    private TextFieldWidget nameField;
    private TextFieldWidget secondsField;
    private boolean repeat = false;
    private String error = "";
    private String savedCommand = "";
    private String savedName = "";
    private String savedSeconds = "";

    public TimerScreen() {
        super(Text.literal("Таймер команд"));
    }

    private Text repeatLabel() {
        return Text.literal(repeat ? "Повторять: да" : "Повторять: нет");
    }

    @Override
    protected void init() {
        int cx = this.width / 2;

        commandField = new TextFieldWidget(this.textRenderer, cx - 150, TOP, 300, 20, Text.literal("Команда"));
        commandField.setMaxLength(256);
        commandField.setPlaceholder(Text.literal("Команда, например /home"));
        commandField.setText(savedCommand);
        this.addDrawableChild(commandField);

        nameField = new TextFieldWidget(this.textRenderer, cx - 150, TOP + 24, 120, 20, Text.literal("Название"));
        nameField.setMaxLength(24);
        nameField.setPlaceholder(Text.literal("Название"));
        nameField.setText(savedName);
        this.addDrawableChild(nameField);

        secondsField = new TextFieldWidget(this.textRenderer, cx - 26, TOP + 24, 56, 20, Text.literal("Сек"));
        secondsField.setMaxLength(6);
        secondsField.setPlaceholder(Text.literal("Сек"));
        secondsField.setText(savedSeconds);
        this.addDrawableChild(secondsField);

        this.addDrawableChild(ButtonWidget.builder(repeatLabel(), b -> {
            repeat = !repeat;
            b.setMessage(repeatLabel());
        }).dimensions(cx + 34, TOP + 24, 116, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Добавить"), b -> addTask())
                .dimensions(cx - 150, TOP + 48, 96, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Меню"),
                        b -> this.client.setScreen(new MainMenuScreen()))
                .dimensions(cx - 48, TOP + 48, 96, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), b -> this.close())
                .dimensions(cx + 54, TOP + 48, 96, 20).build());

        List<TimerTask> tasks = CommandTimerClient.TASKS;
        for (int i = 0; i < Math.min(MAX_ROWS, tasks.size()); i++) {
            final TimerTask task = tasks.get(i);
            this.addDrawableChild(ButtonWidget.builder(Text.literal("X"), b -> {
                tasks.remove(task);
                CommandTimerClient.save();
                rebuild();
            }).dimensions(cx + 130, TOP + 86 + i * 20, 20, 18).build());
        }
    }

    private void rebuild() {
        savedCommand = commandField.getText();
        savedName = nameField.getText();
        savedSeconds = secondsField.getText();
        this.clearAndInit();
    }

    private void addTask() {
        String cmd = commandField.getText().trim();
        String name = nameField.getText().trim();
        int sec;
        try {
            sec = Integer.parseInt(secondsField.getText().trim());
        } catch (NumberFormatException e) {
            error = "Время нужно вписать целым числом секунд";
            return;
        }
        if (cmd.isEmpty()) {
            error = "Впиши команду";
            return;
        }
        if (sec < 1 || sec > 86400) {
            error = "Время: от 1 до 86400 секунд";
            return;
        }
        CommandTimerClient.TASKS.add(new TimerTask(name, cmd, sec * 20, repeat));
        CommandTimerClient.save();
        error = "";
        savedCommand = "";
        savedName = "";
        savedSeconds = "";
        this.clearAndInit();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        int cx = this.width / 2;

        context.drawCenteredTextWithShadow(this.textRenderer, this.title, cx, 12, 0xFFFFFFFF);

        if (!error.isEmpty()) {
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal(error), cx, TOP + 74, 0xFFFF5555);
        }

        List<TimerTask> tasks = CommandTimerClient.TASKS;
        if (tasks.isEmpty()) {
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("Задач пока нет"), cx, TOP + 90, 0xFFAAAAAA);
            return;
        }
        int shown = Math.min(MAX_ROWS, tasks.size());
        for (int i = 0; i < shown; i++) {
            TimerTask t = tasks.get(i);
            String time = CommandTimerClient.formatTime(t.ticksLeft);
            String label = (t.name != null && !t.name.isBlank()) ? t.name + " (" + t.text + ")" : t.text;
            String line = time + "  " + label + (t.repeat ? "  [повтор]" : "");
            line = this.textRenderer.trimToWidth(line, 270);
            context.drawTextWithShadow(this.textRenderer, line, cx - 150, TOP + 91 + i * 20, 0xFFFFFFFF);
        }
        if (tasks.size() > shown) {
            context.drawCenteredTextWithShadow(this.textRenderer,
                    Text.literal("и ещё " + (tasks.size() - shown)), cx, TOP + 91 + shown * 20, 0xFFAAAAAA);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
                                               }

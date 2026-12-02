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
    private TextFieldWidget secondsField;
    private boolean repeat = false;
    private String error = "";
    private String savedCommand = "";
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

        secondsField = new TextFieldWidget(this.textRenderer, cx - 150, TOP + 24, 90, 20, Text.literal("Секунды"));
        secondsField.setMaxLength(6);
        secondsField.setPlaceholder(Text.literal("Секунды"));
        secondsField.setText(savedSeconds);
        this.addDrawableChild(secondsField);

        this.addDrawableChild(ButtonWidget.builder(repeatLabel(), b -> {
            repeat = !repeat;
            b.setMessage(repeatLabel());
        }).dimensions(cx - 54, TOP + 24, 204, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Добавить"), b -> addTask())
                .dimensions(cx - 150, TOP + 48, 145, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), b -> this.close())
                .dimensions(cx + 5, TOP + 48, 145, 20).build());

        List<TimerTask> tasks = CommandTimerClient.TASKS;
        for (int i = 0; i < Math.min(MAX_ROWS, tasks.size()); i++) {
            final TimerTask task = tasks.get(i);
            this.addDrawableChild(ButtonWidget.builder(Text.literal("X"), b -> {
                tasks.remove(task);
                rebuild();
            }).dimensions(cx + 130, TOP + 88 + i * 20, 20, 18).build());
        }
    }

    private void rebuild() {
        savedCommand = commandField.getText();
        savedSeconds = secondsField.getText();
        this.clearAndInit();
    }

    private void addTask() {
        String cmd = commandField.getText().trim();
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
        CommandTimerClient.TASKS.add(new TimerTask(cmd, sec * 20, repeat));
        error = "";
        savedCommand = "";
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
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("Задач пока нет"), cx, TOP + 92, 0xFFAAAAAA);
            return;
        }
        for (int i = 0; i < Math.min(MAX_ROWS, tasks.size()); i++) {
            TimerTask t = tasks.get(i);
            int secs = t.ticksLeft / 20;
            String time = (secs / 60) + ":" + String.format("%02d", secs % 60);
            String line = (t.repeat ? "↻ " : "") + time + "  " + t.text;
            line = this.textRenderer.trimToWidth(line, 270);
            context.drawTextWithShadow(this.textRenderer, line, cx - 150, TOP + 93 + i * 20, 0xFFFFFFFF);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}

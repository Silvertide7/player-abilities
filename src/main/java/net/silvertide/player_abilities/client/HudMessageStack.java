package net.silvertide.player_abilities.client;

import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

public final class HudMessageStack {
    public static final int MOST_MESSAGES_SHOWN = 6;
    public static final int FADE_IN_TICKS = 4;
    public static final int FADE_OUT_TICKS = 10;

    public static final class Message {
        private final Component text;
        private final int colorRgb;
        private final int durationTicks;
        private int ageTicks;
        private int fadeOutTicks;

        private Message(Component text, int colorRgb, int durationTicks) {
            this.text = text;
            this.colorRgb = colorRgb;
            this.durationTicks = durationTicks;
        }

        public Component text() {
            return text;
        }

        public int colorRgb() {
            return colorRgb;
        }

        private boolean isFadingOut() {
            return fadeOutTicks > 0;
        }

        private boolean isTimeUp() {
            return ageTicks > durationTicks;
        }

        public float fadeInProgress(float partialTick) {
            return Mth.clamp((ageTicks + partialTick) / FADE_IN_TICKS, 0.0f, 1.0f);
        }

        public float fadeOutProgress(float partialTick) {
            return !isFadingOut() ? 0.0f : Math.min(1.0f, (fadeOutTicks - 1 + partialTick) / FADE_OUT_TICKS);
        }
    }

    private final List<Message> messages = new ArrayList<>();

    public void add(Component text, int colorRgb, int durationTicks) {
        if (messages.size() == MOST_MESSAGES_SHOWN) {
            messages.remove(messageToFadeOut().orElse(messages.getFirst()));
        }
        messages.add(new Message(text, colorRgb, durationTicks));
    }

    public List<Message> oldestFirst() {
        return Collections.unmodifiableList(messages);
    }

    public void clear() {
        messages.clear();
    }

    public void tick() {
        if (messages.isEmpty()) {
            return;
        }
        messages.forEach(message -> message.ageTicks++);
        messageToFadeOut().ifPresent(message -> {
            if (++message.fadeOutTicks > FADE_OUT_TICKS) {
                messages.remove(message);
            }
        });
    }

    private Optional<Message> messageToFadeOut() {
        return messages.stream().filter(Message::isFadingOut).findFirst()
                .or(() -> messages.stream().filter(Message::isTimeUp).findFirst());
    }
}

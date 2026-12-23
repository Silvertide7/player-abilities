package net.silvertide.player_abilities.dev;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.client.HudMessageStack;

@GameTestHolder(PlayerAbilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DevMessageGameTests {
    private DevMessageGameTests() {
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = "empty")
    public static void messagesFadeOutOneAtATimeOldestFirst(GameTestHelper helper) {
        HudMessageStack stack = new HudMessageStack();
        addMessage(stack, "first", AbilityAPI.DEFAULT_MESSAGE_DURATION_TICKS);
        addMessage(stack, "second", AbilityAPI.DEFAULT_MESSAGE_DURATION_TICKS);
        tick(stack, AbilityAPI.DEFAULT_MESSAGE_DURATION_TICKS);
        helper.assertTrue(stack.oldestFirst().getFirst().fadeOutProgress(1.0f) == 0.0f, "message faded early");
        tick(stack, HudMessageStack.FADE_OUT_TICKS);
        helper.assertTrue(stack.oldestFirst().getFirst().fadeOutProgress(1.0f) == 1.0f, "first message did not fade");
        helper.assertTrue(stack.oldestFirst().getLast().fadeOutProgress(1.0f) == 0.0f, "messages faded together");
        tick(stack, 1);
        helper.assertTrue(stack.oldestFirst().size() == 1, "first message was not removed");
        helper.assertTrue(stack.oldestFirst().getFirst().text().getString().equals("second"), "wrong message was removed");
        tick(stack, HudMessageStack.FADE_OUT_TICKS + 1);
        helper.assertTrue(stack.oldestFirst().isEmpty(), "second message was not removed");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = "empty")
    public static void fullMessageStackDropsItsOldest(GameTestHelper helper) {
        HudMessageStack stack = new HudMessageStack();
        for (int messageNumber = 0; messageNumber <= HudMessageStack.MOST_MESSAGES_SHOWN; messageNumber++) {
            addMessage(stack, String.valueOf(messageNumber), AbilityAPI.DEFAULT_MESSAGE_DURATION_TICKS);
        }
        helper.assertTrue(stack.oldestFirst().size() == HudMessageStack.MOST_MESSAGES_SHOWN, "stack grew past its limit");
        helper.assertTrue(stack.oldestFirst().getFirst().text().getString().equals("1"), "oldest message was not dropped");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = "empty")
    public static void shortMessageLeavesBeforeOlderLongMessage(GameTestHelper helper) {
        HudMessageStack stack = new HudMessageStack();
        addMessage(stack, "long", AbilityAPI.LONGEST_MESSAGE_DURATION_TICKS);
        addMessage(stack, "short", 20);
        tick(stack, 20 + HudMessageStack.FADE_OUT_TICKS + 1);
        helper.assertTrue(stack.oldestFirst().size() == 1, "short message waited for the long one");
        helper.assertTrue(stack.oldestFirst().getFirst().text().getString().equals("long"), "long message left early");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = "empty")
    public static void fullMessageStackDropsAFadingMessageBeforeAnOlderOne(GameTestHelper helper) {
        HudMessageStack stack = new HudMessageStack();
        addMessage(stack, "long", AbilityAPI.LONGEST_MESSAGE_DURATION_TICKS);
        for (int messageNumber = 1; messageNumber < HudMessageStack.MOST_MESSAGES_SHOWN; messageNumber++) {
            addMessage(stack, String.valueOf(messageNumber), 1);
        }
        tick(stack, 2);
        addMessage(stack, "newest", 1);
        helper.assertTrue(stack.oldestFirst().getFirst().text().getString().equals("long"), "long message was dropped");
        helper.assertTrue(stack.oldestFirst().get(1).text().getString().equals("2"), "fading message was kept");
        helper.succeed();
    }

    private static void addMessage(HudMessageStack stack, String text, int durationTicks) {
        stack.add(Component.literal(text), AbilityAPI.DEFAULT_MESSAGE_COLOR_RGB, durationTicks);
    }

    private static void tick(HudMessageStack stack, int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            stack.tick();
        }
    }
}

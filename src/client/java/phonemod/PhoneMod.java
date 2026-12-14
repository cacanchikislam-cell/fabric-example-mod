package phonemod;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PhoneMod implements ClientModInitializer {
    public static KeyBinding OPEN;

    /** Name of the player who is calling us right now (null if nobody). */
    public static volatile String incoming = null;
    /** Name of the player we are in a call with, or are calling. */
    public static volatile String activeCall = null;
    /** True while we wait for the other side to answer. */
    public static volatile boolean ringingOut = false;

    private static final Pattern MARK = Pattern.compile("\\[(CALL|ANSWER|END):(\\w{3,16})\\]");
    private int tick = 0;

    @Override
    public void onInitializeClient() {
        OPEN = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.phonemod.open",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_P,
                KeyBinding.Category.create(Identifier.of("phonemod", "main"))
        ));

        ClientReceiveMessageEvents.GAME.register((msg, overlay) -> handle(msg.getString()));
        ClientReceiveMessageEvents.CHAT.register((msg, signed, sender, params, time) -> handle(msg.getString()));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (OPEN.wasPressed()) {
                if (client.currentScreen == null && client.player != null) {
                    client.setScreen(new PhoneScreen());
                }
            }
            if (incoming != null && client.player != null && ++tick % 40 == 0) {
                client.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 0.6f);
                client.inGameHud.setOverlayMessage(Text.literal("Звонит " + incoming + " — нажми P"), false);
            }
        });
    }

    public static void sendMsg(String target, String text) {
        var mc = MinecraftClient.getInstance();
        if (mc.player != null) mc.player.networkHandler.sendChatCommand("msg " + target + " " + text);
    }

    public static String me() {
        return MinecraftClient.getInstance().getSession().getUsername();
    }

    private static void handle(String text) {
        Matcher m = MARK.matcher(text);
        if (!m.find()) return;
        String kind = m.group(1), name = m.group(2);
        if (name.equalsIgnoreCase(me())) return; // our own echo
        var mc = MinecraftClient.getInstance();
        mc.execute(() -> {
            switch (kind) {
                case "CALL" -> {
                    incoming = name;
                    if (mc.player != null) {
                        mc.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 0.6f);
                        mc.inGameHud.setOverlayMessage(Text.literal("Звонит " + name + " — нажми P"), false);
                    }
                }
                case "ANSWER" -> {
                    if (name.equalsIgnoreCase(activeCall)) {
                        ringingOut = false;
                        mc.inGameHud.setOverlayMessage(Text.literal(name + " ответил(а)"), false);
                    }
                }
                case "END" -> {
                    if (name.equalsIgnoreCase(incoming)) incoming = null;
                    if (name.equalsIgnoreCase(activeCall)) {
                        activeCall = null;
                        ringingOut = false;
                        mc.inGameHud.setOverlayMessage(Text.literal(name + " завершил(а) звонок"), false);
                    }
                }
            }
        });
    }
}

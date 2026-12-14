package phonemod;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;

public class PhoneScreen extends Screen {
    private enum App { HOME, CALC, NOTES, INFO, CMDS, CALL, TALK }

    private static final int W = 130, H = 230;
    private static final StringBuilder NOTES = new StringBuilder();
    private static final StringBuilder TALKBUF = new StringBuilder();
    private static final java.util.List<String> TALKLOG = new java.util.ArrayList<>();
    private static final String[] CALC_KEYS = {
            "7", "8", "9", "/", "4", "5", "6", "*", "1", "2", "3", "-", "C", "0", "=", "+"};
    private static final String[] CMDS = {"home", "spawn", "sethome", "tpa", "back"};

    private App app = App.HOME;
    private String calcCur = "";
    private double calcAcc = 0;
    private char calcOp = 0;
    private boolean calcFresh = false;

    public PhoneScreen() {
        super(Text.literal("Phone"));
    }

    private int px() { return (this.width - W) / 2; }
    private int py() { return (this.height - H) / 2; }

    private static boolean hit(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        int x = px(), y = py();
        // body and screen
        ctx.fill(x - 4, y - 4, x + W + 4, y + H + 4, 0xFF111111);
        ctx.fill(x, y, x + W, y + H, 0xFF1E2A3A);
        ctx.fill(x + W / 2 - 15, y - 2, x + W / 2 + 15, y + 2, 0xFF000000);
        // status bar
        long t = (MinecraftClient.getInstance().world != null)
                ? MinecraftClient.getInstance().world.getTimeOfDay() : 0;
        int mcMin = (int) (((t + 6000) % 24000) * 1440 / 24000);
        String clock = String.format("%02d:%02d", mcMin / 60, mcMin % 60);
        ctx.drawText(textRenderer, clock, x + 6, y + 6, 0xFFFFFFFF, false);

        switch (app) {
            case HOME -> renderHome(ctx, mx, my);
            case CALC -> renderCalc(ctx, mx, my);
            case NOTES -> renderNotes(ctx);
            case INFO -> renderInfo(ctx);
            case CMDS -> renderCmds(ctx, mx, my);
            case CALL -> renderCallList(ctx, mx, my);
            case TALK -> renderTalk(ctx, mx, my);
        }
        if (PhoneMod.incoming != null) renderIncoming(ctx);
        if (app != App.HOME) {
            ctx.fill(x + 35, y + H - 16, x + W - 35, y + H - 8, 0xFF3A4A5E);
            ctx.drawCenteredTextWithShadow(textRenderer, "<", x + W / 2, y + H - 16, 0xFFFFFFFF);
        }
    }

    private void renderHome(DrawContext ctx, int mx, int my) {
        String[] names = {"Calc", "Notes", "Info", "Cmds", "Call"};
        int[] colors = {0xFFE67E22, 0xFFF1C40F, 0xFF3498DB, 0xFF2ECC71, 0xFFE74C3C};
        for (int i = 0; i < 5; i++) {
            int bx = px() + 15 + (i % 2) * 55;
            int by = py() + 30 + (i / 2) * 60;
            ctx.fill(bx, by, bx + 40, by + 40, colors[i]);
            ctx.drawCenteredTextWithShadow(textRenderer, names[i], bx + 20, by + 44, 0xFFFFFFFF);
        }
    }

    private void renderCalc(DrawContext ctx, int mx, int my) {
        int x = px(), y = py();
        ctx.fill(x + 8, y + 22, x + W - 8, y + 44, 0xFF0B1118);
        String shown = calcCur.isEmpty() ? fmt(calcAcc) : calcCur;
        ctx.drawText(textRenderer, shown, x + W - 12 - textRenderer.getWidth(shown), y + 30, 0xFFFFFFFF, false);
        for (int i = 0; i < 16; i++) {
            int bx = x + 8 + (i % 4) * 29;
            int by = y + 52 + (i / 4) * 30;
            boolean over = hit(mx, my, bx, by, 26, 26);
            ctx.fill(bx, by, bx + 26, by + 26, over ? 0xFF5A6E88 : 0xFF3A4A5E);
            ctx.drawCenteredTextWithShadow(textRenderer, CALC_KEYS[i], bx + 13, by + 9, 0xFFFFFFFF);
        }
    }

    private void renderNotes(DrawContext ctx) {
        int x = px(), y = py();
        ctx.fill(x + 8, y + 22, x + W - 8, y + H - 24, 0xFFFFF3B0);
        String[] lines = (NOTES + "_").split("\n", -1);
        int ly = y + 26;
        for (String line : lines) {
            for (var part : textRenderer.wrapLines(Text.literal(line), W - 24)) {
                if (ly > y + H - 36) return;
                ctx.drawText(textRenderer, part, x + 12, ly, 0xFF222222, false);
                ly += 10;
            }
        }
    }

    private void renderInfo(DrawContext ctx) {
        var mc = MinecraftClient.getInstance();
        int x = px() + 10, y = py() + 26;
        if (mc.player == null || mc.world == null) return;
        var p = mc.player.getBlockPos();
        ctx.drawText(textRenderer, "X: " + p.getX(), x, y, 0xFFFFFFFF, false);
        ctx.drawText(textRenderer, "Y: " + p.getY(), x, y + 12, 0xFFFFFFFF, false);
        ctx.drawText(textRenderer, "Z: " + p.getZ(), x, y + 24, 0xFFFFFFFF, false);
        String biome = mc.world.getBiome(p).getKey().map(k -> k.getValue().getPath()).orElse("?");
        ctx.drawText(textRenderer, "Biome: " + biome, x, y + 40, 0xFFFFFFFF, false);
        ctx.drawText(textRenderer, "Dim: " + mc.world.getRegistryKey().getValue().getPath(), x, y + 52, 0xFFFFFFFF, false);
        ctx.drawText(textRenderer, "Day: " + (mc.world.getTimeOfDay() / 24000L), x, y + 64, 0xFFFFFFFF, false);
        ctx.drawText(textRenderer, "HP: " + (int) mc.player.getHealth() + "  Food: " + mc.player.getHungerManager().getFoodLevel(), x, y + 76, 0xFFFFFFFF, false);
        ctx.drawText(textRenderer, "FPS: " + mc.getCurrentFps(), x, y + 88, 0xFFFFFFFF, false);
    }

    private void renderCmds(DrawContext ctx, int mx, int my) {
        for (int i = 0; i < CMDS.length; i++) {
            int bx = px() + 10, by = py() + 26 + i * 30;
            boolean over = hit(mx, my, bx, by, W - 20, 24);
            ctx.fill(bx, by, bx + W - 20, by + 24, over ? 0xFF5A6E88 : 0xFF3A4A5E);
            ctx.drawCenteredTextWithShadow(textRenderer, "/" + CMDS[i], px() + W / 2, by + 8, 0xFFFFFFFF);
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        int x = px(), y = py();
        if (PhoneMod.incoming != null) {
            String who = PhoneMod.incoming;
            if (hit(mx, my, x + 14, y + 112, 50, 24)) {
                PhoneMod.sendMsg(who, "[ANSWER:" + PhoneMod.me() + "] принял(а) звонок");
                PhoneMod.activeCall = who;
                PhoneMod.ringingOut = false;
                PhoneMod.incoming = null;
                TALKLOG.clear();
                app = App.TALK;
                return true;
            }
            if (hit(mx, my, x + W - 64, y + 112, 50, 24)) {
                PhoneMod.sendMsg(who, "[END:" + PhoneMod.me() + "] сбросил(а) звонок");
                PhoneMod.incoming = null;
                return true;
            }
            return true;
        }
        if (app == App.HOME) {
            App[] apps = {App.CALC, App.NOTES, App.INFO, App.CMDS, App.CALL};
            for (int i = 0; i < 5; i++) {
                int bx = x + 15 + (i % 2) * 55;
                int by = y + 30 + (i / 2) * 60;
                if (hit(mx, my, bx, by, 40, 40)) {
                    app = apps[i];
                    if (app == App.CALL && PhoneMod.activeCall != null) app = App.TALK;
                    return true;
                }
            }
        } else {
            if (hit(mx, my, x + 35, y + H - 16, W - 70, 8)) { app = App.HOME; return true; }
            if (app == App.CALC) {
                for (int i = 0; i < 16; i++) {
                    int bx = x + 8 + (i % 4) * 29;
                    int by = y + 52 + (i / 4) * 30;
                    if (hit(mx, my, bx, by, 26, 26)) { calcPress(CALC_KEYS[i]); return true; }
                }
            } else if (app == App.CALL) {
                var players = onlineOthers();
                for (int i = 0; i < players.size() && i < 7; i++) {
                    if (hit(mx, my, x + 10, y + 26 + i * 24, W - 20, 20)) {
                        String target = players.get(i);
                        PhoneMod.sendMsg(target, "[CALL:" + PhoneMod.me() + "] звонит тебе! Нажми P (мод Phone) или ответь в чат");
                        PhoneMod.activeCall = target;
                        PhoneMod.ringingOut = true;
                        TALKLOG.clear();
                        app = App.TALK;
                        return true;
                    }
                }
            } else if (app == App.TALK) {
                if (hit(mx, my, x + 10, y + H - 44, W - 20, 20) && PhoneMod.activeCall != null) {
                    PhoneMod.sendMsg(PhoneMod.activeCall, "[END:" + PhoneMod.me() + "] завершил(а) звонок");
                    PhoneMod.activeCall = null;
                    PhoneMod.ringingOut = false;
                    app = App.HOME;
                    return true;
                }
            } else if (app == App.CMDS) {
                for (int i = 0; i < CMDS.length; i++) {
                    if (hit(mx, my, x + 10, y + 26 + i * 30, W - 20, 24)) {
                        var mc = MinecraftClient.getInstance();
                        if (mc.player != null) mc.player.networkHandler.sendChatCommand(CMDS[i]);
                        this.close();
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (app == App.NOTES) {
            int key = input.key();
            if (key == 259 && NOTES.length() > 0) { NOTES.deleteCharAt(NOTES.length() - 1); return true; }
            if (key == 257 || key == 335) { NOTES.append('\n'); return true; }
        }
        if (app == App.TALK) {
            int key = input.key();
            if (key == 259 && TALKBUF.length() > 0) { TALKBUF.deleteCharAt(TALKBUF.length() - 1); return true; }
            if ((key == 257 || key == 335) && TALKBUF.length() > 0 && PhoneMod.activeCall != null) {
                String text = TALKBUF.toString();
                PhoneMod.sendMsg(PhoneMod.activeCall, text);
                TALKLOG.add("Вы: " + text);
                if (TALKLOG.size() > 6) TALKLOG.remove(0);
                TALKBUF.setLength(0);
                return true;
            }
        }
        if (PhoneMod.OPEN.matchesKey(input) && app != App.NOTES && app != App.TALK) { this.close(); return true; }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (app == App.NOTES && NOTES.length() < 500) {
            NOTES.append(Character.toChars(input.codepoint()));
            return true;
        }
        if (app == App.TALK && TALKBUF.length() < 100) {
            TALKBUF.append(Character.toChars(input.codepoint()));
            return true;
        }
        return super.charTyped(input);
    }

    private java.util.List<String> onlineOthers() {
        var mc = MinecraftClient.getInstance();
        var list = new java.util.ArrayList<String>();
        if (mc.getNetworkHandler() == null) return list;
        String me = PhoneMod.me();
        for (var e : mc.getNetworkHandler().getPlayerList()) {
            String n = e.getProfile().name();
            if (!n.equalsIgnoreCase(me)) list.add(n);
        }
        java.util.Collections.sort(list);
        return list;
    }

    private void renderCallList(DrawContext ctx, int mx, int my) {
        int x = px(), y = py();
        var players = onlineOthers();
        if (players.isEmpty()) {
            ctx.drawCenteredTextWithShadow(textRenderer, "Никого онлайн", x + W / 2, y + 40, 0xFFAAAAAA);
            return;
        }
        for (int i = 0; i < players.size() && i < 7; i++) {
            int by = y + 26 + i * 24;
            boolean over = hit(mx, my, x + 10, by, W - 20, 20);
            ctx.fill(x + 10, by, x + W - 10, by + 20, over ? 0xFF2E8B57 : 0xFF3A4A5E);
            ctx.drawText(textRenderer, "☎ " + players.get(i), x + 16, by + 6, 0xFFFFFFFF, false);
        }
    }

    private void renderTalk(DrawContext ctx, int mx, int my) {
        int x = px(), y = py();
        String who = PhoneMod.activeCall;
        if (who == null) {
            ctx.drawCenteredTextWithShadow(textRenderer, "Нет активного звонка", x + W / 2, y + 40, 0xFFAAAAAA);
            return;
        }
        ctx.drawCenteredTextWithShadow(textRenderer, who, x + W / 2, y + 26, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, PhoneMod.ringingOut ? "Вызов..." : "Разговор",
                x + W / 2, y + 38, PhoneMod.ringingOut ? 0xFFF1C40F : 0xFF2ECC71);
        int ly = y + 54;
        for (String line : TALKLOG) {
            for (var part : textRenderer.wrapLines(Text.literal(line), W - 20)) {
                if (ly > y + H - 76) break;
                ctx.drawText(textRenderer, part, x + 10, ly, 0xFFDDDDDD, false);
                ly += 10;
            }
        }
        ctx.drawText(textRenderer, "Ответы видны в чате слева", x + 10, y + H - 70, 0xFF778899, false);
        ctx.fill(x + 10, y + H - 60, x + W - 10, y + H - 48, 0xFF0B1118);
        String buf = TALKBUF + "_";
        while (textRenderer.getWidth(buf) > W - 26 && buf.length() > 1) buf = buf.substring(1);
        ctx.drawText(textRenderer, buf, x + 14, y + H - 58, 0xFFFFFFFF, false);
        boolean over = hit(mx, my, x + 10, y + H - 44, W - 20, 20);
        ctx.fill(x + 10, y + H - 44, x + W - 10, y + H - 24, over ? 0xFFE74C3C : 0xFFB03A2E);
        ctx.drawCenteredTextWithShadow(textRenderer, "Завершить", x + W / 2, y + H - 38, 0xFFFFFFFF);
    }

    private void renderIncoming(DrawContext ctx) {
        int x = px(), y = py();
        ctx.fill(x + 6, y + 60, x + W - 6, y + 150, 0xFF0B1118);
        ctx.drawCenteredTextWithShadow(textRenderer, "Входящий звонок", x + W / 2, y + 70, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, PhoneMod.incoming, x + W / 2, y + 86, 0xFFF1C40F);
        ctx.fill(x + 14, y + 112, x + 64, y + 136, 0xFF2ECC71);
        ctx.drawCenteredTextWithShadow(textRenderer, "Принять", x + 39, y + 120, 0xFFFFFFFF);
        ctx.fill(x + W - 64, y + 112, x + W - 14, y + 136, 0xFFE74C3C);
        ctx.drawCenteredTextWithShadow(textRenderer, "Сбросить", x + W - 39, y + 120, 0xFFFFFFFF);
    }

    // ---- calculator ----
    private static String fmt(double d) {
        return d == Math.floor(d) && Math.abs(d) < 1e12 ? String.valueOf((long) d) : String.valueOf(d);
    }

    private void apply() {
        if (calcOp == 0 || calcCur.isEmpty()) return;
        double v;
        try { v = Double.parseDouble(calcCur); } catch (NumberFormatException e) { return; }
        switch (calcOp) {
            case '+' -> calcAcc += v;
            case '-' -> calcAcc -= v;
            case '*' -> calcAcc *= v;
            case '/' -> calcAcc = v == 0 ? 0 : calcAcc / v;
        }
    }

    private void calcPress(String k) {
        char c = k.charAt(0);
        if (Character.isDigit(c)) {
            if (calcFresh) { calcCur = ""; calcFresh = false; }
            if (calcCur.length() < 12) calcCur += k;
        } else if (c == 'C') {
            calcCur = ""; calcAcc = 0; calcOp = 0; calcFresh = false;
        } else if (c == '=') {
            apply(); calcCur = ""; calcOp = 0; calcFresh = true;
        } else {
            if (calcOp == 0) {
                try { calcAcc = calcCur.isEmpty() ? calcAcc : Double.parseDouble(calcCur); } catch (NumberFormatException ignored) {}
            } else apply();
            calcCur = ""; calcOp = c; calcFresh = false;
        }
    }
}

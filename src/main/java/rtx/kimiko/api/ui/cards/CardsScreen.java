package rtx.kimiko.api.ui.cards;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import kotlin.jvm.internal.DefaultConstructorMarker;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.jetbrains.annotations.NotNull;
import rtx.kimiko.api.cards.Card;
import rtx.kimiko.api.cards.CardsAvatars;
import rtx.kimiko.api.cards.CardsClient;
import rtx.kimiko.api.cards.CardsInvite;
import rtx.kimiko.api.cards.CardsState;
import rtx.kimiko.api.cards.CardsUser;
import rtx.kimiko.api.drags.Position;
import rtx.kimiko.api.lang.I18n;
import rtx.kimiko.api.ui.BaseScreen;
import rtx.kimiko.api.ui.mainmenu.MenuTheme;
import rtx.kimiko.utils.render.fonts.Fonts;
import rtx.kimiko.utils.render.render2d.Render2D;
import rtx.kimiko.utils.render.render2d.rectangle.tablepanel.BuiltTablePanel;
import rtx.kimiko.utils.sounds.Sounds;

public class CardsScreen extends BaseScreen {
    public static final String[] EMOTES = new String[]{"heart", "like", "dislike", "fire", "cry", "laugh"};
    private static final String[] EMOTE_LABELS = new String[]{"♥", "+1", "-1", "GG", ":(", "ХА"};

    @NotNull
    public static final Companion Companion = new Companion(null);

    private static final int COL_BG_DIM = 0xAA070A10;
    private static final int COL_PANEL = 0xEE10151E;
    private static final int COL_PANEL_ALT = 0xDD171F2C;
    private static final int COL_BORDER = 0x33FFFFFF;
    private static final int COL_FELT_TOP = 0xFF144230;
    private static final int COL_FELT_BOT = 0xFF0C2A1F;
    private static final int COL_WOOD_LIGHT = 0xFF5A3923;
    private static final int COL_WOOD_DARK = 0xFF2F1B0E;
    private static final int COL_TEXT = 0xFFF2F5FA;
    private static final int COL_MUTED = 0xFFA5B0C2;
    private static final int COL_GREEN = 0xFF2ECC71;
    private static final int COL_RED = 0xFFE74C3C;
    private static final int COL_AMBER = 0xFFF39C12;

    private final List<HitBox> hits = new ArrayList<HitBox>();
    private int selectedCard = -1;
    private float lobbyScroll;
    private long lastNoticeAt;
    private String noticeText;
    private String noticeLevel = "info";
    private long noticeUntilMs;
    private long lastEmoteAt;
    private String activeEmoteText;
    private boolean activeEmoteFromYou;
    private long activeEmoteUntilMs;
    private boolean rematchSent;
    private long lastGameSeq = -1L;

    public CardsScreen() {
        super(Text.literal("Cards"));
    }

    @Override
    protected void init() {
        super.init();
        CardsClient.INSTANCE.start();
    }

    @Override
    protected void renderScreen(@NotNull DrawContext graphics, int mouseX, int mouseY, float partialTick) {
        this.hits.clear();
        float w = Position.Companion.screenWidth();
        float h = Position.Companion.screenHeight();
        float mx = Position.Companion.mouseX();
        float my = Position.Companion.mouseY();
        long now = System.currentTimeMillis();

        Render2D.rect(0.0f, 0.0f, w, h, COL_BG_DIM);

        CardsState state = CardsClient.INSTANCE.state();
        this.pollEvents(state, now);

        float panelW = Math.min(w - 36.0f, Math.max(540.0f, w * 0.84f));
        float panelH = Math.min(h - 32.0f, Math.max(360.0f, h * 0.86f));
        float px = (w - panelW) * 0.5f;
        float py = (h - panelH) * 0.5f;

        if (state == null) {
            this.selectedCard = -1;
            this.rematchSent = false;
            this.lastGameSeq = -1L;
            this.renderLobby(px, py, panelW, panelH, mx, my);
        } else {
            if (state.seq != this.lastGameSeq) {
                this.lastGameSeq = state.seq;
                if (!state.over) {
                    this.rematchSent = false;
                }
                if (this.selectedCard >= 0 && !state.hand.contains(this.selectedCard)) {
                    this.selectedCard = -1;
                }
            }
            this.renderTable(state, px, py, panelW, panelH, mx, my, now);
        }

        if (this.noticeText != null && now < this.noticeUntilMs) {
            this.renderNoticeToast(w, py, now);
        }
    }

    private void pollEvents(CardsState state, long now) {
        CardsClient.Notice n = CardsClient.INSTANCE.takeNotice(this.lastNoticeAt);
        if (n != null) {
            this.lastNoticeAt = n.at();
            this.noticeText = n.message();
            this.noticeLevel = n.level();
            this.noticeUntilMs = now + 3500L;
        }
        CardsClient.Emote e = CardsClient.INSTANCE.takeEmote(this.lastEmoteAt);
        if (e != null) {
            this.lastEmoteAt = e.at();
            int idx = Math.max(0, Math.min(EMOTE_LABELS.length - 1, e.n()));
            this.activeEmoteText = EMOTE_LABELS[idx];
            this.activeEmoteFromYou = state != null && e.from().equals(state.you);
            this.activeEmoteUntilMs = now + 2600L;
        }
    }

    private void renderLobby(float px, float py, float pw, float ph, float mx, float my) {
        int accent = MenuTheme.accent(255.0f, 1.0f);
        Render2D.rect(px, py, pw, ph, 14.0f, COL_PANEL);
        Render2D.outline(px, py, pw, ph, 14.0f, 1.0f, COL_BORDER);

        float pad = 18.0f;
        float topY = py + pad;

        Fonts.BOLD.draw(I18n.tr("Подкидной дурак"), px + pad, topY, 16.0f, COL_TEXT);

        boolean online = CardsClient.INSTANCE.isConnected();
        String statusText = online ? I18n.tr("Онлайн") : I18n.tr("Оффлайн режим");
        int statusColor = online ? COL_GREEN : COL_AMBER;
        float statusW = Fonts.MEDIUM.width(statusText, 9.5f) + 20.0f;
        float titleW = Fonts.BOLD.width(I18n.tr("Подкидной дурак"), 16.0f);
        float badgeX = px + pad + titleW + 12.0f;
        Render2D.rect(badgeX, topY + 1.0f, statusW, 18.0f, 9.0f, MenuTheme.fade(statusColor, 0.22f));
        Render2D.circle(badgeX + 8.0f, topY + 10.0f, 3.0f, statusColor);
        Fonts.MEDIUM.draw(statusText, badgeX + 14.0f, topY + 4.5f, 9.5f, statusColor);

        float closeW = 68.0f;
        float closeH = 22.0f;
        this.drawButton(px + pw - pad - closeW, topY - 1.0f, closeW, closeH, I18n.tr("Закрыть"), 0x33FFFFFF, COL_TEXT, mx, my, () -> {
            Sounds.play("gui_close");
            this.close();
        });

        float botW = 148.0f;
        float botX = px + pw - pad - closeW - 10.0f - botW;
        this.drawButton(botX, topY - 1.0f, botW, closeH, I18n.tr("Играть с ботом"), accent, 0xFF0A0E14, mx, my, () -> {
            Sounds.play("select_category");
            CardsClient.INSTANCE.startLocalGame();
        });

        float bodyY = topY + 32.0f;
        float bodyH = ph - (bodyY - py) - pad;
        float colGap = 14.0f;
        float leftW = (pw - pad * 2.0f - colGap) * 0.44f;
        float rightW = (pw - pad * 2.0f - colGap) - leftW;
        float leftX = px + pad;
        float rightX = leftX + leftW + colGap;

        // Left column: Incoming invites + quick rules
        Render2D.rect(leftX, bodyY, leftW, bodyH, 10.0f, COL_PANEL_ALT);
        Render2D.outline(leftX, bodyY, leftW, bodyH, 10.0f, 1.0f, 0x22FFFFFF);
        Fonts.SEMIBOLD.draw(I18n.tr("Приглашения"), leftX + 12.0f, bodyY + 10.0f, 11.5f, COL_TEXT);

        List<CardsInvite> invites = CardsClient.INSTANCE.invites();
        float iy = bodyY + 32.0f;
        if (invites.isEmpty()) {
            Fonts.REGULAR.draw(I18n.tr("Входящих приглашений нет"), leftX + 12.0f, iy, 9.5f, COL_MUTED);
        } else {
            for (CardsInvite inv : invites) {
                if (iy + 42.0f > bodyY + bodyH - 86.0f) {
                    break;
                }
                Render2D.rect(leftX + 10.0f, iy, leftW - 20.0f, 38.0f, 8.0f, 0x22FFFFFF);
                this.drawAvatar(inv.fromId(), inv.fromAvatar(), leftX + 16.0f, iy + 6.0f, 26.0f);
                Fonts.SEMIBOLD.draw(this.truncate(inv.fromName(), leftW - 148.0f, 10.0f), leftX + 48.0f, iy + 13.0f, 10.0f, COL_TEXT);

                float btnH = 20.0f;
                float decW = 24.0f;
                float accW = 64.0f;
                float decX = leftX + leftW - 16.0f - decW;
                float accX = decX - 6.0f - accW;
                String inviteId = inv.id();
                this.drawButton(accX, iy + 9.0f, accW, btnH, I18n.tr("Принять"), COL_GREEN, 0xFF0A0E14, mx, my, () -> {
                    Sounds.play("select_category");
                    CardsClient.INSTANCE.respondInvite(inviteId, true);
                });
                this.drawButton(decX, iy + 9.0f, decW, btnH, "X", COL_RED, COL_TEXT, mx, my, () -> {
                    Sounds.play("gui_close");
                    CardsClient.INSTANCE.respondInvite(inviteId, false);
                });
                iy += 44.0f;
            }
        }

        // Quick hint footer inside left card
        float tipY = bodyY + bodyH - 74.0f;
        Render2D.rect(leftX + 10.0f, tipY, leftW - 20.0f, 64.0f, 8.0f, 0x16FFFFFF);
        Fonts.SEMIBOLD.draw(I18n.tr("Управление"), leftX + 18.0f, tipY + 8.0f, 9.5f, accent);
        Fonts.REGULAR.draw(I18n.tr("ЛКМ — атака / защита по карте"), leftX + 18.0f, tipY + 23.0f, 8.5f, COL_MUTED);
        Fonts.REGULAR.draw(I18n.tr("ПКМ — перевод картой того же ранга"), leftX + 18.0f, tipY + 36.0f, 8.5f, COL_MUTED);
        Fonts.REGULAR.draw(I18n.tr("ESC — закрыть стол"), leftX + 18.0f, tipY + 49.0f, 8.5f, COL_MUTED);

        // Right column: Online Kimiko players
        Render2D.rect(rightX, bodyY, rightW, bodyH, 10.0f, COL_PANEL_ALT);
        Render2D.outline(rightX, bodyY, rightW, bodyH, 10.0f, 1.0f, 0x22FFFFFF);

        String selfId = CardsClient.INSTANCE.selfId();
        List<CardsUser> allOnline = CardsClient.INSTANCE.online();
        List<CardsUser> others = new ArrayList<CardsUser>();
        for (CardsUser u : allOnline) {
            if (!u.id().equals(selfId)) {
                others.add(u);
            }
        }
        Fonts.SEMIBOLD.draw(I18n.tr("Игроки онлайн") + " (" + others.size() + ")", rightX + 12.0f, bodyY + 10.0f, 11.5f, COL_TEXT);

        float listTop = bodyY + 32.0f;
        float listH = bodyH - 42.0f;
        float rowH = 38.0f;
        float totalH = others.size() * (rowH + 6.0f);
        float maxScroll = Math.max(0.0f, totalH - listH);
        this.lobbyScroll = Math.max(0.0f, Math.min(maxScroll, this.lobbyScroll));

        if (others.isEmpty()) {
            String emptyMsg = online
                    ? I18n.tr("Сейчас рядом нет свободных игроков. Нажмите «Играть с ботом»!")
                    : I18n.tr("Сервер карт недоступен — доступна игра с ботом.");
            Fonts.REGULAR.draw(emptyMsg, rightX + 12.0f, listTop + 4.0f, 9.5f, COL_MUTED);
        } else {
            float ry = listTop - this.lobbyScroll;
            for (CardsUser u : others) {
                if (ry + rowH >= listTop && ry <= listTop + listH) {
                    Render2D.rect(rightX + 10.0f, ry, rightW - 20.0f, rowH, 8.0f, 0x1AFFFFFF);
                    this.drawAvatar(u.id(), u.avatar(), rightX + 16.0f, ry + 6.0f, 26.0f);
                    Fonts.SEMIBOLD.draw(this.truncate(u.name(), rightW - 140.0f, 10.0f), rightX + 48.0f, ry + 7.0f, 10.0f, COL_TEXT);
                    Fonts.REGULAR.draw(u.inGame() ? I18n.tr("В партии") : I18n.tr("Свободен"), rightX + 48.0f, ry + 21.0f, 8.5f, u.inGame() ? COL_AMBER : COL_GREEN);

                    if (!u.inGame()) {
                        String targetId = u.id();
                        float invW = 84.0f;
                        this.drawButton(rightX + rightW - 16.0f - invW, ry + 9.0f, invW, 20.0f, I18n.tr("Пригласить"), accent, 0xFF0A0E14, mx, my, () -> {
                            Sounds.play("select_category");
                            CardsClient.INSTANCE.invite(targetId);
                            this.noticeText = I18n.tr("Приглашение отправлено: ") + u.name();
                            this.noticeLevel = "info";
                            this.noticeUntilMs = System.currentTimeMillis() + 2600L;
                        });
                    }
                }
                ry += rowH + 6.0f;
            }
        }
    }

    private void renderTable(CardsState state, float px, float py, float pw, float ph, float mx, float my, long now) {
        int accent = MenuTheme.accent(255.0f, 1.0f);

        Render2D.tablePanel(new BuiltTablePanel(
                px, py, pw, ph, 16.0f, 8.0f,
                COL_FELT_TOP, COL_FELT_BOT, COL_WOOD_LIGHT, COL_WOOD_DARK
        ));

        float innerX = px + 14.0f;
        float innerY = py + 12.0f;
        float innerW = pw - 28.0f;
        float innerH = ph - 24.0f;

        // Top opponent bar
        float topH = 44.0f;
        Render2D.rect(innerX, innerY, innerW, topH, 10.0f, 0x990A1511);
        this.drawAvatar(state.opponentId, state.opponentAvatar, innerX + 8.0f, innerY + 8.0f, 28.0f);
        String oppLabel = state.opponentName.isEmpty() ? I18n.tr("Соперник") : state.opponentName;
        Fonts.SEMIBOLD.draw(oppLabel, innerX + 42.0f, innerY + 8.0f, 10.5f, COL_TEXT);
        String scoreStr = I18n.tr("Счёт") + " " + state.scoreYou + " : " + state.scoreOpponent + "   •   " + I18n.tr("Карт: ") + state.opponentCards;
        Fonts.REGULAR.draw(scoreStr, innerX + 42.0f, innerY + 23.0f, 8.5f, COL_MUTED);

        // Turn status pill centered in top bar
        String phaseText = this.phaseLabel(state);
        int phaseColor = state.over ? (state.youWon() ? COL_GREEN : (state.draw ? COL_AMBER : COL_RED))
                : (state.yourClock() ? accent : COL_MUTED);
        float phaseW = Fonts.SEMIBOLD.width(phaseText, 10.5f) + 22.0f;
        float phaseX = innerX + (innerW - phaseW) * 0.5f;
        Render2D.rect(phaseX, innerY + 10.0f, phaseW, 22.0f, 11.0f, MenuTheme.fade(phaseColor, 0.22f));
        Fonts.SEMIBOLD.draw(phaseText, phaseX + 11.0f, innerY + 15.5f, 10.5f, phaseColor);

        // Turn timer progress bar under top bar
        if (!state.over && state.deadlineAt > 0L && state.deadlineTotal > 0L) {
            float rem = Math.max(0.0f, Math.min(1.0f, (float)(state.deadlineAt - now) / (float)state.deadlineTotal));
            float barW = Math.min(220.0f, innerW * 0.36f);
            float barX = innerX + (innerW - barW) * 0.5f;
            float barY = innerY + topH + 3.0f;
            Render2D.rect(barX, barY, barW, 3.0f, 1.5f, 0x33FFFFFF);
            int barCol = rem < 0.25f ? COL_RED : phaseColor;
            Render2D.rect(barX, barY, barW * rem, 3.0f, 1.5f, barCol);
        }

        // Leave button on top-right
        float leaveW = 74.0f;
        this.drawButton(innerX + innerW - leaveW - 8.0f, innerY + 11.0f, leaveW, 22.0f, I18n.tr("Выйти"), 0x44E74C3C, COL_TEXT, mx, my, () -> {
            Sounds.play("gui_close");
            CardsClient.INSTANCE.leaveRoom();
        });

        // Opponent card backs row
        float oppCardH = Math.min(54.0f, innerH * 0.14f);
        float oppCardW = oppCardH / Card.RATIO;
        int oppVis = Math.min(state.opponentCards, 18);
        if (oppVis > 0) {
            float step = Math.min(oppCardW * 0.52f, (innerW * 0.45f - oppCardW) / Math.max(1, oppVis - 1));
            float rowW = oppCardW + step * (oppVis - 1);
            float ox = innerX + (innerW - rowW) * 0.5f;
            float oy = innerY + topH + 10.0f;
            for (int i = 0; i < oppVis; i++) {
                this.drawCardBack(ox + i * step, oy, oppCardW, oppCardH);
            }
        }

        // Card sizes for table and hand
        float cardH = Math.max(66.0f, Math.min(96.0f, innerH * 0.24f));
        float cardW = cardH / Card.RATIO;
        float midY = innerY + innerH * 0.45f;

        // Left side: Deck + Trump card / suit emblem
        float deckX = innerX + 24.0f;
        float deckY = midY - cardH * 0.5f;
        if (state.deckCount > 0) {
            if (Card.isValid(state.trumpCard)) {
                float tx = deckX + cardW * 0.35f;
                float ty = deckY + (cardH - cardW) * 0.5f;
                Render2D.imageUv(
                        Card.ATLAS, tx, ty, cardW, cardH, 4.0f, 0.7f,
                        Card.u0(state.trumpCard), Card.v0(state.trumpCard),
                        Card.u1(state.trumpCard), Card.v1(state.trumpCard),
                        0xFFFFFFFF, 90.0f, tx + cardW * 0.5f, ty + cardH * 0.5f
                );
            }
            if (state.deckCount > 1) {
                this.drawCardBack(deckX, deckY, cardW, cardH);
            }
            String deckLabel = String.valueOf(state.deckCount);
            float dlW = Fonts.BOLD.width(deckLabel, 11.0f) + 12.0f;
            Render2D.rect(deckX + (cardW - dlW) * 0.5f, deckY + cardH + 6.0f, dlW, 16.0f, 8.0f, 0xAA0A1511);
            Fonts.BOLD.draw(deckLabel, deckX + (cardW - dlW) * 0.5f + 6.0f, deckY + cardH + 9.0f, 11.0f, COL_TEXT);
        } else {
            float embSize = cardW * 0.72f;
            float ex = deckX + (cardW - embSize) * 0.5f;
            float ey = midY - embSize * 0.5f;
            Render2D.imageUv(
                    Card.ATLAS, ex, ey, embSize, embSize, 4.0f, 0.7f,
                    Card.emblemU0(), Card.emblemV0(state.trumpSuit),
                    Card.emblemU1(), Card.emblemV1(state.trumpSuit),
                    0xAAFFFFFF
            );
            String suitTxt = Card.suitName(state.trumpSuit);
            float sw = Fonts.MEDIUM.width(suitTxt, 8.5f);
            Fonts.MEDIUM.draw(suitTxt, deckX + (cardW - sw) * 0.5f, ey + embSize + 6.0f, 8.5f, COL_MUTED);
        }

        // Right side: Discard pile
        float discX = innerX + innerW - cardW - 24.0f;
        float discY = midY - cardH * 0.5f;
        if (state.discardCount > 0) {
            this.drawCardBack(discX - 3.0f, discY + 2.0f, cardW, cardH);
            this.drawCardBack(discX, discY, cardW, cardH);
            String discLabel = I18n.tr("Бито: ") + state.discardCount;
            float dw = Fonts.MEDIUM.width(discLabel, 8.5f);
            Fonts.MEDIUM.draw(discLabel, discX + (cardW - dw) * 0.5f, discY + cardH + 7.0f, 8.5f, COL_MUTED);
        }

        // Center battle table pairs (up to 6)
        int pairCount = state.table.size();
        if (pairCount > 0) {
            float slotW = cardW + 18.0f;
            float slotGap = 10.0f;
            int perRow = pairCount <= 3 ? pairCount : (pairCount + 1) / 2;
            int rows = pairCount <= 3 ? 1 : 2;
            float totalH = rows * (cardH + 14.0f) + (rows - 1) * 8.0f;
            float startY = midY - totalH * 0.5f;

            for (int i = 0; i < pairCount; i++) {
                int row = i / perRow;
                int col = i % perRow;
                int colsInRow = (row == rows - 1) ? (pairCount - row * perRow) : perRow;
                float rowW = colsInRow * slotW + (colsInRow - 1) * slotGap;
                float sx = innerX + (innerW - rowW) * 0.5f + col * (slotW + slotGap);
                float sy = startY + row * (cardH + 22.0f);

                CardsState.Pair pair = state.table.get(i);
                boolean targetable = !state.over && !state.youAttack() && !pair.defended()
                        && this.selectedCard >= 0 && state.canDefendWith(i, this.selectedCard);

                if (targetable) {
                    boolean hov = mx >= sx - 3.0f && mx <= sx + cardW + 3.0f && my >= sy - 3.0f && my <= sy + cardH + 3.0f;
                    Render2D.outline(sx - 2.0f, sy - 2.0f, cardW + 4.0f, cardH + 4.0f, 6.0f, hov ? 2.5f : 1.5f, accent);
                    int slotIdx = i;
                    int defCard = this.selectedCard;
                    this.hits.add(new HitBox(sx - 3.0f, sy - 3.0f, cardW + 6.0f, cardH + 6.0f, 0, () -> {
                        if (CardsClient.INSTANCE.defend(slotIdx, defCard)) {
                            Sounds.play("select_category");
                            this.selectedCard = -1;
                        }
                    }));
                }

                this.drawCardFace(pair.attack(), sx, sy, cardW, cardH);
                if (pair.defended()) {
                    this.drawCardFace(pair.defense(), sx + 12.0f, sy + 12.0f, cardW, cardH);
                }
            }
        } else if (!state.over) {
            String hint = state.youAttack() ? I18n.tr("Выберите карту в руке для атаки") : I18n.tr("Ожидание хода соперника...");
            float hw = Fonts.MEDIUM.width(hint, 10.5f);
            Fonts.MEDIUM.draw(hint, innerX + (innerW - hw) * 0.5f, midY - 6.0f, 10.5f, 0x99FFFFFF);
        }

        // Action buttons (Бито / Взять / Перевести) above player hand
        float handH = Math.max(74.0f, Math.min(104.0f, innerH * 0.25f));
        float handW = handH / Card.RATIO;
        float handBaseY = innerY + innerH - handH - 12.0f;
        float controlsY = handBaseY - 34.0f;

        if (!state.over) {
            List<ActionBtn> actions = new ArrayList<ActionBtn>();
            if (state.canDone()) {
                String label = state.taking ? I18n.tr("Пусть берёт") : I18n.tr("Бито");
                actions.add(new ActionBtn(label, COL_GREEN, 0xFF0A0E14, () -> {
                    if (CardsClient.INSTANCE.done()) {
                        Sounds.play("select_category");
                        this.selectedCard = -1;
                    }
                }));
            }
            if (state.canTake()) {
                actions.add(new ActionBtn(I18n.tr("Взять"), COL_AMBER, 0xFF0A0E14, () -> {
                    if (CardsClient.INSTANCE.take()) {
                        Sounds.play("gui_close");
                        this.selectedCard = -1;
                    }
                }));
            }
            if (this.selectedCard >= 0 && state.canTransferWith(this.selectedCard)) {
                int cardToTransfer = this.selectedCard;
                actions.add(new ActionBtn(I18n.tr("Перевести"), accent, 0xFF0A0E14, () -> {
                    if (CardsClient.INSTANCE.transfer(cardToTransfer)) {
                        Sounds.play("select_category");
                        this.selectedCard = -1;
                    }
                }));
            }
            if (!actions.isEmpty()) {
                float btnW = 104.0f;
                float gap = 10.0f;
                float totalBtnW = actions.size() * btnW + (actions.size() - 1) * gap;
                float bx = innerX + (innerW - totalBtnW) * 0.5f;
                for (ActionBtn a : actions) {
                    this.drawButton(bx, controlsY, btnW, 24.0f, a.label, a.bg, a.fg, mx, my, a.action);
                    bx += btnW + gap;
                }
            }
        }

        // Emote strip at bottom-left
        float emoteY = innerY + innerH - 26.0f;
        float emoteX = innerX + 6.0f;
        for (int i = 0; i < EMOTE_LABELS.length; i++) {
            int emoteIdx = i;
            this.drawButton(emoteX + i * 28.0f, emoteY, 24.0f, 20.0f, EMOTE_LABELS[i], 0x550A1511, COL_TEXT, mx, my, () -> {
                if (CardsClient.INSTANCE.emote(emoteIdx)) {
                    this.activeEmoteText = EMOTE_LABELS[emoteIdx];
                    this.activeEmoteFromYou = true;
                    this.activeEmoteUntilMs = System.currentTimeMillis() + 2600L;
                }
            });
        }

        // Player sorted hand fan
        List<Integer> sortedHand = new ArrayList<Integer>(state.hand);
        sortedHand.sort(Comparator.comparingInt(c -> Card.sortValue(c, state.trumpSuit)));

        int n = sortedHand.size();
        if (n > 0) {
            float maxRowW = Math.max(handW, innerW - 360.0f);
            float step = n <= 1 ? 0.0f : Math.min(handW * 0.74f, (maxRowW - handW) / (float)(n - 1));
            float totalRowW = handW + step * Math.max(0, n - 1);
            float startX = innerX + (innerW - totalRowW) * 0.5f;

            // Find top-most hovered card (iterate right-to-left because rightmost overlaps left)
            int hoveredIdx = -1;
            for (int i = n - 1; i >= 0; i--) {
                float cx = startX + i * step;
                float cy = handBaseY - (sortedHand.get(i) == this.selectedCard ? 12.0f : 0.0f);
                if (mx >= cx && mx <= cx + handW && my >= cy - 12.0f && my <= cy + handH) {
                    hoveredIdx = i;
                    break;
                }
            }

            for (int i = 0; i < n; i++) {
                int card = sortedHand.get(i);
                boolean playable = this.isCardPlayable(state, card);
                boolean selected = card == this.selectedCard;
                boolean hovered = i == hoveredIdx;
                float lift = selected ? 14.0f : (hovered && playable ? 10.0f : (hovered ? 4.0f : 0.0f));
                float cx = startX + i * step;
                float cy = handBaseY - lift;

                this.drawCardFace(card, cx, cy, handW, handH, playable || state.over ? 0xFFFFFFFF : 0xB8CCCCCC);
                if (selected) {
                    Render2D.outline(cx - 1.5f, cy - 1.5f, handW + 3.0f, handH + 3.0f, 5.0f, 2.0f, accent);
                } else if (playable && hovered) {
                    Render2D.outline(cx - 1.0f, cy - 1.0f, handW + 2.0f, handH + 2.0f, 5.0f, 1.5f, MenuTheme.fade(accent, 0.85f));
                }

                float hitW = (i == n - 1) ? handW : Math.min(handW, Math.max(step, 14.0f));
                if (playable) {
                    int clickedCard = card;
                    this.hits.add(new HitBox(cx, cy, hitW, handH, 0, () -> this.handleCardLeftClick(state, clickedCard)));
                    if (state.canTransferWith(clickedCard)) {
                        this.hits.add(new HitBox(cx, cy, hitW, handH, 1, () -> {
                            if (CardsClient.INSTANCE.transfer(clickedCard)) {
                                Sounds.play("select_category");
                                this.selectedCard = -1;
                            }
                        }));
                    }
                }
            }
        }

        // Active emote speech bubble
        if (this.activeEmoteText != null && now < this.activeEmoteUntilMs) {
            float ew = Fonts.BOLD.width(this.activeEmoteText, 14.0f) + 22.0f;
            float ex = innerX + (innerW - ew) * 0.5f;
            float ey = this.activeEmoteFromYou ? handBaseY - 58.0f : innerY + topH + 14.0f;
            Render2D.rect(ex, ey, ew, 26.0f, 13.0f, 0xEE111824);
            Render2D.outline(ex, ey, ew, 26.0f, 13.0f, 1.2f, accent);
            Fonts.BOLD.draw(this.activeEmoteText, ex + 11.0f, ey + 6.0f, 14.0f, COL_TEXT);
        }

        // Game Over overlay card
        if (state.over) {
            float ow = 260.0f;
            float oh = 104.0f;
            float ox = innerX + (innerW - ow) * 0.5f;
            float oy = midY - oh * 0.5f;
            Render2D.rect(ox, oy, ow, oh, 12.0f, 0xEE0F141D);
            Render2D.outline(ox, oy, ow, oh, 12.0f, 1.5f, phaseColor);

            String title = state.draw ? I18n.tr("Ничья!") : (state.youWon() ? I18n.tr("Победа!") : I18n.tr("Поражение"));
            float tw = Fonts.BOLD.width(title, 16.0f);
            Fonts.BOLD.draw(title, ox + (ow - tw) * 0.5f, oy + 14.0f, 16.0f, phaseColor);

            String sub = I18n.tr("Счёт: ") + state.scoreYou + " : " + state.scoreOpponent;
            float sw = Fonts.MEDIUM.width(sub, 10.0f);
            Fonts.MEDIUM.draw(sub, ox + (ow - sw) * 0.5f, oy + 38.0f, 10.0f, COL_MUTED);

            float bw = 112.0f;
            float by = oy + oh - 34.0f;
            String rematchLabel = this.rematchSent && !CardsClient.INSTANCE.isLocalGame()
                    ? I18n.tr("Ожидание...")
                    : I18n.tr("Реванш");
            this.drawButton(ox + 14.0f, by, bw, 24.0f, rematchLabel, accent, 0xFF0A0E14, mx, my, () -> {
                if (CardsClient.INSTANCE.rematch()) {
                    Sounds.play("select_category");
                    this.rematchSent = true;
                }
            });
            this.drawButton(ox + ow - 14.0f - bw, by, bw, 24.0f, I18n.tr("В лобби"), 0x33FFFFFF, COL_TEXT, mx, my, () -> {
                Sounds.play("gui_close");
                CardsClient.INSTANCE.leaveRoom();
            });
        }
    }

    private void handleCardLeftClick(CardsState state, int card) {
        if (state.canAttackWith(card)) {
            if (CardsClient.INSTANCE.attack(card)) {
                Sounds.play("select_category");
                this.selectedCard = -1;
            }
            return;
        }
        if (!state.youAttack()) {
            int firstValidSlot = -1;
            int validCount = 0;
            for (int i = 0; i < state.table.size(); i++) {
                if (state.canDefendWith(i, card)) {
                    if (firstValidSlot < 0) {
                        firstValidSlot = i;
                    }
                    validCount++;
                }
            }
            if (validCount == 1) {
                if (CardsClient.INSTANCE.defend(firstValidSlot, card)) {
                    Sounds.play("select_category");
                    this.selectedCard = -1;
                }
                return;
            }
            if (validCount > 1) {
                if (this.selectedCard == card) {
                    if (CardsClient.INSTANCE.defend(firstValidSlot, card)) {
                        Sounds.play("select_category");
                        this.selectedCard = -1;
                    }
                } else {
                    this.selectedCard = card;
                    Sounds.play("select_category");
                }
                return;
            }
            if (state.canTransferWith(card)) {
                if (CardsClient.INSTANCE.transfer(card)) {
                    Sounds.play("select_category");
                    this.selectedCard = -1;
                }
            }
        }
    }

    private boolean isCardPlayable(CardsState state, int card) {
        if (state.over) {
            return false;
        }
        return state.canAttackWith(card) || state.canDefendSomething(card) || state.canTransferWith(card);
    }

    private String phaseLabel(CardsState state) {
        if (state.over) {
            return state.draw ? I18n.tr("Партия завершена — Ничья")
                    : (state.youWon() ? I18n.tr("Партия завершена — Победа") : I18n.tr("Партия завершена — Поражение"));
        }
        if (state.taking) {
            return state.youAttack() ? I18n.tr("Соперник берёт — можно подкинуть") : I18n.tr("Вы берёте карты...");
        }
        if (state.youAttack()) {
            return state.undefended() > 0 ? I18n.tr("Соперник отбивается...") : I18n.tr("Ваш ход — атака");
        }
        return state.undefended() > 0 ? I18n.tr("Ваш ход — защита") : I18n.tr("Ход соперника...");
    }

    private void renderNoticeToast(float screenW, float panelY, long now) {
        float tw = Fonts.MEDIUM.width(this.noticeText, 10.0f) + 26.0f;
        float tx = (screenW - tw) * 0.5f;
        float ty = Math.max(8.0f, panelY - 26.0f);
        int border = "error".equalsIgnoreCase(this.noticeLevel) ? COL_RED : MenuTheme.accent(255.0f, 1.0f);
        Render2D.rect(tx, ty, tw, 22.0f, 11.0f, 0xEE10151E);
        Render2D.outline(tx, ty, tw, 22.0f, 11.0f, 1.0f, border);
        Fonts.MEDIUM.draw(this.noticeText, tx + 13.0f, ty + 5.5f, 10.0f, COL_TEXT);
    }

    private void drawCardFace(int card, float x, float y, float w, float h) {
        this.drawCardFace(card, x, y, w, h, 0xFFFFFFFF);
    }

    private void drawCardFace(int card, float x, float y, float w, float h, int color) {
        if (!Card.isValid(card)) {
            this.drawCardBack(x, y, w, h);
            return;
        }
        Render2D.imageUv(
                Card.ATLAS, x, y, w, h, 4.0f, 0.7f,
                Card.u0(card), Card.v0(card),
                Card.u1(card), Card.v1(card),
                color
        );
    }

    private void drawCardBack(float x, float y, float w, float h) {
        Render2D.imageUv(
                Card.ATLAS, x, y, w, h, 4.0f, 0.7f,
                Card.backU0(), Card.backV0(),
                Card.backU1(), Card.backV1(),
                0xFFFFFFFF
        );
    }

    private void drawAvatar(String id, String avatarUrl, float x, float y, float size) {
        String tex = CardsAvatars.texture(id, avatarUrl);
        if (tex != null && Render2D.imageReady(tex)) {
            Render2D.image(tex, x, y, size, size * 0.5f);
        } else {
            Render2D.rect(x, y, size, size, size * 0.5f, 0x33FFFFFF);
            String initial = (id != null && !id.isEmpty()) ? id.substring(0, 1).toUpperCase() : "?";
            float iw = Fonts.BOLD.width(initial, size * 0.48f);
            Fonts.BOLD.draw(initial, x + (size - iw) * 0.5f, y + size * 0.25f, size * 0.48f, COL_TEXT);
        }
    }

    private void drawButton(float x, float y, float w, float h, String label, int bg, int fg, float mx, float my, Runnable onClick) {
        boolean hovered = mx >= x && mx <= x + w && my >= y && my <= y + h;
        int fill = hovered ? MenuTheme.mix(bg, 0xFFFFFFFF, 0.14f) : bg;
        Render2D.rect(x, y, w, h, 7.0f, fill);
        if (hovered) {
            Render2D.outline(x, y, w, h, 7.0f, 1.0f, 0x55FFFFFF);
        }
        float lw = Fonts.SEMIBOLD.width(label, 9.5f);
        Fonts.SEMIBOLD.draw(label, x + (w - lw) * 0.5f, y + (h - 9.5f) * 0.5f - 0.5f, 9.5f, fg);
        this.hits.add(new HitBox(x, y, w, h, 0, onClick));
    }

    private String truncate(String s, float maxW, float size) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        if (Fonts.SEMIBOLD.width(s, size) <= maxW) {
            return s;
        }
        String out = s;
        while (out.length() > 1 && Fonts.SEMIBOLD.width(out + "...", size) > maxW) {
            out = out.substring(0, out.length() - 1);
        }
        return out + "...";
    }

    @Override
    public boolean mouseClicked(@NotNull Click event, boolean doubleClick) {
        float mx = Position.Companion.mouseX();
        float my = Position.Companion.mouseY();
        int button = event.button();
        for (int i = this.hits.size() - 1; i >= 0; i--) {
            HitBox hb = this.hits.get(i);
            if (hb.button == button && mx >= hb.x && mx <= hb.x + hb.w && my >= hb.y && my <= hb.y + hb.h) {
                hb.onClick.run();
                return true;
            }
        }
        if (button == 0 && this.selectedCard >= 0) {
            this.selectedCard = -1;
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (CardsClient.INSTANCE.state() == null) {
            this.lobbyScroll = Math.max(0.0f, this.lobbyScroll - (float)vertical * 24.0f);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(@NotNull KeyInput event) {
        if (event.key() == 256) {
            Sounds.play("gui_close");
            this.close();
            return true;
        }
        return super.keyPressed(event);
    }

    private static final class HitBox {
        final float x;
        final float y;
        final float w;
        final float h;
        final int button;
        final Runnable onClick;

        HitBox(float x, float y, float w, float h, int button, Runnable onClick) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.button = button;
            this.onClick = onClick;
        }
    }

    private static final class ActionBtn {
        final String label;
        final int bg;
        final int fg;
        final Runnable action;

        ActionBtn(String label, int bg, int fg, Runnable action) {
            this.label = label;
            this.bg = bg;
            this.fg = fg;
            this.action = action;
        }
    }

    public static final class Companion {
        private Companion() {
        }

        public /* synthetic */ Companion(DefaultConstructorMarker m) {
            this();
        }

        public void open() {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc == null) {
                return;
            }
            if (mc.isOnThread()) {
                mc.setScreen(new CardsScreen());
            } else {
                mc.execute(() -> mc.setScreen(new CardsScreen()));
            }
        }
    }
}

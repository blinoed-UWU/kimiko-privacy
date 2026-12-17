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
    private static final String[] EMOTE_LABELS = new String[]{"A", "+1", "-1", "GG", ":(", "ХА"};
    private static final int EMOTE_HEART_INDEX = 0;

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
    private float lobbyMaxScroll;
    private float inviteScroll;
    private float inviteMaxScroll;
    private float leftColX;
    private float leftColY;
    private float leftColW;
    private float leftColH;
    private long lastNoticeAt;
    private String noticeText;
    private String noticeLevel = "info";
    private long noticeUntilMs;
    private long lastEmoteAt;
    private int yourEmoteIdx = -1;
    private long yourEmoteUntilMs;
    private int oppEmoteIdx = -1;
    private long oppEmoteUntilMs;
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

        float panelW = Math.min(w - 24.0f, Math.max(540.0f, w * 0.84f));
        float panelH = Math.min(h - 24.0f, Math.max(360.0f, h * 0.86f));
        panelW = Math.max(280.0f, panelW);
        panelH = Math.max(200.0f, panelH);
        float px = (w - panelW) * 0.5f;
        float py = (h - panelH) * 0.5f;

        if (state == null) {
            this.selectedCard = -1;
            this.rematchSent = false;
            this.lastGameSeq = -1L;
            this.renderLobby(graphics, px, py, panelW, panelH, mx, my);
        } else {
            if (state.seq != this.lastGameSeq) {
                this.lastGameSeq = state.seq;
                if (!state.over) {
                    this.rematchSent = false;
                }
                if (this.selectedCard >= 0 && (!state.hand.contains(this.selectedCard) || !this.isCardPlayable(state, this.selectedCard))) {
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
            boolean fromYou = state != null && state.you.equals(e.from());
            if (fromYou) {
                this.yourEmoteIdx = idx;
                this.yourEmoteUntilMs = now + 2600L;
            } else {
                this.oppEmoteIdx = idx;
                this.oppEmoteUntilMs = now + 2600L;
            }
        }
    }

    private void renderLobby(DrawContext graphics, float px, float py, float pw, float ph, float mx, float my) {
        int accent = MenuTheme.accent(255.0f, 1.0f);
        Render2D.rect(px, py, pw, ph, 14.0f, COL_PANEL);
        Render2D.outline(px, py, pw, ph, 14.0f, 1.0f, COL_BORDER);

        boolean compact = pw < 520.0f;
        float pad = compact ? 12.0f : 18.0f;
        float topY = py + pad;

        float closeW = compact ? 58.0f : 68.0f;
        float closeH = 22.0f;
        float closeX = px + pw - pad - closeW;
        this.drawButton(closeX, topY - 1.0f, closeW, closeH, I18n.tr("Закрыть"), 0x33FFFFFF, COL_TEXT, mx, my, () -> {
            Sounds.play("gui_close");
            this.close();
        });

        String botLabel = I18n.tr("Играть с ботом");
        float botW = Math.min(compact ? 118.0f : 148.0f, Math.max(96.0f, Fonts.SEMIBOLD.width(botLabel, compact ? 8.5f : 9.5f) + 20.0f));
        float botX = closeX - 8.0f - botW;
        this.drawButton(botX, topY - 1.0f, botW, closeH, botLabel, accent, 0xFF0A0E14, mx, my, () -> {
            Sounds.play("select_category");
            CardsClient.INSTANCE.startLocalGame();
        });

        float titleSize = compact ? 13.0f : 16.0f;
        String title = I18n.tr("Подкидной дурак");
        float maxHeaderRight = botX - 10.0f;

        boolean online = CardsClient.INSTANCE.isConnected();
        String statusText = online ? I18n.tr("Онлайн") : I18n.tr("Оффлайн режим");
        int statusColor = online ? COL_GREEN : COL_AMBER;
        float statusFont = compact ? 8.5f : 9.5f;
        float statusW = Fonts.MEDIUM.width(statusText, statusFont) + 20.0f;

        float maxTitleW = Math.max(60.0f, maxHeaderRight - (px + pad) - statusW - 10.0f);
        String drawnTitle = this.truncate(title, maxTitleW, titleSize, Fonts.BOLD);
        float titleW = Fonts.BOLD.width(drawnTitle, titleSize);
        Fonts.BOLD.draw(drawnTitle, px + pad, topY + (compact ? 2.0f : 0.0f), titleSize, COL_TEXT);

        float badgeX = px + pad + titleW + 10.0f;
        if (badgeX + statusW <= maxHeaderRight + 2.0f) {
            Render2D.rect(badgeX, topY + 1.0f, statusW, 18.0f, 9.0f, MenuTheme.fade(statusColor, 0.22f));
            Render2D.circle(badgeX + 8.0f, topY + 10.0f, 3.0f, statusColor);
            Fonts.MEDIUM.draw(statusText, badgeX + 14.0f, topY + 4.5f, statusFont, statusColor);
        }

        float bodyY = topY + 30.0f;
        float bodyH = Math.max(80.0f, ph - (bodyY - py) - pad);
        float colGap = compact ? 10.0f : 14.0f;
        float leftW = (pw - pad * 2.0f - colGap) * 0.44f;
        float rightW = (pw - pad * 2.0f - colGap) - leftW;
        float leftX = px + pad;
        float rightX = leftX + leftW + colGap;

        this.leftColX = leftX;
        this.leftColY = bodyY;
        this.leftColW = leftW;
        this.leftColH = bodyH;

        // Left column: Incoming invites + quick rules
        Render2D.rect(leftX, bodyY, leftW, bodyH, 10.0f, COL_PANEL_ALT);
        Render2D.outline(leftX, bodyY, leftW, bodyH, 10.0f, 1.0f, 0x22FFFFFF);
        Fonts.SEMIBOLD.draw(I18n.tr("Приглашения"), leftX + 12.0f, bodyY + 10.0f, 11.5f, COL_TEXT);

        boolean showTips = bodyH >= 150.0f;
        float tipH = showTips ? 64.0f : 0.0f;
        float invListTop = bodyY + 30.0f;
        float invListBottom = showTips ? (bodyY + bodyH - tipH - 16.0f) : (bodyY + bodyH - 10.0f);
        float invListH = Math.max(24.0f, invListBottom - invListTop);

        List<CardsInvite> invites = CardsClient.INSTANCE.invites();
        float invRowH = 38.0f;
        float invTotalH = invites.size() * (invRowH + 6.0f);
        this.inviteMaxScroll = Math.max(0.0f, invTotalH - invListH);
        this.inviteScroll = Math.max(0.0f, Math.min(this.inviteMaxScroll, this.inviteScroll));

        Render2D.pushScissor(graphics, leftX + 6.0f, invListTop, leftW - 12.0f, invListH);
        try {
            if (invites.isEmpty()) {
                this.drawWrapped(I18n.tr("Входящих приглашений нет"), leftX + 12.0f, invListTop + 2.0f, leftW - 24.0f, 9.5f, 12.0f, COL_MUTED, 3);
            } else {
                float iy = invListTop - this.inviteScroll;
                for (CardsInvite inv : invites) {
                    if (iy + invRowH >= invListTop && iy <= invListBottom) {
                        Render2D.rect(leftX + 10.0f, iy, leftW - 20.0f, invRowH, 8.0f, 0x22FFFFFF);
                        this.drawAvatar(inv.fromId(), inv.fromAvatar(), inv.fromName(), leftX + 16.0f, iy + 6.0f, 26.0f);

                        float btnH = 20.0f;
                        float decW = 22.0f;
                        float accW = Math.min(64.0f, Math.max(46.0f, leftW * 0.28f));
                        float decX = leftX + leftW - 14.0f - decW;
                        float accX = decX - 5.0f - accW;
                        float nameMaxW = Math.max(18.0f, accX - (leftX + 48.0f) - 4.0f);
                        Fonts.SEMIBOLD.draw(this.truncate(inv.fromName(), nameMaxW, 9.5f), leftX + 48.0f, iy + 13.5f, 9.5f, COL_TEXT);

                        String inviteId = inv.id();
                        boolean rowInClip = my >= invListTop && my <= invListBottom;
                        this.drawClippedButton(accX, iy + 9.0f, accW, btnH, I18n.tr("Принять"), COL_GREEN, 0xFF0A0E14, mx, my, invListTop, invListBottom, rowInClip, () -> {
                            Sounds.play("select_category");
                            CardsClient.INSTANCE.respondInvite(inviteId, true);
                        });
                        this.drawClippedButton(decX, iy + 9.0f, decW, btnH, "X", COL_RED, COL_TEXT, mx, my, invListTop, invListBottom, rowInClip, () -> {
                            Sounds.play("gui_close");
                            CardsClient.INSTANCE.respondInvite(inviteId, false);
                        });
                    }
                    iy += invRowH + 6.0f;
                }
            }
        } finally {
            Render2D.popScissor(graphics);
        }

        if (this.inviteMaxScroll > 0.5f) {
            float trackX = leftX + leftW - 5.0f;
            float ratio = Math.max(0.15f, invListH / Math.max(1.0f, invTotalH));
            float thumbH = Math.max(16.0f, invListH * ratio);
            float thumbY = invListTop + (invListH - thumbH) * (this.inviteScroll / this.inviteMaxScroll);
            Render2D.rect(trackX, invListTop, 2.5f, invListH, 1.25f, 0x22FFFFFF);
            Render2D.rect(trackX, thumbY, 2.5f, thumbH, 1.25f, 0x77FFFFFF);
        }

        // Quick hint footer inside left card
        if (showTips) {
            float tipY = bodyY + bodyH - tipH - 10.0f;
            Render2D.rect(leftX + 10.0f, tipY, leftW - 20.0f, tipH, 8.0f, 0x16FFFFFF);
            float tipMaxW = leftW - 32.0f;
            Fonts.SEMIBOLD.draw(this.truncate(I18n.tr("Управление"), tipMaxW, 9.5f), leftX + 16.0f, tipY + 8.0f, 9.5f, accent);
            Fonts.REGULAR.draw(this.truncate(I18n.tr("ЛКМ — атака / защита по карте"), tipMaxW, 8.5f, Fonts.REGULAR), leftX + 16.0f, tipY + 23.0f, 8.5f, COL_MUTED);
            Fonts.REGULAR.draw(this.truncate(I18n.tr("ПКМ — перевод картой того же ранга"), tipMaxW, 8.5f, Fonts.REGULAR), leftX + 16.0f, tipY + 36.0f, 8.5f, COL_MUTED);
            Fonts.REGULAR.draw(this.truncate(I18n.tr("ESC — закрыть стол"), tipMaxW, 8.5f, Fonts.REGULAR), leftX + 16.0f, tipY + 49.0f, 8.5f, COL_MUTED);
        }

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
        float listH = Math.max(24.0f, bodyH - 42.0f);
        float listBottom = listTop + listH;
        float rowH = 38.0f;
        float totalH = others.size() * (rowH + 6.0f);
        this.lobbyMaxScroll = Math.max(0.0f, totalH - listH);
        this.lobbyScroll = Math.max(0.0f, Math.min(this.lobbyMaxScroll, this.lobbyScroll));

        Render2D.pushScissor(graphics, rightX + 6.0f, listTop, rightW - 12.0f, listH);
        try {
            if (others.isEmpty()) {
                String emptyMsg = online
                        ? I18n.tr("Сейчас рядом нет свободных игроков. Нажмите «Играть с ботом»!")
                        : I18n.tr("Сервер карт недоступен — доступна игра с ботом.");
                this.drawWrapped(emptyMsg, rightX + 12.0f, listTop + 4.0f, rightW - 24.0f, 9.5f, 13.0f, COL_MUTED, 5);
            } else {
                float ry = listTop - this.lobbyScroll;
                boolean listHovered = mx >= rightX && mx <= rightX + rightW && my >= listTop && my <= listBottom;
                for (CardsUser u : others) {
                    if (ry + rowH >= listTop && ry <= listBottom) {
                        Render2D.rect(rightX + 10.0f, ry, rightW - 20.0f, rowH, 8.0f, 0x1AFFFFFF);
                        this.drawAvatar(u.id(), u.avatar(), u.name(), rightX + 16.0f, ry + 6.0f, 26.0f);
                        float invW = Math.min(84.0f, Math.max(60.0f, rightW * 0.30f));
                        float nameMaxW = Math.max(24.0f, rightW - (u.inGame() ? 66.0f : (invW + 72.0f)));
                        Fonts.SEMIBOLD.draw(this.truncate(u.name(), nameMaxW, 10.0f), rightX + 48.0f, ry + 7.0f, 10.0f, COL_TEXT);
                        Fonts.REGULAR.draw(u.inGame() ? I18n.tr("В партии") : I18n.tr("Свободен"), rightX + 48.0f, ry + 21.0f, 8.5f, u.inGame() ? COL_AMBER : COL_GREEN);

                        if (!u.inGame()) {
                            String targetId = u.id();
                            String targetName = u.name();
                            this.drawClippedButton(rightX + rightW - 16.0f - invW, ry + 9.0f, invW, 20.0f, I18n.tr("Пригласить"), accent, 0xFF0A0E14, mx, my, listTop, listBottom, listHovered, () -> {
                                if (CardsClient.INSTANCE.invite(targetId)) {
                                    Sounds.play("select_category");
                                    this.noticeText = I18n.tr("Приглашение отправлено: ") + targetName;
                                    this.noticeLevel = "info";
                                    this.noticeUntilMs = System.currentTimeMillis() + 2600L;
                                } else {
                                    Sounds.play("gui_close");
                                    this.noticeText = I18n.tr("Не удалось отправить приглашение");
                                    this.noticeLevel = "error";
                                    this.noticeUntilMs = System.currentTimeMillis() + 2600L;
                                }
                            });
                        }
                    }
                    ry += rowH + 6.0f;
                }
            }
        } finally {
            Render2D.popScissor(graphics);
        }

        if (this.lobbyMaxScroll > 0.5f) {
            float trackX = rightX + rightW - 5.0f;
            float ratio = Math.max(0.15f, listH / Math.max(1.0f, totalH));
            float thumbH = Math.max(16.0f, listH * ratio);
            float thumbY = listTop + (listH - thumbH) * (this.lobbyScroll / this.lobbyMaxScroll);
            Render2D.rect(trackX, listTop, 2.5f, listH, 1.25f, 0x22FFFFFF);
            Render2D.rect(trackX, thumbY, 2.5f, thumbH, 1.25f, 0x77FFFFFF);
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
        float topH = Math.min(44.0f, Math.max(32.0f, innerH * 0.12f));
        Render2D.rect(innerX, innerY, innerW, topH, 10.0f, 0x990A1511);

        // Leave button on top-right
        float leaveW = Math.min(74.0f, Math.max(54.0f, innerW * 0.14f));
        float leaveH = Math.min(22.0f, topH - 10.0f);
        float leaveX = innerX + innerW - leaveW - 8.0f;
        this.drawButton(leaveX, innerY + (topH - leaveH) * 0.5f, leaveW, leaveH, I18n.tr("Выйти"), 0x44E74C3C, COL_TEXT, mx, my, () -> {
            Sounds.play("gui_close");
            CardsClient.INSTANCE.leaveRoom();
        });

        // Turn status pill centered in top bar (clamped so it doesn't collide with opponent info or leave button)
        String phaseText = this.phaseLabel(state);
        int phaseColor = state.over ? (state.youWon() ? COL_GREEN : (state.draw ? COL_AMBER : COL_RED))
                : (state.yourClock() ? accent : COL_MUTED);
        float phaseFont = innerW < 460.0f ? 8.5f : 10.0f;
        float maxPhasePillW = Math.max(80.0f, innerW * 0.44f);
        String drawnPhase = this.truncate(phaseText, maxPhasePillW - 18.0f, phaseFont);
        float phaseW = Fonts.SEMIBOLD.width(drawnPhase, phaseFont) + 20.0f;
        float phaseX = innerX + (innerW - phaseW) * 0.5f;
        if (phaseX + phaseW > leaveX - 6.0f) {
            phaseX = Math.max(innerX + 120.0f, leaveX - 6.0f - phaseW);
        }
        float phaseH = Math.min(22.0f, topH - 10.0f);
        float phaseY = innerY + (topH - phaseH) * 0.5f;
        Render2D.rect(phaseX, phaseY, phaseW, phaseH, phaseH * 0.5f, MenuTheme.fade(phaseColor, 0.22f));
        Fonts.SEMIBOLD.draw(drawnPhase, phaseX + (phaseW - Fonts.SEMIBOLD.width(drawnPhase, phaseFont)) * 0.5f, phaseY + (phaseH - phaseFont) * 0.5f - 0.5f, phaseFont, phaseColor);

        float avSize = Math.min(28.0f, topH - 10.0f);
        this.drawAvatar(state.opponentId, state.opponentAvatar, state.opponentName, innerX + 8.0f, innerY + (topH - avSize) * 0.5f, avSize);
        if (!state.opponentOnline) {
            Render2D.circle(innerX + 8.0f + avSize - 3.0f, innerY + (topH - avSize) * 0.5f + avSize - 3.0f, 3.5f, COL_RED);
        }

        float infoX = innerX + 12.0f + avSize;
        float infoMaxW = Math.max(32.0f, phaseX - infoX - 8.0f);
        String oppLabel = state.opponentName.isEmpty() ? I18n.tr("Соперник") : state.opponentName;
        if (!state.opponentOnline) {
            oppLabel = oppLabel + " (" + I18n.tr("оффлайн") + ")";
        }
        float oppNameFont = topH < 38.0f ? 9.0f : 10.5f;
        Fonts.SEMIBOLD.draw(this.truncate(oppLabel, infoMaxW, oppNameFont), infoX, innerY + (topH < 38.0f ? 5.0f : 8.0f), oppNameFont, COL_TEXT);
        String scoreStr = I18n.tr("Счёт") + " " + state.scoreYou + " : " + state.scoreOpponent + " • " + I18n.tr("Карт: ") + state.opponentCards;
        float scoreFont = topH < 38.0f ? 7.5f : 8.5f;
        Fonts.REGULAR.draw(this.truncate(scoreStr, infoMaxW, scoreFont, Fonts.REGULAR), infoX, innerY + (topH < 38.0f ? 18.0f : 23.0f), scoreFont, COL_MUTED);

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

        // Opponent card backs row
        float oppCardH = Math.max(24.0f, Math.min(54.0f, innerH * 0.12f));
        float oppCardW = oppCardH / Card.RATIO;
        float oppRowY = innerY + topH + 9.0f;
        int oppVis = Math.min(state.opponentCards, 18);
        if (oppVis > 0) {
            float maxOppRowW = Math.max(oppCardW, innerW * 0.48f);
            float step = oppVis <= 1 ? 0.0f : Math.min(oppCardW * 0.52f, (maxOppRowW - oppCardW) / (float)(oppVis - 1));
            float rowW = oppCardW + step * Math.max(0, oppVis - 1);
            float ox = innerX + (innerW - rowW) * 0.5f;
            for (int i = 0; i < oppVis; i++) {
                this.drawCardBack(ox + i * step, oppRowY, oppCardW, oppCardH);
            }
        }

        // Bottom hand & action button vertical budget
        float handH = Math.max(44.0f, Math.min(104.0f, innerH * 0.23f));
        float handW = handH / Card.RATIO;
        float handBaseY = innerY + innerH - handH - 10.0f;
        float controlsH = innerH < 240.0f ? 20.0f : 24.0f;
        float controlsY = handBaseY - controlsH - 10.0f;

        // Center battle zone vertical bounds (guaranteed non-overlapping with opp cards and controls)
        float battleTop = oppRowY + oppCardH + 8.0f;
        float battleBottom = controlsY - 8.0f;
        float battleAvailH = Math.max(48.0f, battleBottom - battleTop);
        float midY = (battleTop + battleBottom) * 0.5f;

        // Deck & Discard card size
        float sideCardH = Math.max(40.0f, Math.min(90.0f, Math.min(battleAvailH * 0.72f, innerW * 0.14f)));
        float sideCardW = sideCardH / Card.RATIO;

        // Left side: Deck + Trump card / suit emblem
        float deckX = innerX + Math.min(22.0f, innerW * 0.03f);
        float deckY = midY - sideCardH * 0.5f;
        if (state.deckCount > 0) {
            if (Card.isValid(state.trumpCard)) {
                float tx = state.deckCount > 1 ? (deckX + sideCardW * 0.35f) : deckX;
                float ty = deckY;
                Render2D.imageUv(
                        Card.ATLAS, tx, ty, sideCardW, sideCardH, 4.0f, 0.7f,
                        Card.u0(state.trumpCard), Card.v0(state.trumpCard),
                        Card.u1(state.trumpCard), Card.v1(state.trumpCard),
                        0xFFFFFFFF, 90.0f, tx + sideCardW * 0.5f, ty + sideCardH * 0.5f
                );
            }
            if (state.deckCount > 1) {
                this.drawCardBack(deckX, deckY, sideCardW, sideCardH);
            }
            String deckLabel = String.valueOf(state.deckCount);
            float dlW = Fonts.BOLD.width(deckLabel, 10.5f) + 12.0f;
            Render2D.rect(deckX + (sideCardW - dlW) * 0.5f, deckY + sideCardH + 5.0f, dlW, 15.0f, 7.5f, 0xAA0A1511);
            Fonts.BOLD.draw(deckLabel, deckX + (sideCardW - dlW) * 0.5f + 6.0f, deckY + sideCardH + 8.0f, 10.5f, COL_TEXT);
        } else if (state.trumpSuit >= 0 && state.trumpSuit < 4) {
            float embSize = sideCardW * 0.72f;
            float ex = deckX + (sideCardW - embSize) * 0.5f;
            float ey = midY - embSize * 0.5f;
            Render2D.imageUv(
                    Card.ATLAS, ex, ey, embSize, embSize, 4.0f, 0.7f,
                    Card.emblemU0(), Card.emblemV0(state.trumpSuit),
                    Card.emblemU1(), Card.emblemV1(state.trumpSuit),
                    0xAAFFFFFF
            );
            String suitTxt = I18n.tr(Card.suitName(state.trumpSuit));
            float sw = Fonts.MEDIUM.width(suitTxt, 8.5f);
            Fonts.MEDIUM.draw(suitTxt, deckX + (sideCardW - sw) * 0.5f, ey + embSize + 6.0f, 8.5f, COL_MUTED);
        }

        // Right side: Discard pile
        float discX = innerX + innerW - sideCardW - Math.min(22.0f, innerW * 0.03f);
        float discY = midY - sideCardH * 0.5f;
        if (state.discardCount > 0) {
            this.drawCardBack(discX - 3.0f, discY + 2.0f, sideCardW, sideCardH);
            this.drawCardBack(discX, discY, sideCardW, sideCardH);
            String discLabel = I18n.tr("Бито: ") + state.discardCount;
            float dw = Fonts.MEDIUM.width(discLabel, 8.5f);
            Fonts.MEDIUM.draw(discLabel, discX + (sideCardW - dw) * 0.5f, discY + sideCardH + 6.0f, 8.5f, COL_MUTED);
        }

        // Center battle table pairs (up to 6), scaled to fit both height and width between deck & discard
        float centerLeft = deckX + sideCardW * 0.85f + sideCardH * 0.5f + 10.0f;
        float centerRight = discX - 10.0f;
        float centerAvailW = Math.max(100.0f, centerRight - centerLeft);
        float centerMidX = (centerLeft + centerRight) * 0.5f;

        int pairCount = state.table.size();
        if (pairCount > 0) {
            int perRow = pairCount <= 3 ? pairCount : (pairCount + 1) / 2;
            int rows = pairCount <= 3 ? 1 : 2;
            float rowGap = 6.0f;
            float slotGap = 8.0f;

            float maxCardHByHeight = rows == 1
                    ? (battleAvailH / 1.15f)
                    : ((battleAvailH - rowGap) / 2.30f);
            float maxCardWByWidth = (centerAvailW - (perRow - 1) * slotGap) / (perRow * 1.18f);
            float cardH = Math.max(32.0f, Math.min(92.0f, Math.min(maxCardHByHeight, maxCardWByWidth * Card.RATIO)));
            float cardW = cardH / Card.RATIO;
            float defOff = Math.max(6.0f, Math.min(12.0f, cardH * 0.14f));
            float slotW = cardW + defOff + 4.0f;
            float slotH = cardH + defOff;
            float totalH = rows * slotH + (rows - 1) * rowGap;
            float startY = midY - totalH * 0.5f;

            for (int i = 0; i < pairCount; i++) {
                int row = i / perRow;
                int col = i % perRow;
                int colsInRow = (row == rows - 1) ? (pairCount - row * perRow) : perRow;
                float rowW = colsInRow * slotW + (colsInRow - 1) * slotGap;
                float sx = centerMidX - rowW * 0.5f + col * (slotW + slotGap);
                float sy = startY + row * (slotH + rowGap);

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
                    this.drawCardFace(pair.defense(), sx + defOff, sy + defOff, cardW, cardH);
                }
            }
        } else if (!state.over) {
            String hint = state.youAttack() ? I18n.tr("Выберите карту в руке для атаки") : I18n.tr("Ожидание хода соперника...");
            float hintSize = innerW < 460.0f ? 9.0f : 10.5f;
            String drawnHint = this.truncate(hint, centerAvailW, hintSize, Fonts.MEDIUM);
            float hw = Fonts.MEDIUM.width(drawnHint, hintSize);
            Fonts.MEDIUM.draw(drawnHint, centerMidX - hw * 0.5f, midY - hintSize * 0.5f, hintSize, 0x99FFFFFF);
        }

        // Action buttons (Бито / Взять / Перевести) above player hand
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
                float btnW = Math.min(104.0f, Math.max(76.0f, (innerW - 40.0f) / Math.max(1, actions.size()) - 10.0f));
                float gap = 10.0f;
                float totalBtnW = actions.size() * btnW + (actions.size() - 1) * gap;
                float bx = innerX + (innerW - totalBtnW) * 0.5f;
                for (ActionBtn a : actions) {
                    this.drawButton(bx, controlsY, btnW, controlsH, a.label, a.bg, a.fg, mx, my, a.action);
                    bx += btnW + gap;
                }
            }
        }

        // Emote strip at bottom-left
        float emoteBtnW = innerW < 480.0f ? 20.0f : 24.0f;
        float emoteBtnH = innerW < 480.0f ? 18.0f : 20.0f;
        float emoteGap = innerW < 480.0f ? 3.0f : 4.0f;
        float emoteY = innerY + innerH - emoteBtnH - 6.0f;
        float emoteX = innerX + 6.0f;
        float emoteStripRight = emoteX + EMOTE_LABELS.length * (emoteBtnW + emoteGap);
        for (int i = 0; i < EMOTE_LABELS.length; i++) {
            int emoteIdx = i;
            float ex = emoteX + i * (emoteBtnW + emoteGap);
            this.drawEmoteButton(ex, emoteY, emoteBtnW, emoteBtnH, emoteIdx, mx, my, () -> {
                if (CardsClient.INSTANCE.emote(emoteIdx)) {
                    this.yourEmoteIdx = emoteIdx;
                    this.yourEmoteUntilMs = System.currentTimeMillis() + 2600L;
                }
            });
        }

        // Player sorted hand fan
        List<Integer> sortedHand = new ArrayList<Integer>(state.hand);
        sortedHand.sort(Comparator.comparingInt(c -> Card.sortValue(c, state.trumpSuit)));

        int n = sortedHand.size();
        if (n > 0) {
            float handLeftLimit = emoteStripRight + 8.0f;
            float handRightLimit = innerX + innerW - 8.0f;
            float centeredMaxW = Math.max(handW, innerW - (emoteStripRight - innerX + 12.0f) * 2.0f);
            float availRightW = Math.max(handW, handRightLimit - handLeftLimit);
            float maxRowW = Math.max(centeredMaxW, availRightW);

            float naturalStep = handW * 0.72f;
            float step = n <= 1 ? 0.0f : Math.min(naturalStep, (maxRowW - handW) / (float)(n - 1));
            step = Math.max(0.0f, step);
            float totalRowW = handW + step * Math.max(0, n - 1);
            float startX = innerX + (innerW - totalRowW) * 0.5f;
            if (startX < handLeftLimit) {
                startX = handLeftLimit + Math.max(0.0f, (availRightW - totalRowW) * 0.5f);
            }

            // Find top-most hovered card (iterate right-to-left because rightmost overlaps left)
            int hoveredIdx = -1;
            for (int i = n - 1; i >= 0; i--) {
                float cx = startX + i * step;
                float cy = handBaseY - (sortedHand.get(i) == this.selectedCard ? 14.0f : 0.0f);
                if (mx >= cx && mx <= cx + handW && my >= cy - 12.0f && my <= handBaseY + handH) {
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

                // Register full card rect in draw order so top-most overlapping card always captures clicks
                float hitH = (handBaseY + handH) - cy;
                int clickedCard = card;
                if (playable) {
                    this.hits.add(new HitBox(cx, cy, handW, hitH, 0, () -> this.handleCardLeftClick(state, clickedCard)));
                    this.hits.add(new HitBox(cx, cy, handW, hitH, 1, () -> {
                        if (state.canTransferWith(clickedCard) && CardsClient.INSTANCE.transfer(clickedCard)) {
                            Sounds.play("select_category");
                            this.selectedCard = -1;
                        }
                    }));
                } else if (!state.over) {
                    this.hits.add(new HitBox(cx, cy, handW, hitH, 0, () -> {
                        this.selectedCard = -1;
                    }));
                    this.hits.add(new HitBox(cx, cy, handW, hitH, 1, () -> {
                    }));
                }
            }
        }

        // Active emote speech bubbles (separate slots for you & opponent)
        if (this.oppEmoteIdx >= 0 && now < this.oppEmoteUntilMs) {
            this.renderEmoteBubble(this.oppEmoteIdx, innerX + innerW * 0.5f, oppRowY + 4.0f, accent);
        }
        if (this.yourEmoteIdx >= 0 && now < this.yourEmoteUntilMs) {
            this.renderEmoteBubble(this.yourEmoteIdx, innerX + innerW * 0.5f, Math.max(battleTop, controlsY - 30.0f), accent);
        }

        // Game Over overlay card
        if (state.over) {
            float ow = Math.min(260.0f, innerW - 24.0f);
            float oh = 104.0f;
            float ox = innerX + (innerW - ow) * 0.5f;
            float oy = midY - oh * 0.5f;
            Render2D.rect(ox, oy, ow, oh, 12.0f, 0xEE0F141D);
            Render2D.outline(ox, oy, ow, oh, 12.0f, 1.5f, phaseColor);
            // Swallow clicks inside the overlay card behind its buttons
            this.hits.add(new HitBox(ox, oy, ow, oh, 0, () -> {}));
            this.hits.add(new HitBox(ox, oy, ow, oh, 1, () -> {}));

            String title = state.draw ? I18n.tr("Ничья!") : (state.youWon() ? I18n.tr("Победа!") : I18n.tr("Поражение"));
            float tw = Fonts.BOLD.width(title, 16.0f);
            Fonts.BOLD.draw(title, ox + (ow - tw) * 0.5f, oy + 14.0f, 16.0f, phaseColor);

            String sub = I18n.tr("Счёт: ") + state.scoreYou + " : " + state.scoreOpponent;
            float sw = Fonts.MEDIUM.width(sub, 10.0f);
            Fonts.MEDIUM.draw(sub, ox + (ow - sw) * 0.5f, oy + 38.0f, 10.0f, COL_MUTED);

            float bw = (ow - 36.0f) * 0.5f;
            float by = oy + oh - 34.0f;
            boolean waitingRematch = this.rematchSent && !CardsClient.INSTANCE.isLocalGame();
            String rematchLabel = waitingRematch ? I18n.tr("Ожидание...") : I18n.tr("Реванш");
            int rematchBg = waitingRematch ? 0x44FFFFFF : accent;
            int rematchFg = waitingRematch ? COL_MUTED : 0xFF0A0E14;
            this.drawButton(ox + 14.0f, by, bw, 24.0f, rematchLabel, rematchBg, rematchFg, mx, my, () -> {
                if (waitingRematch) {
                    return;
                }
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

    private void drawEmoteButton(float x, float y, float w, float h, int emoteIdx, float mx, float my, Runnable onClick) {
        boolean hovered = mx >= x && mx <= x + w && my >= y && my <= y + h;
        int bg = 0x550A1511;
        int fill = hovered ? MenuTheme.mix(bg, 0xFFFFFFFF, 0.14f) : bg;
        Render2D.rect(x, y, w, h, 7.0f, fill);
        if (hovered) {
            Render2D.outline(x, y, w, h, 7.0f, 1.0f, 0x55FFFFFF);
        }
        if (emoteIdx == EMOTE_HEART_INDEX) {
            float sz = Math.min(w, h) * 0.55f;
            float hw = Fonts.HEART.msdfWidth("A", sz);
            Fonts.HEART.msdf("A", x + (w - hw) * 0.5f, y + (h - sz) * 0.5f, sz, COL_RED);
        } else {
            String label = EMOTE_LABELS[emoteIdx];
            float fontSize = w < 22.0f ? 8.0f : 9.0f;
            float lw = Fonts.SEMIBOLD.width(label, fontSize);
            Fonts.SEMIBOLD.draw(label, x + (w - lw) * 0.5f, y + (h - fontSize) * 0.5f - 0.5f, fontSize, COL_TEXT);
        }
        this.hits.add(new HitBox(x, y, w, h, 0, onClick));
    }

    private void renderEmoteBubble(int emoteIdx, float centerX, float y, int accent) {
        if (emoteIdx < 0 || emoteIdx >= EMOTE_LABELS.length) {
            return;
        }
        float bh = 26.0f;
        if (emoteIdx == EMOTE_HEART_INDEX) {
            float sz = 14.0f;
            float bw = Fonts.HEART.msdfWidth("A", sz) + 22.0f;
            float bx = centerX - bw * 0.5f;
            Render2D.rect(bx, y, bw, bh, 13.0f, 0xEE111824);
            Render2D.outline(bx, y, bw, bh, 13.0f, 1.2f, accent);
            Fonts.HEART.msdf("A", bx + 11.0f, y + (bh - sz) * 0.5f, sz, COL_RED);
        } else {
            String text = EMOTE_LABELS[emoteIdx];
            float bw = Fonts.BOLD.width(text, 14.0f) + 22.0f;
            float bx = centerX - bw * 0.5f;
            Render2D.rect(bx, y, bw, bh, 13.0f, 0xEE111824);
            Render2D.outline(bx, y, bw, bh, 13.0f, 1.2f, accent);
            Fonts.BOLD.draw(text, bx + 11.0f, y + 6.0f, 14.0f, COL_TEXT);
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
        float maxW = Math.max(120.0f, screenW - 36.0f);
        String msg = this.truncate(this.noticeText, maxW - 26.0f, 10.0f, Fonts.MEDIUM);
        float tw = Fonts.MEDIUM.width(msg, 10.0f) + 26.0f;
        float tx = (screenW - tw) * 0.5f;
        float ty = Math.max(8.0f, panelY - 26.0f);
        int border = "error".equalsIgnoreCase(this.noticeLevel) ? COL_RED : MenuTheme.accent(255.0f, 1.0f);
        Render2D.rect(tx, ty, tw, 22.0f, 11.0f, 0xEE10151E);
        Render2D.outline(tx, ty, tw, 22.0f, 11.0f, 1.0f, border);
        Fonts.MEDIUM.draw(msg, tx + 13.0f, ty + 5.5f, 10.0f, COL_TEXT);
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

    private void drawAvatar(String id, String avatarUrl, String displayName, float x, float y, float size) {
        String tex = CardsAvatars.texture(id, avatarUrl);
        if (tex != null && Render2D.imageReady(tex)) {
            Render2D.image(tex, x, y, size, size * 0.5f);
        } else {
            Render2D.rect(x, y, size, size, size * 0.5f, 0x33FFFFFF);
            String src = (displayName != null && !displayName.isBlank()) ? displayName.trim() : id;
            String initial = (src != null && !src.isEmpty()) ? src.substring(0, 1).toUpperCase() : "?";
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
        float fontSize = w < 64.0f ? 8.5f : 9.5f;
        String text = this.truncate(label, Math.max(10.0f, w - 8.0f), fontSize);
        float lw = Fonts.SEMIBOLD.width(text, fontSize);
        Fonts.SEMIBOLD.draw(text, x + (w - lw) * 0.5f, y + (h - fontSize) * 0.5f - 0.5f, fontSize, fg);
        this.hits.add(new HitBox(x, y, w, h, 0, onClick));
    }

    private void drawClippedButton(float x, float y, float w, float h, String label, int bg, int fg, float mx, float my, float clipTop, float clipBottom, boolean parentHovered, Runnable onClick) {
        float visTop = Math.max(y, clipTop);
        float visBottom = Math.min(y + h, clipBottom);
        boolean canHit = visBottom > visTop;
        boolean hovered = parentHovered && canHit && mx >= x && mx <= x + w && my >= visTop && my <= visBottom;
        int fill = hovered ? MenuTheme.mix(bg, 0xFFFFFFFF, 0.14f) : bg;
        Render2D.rect(x, y, w, h, 7.0f, fill);
        if (hovered) {
            Render2D.outline(x, y, w, h, 7.0f, 1.0f, 0x55FFFFFF);
        }
        float fontSize = w < 64.0f ? 8.5f : 9.5f;
        String text = this.truncate(label, Math.max(10.0f, w - 8.0f), fontSize);
        float lw = Fonts.SEMIBOLD.width(text, fontSize);
        Fonts.SEMIBOLD.draw(text, x + (w - lw) * 0.5f, y + (h - fontSize) * 0.5f - 0.5f, fontSize, fg);
        if (canHit) {
            this.hits.add(new HitBox(x, visTop, w, visBottom - visTop, 0, onClick));
        }
    }

    private void drawWrapped(String text, float x, float y, float maxW, float size, float lineH, int color, int maxLines) {
        if (text == null || text.isEmpty() || maxW <= 8.0f || maxLines <= 0) {
            return;
        }
        String[] words = text.split("\\s+");
        StringBuilder line = new StringBuilder();
        int drawn = 0;
        for (int i = 0; i < words.length; i++) {
            String word = words[i];
            String cand = line.length() == 0 ? word : line + " " + word;
            if (Fonts.REGULAR.width(cand, size) <= maxW) {
                line.setLength(0);
                line.append(cand);
            } else {
                if (line.length() > 0) {
                    if (drawn + 1 >= maxLines) {
                        Fonts.REGULAR.draw(this.truncate(line + " " + word, maxW, size, Fonts.REGULAR), x, y + drawn * lineH, size, color);
                        return;
                    }
                    Fonts.REGULAR.draw(line.toString(), x, y + drawn * lineH, size, color);
                    drawn++;
                    line.setLength(0);
                    line.append(word);
                } else {
                    Fonts.REGULAR.draw(this.truncate(word, maxW, size, Fonts.REGULAR), x, y + drawn * lineH, size, color);
                    drawn++;
                    if (drawn >= maxLines) {
                        return;
                    }
                }
            }
        }
        if (line.length() > 0 && drawn < maxLines) {
            Fonts.REGULAR.draw(this.truncate(line.toString(), maxW, size, Fonts.REGULAR), x, y + drawn * lineH, size, color);
        }
    }

    private String truncate(String s, float maxW, float size) {
        return this.truncate(s, maxW, size, Fonts.SEMIBOLD);
    }

    private String truncate(String s, float maxW, float size, Fonts font) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        if (maxW <= 4.0f) {
            return "";
        }
        if (font.width(s, size) <= maxW) {
            return s;
        }
        String out = s;
        while (out.length() > 1 && font.width(out + "...", size) > maxW) {
            out = out.substring(0, out.length() - 1);
        }
        if (font.width(out + "...", size) > maxW) {
            return out;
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
            float mx = Position.Companion.mouseX();
            float my = Position.Companion.mouseY();
            if (mx >= this.leftColX && mx <= this.leftColX + this.leftColW && my >= this.leftColY && my <= this.leftColY + this.leftColH) {
                this.inviteScroll = Math.max(0.0f, Math.min(this.inviteMaxScroll, this.inviteScroll - (float)vertical * 24.0f));
            } else {
                this.lobbyScroll = Math.max(0.0f, Math.min(this.lobbyMaxScroll, this.lobbyScroll - (float)vertical * 24.0f));
            }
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

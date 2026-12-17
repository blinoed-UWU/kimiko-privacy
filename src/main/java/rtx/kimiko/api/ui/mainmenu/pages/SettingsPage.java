package rtx.kimiko.api.ui.mainmenu.pages;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.pack.PackScreen;
import net.minecraft.text.Text;
import org.jetbrains.annotations.NotNull;
import rtx.kimiko.api.lang.I18n;
import rtx.kimiko.api.ui.mainmenu.MainMenuScreen;
import rtx.kimiko.api.ui.mainmenu.MenuControls;
import rtx.kimiko.api.ui.mainmenu.MenuPage;
import rtx.kimiko.api.ui.mainmenu.MenuSettings;
import rtx.kimiko.api.ui.mainmenu.MenuTheme;
import rtx.kimiko.api.ui.window.MainWindow;
import rtx.kimiko.utils.render.fonts.Fonts;
import rtx.kimiko.utils.sounds.Sounds;

public class SettingsPage extends MenuPage {
    private final MenuControls.Button minecraftSettings = new MenuControls.Button(I18n.tr("Настройки Minecraft"), true).icon(Fonts.I2, "л");
    private final MenuControls.Button resourcePacks = new MenuControls.Button(I18n.tr("Наборы ресурсов"), false).icon(Fonts.I2, "O");
    private final MenuControls.Button classicMenu = new MenuControls.Button(I18n.tr("Классическое меню"), false).icon(Fonts.I2, "G");
    private final MenuControls.Toggle introToggle = new MenuControls.Toggle(I18n.tr("Анимация при открытии"), MenuSettings.intro());
    private final MenuControls.Toggle driftToggle = new MenuControls.Toggle(I18n.tr("Плавающий дрифт камеры"), MenuSettings.drift());

    @Override
    public void onShow() {
        this.minecraftSettings.label(I18n.tr("Настройки Minecraft"));
        this.resourcePacks.label(I18n.tr("Наборы ресурсов"));
        this.classicMenu.label(I18n.tr("Классическое меню"));
        this.introToggle.label(I18n.tr("Анимация при открытии"));
        this.introToggle.set(MenuSettings.intro());
        this.driftToggle.label(I18n.tr("Плавающий дрифт камеры"));
        this.driftToggle.set(MenuSettings.drift());
    }

    @Override
    public void render(@NotNull DrawContext graphics, float mouseX, float mouseY, float dt, float alpha, float appear) {
        if (alpha <= 0.004f) {
            return;
        }
        boolean interactive = appear > 0.85f;
        float s0 = MenuTheme.stagger(appear, 0, 4, 0.22f);
        float s1 = MenuTheme.stagger(appear, 1, 4, 0.22f);
        float s2 = MenuTheme.stagger(appear, 2, 4, 0.22f);

        float gap = MenuTheme.GAP;
        float availH = Math.max(180.0f, this.h - gap * 2.0f);
        float card1H = Math.min(96.0f, availH * 0.36f);
        float card2H = Math.min(92.0f, availH * 0.34f);

        // Карточка 1: Настройки игры Minecraft
        float card1Y = this.y + (1.0f - MenuTheme.ease(s0)) * 18.0f;
        MenuTheme.panel(this.x, card1Y, this.w, card1H, MenuTheme.PANEL_RADIUS, alpha * s0 * 0.92f);

        Fonts.BOLD.draw(I18n.tr("НАСТРОЙКИ MINECRAFT"), this.x + 20.0f, card1Y + 14.0f, 6.0f, MenuTheme.white(255.0f, alpha * s0));
        Fonts.MEDIUM.draw(I18n.tr("Графика, звук, управление, язык и ресурс-паки игры"), this.x + 20.0f, card1Y + 29.0f, 4.6f, MenuTheme.inkMuted(alpha * s0));

        float btnW = Math.min(160.0f, (this.w - 50.0f) * 0.5f);
        float btnH = Math.min(24.0f, Math.max(18.0f, card1H - 54.0f));
        float btnY = card1Y + card1H - btnH - 14.0f;

        this.minecraftSettings.bounds(this.x + 20.0f, btnY, btnW, btnH);
        this.minecraftSettings.render(mouseX, mouseY, dt, alpha * s0, interactive);

        this.resourcePacks.bounds(this.x + 30.0f + btnW, btnY, btnW, btnH);
        this.resourcePacks.render(mouseX, mouseY, dt, alpha * s0, interactive);

        // Карточка 2: Настройки интерфейса меню Kimiko
        float card2Y = card1Y + card1H + gap + (1.0f - MenuTheme.ease(s1)) * 14.0f;
        MenuTheme.panel(this.x, card2Y, this.w, card2H, MenuTheme.PANEL_RADIUS, alpha * s1 * 0.92f);

        Fonts.BOLD.draw(I18n.tr("ИНТЕРФЕЙС И ЭФФЕКТЫ KIMIKO"), this.x + 20.0f, card2Y + 14.0f, 6.0f, MenuTheme.white(255.0f, alpha * s1));
        Fonts.MEDIUM.draw(I18n.tr("Параметры анимации и камеры в главном меню"), this.x + 20.0f, card2Y + 29.0f, 4.6f, MenuTheme.inkMuted(alpha * s1));

        float toggleW = Math.min(200.0f, (this.w - 50.0f) * 0.5f);
        float toggleY = card2Y + card2H - 32.0f;
        this.introToggle.bounds(this.x + 20.0f, toggleY, toggleW, 22.0f);
        this.introToggle.render(mouseX, mouseY, dt, alpha * s1, interactive);

        this.driftToggle.bounds(this.x + 30.0f + toggleW, toggleY, toggleW, 22.0f);
        this.driftToggle.render(mouseX, mouseY, dt, alpha * s1, interactive);

        // Карточка 3: Информация о сборке Kimiko Privacy Remake + переход в классическое меню
        float card3Y = card2Y + card2H + gap + (1.0f - MenuTheme.ease(s2)) * 14.0f;
        float card3H = Math.max(58.0f, this.y + this.h - card3Y);
        MenuTheme.panel(this.x, card3Y, this.w, card3H, MenuTheme.PANEL_RADIUS, alpha * s2 * 0.92f);

        float classicW = Math.min(136.0f, this.w * 0.3f);
        float classicH = Math.min(22.0f, Math.max(18.0f, card3H - 20.0f));
        float textMaxW = Math.max(80.0f, this.w - 36.0f - classicW - 14.0f);

        Fonts.BOLD.draw(I18n.tr("О СБОРКЕ И ПРИВАТНОСТИ"), this.x + 20.0f, card3Y + 14.0f, 6.0f, MenuTheme.white(255.0f, alpha * s2));
        String aboutLine = I18n.tr("Kimiko Client v1.5 Privacy Remake — полностью автономная сборка");
        float aboutSize = 4.6f;
        while (Fonts.MEDIUM.width(aboutLine, aboutSize) > textMaxW && aboutSize > 3.2f) {
            aboutSize -= 0.15f;
        }
        Fonts.MEDIUM.draw(aboutLine, this.x + 20.0f, card3Y + 29.0f, aboutSize, MenuTheme.inkMuted(alpha * s2));

        String buildInfo = "Recode & Privacy by ShadowTLS | " + MainWindow.getMinecraftVersionName() + " | ESC — " + I18n.tr("обычное меню");
        float infoSize = 4.4f;
        while (Fonts.SEMIBOLD.width(buildInfo, infoSize) > textMaxW && infoSize > 3.2f) {
            infoSize -= 0.15f;
        }
        Fonts.SEMIBOLD.draw(buildInfo, this.x + 20.0f, card3Y + 44.0f, infoSize, MenuTheme.accentBright(220.0f, alpha * s2));

        this.classicMenu.bounds(this.x + this.w - classicW - 16.0f, card3Y + (card3H - classicH) * 0.5f, classicW, classicH);
        this.classicMenu.render(mouseX, mouseY, dt, alpha * s2, interactive);
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (button != 0) {
            return false;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        MainMenuScreen parent = MainMenuScreen.Companion.instance();

        if (this.minecraftSettings.contains(mouseX, mouseY)) {
            this.minecraftSettings.tap();
            Sounds.play("gui_click");
            mc.setScreen(new OptionsScreen(parent, mc.options));
            return true;
        }

        if (this.resourcePacks.contains(mouseX, mouseY)) {
            this.resourcePacks.tap();
            Sounds.play("gui_click");
            mc.setScreen(new PackScreen(mc.getResourcePackManager(), repository -> {
                mc.options.refreshResourcePacks(repository);
                mc.setScreen(parent);
            }, mc.getResourcePackDir(), Text.translatable("resourcePack.title")));
            return true;
        }

        if (this.classicMenu.contains(mouseX, mouseY)) {
            this.classicMenu.tap();
            Sounds.play("gui_click");
            MenuSettings.save();
            MainMenuScreen.setOpenedVanilla(true);
            mc.setScreen(new TitleScreen());
            return true;
        }

        if (this.introToggle.contains(mouseX, mouseY)) {
            boolean next = this.introToggle.click();
            MenuSettings.setIntro(next);
            MenuSettings.save();
            return true;
        }

        if (this.driftToggle.contains(mouseX, mouseY)) {
            boolean next = this.driftToggle.click();
            MenuSettings.setDrift(next);
            MenuSettings.save();
            return true;
        }

        return false;
    }
}

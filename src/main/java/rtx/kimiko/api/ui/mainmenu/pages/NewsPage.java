package rtx.kimiko.api.ui.mainmenu.pages;

import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.NotNull;
import rtx.kimiko.api.lang.I18n;
import rtx.kimiko.api.ui.mainmenu.MenuPage;
import rtx.kimiko.api.ui.mainmenu.MenuTheme;
import rtx.kimiko.utils.render.fonts.Fonts;
import rtx.kimiko.utils.render.others.RoundedScissor;
import rtx.kimiko.utils.render.render2d.Render2D;

import java.util.ArrayList;
import java.util.List;

public class NewsPage extends MenuPage {
    private final List<NewsItem> items = new ArrayList<>();
    private float scroll = 0.0f;
    private float scrollTarget = 0.0f;
    private float contentHeight = 0.0f;

    public NewsPage() {
        initNews();
    }

    private void initNews() {
        this.items.clear();
        this.items.add(new NewsItem(
            "REMAKE 1.5.3",
            "17.12.2026",
            "Полное завершение всех подсистем и глубокий аудит",
            "Добавлен игровой стол Подкидного Дурака, вход в Microsoft-аккаунты IAS, голосовые заметки и микрофон, пост-шейдеры рук/осколков/свечения, Trow Pearl Helper, 9 скинов робота и двусторонняя синхронизация гардероба.",
            Fonts.KIMIKO,
            "x"
        ));
        this.items.add(new NewsItem(
            "REMAKE 1.5.2",
            "30.10.2026",
            "Идеальная стабильность и глобальное исправление багов",
            "Проведен полный аудит кодовой базы: устранен срыв ножниц Scissor (картинки больше не вылезают за границы), защищены кнопки главного меню, обеспечена потокобезопасность друзей и конфигов, исправлен вход в аккаунты.",
            Fonts.KIMIKO,
            "x"
        ));
        this.items.add(new NewsItem(
            "ГЛАВНОЕ МЕНЮ",
            "28.10.2026",
            "Обновленная галерея и безупречная анимация",
            "Интерактивное меню Kimiko стало основным экраном игры. Добавлены плавные интро-эффекты, выбор живых обоев, быстрые кнопки настроек и безопасный возврат в классическое меню.",
            Fonts.I2,
            "O"
        ));
        this.items.add(new NewsItem(
            "КОСМЕТИКА",
            "25.10.2026",
            "Kimiko Privacy Remake — Полная разблокировка",
            "Вся косметика, крылья, плащи и питомцы теперь полностью бесплатны и разблокированы без привязки к сайтам и донатам. Клиент работает на 100% автономно и приватно.",
            Fonts.I2,
            "е"
        ));
        this.items.add(new NewsItem(
            "АККАУНТЫ",
            "20.10.2026",
            "Интеграция менеджера аккаунтов IAS",
            "Встроен быстрый переключатель учетных записей прямо в клиенте: смена аккаунтов без перезапуска игры, автоматическая подгрузка официальных скинов и поддержка оффлайн-ников.",
            Fonts.I2,
            "p"
        ));
        this.items.add(new NewsItem(
            "БЕЗОПАСНОСТЬ",
            "16.10.2026",
            "Автономный режим и отключение телеметрии",
            "Сетевая изоляция и защита от утечки данных: отключена внешняя телеметрия, защищены сетевые сокеты и гарантирована максимальная производительность без лагов.",
            Fonts.I2,
            "K"
        ));
    }

    @Override
    public void onShow() {
        // Гарантируем актуальность списка
        if (this.items.isEmpty()) {
            initNews();
        }
    }

    @Override
    public void render(@NotNull DrawContext graphics, float mouseX, float mouseY, float dt, float alpha, float appear) {
        if (alpha <= 0.004f) {
            return;
        }
        boolean interactive = appear > 0.85f;
        float s0 = MenuTheme.stagger(appear, 0, 3, 0.24f);
        float s1 = MenuTheme.stagger(appear, 1, 3, 0.24f);

        // Вся страница представляет собой панель с заголовком и списком новостей
        float py = this.y + (1.0f - MenuTheme.ease(s0)) * 16.0f;
        MenuTheme.panel(this.x, py, this.w, this.h, MenuTheme.PANEL_RADIUS, alpha * s0 * 0.92f);

        // Чип версии справа
        String vBadge = "Kimiko v1.5 Privacy";
        float vBadgeW = Fonts.SEMIBOLD.width(vBadge, 4.6f) + 14.0f;
        float vBadgeX = this.x + this.w - vBadgeW - 18.0f;
        Render2D.rect(vBadgeX, py + 16.0f, vBadgeW, 14.0f, 7.0f, MenuTheme.accent(35.0f, alpha * s0));
        Fonts.SEMIBOLD.draw(vBadge, vBadgeX + 7.0f, py + 20.0f, 4.6f, MenuTheme.accentBright(235.0f, alpha * s0));

        // Заголовок и подзаголовок (защищены от наложения на бейдж)
        float headerMaxW = Math.max(80.0f, vBadgeX - (this.x + 18.0f) - 10.0f);
        String headerTitle = I18n.tr("НОВОСТИ РЕМЕЙКА");
        Fonts.BOLD.draw(headerTitle, this.x + 18.0f, py + 14.0f, 6.0f, MenuTheme.white(255.0f, alpha * s0));
        String headerSub = I18n.tr("Актуальная информация и список изменений Kimiko Privacy Remake");
        float subSize = 4.6f;
        while (Fonts.MEDIUM.width(headerSub, subSize) > headerMaxW && subSize > 3.2f) {
            subSize -= 0.15f;
        }
        Fonts.MEDIUM.draw(headerSub, this.x + 18.0f, py + 29.0f, subSize, MenuTheme.inkMuted(alpha * s0));

        MenuTheme.hairline(this.x + 18.0f, py + 42.0f, this.w - 36.0f, alpha * s0 * 0.7f);

        // Список новостей со скроллингом и динамической высотой карточек
        float listTop = py + 48.0f;
        float listH = this.h - 56.0f;
        float cardW = Math.max(80.0f, this.w - 36.0f);
        float iconBoxSize = 34.0f;
        float textOffsetX = 12.0f + iconBoxSize + 14.0f;
        float maxTextW = Math.max(60.0f, cardW - textOffsetX - 16.0f);
        float gap = 8.0f;
        float descFontSize = 4.4f;
        float descLineH = 10.5f;

        List<List<String>> wrappedAll = new ArrayList<>(this.items.size());
        float[] cardHeights = new float[this.items.size()];
        float totalH = 0.0f;
        for (int i = 0; i < this.items.size(); i++) {
            NewsItem item = this.items.get(i);
            List<String> descLines = wrapText(item.description, descFontSize, maxTextW);
            wrappedAll.add(descLines);
            float cardH = Math.max(66.0f, 44.0f + descLines.size() * descLineH + 6.0f);
            cardHeights[i] = cardH;
            totalH += cardH;
            if (i < this.items.size() - 1) {
                totalH += gap;
            }
        }

        this.contentHeight = totalH;
        float maxScroll = Math.max(0.0f, this.contentHeight - listH);
        this.scrollTarget = Math.max(0.0f, Math.min(maxScroll, this.scrollTarget));
        this.scroll = MenuTheme.approach(this.scroll, this.scrollTarget, dt, 14.0f);
        this.scroll = Math.max(0.0f, Math.min(maxScroll, this.scroll));

        if (listH > 5.0f) {
            Render2D.pushScissor(graphics, this.x + 14.0f, listTop, this.w - 28.0f, listH);
            RoundedScissor.push(graphics, this.x + 14.0f, listTop, this.w - 28.0f, listH, 6.0f, 6.0f, 6.0f, 6.0f);
            try {
                float cursorY = listTop - this.scroll;
                for (int i = 0; i < this.items.size(); i++) {
                    NewsItem item = this.items.get(i);
                    float cardH = cardHeights[i];
                    float cx = this.x + 18.0f;
                    float cy = cursorY;
                    cursorY += cardH + gap;

                    if (cy + cardH < listTop - 10.0f || cy > listTop + listH + 10.0f) {
                        continue;
                    }

                    boolean hovered = interactive && mouseX >= cx && mouseX <= cx + cardW && mouseY >= cy && mouseY <= cy + cardH && mouseY >= listTop && mouseY <= listTop + listH;
                    item.hover = MenuTheme.approach(item.hover, hovered ? 1.0f : 0.0f, dt, 12.0f);

                    // Карточка новости
                    MenuTheme.card(cx, cy, cardW, cardH, 9.0f, alpha * s1 * (0.6f + 0.35f * item.hover), item.hover * 0.8f);

                    // Иконка слева
                    float iconX = cx + 12.0f;
                    float iconY = cy + (cardH - iconBoxSize) * 0.5f;
                    Render2D.rect(iconX, iconY, iconBoxSize, iconBoxSize, 8.0f, MenuTheme.accent(20.0f + 16.0f * item.hover, alpha * s1));
                    Render2D.outline(iconX, iconY, iconBoxSize, iconBoxSize, 8.0f, 0.7f, MenuTheme.accent(70.0f + 50.0f * item.hover, alpha * s1));

                    float glyphSize = 13.0f;
                    float glyphW = item.iconFont.msdfWidth(item.iconGlyph, glyphSize);
                    item.iconFont.msdf(item.iconGlyph, iconX + (iconBoxSize - glyphW) * 0.5f, iconY + (iconBoxSize - glyphSize) * 0.5f + 0.5f, glyphSize, MenuTheme.accentBright(240.0f, alpha * s1));

                    // Контент справа
                    float textX = cx + textOffsetX;

                    // Тег и дата
                    float tagSize = 4.0f;
                    float tagW = Fonts.SEMIBOLD.width(item.tag, tagSize) + 10.0f;
                    float tagH = 10.0f;
                    Render2D.rect(textX, cy + 10.0f, tagW, tagH, 5.0f, MenuTheme.accent(45.0f, alpha * s1));
                    Fonts.SEMIBOLD.draw(item.tag, textX + 5.0f, cy + 12.5f, tagSize, MenuTheme.accentBright(255.0f, alpha * s1));

                    Fonts.MEDIUM.draw(item.date, textX + tagW + 8.0f, cy + 12.5f, 4.2f, MenuTheme.inkFaint(alpha * s1));

                    // Заголовок (масштабируется на узких экранах)
                    float titleSize = 5.8f;
                    while (Fonts.BOLD.width(item.title, titleSize) > maxTextW && titleSize > 4.2f) {
                        titleSize -= 0.2f;
                    }
                    Fonts.BOLD.draw(item.title, textX, cy + 24.0f, titleSize, MenuTheme.white(255.0f, alpha * s1));

                    // Полное описание с переносом всех строк без обрезки
                    List<String> descLines = wrappedAll.get(i);
                    float lineY = cy + 39.0f;
                    for (int l = 0; l < descLines.size(); l++) {
                        Fonts.MEDIUM.draw(descLines.get(l), textX, lineY, descFontSize, MenuTheme.inkMuted(alpha * s1));
                        lineY += descLineH;
                    }
                }
            } finally {
                RoundedScissor.pop();
                Render2D.popScissor(graphics);
            }
        }

        // Полоса прокрутки
        if (maxScroll > 0.5f && listH > 20.0f) {
            float barH = Math.max(20.0f, listH * (listH / Math.max(1.0f, this.contentHeight)));
            float barY = listTop + (listH - barH) * (this.scroll / maxScroll);
            Render2D.rect(this.x + this.w - 10.0f, listTop, 2.0f, listH, 1.0f, MenuTheme.white(12.0f, alpha * s1));
            Render2D.rect(this.x + this.w - 10.0f, barY, 2.0f, barH, 1.0f, MenuTheme.accent(160.0f, alpha * s1));
        }
    }

    @Override
    public boolean mouseScrolled(float mouseX, float mouseY, double delta) {
        if (mouseX < this.x || mouseX > this.x + this.w || mouseY < this.y || mouseY > this.y + this.h) {
            return false;
        }
        this.scrollTarget -= (float)delta * 30.0f;
        float listH = this.h - 56.0f;
        float maxScroll = Math.max(0.0f, this.contentHeight - listH);
        this.scrollTarget = Math.max(0.0f, Math.min(maxScroll, this.scrollTarget));
        return true;
    }

    private List<String> wrapText(String text, float size, float maxWidth) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return lines;
        }
        String[] words = text.trim().split("\\s+");
        StringBuilder current = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) {
                continue;
            }
            if (current.length() == 0) {
                current.append(word);
            } else {
                String test = current + " " + word;
                if (Fonts.MEDIUM.width(test, size) <= maxWidth) {
                    current.append(" ").append(word);
                } else {
                    lines.add(current.toString());
                    current = new StringBuilder(word);
                }
            }
        }
        if (current.length() > 0) {
            lines.add(current.toString());
        }
        return lines;
    }

    private static class NewsItem {
        final String tag;
        final String date;
        final String title;
        final String description;
        final Fonts iconFont;
        final String iconGlyph;
        float hover = 0.0f;

        NewsItem(String tag, String date, String title, String description, Fonts iconFont, String iconGlyph) {
            this.tag = tag;
            this.date = date;
            this.title = title;
            this.description = description;
            this.iconFont = iconFont;
            this.iconGlyph = iconGlyph;
        }
    }
}

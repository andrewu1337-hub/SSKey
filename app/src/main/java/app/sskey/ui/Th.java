package app.sskey.ui;

import android.content.Context;
import android.content.res.Configuration;

import app.sskey.Prefs;

/** Цвета темы. Тёмная по умолчанию: чёрный, белый, тёплый коричневый акцент (как листик на иконке). */
public final class Th {
    private Th() {}

    public static boolean dark = true;
    public static int bg, surface, surface2, surface3, stroke, text, text2, text3, accent, accentSoft, onAccent, danger, ok;

    public static void load(Context c) {
        String t = Prefs.theme(c);
        boolean d;
        if ("light".equals(t)) d = false;
        else if ("system".equals(t))
            d = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        else d = true;
        set(d);
    }

    static void set(boolean d) {
        dark = d;
        if (d) {
            bg = 0xFF000000;
            surface = 0xFF111111;
            surface2 = 0xFF1A1A1C;
            surface3 = 0xFF252528;
            stroke = 0xFF232325;
            text = 0xFFFFFFFF;
            text2 = 0xFF9A9A9F;
            text3 = 0xFF5C5C61;
            accent = 0xFFC8925A;
            accentSoft = 0x33C8925A;
            onAccent = 0xFF000000;
            danger = 0xFFFF453A;
            ok = 0xFF32D74B;
        } else {
            bg = 0xFFF2F2F7;
            surface = 0xFFFFFFFF;
            surface2 = 0xFFEDEDF1;
            surface3 = 0xFFE1E1E6;
            stroke = 0xFFE0E0E5;
            text = 0xFF000000;
            text2 = 0xFF6C6C70;
            text3 = 0xFFA5A5AA;
            accent = 0xFF8B5E34;
            accentSoft = 0x268B5E34;
            onAccent = 0xFFFFFFFF;
            danger = 0xFFE5342A;
            ok = 0xFF1FA33A;
        }
    }

    /** Цвета для текста в заметках. 0 — цвет по умолчанию. */
    public static final int[] NOTE_COLORS = {0, 0xFFFF453A, 0xFFFF9F0A, 0xFFFFD60A, 0xFF32D74B, 0xFF64D2FF,
            0xFF0A84FF, 0xFFBF5AF2, 0xFFFF6FAE, 0xFFC8925A, 0xFF8E8E93};

    /** Палитра для банковских карт. */
    public static final int[] CARD_COLORS = {0xFF0B0B0C, 0xFF2C2C2E, 0xFF8E8E93, 0xFFE5E5EA, 0xFF0A2A66,
            0xFF0A84FF, 0xFF00A3A3, 0xFF0B6E4F, 0xFF32D74B, 0xFFFFD60A, 0xFFFF9F0A, 0xFFFF6B00, 0xFFE30613,
            0xFF8B0F2E, 0xFFFF6FAE, 0xFF6E2CF2, 0xFF3A1C71, 0xFFC8925A, 0xFF5A3A1E, 0xFFB8B8BD};
}

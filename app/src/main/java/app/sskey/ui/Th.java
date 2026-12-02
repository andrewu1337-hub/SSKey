package app.sskey.ui;

import android.content.Context;
import android.content.res.Configuration;

import app.sskey.Prefs;

/** Цвета темы. Тёмная по умолчанию: чёрный, белый, тёплый коричневый акцент (как листик на иконке). */
public final class Th {
    private Th() {}

    public static boolean dark = true;
    public static int bg, surface, surfaceSolid, surface2, surface3, stroke, text, text2, text3, accent, accentSoft, onAccent, danger, ok;
    public static boolean multiColor = true;
    public static int tileAlpha;
    public static String bgMode = "glow";

    public static void load(Context c) {
        String t = Prefs.theme(c);
        boolean d;
        if ("light".equals(t)) d = false;
        else if ("system".equals(t))
            d = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        else d = true;
        set(d);
        int a = Prefs.accent(c);
        if (a != 0) {
            accent = a;
            accentSoft = (a & 0x00FFFFFF) | 0x33000000;
            onAccent = Ui.isLight(a) ? 0xFF000000 : 0xFFFFFFFF;
        }
        multiColor = "multi".equals(Prefs.iconMode(c));
        tileAlpha = Math.max(0, Math.min(80, Prefs.tileAlpha(c)));
        bgMode = Prefs.bg(c);
        surfaceSolid = surface;
        surface = withAlpha(surface, Math.round(255 * (100 - tileAlpha) / 100f));
    }

    public static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (Math.max(0, Math.min(255, alpha)) << 24);
    }

    /** Цвет иконки категории: свой у каждой категории или общий цвет акцента. */
    public static int catColor(app.sskey.core.Vault.Category c) {
        if (!multiColor || c == null) return accent;
        if (c.color != null) {
            try {
                return (int) Long.parseLong(c.color, 16) | 0xFF000000;
            } catch (Exception ignored) {
            }
        }
        switch (c.kind) {
            case "docs": return 0xFF0A84FF;
            case "auto": return 0xFFFF9F0A;
            case "cards": return 0xFF32D74B;
            case "passwords": return 0xFFBF5AF2;
            case "notes": return dark ? 0xFFFFD60A : 0xFFE0A800;
            case "files": return 0xFF64D2FF;
            case "photos": return 0xFFFF6FAE;
            default: return CAT_COLORS[Math.abs(c.id.hashCode()) % CAT_COLORS.length];
        }
    }

    public static int soft(int color) {
        return withAlpha(color, dark ? 0x30 : 0x26);
    }

    /** Цвета для своих категорий. */
    public static final int[] CAT_COLORS = {0xFFFF453A, 0xFFFF9F0A, 0xFF32D74B, 0xFF64D2FF, 0xFF0A84FF, 0xFFBF5AF2,
            0xFFFF6FAE, 0xFFC8925A, 0xFF30D158, 0xFF5E5CE6};

    /** Цвета акцента (иконки, кнопки). */
    public static final int[] ACCENTS = {0, 0xFFFF7A1A, 0xFFFF453A, 0xFFFF6FAE, 0xFFBF5AF2, 0xFF5E5CE6, 0xFF0A84FF,
            0xFF64D2FF, 0xFF30D158, 0xFFFFD60A, 0xFFFFFFFF, 0xFF8E8E93};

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

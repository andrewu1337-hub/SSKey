package app.sskey.ui;

import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

import app.sskey.R;

/** Набор иконок: для категорий, транспорта и интерфейса. */
public final class Icons {
    private Icons() {}

    /** Иконки, которые можно выбрать для своей категории. */
    public static final String[] PICK = {"doc", "car", "card", "key", "note", "file", "image", "folder", "plane",
            "crown", "food", "receipt", "bulb", "link", "shield", "health", "home", "work", "heart", "gift",
            "book", "tag", "star", "globe", "camera", "clock"};

    /** Виды транспорта: ключ, название. */
    public static final String[][] VEHICLES = {
            {"car", "Машина"}, {"sportcar", "Спорткар"}, {"van", "Бус"}, {"camper", "Автодом"},
            {"truck", "Грузовик"}, {"moto", "Мотоцикл"}, {"sportbike", "Спортбайк"}, {"scooter", "Скутер"},
            {"bicycle", "Велосипед"}};

    public static String vehicleName(String key) {
        for (String[] v : VEHICLES) if (v[0].equals(key)) return v[1];
        return "Машина";
    }

    public static int vehicle(String key) {
        if (key == null) return R.drawable.ic_car;
        switch (key) {
            case "sportcar": return R.drawable.ic_sportcar;
            case "van": return R.drawable.ic_van;
            case "camper": return R.drawable.ic_camper;
            case "truck": return R.drawable.ic_truck;
            case "moto": return R.drawable.ic_moto;
            case "sportbike": return R.drawable.ic_sportbike;
            case "scooter": return R.drawable.ic_scooter;
            case "bicycle": return R.drawable.ic_bicycle;
            default: return R.drawable.ic_car;
        }
    }

    public static int res(String key) {
        if (key == null) return R.drawable.ic_folder;
        switch (key) {
            case "doc": return R.drawable.ic_doc;
            case "car": return R.drawable.ic_car;
            case "card": return R.drawable.ic_card;
            case "key": return R.drawable.ic_key;
            case "note": return R.drawable.ic_note;
            case "file": return R.drawable.ic_file;
            case "image": return R.drawable.ic_image;
            case "plane": return R.drawable.ic_plane;
            case "crown": return R.drawable.ic_crown;
            case "food": return R.drawable.ic_food;
            case "receipt": return R.drawable.ic_receipt;
            case "bulb": return R.drawable.ic_bulb;
            case "link": return R.drawable.ic_link;
            case "shield": return R.drawable.ic_shield;
            case "health": return R.drawable.ic_health;
            case "home": return R.drawable.ic_home;
            case "work": return R.drawable.ic_work;
            case "heart": return R.drawable.ic_heart;
            case "gift": return R.drawable.ic_gift;
            case "book": return R.drawable.ic_book;
            case "tag": return R.drawable.ic_tag;
            case "star": return R.drawable.ic_star;
            case "globe": return R.drawable.ic_globe;
            case "camera": return R.drawable.ic_camera;
            case "clock": return R.drawable.ic_clock;
            default: return R.drawable.ic_folder;
        }
    }

    public static boolean isEmoji(String icon) {
        return icon != null && icon.startsWith("e:");
    }

    /** Иконка категории: векторная или смайлик, который выбрал пользователь. */
    public static View view(Context c, String icon, int tint, int sizeDp) {
        if (isEmoji(icon)) {
            TextView t = new TextView(c);
            t.setText(icon.substring(2));
            t.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.dp(sizeDp) * 0.86f);
            t.setGravity(Gravity.CENTER);
            t.setIncludeFontPadding(false);
            t.setLayoutParams(Ui.lp(Ui.dp(sizeDp + 6), Ui.dp(sizeDp + 6)));
            return t;
        }
        return Ui.icon(c, res(icon), tint, sizeDp);
    }

    // ---------- флаги стран ----------

    /** 🇳🇱 из «NL». */
    public static String flag(String cc) {
        if (cc == null || cc.length() != 2) return "";
        cc = cc.toUpperCase(java.util.Locale.ROOT);
        int a = cc.charAt(0) - 'A' + 0x1F1E6, b = cc.charAt(1) - 'A' + 0x1F1E6;
        if (a < 0x1F1E6 || a > 0x1F1FF || b < 0x1F1E6 || b > 0x1F1FF) return "";
        return new String(Character.toChars(a)) + new String(Character.toChars(b));
    }

    public static String countryName(String cc) {
        if (cc == null || cc.length() != 2) return "";
        return new java.util.Locale("", cc).getDisplayCountry(new java.util.Locale("ru"));
    }

    static final String[] EU = {"AT", "BE", "BG", "HR", "CY", "CZ", "DK", "EE", "FI", "FR", "DE", "GR", "HU", "IE",
            "IT", "LV", "LT", "LU", "MT", "NL", "PL", "PT", "RO", "SK", "SI", "ES", "SE"};

    public static boolean eu(String cc) {
        if (cc == null) return false;
        for (String e : EU) if (e.equalsIgnoreCase(cc)) return true;
        return false;
    }

    /** Код страны на номерном знаке (EU-полоска). */
    public static String plateCode(String cc) {
        if (cc == null) return "";
        switch (cc.toUpperCase(java.util.Locale.ROOT)) {
            case "AT": return "A";
            case "BE": return "B";
            case "DE": return "D";
            case "ES": return "E";
            case "FR": return "F";
            case "HU": return "H";
            case "IT": return "I";
            case "LU": return "L";
            case "MT": return "M";
            case "PT": return "P";
            case "SE": return "S";
            case "FI": return "FIN";
            case "DK": return "DK";
            case "IE": return "IRL";
            case "LT": return "LT";
            case "LV": return "LV";
            case "EE": return "EST";
            case "SI": return "SLO";
            case "SK": return "SK";
            case "CZ": return "CZ";
            case "PL": return "PL";
            case "NL": return "NL";
            case "RO": return "RO";
            case "BG": return "BG";
            case "HR": return "HR";
            case "GR": return "GR";
            case "CY": return "CY";
            default: return cc.toUpperCase(java.util.Locale.ROOT);
        }
    }
}

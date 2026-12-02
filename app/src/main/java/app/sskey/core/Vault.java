package app.sskey.core;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Все данные пользователя (в памяти — только пока приложение разблокировано). */
public final class Vault {

    // Виды категорий
    public static final String K_DOCS = "docs", K_AUTO = "auto", K_CARDS = "cards", K_PASS = "passwords",
            K_NOTES = "notes", K_FILES = "files", K_PHOTOS = "photos", K_CUSTOM = "custom";

    // Виды записей
    public static final String I_DOC = "doc", I_VEHICLE = "vehicle", I_CARD = "card", I_PASS = "password",
            I_NOTE = "note", I_FILE = "file", I_PHOTO = "photo", I_GENERIC = "generic";

    // Виды блоков
    public static final String B_NOTE = "note", B_PHOTO = "photo", B_FILE = "file", B_DOC = "doc", B_DIVIDER = "divider";

    public final List<Category> cats = new ArrayList<>();
    public final List<Item> items = new ArrayList<>();

    public static String newId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    public static final class Category {
        public String id, name, icon, kind, color;
        public int order;
        public boolean hidden;

        JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("name", name);
            o.put("icon", icon);
            o.put("kind", kind);
            o.put("order", order);
            if (color != null) o.put("color", color);
            if (hidden) o.put("hidden", true);
            return o;
        }

        static Category fromJson(JSONObject o) {
            Category c = new Category();
            c.id = o.optString("id");
            c.name = o.optString("name");
            c.icon = o.optString("icon", "folder");
            c.kind = o.optString("kind", K_CUSTOM);
            c.order = o.optInt("order");
            c.hidden = o.optBoolean("hidden");
            c.color = opt(o, "color");
            return c;
        }

        public boolean builtin() {
            return !K_CUSTOM.equals(kind);
        }

        /** Какой вид записи создаётся в этой категории по умолчанию. */
        public String itemKind() {
            switch (kind) {
                case K_DOCS: return I_DOC;
                case K_AUTO: return I_VEHICLE;
                case K_CARDS: return I_CARD;
                case K_PASS: return I_PASS;
                case K_NOTES: return I_NOTE;
                case K_FILES: return I_FILE;
                case K_PHOTOS: return I_PHOTO;
                default: return I_GENERIC;
            }
        }
    }

    public static final class Block {
        public String id, t;
        public String text = "", spans;        // заметка: текст + оформление (JSON)
        public String blob, blob2, thumb, thumb2; // фото / документ (две стороны) и миниатюры
        public String name, mime;              // файл
        public long size;

        public Block() {}

        public Block(String type) {
            id = newId();
            t = type;
        }

        JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("t", t);
            if (text != null && !text.isEmpty()) o.put("text", text);
            if (spans != null) o.put("spans", spans);
            if (blob != null) o.put("blob", blob);
            if (blob2 != null) o.put("blob2", blob2);
            if (thumb != null) o.put("thumb", thumb);
            if (thumb2 != null) o.put("thumb2", thumb2);
            if (name != null) o.put("name", name);
            if (mime != null) o.put("mime", mime);
            if (size > 0) o.put("size", size);
            return o;
        }

        static Block fromJson(JSONObject o) {
            Block b = new Block();
            b.id = o.optString("id", newId());
            b.t = o.optString("t", B_NOTE);
            b.text = o.optString("text", "");
            b.spans = o.has("spans") ? o.optString("spans") : null;
            b.blob = opt(o, "blob");
            b.blob2 = opt(o, "blob2");
            b.thumb = opt(o, "thumb");
            b.thumb2 = opt(o, "thumb2");
            b.name = opt(o, "name");
            b.mime = opt(o, "mime");
            b.size = o.optLong("size");
            return b;
        }

        /** Все id вложений этого блока. */
        public List<String> blobIds() {
            List<String> l = new ArrayList<>();
            if (blob != null) l.add(blob);
            if (blob2 != null) l.add(blob2);
            if (thumb != null) l.add(thumb);
            if (thumb2 != null) l.add(thumb2);
            return l;
        }
    }

    public static final class Item {
        public String id, cat, kind, title = "";
        public boolean fav;
        public long created, updated, order;
        public final Map<String, String> f = new LinkedHashMap<>();
        public final List<Block> blocks = new ArrayList<>();

        public String get(String k) {
            String v = f.get(k);
            return v == null ? "" : v;
        }

        public void set(String k, String v) {
            if (v == null || v.isEmpty()) f.remove(k);
            else f.put(k, v);
        }

        public Block block(String id) {
            for (Block b : blocks) if (b.id.equals(id)) return b;
            return null;
        }

        public Block first(String type) {
            for (Block b : blocks) if (type.equals(b.t)) return b;
            return null;
        }

        public int count(String type) {
            int n = 0;
            for (Block b : blocks) if (type.equals(b.t)) n++;
            return n;
        }

        JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("cat", cat);
            o.put("kind", kind);
            o.put("title", title);
            if (fav) o.put("fav", true);
            o.put("created", created);
            o.put("updated", updated);
            o.put("order", order);
            JSONObject fo = new JSONObject();
            for (Map.Entry<String, String> e : f.entrySet()) fo.put(e.getKey(), e.getValue());
            o.put("f", fo);
            JSONArray ba = new JSONArray();
            for (Block b : blocks) ba.put(b.toJson());
            o.put("blocks", ba);
            return o;
        }

        static Item fromJson(JSONObject o) throws JSONException {
            Item it = new Item();
            it.id = o.optString("id");
            it.cat = o.optString("cat");
            it.kind = o.optString("kind", I_GENERIC);
            it.title = o.optString("title", "");
            it.fav = o.optBoolean("fav");
            it.created = o.optLong("created");
            it.updated = o.optLong("updated");
            it.order = o.optLong("order", it.created);
            JSONObject fo = o.optJSONObject("f");
            if (fo != null) {
                Iterator<String> keys = fo.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    it.f.put(k, fo.optString(k));
                }
            }
            JSONArray ba = o.optJSONArray("blocks");
            if (ba != null) for (int i = 0; i < ba.length(); i++) it.blocks.add(Block.fromJson(ba.getJSONObject(i)));
            return it;
        }

        /** Текст для поиска: только несекретные поля и заметки. */
        public String searchText() {
            StringBuilder sb = new StringBuilder(title).append(' ');
            for (String k : new String[]{"login", "url", "bank", "plate", "year", "doctype", "holder", "vtype"})
                sb.append(get(k)).append(' ');
            for (Block b : blocks) {
                if (B_NOTE.equals(b.t) || B_DIVIDER.equals(b.t)) sb.append(b.text).append(' ');
                if (b.name != null) sb.append(b.name).append(' ');
            }
            return sb.toString().toLowerCase(Locale.ROOT);
        }
    }

    // ---------- доступ ----------

    public Category cat(String id) {
        for (Category c : cats) if (c.id.equals(id)) return c;
        return null;
    }

    public Category catByKind(String kind) {
        for (Category c : cats) if (c.kind.equals(kind)) return c;
        return null;
    }

    public Item item(String id) {
        for (Item i : items) if (i.id.equals(id)) return i;
        return null;
    }

    public List<Category> visibleCats() {
        List<Category> l = new ArrayList<>();
        for (Category c : cats) if (!c.hidden) l.add(c);
        Collections.sort(l, (a, b) -> Integer.compare(a.order, b.order));
        return l;
    }

    public List<Item> itemsIn(String catId) {
        List<Item> l = new ArrayList<>();
        for (Item i : items) if (i.cat.equals(catId)) l.add(i);
        Collections.sort(l, (a, b) -> {
            if (a.fav != b.fav) return a.fav ? -1 : 1;
            return Long.compare(a.order, b.order);
        });
        return l;
    }

    public List<Item> favorites() {
        List<Item> l = new ArrayList<>();
        for (Item i : items) if (i.fav) l.add(i);
        Collections.sort(l, (a, b) -> Long.compare(b.updated, a.updated));
        return l;
    }

    public List<Item> recent(int max) {
        List<Item> l = new ArrayList<>(items);
        Collections.sort(l, (a, b) -> Long.compare(b.updated, a.updated));
        return l.size() > max ? new ArrayList<>(l.subList(0, max)) : l;
    }

    public int count(String catId) {
        int n = 0;
        for (Item i : items) if (i.cat.equals(catId)) n++;
        return n;
    }

    public Item newItem(Category c) {
        Item it = new Item();
        it.id = newId();
        it.cat = c.id;
        it.kind = c.itemKind();
        it.created = it.updated = it.order = System.currentTimeMillis();
        return it;
    }

    public Category addCategory(String name, String icon) {
        Category c = new Category();
        c.id = newId();
        c.name = name;
        c.icon = icon;
        c.kind = K_CUSTOM;
        int max = 0;
        for (Category x : cats) max = Math.max(max, x.order);
        c.order = max + 1;
        cats.add(c);
        return c;
    }

    /** Все id вложений, на которые ссылаются записи. */
    public List<String> allBlobIds() {
        List<String> l = new ArrayList<>();
        for (Item i : items) for (Block b : i.blocks) l.addAll(b.blobIds());
        return l;
    }

    // ---------- JSON ----------

    public String toJson() {
        try {
            JSONObject o = new JSONObject();
            o.put("v", 1);
            JSONArray ca = new JSONArray();
            for (Category c : cats) ca.put(c.toJson());
            o.put("cats", ca);
            JSONArray ia = new JSONArray();
            for (Item i : items) ia.put(i.toJson());
            o.put("items", ia);
            return o.toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    public static Vault fromJson(String s) throws JSONException {
        JSONObject o = new JSONObject(s);
        Vault v = new Vault();
        JSONArray ca = o.optJSONArray("cats");
        if (ca != null) for (int i = 0; i < ca.length(); i++) v.cats.add(Category.fromJson(ca.getJSONObject(i)));
        JSONArray ia = o.optJSONArray("items");
        if (ia != null) for (int i = 0; i < ia.length(); i++) v.items.add(Item.fromJson(ia.getJSONObject(i)));
        return v;
    }

    public static Vault createDefault() {
        Vault v = new Vault();
        v.builtin(K_DOCS, "Документы", "doc", 0);
        v.builtin(K_AUTO, "Авто", "car", 1);
        v.builtin(K_CARDS, "Карты", "card", 2);
        v.builtin(K_PASS, "Пароли", "key", 3);
        v.builtin(K_NOTES, "Заметки", "note", 4);
        v.builtin(K_FILES, "Файлы", "file", 5);
        v.builtin(K_PHOTOS, "Фото", "image", 6);
        return v;
    }

    private void builtin(String kind, String name, String icon, int order) {
        Category c = new Category();
        c.id = kind;
        c.kind = kind;
        c.name = name;
        c.icon = icon;
        c.order = order;
        cats.add(c);
    }

    private static String opt(JSONObject o, String k) {
        if (!o.has(k) || o.isNull(k)) return null;
        String s = o.optString(k, null);
        return s == null || s.isEmpty() ? null : s;
    }
}

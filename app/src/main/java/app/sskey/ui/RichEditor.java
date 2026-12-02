package app.sskey.ui;

import android.app.Activity;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.sskey.R;
import app.sskey.core.Vault;

/** Редактор заметки: панель (жирный, курсив, размер, цвет, разделитель) + поле текста. */
public class RichEditor extends LinearLayout {

    private final EditText edit;
    private final Vault.Block block;
    private final TextView sizeBtn;
    private final View colorDot;
    private final Activity act;

    public RichEditor(Activity a, Vault.Block b) {
        super(a);
        act = a;
        block = b;
        setOrientation(VERTICAL);

        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout tb = Ui.hbox(a);
        tb.setPadding(Ui.dp(2), 0, Ui.dp(2), Ui.dp(4));
        hs.addView(tb);
        addView(hs);

        edit = new EditText(a);
        edit.setText(RichText.build(b.text, b.spans));
        edit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        edit.setTextColor(Th.text);
        edit.setHintTextColor(Th.text3);
        edit.setHint("Текст заметки");
        edit.setBackground(null);
        edit.setPadding(Ui.dp(4), Ui.dp(6), Ui.dp(4), Ui.dp(6));
        edit.setGravity(Gravity.TOP | Gravity.START);
        edit.setMinLines(3);
        edit.setLineSpacing(0, 1.18f);
        edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        edit.setTextCursorDrawable(Ui.cursor());
        edit.setHighlightColor(Th.accentSoft);
        Ui.noLearning(edit);
        addView(edit, Ui.lp(Ui.MATCH, Ui.WRAP));

        tb.addView(tool(a, R.drawable.ic_bold, () -> style(Typeface.BOLD)));
        tb.addView(tool(a, R.drawable.ic_italic, () -> style(Typeface.ITALIC)));
        sizeBtn = Ui.text(a, "M", 14, Th.text, 700);
        sizeBtn.setGravity(Gravity.CENTER);
        Ui.bg(sizeBtn, Th.surface3, 10);
        sizeBtn.setOnClickListener(v -> cycleSize());
        tb.addView(sizeBtn, toolLp());
        FrameLayout cb = new FrameLayout(a);
        colorDot = new View(a);
        colorDot.setBackground(Ui.circle(0xFFFF9F0A));
        cb.addView(colorDot, Ui.flp(Ui.dp(18), Ui.dp(18), Gravity.CENTER));
        Ui.bg(cb, Th.surface3, 10);
        cb.setOnClickListener(v -> pickColor());
        tb.addView(cb, toolLp());
        tb.addView(tool(a, R.drawable.ic_divider, this::divider));
    }

    private LinearLayout.LayoutParams toolLp() {
        LinearLayout.LayoutParams p = Ui.lp(Ui.dp(40), Ui.dp(36));
        p.rightMargin = Ui.dp(6);
        return p;
    }

    private View tool(Activity a, int icon, Runnable r) {
        FrameLayout f = new FrameLayout(a);
        f.addView(Ui.icon(a, icon, Th.text, 20), Ui.flp(Ui.dp(20), Ui.dp(20), Gravity.CENTER));
        Ui.bg(f, Th.surface3, 10);
        f.setClickable(true);
        f.setOnClickListener(v -> r.run());
        f.setLayoutParams(toolLp());
        return f;
    }

    private int[] sel() {
        Editable e = edit.getText();
        return RichText.range(e, edit.getSelectionStart(), edit.getSelectionEnd());
    }

    private void style(int s) {
        int[] r = sel();
        RichText.toggleStyle(edit.getText(), r[0], r[1], s);
    }

    private void cycleSize() {
        int[] r = sel();
        float cur = RichText.sizeAt(edit.getText(), r[0]);
        int idx = 1;
        for (int i = 0; i < RichText.SIZES.length; i++) if (Math.abs(RichText.SIZES[i] - cur) < 0.01f) idx = i;
        idx = (idx + 1) % RichText.SIZES.length;
        RichText.size(edit.getText(), r[0], r[1], RichText.SIZES[idx]);
        sizeBtn.setText(RichText.SIZE_NAMES[idx]);
    }

    private void pickColor() {
        final int[] r = sel();
        Ui.hideKeyboard(edit);
        Sheet.colors(act, "Цвет текста", Th.NOTE_COLORS, -1, col -> {
            RichText.color(edit.getText(), r[0], r[1], col);
            colorDot.setBackground(Ui.circle(col == 0 ? Th.text : col));
        });
    }

    private void divider() {
        int pos = Math.max(0, edit.getSelectionEnd());
        int np = RichText.insertDivider(edit.getText(), pos);
        edit.setSelection(Math.min(np, edit.length()));
    }

    /** Записать текст и оформление обратно в блок. */
    public void commit() {
        Editable e = edit.getText();
        block.text = e.toString();
        block.spans = RichText.toJson(e);
    }

    public EditText edit() {
        return edit;
    }
}

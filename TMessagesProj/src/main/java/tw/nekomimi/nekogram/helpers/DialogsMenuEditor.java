package tw.nekomimi.nekogram.helpers;

import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Components.LayoutHelper;

import java.util.ArrayList;

/** Editor for the main screen ⋮ menu: on/off per item, move up/down, add/remove gaps. */
public final class DialogsMenuEditor {

    private DialogsMenuEditor() {
    }

    public static AlertDialog create(Context context) {
        final ArrayList<String> entries = DialogsMenuLayout.load();
        final ArrayList<String> hiddenOnly = new ArrayList<>();
        for (String e : entries) {
            if (!DialogsMenuLayout.GAP.equals(e) && !DialogsMenuLayout.hasOwnToggle(e) && !DialogsMenuLayout.isEnabled(e)) {
                hiddenOnly.add(e);
            }
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle(LocaleController.getString(R.string.CustomDialogsMenu));

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);

        TextView hint = new TextView(context);
        hint.setText(LocaleController.getString(R.string.DialogsMenuEditorHint));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        hint.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
        hint.setPadding(AndroidUtilities.dp(24), AndroidUtilities.dp(4), AndroidUtilities.dp(24), AndroidUtilities.dp(8));
        root.addView(hint, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        ScrollView scrollView = new ScrollView(context) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int max = (int) (AndroidUtilities.displaySize.y * 0.55f);
                super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST));
            }
        };
        final LinearLayout list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        scrollView.addView(list, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        root.addView(scrollView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        final Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            list.removeAllViews();
            for (int i = 0; i < entries.size(); i++) {
                final int index = i;
                final String entry = entries.get(i);
                LinearLayout row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);

                row.addView(arrow(context, R.drawable.msg_go_up, index > 0, () -> {
                    entries.remove(index);
                    entries.add(index - 1, entry);
                    DialogsMenuLayout.save(entries, hiddenOnly);
                    rebuild[0].run();
                }), LayoutHelper.createLinear(36, 48));
                row.addView(arrow(context, R.drawable.msg_go_down, index < entries.size() - 1, () -> {
                    entries.remove(index);
                    entries.add(index + 1, entry);
                    DialogsMenuLayout.save(entries, hiddenOnly);
                    rebuild[0].run();
                }), LayoutHelper.createLinear(36, 48));

                if (DialogsMenuLayout.GAP.equals(entry)) {
                    TextView gap = new TextView(context);
                    gap.setText("—— " + LocaleController.getString(R.string.DialogsMenuGap) + " ——");
                    gap.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
                    gap.setGravity(Gravity.CENTER);
                    gap.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
                    row.addView(gap, LayoutHelper.createLinear(0, 48, 1f));
                    row.addView(arrow(context, R.drawable.msg_delete, true, () -> {
                        entries.remove(index);
                        DialogsMenuLayout.save(entries, hiddenOnly);
                        rebuild[0].run();
                    }), LayoutHelper.createLinear(48, 48));
                } else {
                    TextCheckCell cell = new TextCheckCell(context);
                    boolean enabled = DialogsMenuLayout.hasOwnToggle(entry) ? DialogsMenuLayout.isEnabled(entry) : !hiddenOnly.contains(entry);
                    cell.setTextAndCheck(DialogsMenuLayout.title(entry), enabled, false);
                    cell.setBackground(Theme.getSelectorDrawable(false));
                    cell.setOnClickListener(v -> {
                        boolean now = !cell.isChecked();
                        cell.setChecked(now);
                        if (DialogsMenuLayout.hasOwnToggle(entry)) {
                            DialogsMenuLayout.setOwnToggle(entry, now);
                        } else {
                            if (now) {
                                hiddenOnly.remove(entry);
                            } else if (!hiddenOnly.contains(entry)) {
                                hiddenOnly.add(entry);
                            }
                        }
                        DialogsMenuLayout.save(entries, hiddenOnly);
                    });
                    row.addView(cell, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
                }
                list.addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
            }
        };
        rebuild[0].run();

        builder.setView(root);
        builder.setPositiveButton(LocaleController.getString(R.string.OK), null);
        builder.setNeutralButton(LocaleController.getString(R.string.DialogsMenuAddGap), null);
        builder.setNegativeButton(LocaleController.getString(R.string.DialogsMenuReset), null);
        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(d -> {
            android.view.View add = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
            if (add != null) {
                add.setOnClickListener(v -> {
                    entries.add(0, DialogsMenuLayout.GAP);
                    DialogsMenuLayout.save(entries, hiddenOnly);
                    rebuild[0].run();
                    scrollView.post(() -> scrollView.fullScroll(ScrollView.FOCUS_UP));
                });
            }
            android.view.View reset = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
            if (reset != null) {
                reset.setOnClickListener(v -> {
                    DialogsMenuLayout.reset();
                    entries.clear();
                    entries.addAll(DialogsMenuLayout.load());
                    hiddenOnly.clear();
                    rebuild[0].run();
                });
            }
        });
        return dialog;
    }

    private static ImageView arrow(Context context, int icon, boolean enabled, Runnable action) {
        ImageView imageView = new ImageView(context);
        imageView.setScaleType(ImageView.ScaleType.CENTER);
        imageView.setImageResource(icon);
        imageView.setColorFilter(new PorterDuffColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon), PorterDuff.Mode.MULTIPLY));
        imageView.setAlpha(enabled ? 1f : 0.25f);
        imageView.setEnabled(enabled);
        imageView.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector), Theme.RIPPLE_MASK_CIRCLE_20DP));
        imageView.setOnClickListener(v -> {
            if (enabled) action.run();
        });
        return imageView;
    }
}

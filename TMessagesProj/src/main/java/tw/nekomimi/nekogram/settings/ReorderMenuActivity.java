package tw.nekomimi.nekogram.settings;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.CheckBoxSquare;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.Switch;

import java.util.ArrayList;
import java.util.Collections;

import static org.telegram.messenger.AndroidUtilities.dp;

/**
 * Full page menu editor in the entinyGram style, with a few extras:
 * a live preview of the menu at the top, rounded cards, tinted icon tiles, a hidden state per row,
 * dashed dividers that can be added, dragged and removed, "show all" and a confirmed reset.
 */
public class ReorderMenuActivity extends BaseFragment {

    public static final String GAP = "|";

    public interface Spec {
        CharSequence title();
        CharSequence description();
        ArrayList<String> load();
        void save(java.util.List<String> entries);
        void reset();
        boolean supportsDividers();
        int icon(String key);
        CharSequence label(String key);
        boolean isShown(String key);
        void setShown(String key, boolean shown);
        default boolean canCompact(String key) { return false; }
        default boolean isCompact(String key) { return false; }
        default void setCompact(String key, boolean compact) {}
        /** false = a plain switch page with the same cards (no drag, no preview, no dividers). */
        default boolean reorderable() { return true; }
        /** 0 = popup menu, 1 = selection action bar, 2 = delete dialog with checkboxes. */
        default int previewStyle() { return 0; }
        /** Whether the item appears in the live preview (defaults to its switch). */
        default boolean previewVisible(String key) { return isShown(key); }
    }

    private final Spec spec;

    public ReorderMenuActivity(Spec spec) {
        this.spec = spec;
    }

    private static final int TYPE_ITEM = 0;
    private static final int TYPE_ACTION = 1;
    private static final int TYPE_SPACE = 2;
    private static final int TYPE_INFO = 3;
    private static final int TYPE_PREVIEW = 4;
    private static final int TYPE_HEADER = 5;

    private static final int ACTION_ADD_GAP = 1;
    private static final int ACTION_SHOW_ALL = 2;
    private static final int ACTION_RESET = 3;

    private static final int CARD_MARGIN = 14;
    private static final int CARD_RADIUS = 18;

    private final ArrayList<String> entries = new ArrayList<>();
    private RecyclerListView listView;
    private ListAdapter adapter;
    private ItemTouchHelper itemTouchHelper;

    // ---------------------------------------------------------------- rows
    // info, preview, space, header, entries..., [add divider], space, actions header, show all, reset, space

    private int rInfo, rPreview, rHeader, rFirstEntry, rAddGap, rActionsHeader, rShowAll, rReset, rCount;

    private void updateRows() {
        int r = 0;
        rInfo = spec.description() != null ? r++ : -1;
        rPreview = (spec.reorderable() || spec.previewStyle() != 0) ? r++ : -1;
        r++; // space
        rHeader = r++;
        rFirstEntry = r;
        r += entries.size();
        rAddGap = spec.supportsDividers() ? r++ : -1;
        r++; // space
        rActionsHeader = r++;
        rShowAll = spec.reorderable() ? r++ : -1;
        rReset = r++;
        r++; // bottom space
        rCount = r;
    }

    private int entryIndex(int position) {
        int i = position - rFirstEntry;
        return i >= 0 && i < entries.size() ? i : -1;
    }

    private void loadEntries() {
        entries.clear();
        entries.addAll(spec.load());
        updateRows();
    }

    private void save() {
        spec.save(entries);
    }

    private int accent() {
        return Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader);
    }

    private int shownCount() {
        int n = 0;
        for (String e : entries) if (!GAP.equals(e) && spec.isShown(e)) n++;
        return n;
    }

    private int itemCount() {
        int n = 0;
        for (String e : entries) if (!GAP.equals(e)) n++;
        return n;
    }

    // ---------------------------------------------------------------- card backgrounds

    /** Rounded card piece: top corners for the first row of a card, bottom corners for the last. */
    private static GradientDrawable cardBackground(boolean top, boolean bottom) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(Theme.getColor(Theme.key_windowBackgroundWhite));
        float r = dp(CARD_RADIUS);
        d.setCornerRadii(new float[]{top ? r : 0, top ? r : 0, top ? r : 0, top ? r : 0,
                bottom ? r : 0, bottom ? r : 0, bottom ? r : 0, bottom ? r : 0});
        return d;
    }

    private boolean isCardTop(int position) {
        return position == rHeader || position == rActionsHeader;
    }

    private boolean isCardBottom(int position) {
        if (position == rReset) return true;
        if (rAddGap >= 0) return position == rAddGap;
        return entries.size() > 0 && position == rFirstEntry + entries.size() - 1;
    }

    private void applyCard(View view, int position) {
        view.setBackground(cardBackground(isCardTop(position), isCardBottom(position)));
    }

    private void refreshVisibleCards() {
        if (listView == null) return;
        for (int i = 0; i < listView.getChildCount(); i++) {
            View child = listView.getChildAt(i);
            int pos = listView.getChildAdapterPosition(child);
            if (pos == RecyclerView.NO_POSITION) continue;
            int type = adapter.getItemViewType(pos);
            if (type == TYPE_ITEM || type == TYPE_ACTION || type == TYPE_HEADER) {
                applyCard(child, pos);
            }
            if (type == TYPE_HEADER) {
                ((HeaderCell) child).bind();
            }
            if (type == TYPE_PREVIEW) {
                ((PreviewCell) child).rebuild();
            }
        }
    }

    private void refreshPreviewAndHeader() {
        if (adapter == null) return;
        if (rPreview >= 0) adapter.notifyItemChanged(rPreview);
        adapter.notifyItemChanged(rHeader);
    }

    // ---------------------------------------------------------------- fragment

    @Override
    public boolean onFragmentCreate() {
        loadEntries();
        return super.onFragmentCreate();
    }

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle(spec.title());
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        FrameLayout frameLayout = new FrameLayout(context);
        frameLayout.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        fragmentView = frameLayout;

        listView = new RecyclerListView(context);
        listView.setLayoutManager(new LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false));
        listView.setVerticalScrollBarEnabled(false);
        listView.setClipToPadding(false);
        adapter = new ListAdapter(context);
        listView.setAdapter(adapter);
        frameLayout.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        itemTouchHelper = new ItemTouchHelper(new TouchHelperCallback());
        itemTouchHelper.attachToRecyclerView(listView);

        listView.setOnItemClickListener((view, position) -> {
            int idx = entryIndex(position);
            if (idx >= 0) {
                String entry = entries.get(idx);
                ItemCell cell = (ItemCell) view;
                if (GAP.equals(entry)) {
                    // entinyGram style: switching a divider off removes it
                    cell.switchView.setChecked(false, true);
                    listView.postDelayed(() -> removeGapAt(cell), 180);
                    return;
                }
                boolean now = !cell.switchView.isChecked();
                cell.switchView.setChecked(now, true);
                spec.setShown(entry, now);
                cell.updateState(true);
                refreshPreviewAndHeader();
            } else if (position == rAddGap) {
                // a new divider lands at the bottom of the list, right above "Add divider"
                entries.add(GAP);
                save();
                updateRows();
                int at = rFirstEntry + entries.size() - 1;
                adapter.notifyItemInserted(at);
                if (at > rFirstEntry) adapter.notifyItemChanged(at - 1);
                listView.post(this::refreshVisibleCards);
                refreshPreviewAndHeader();
                listView.smoothScrollToPosition(Math.min(rCount - 1, at + 1));
            } else if (position == rShowAll) {
                for (String e : entries) {
                    if (!GAP.equals(e) && !spec.isShown(e)) spec.setShown(e, true);
                }
                adapter.notifyDataSetChanged();
            } else if (position == rReset) {
                AlertDialog.Builder builder = new AlertDialog.Builder(context);
                builder.setTitle(LocaleController.getString(R.string.DialogsMenuReset));
                builder.setMessage(LocaleController.getString(R.string.ReorderResetConfirm));
                builder.setPositiveButton(LocaleController.getString(R.string.OK), (d, w) -> {
                    spec.reset();
                    loadEntries();
                    adapter.notifyDataSetChanged();
                });
                builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
                showDialog(builder.create());
            }
        });
        return fragmentView;
    }

    private void removeGapAt(ItemCell cell) {
        if (cell.holder == null) return;
        int pos = cell.holder.getAdapterPosition();
        int idx = entryIndex(pos);
        if (idx < 0 || !GAP.equals(entries.get(idx))) return;
        entries.remove(idx);
        save();
        updateRows();
        adapter.notifyItemRemoved(pos);
        listView.post(this::refreshVisibleCards);
        refreshPreviewAndHeader();
    }

    // ---------------------------------------------------------------- cells

    /** Live miniature of the menu as it will open, built from the current order. */
    private class PreviewCell extends FrameLayout {
        private final LinearLayout popup;
        private final LinearLayout iconBar;
        private final LinearLayout rows;
        private final TextView label;

        PreviewCell(Context context) {
            super(context);
            int a = accent();
            GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{
                    ColorUtils.setAlphaComponent(a, 0x40), ColorUtils.setAlphaComponent(a, 0x12)});
            bg.setCornerRadius(dp(CARD_RADIUS + 4));
            setBackground(bg);

            label = new TextView(context);
            label.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
            label.setTypeface(AndroidUtilities.bold());
            label.setTextColor(a);
            label.setText(LocaleController.getString(R.string.ReorderPreview));
            label.setCompoundDrawablePadding(dp(6));
            addView(label, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT,
                    (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP, 18, 14, 18, 0));

            popup = new LinearLayout(context);
            popup.setOrientation(LinearLayout.VERTICAL);
            GradientDrawable pbg = new GradientDrawable();
            pbg.setColor(Theme.getColor(Theme.key_windowBackgroundWhite));
            pbg.setCornerRadius(dp(14));
            popup.setBackground(pbg);
            popup.setElevation(dp(6));
            popup.setPadding(0, dp(6), 0, dp(6));
            addView(popup, LayoutHelper.createFrame(230, LayoutHelper.WRAP_CONTENT,
                    (LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT) | Gravity.TOP, 18, 42, 18, 18));

            iconBar = new LinearLayout(context);
            iconBar.setOrientation(LinearLayout.HORIZONTAL);
            iconBar.setGravity(Gravity.CENTER);
            popup.addView(iconBar, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 40));

            rows = new LinearLayout(context);
            rows.setOrientation(LinearLayout.VERTICAL);
            popup.addView(rows, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
            rebuild();
        }

        private void setPopupWidth(int widthDp) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) popup.getLayoutParams();
            if (lp == null) return;
            int w = widthDp < 0 ? LayoutHelper.MATCH_PARENT : dp(widthDp);
            if (lp.width != w) {
                lp.width = w;
                popup.setLayoutParams(lp);
            }
        }

        /** The bar that shows on top of a chat when a message is selected. */
        private void rebuildActionBar(Context context) {
            setPopupWidth(-1);
            popup.setPadding(0, 0, 0, 0);
            rows.setVisibility(GONE);
            iconBar.setVisibility(VISIBLE);
            iconBar.setGravity(Gravity.CENTER_VERTICAL);
            iconBar.setPadding(dp(4), 0, dp(4), 0);
            ViewGroup.LayoutParams barLp = iconBar.getLayoutParams();
            if (barLp != null && barLp.height != dp(52)) { barLp.height = dp(52); iconBar.setLayoutParams(barLp); }
            int iconColor = Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon);
            ImageView close = new ImageView(context);
            close.setScaleType(ImageView.ScaleType.CENTER);
            close.setImageResource(R.drawable.msg_close);
            close.setColorFilter(new PorterDuffColorFilter(iconColor, PorterDuff.Mode.MULTIPLY));
            iconBar.addView(close, LayoutHelper.createLinear(44, 44));
            TextView count = new TextView(context);
            count.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
            count.setTypeface(AndroidUtilities.bold());
            count.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            count.setText("1");
            count.setGravity(Gravity.CENTER_VERTICAL);
            iconBar.addView(count, LayoutHelper.createLinear(0, 44, 1f, 8, 0, 0, 0));
            for (String e : entries) {
                if (GAP.equals(e) || !spec.previewVisible(e)) continue;
                ImageView iv = new ImageView(context);
                iv.setScaleType(ImageView.ScaleType.CENTER);
                int res = spec.icon(e);
                if (res != 0) iv.setImageResource(res);
                iv.setColorFilter(new PorterDuffColorFilter(iconColor, PorterDuff.Mode.MULTIPLY));
                iconBar.addView(iv, LayoutHelper.createLinear(42, 44));
            }
            ImageView more = new ImageView(context);
            more.setScaleType(ImageView.ScaleType.CENTER);
            more.setImageResource(R.drawable.ic_ab_other);
            more.setColorFilter(new PorterDuffColorFilter(iconColor, PorterDuff.Mode.MULTIPLY));
            iconBar.addView(more, LayoutHelper.createLinear(40, 44));
        }

        /** The "Delete message" dialog, with each option's default tick. */
        private void rebuildDeleteDialog(Context context) {
            setPopupWidth(260);
            popup.setPadding(0, dp(14), 0, dp(10));
            iconBar.setVisibility(GONE);
            rows.setVisibility(VISIBLE);
            int textColor = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText);
            TextView title = new TextView(context);
            title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            title.setTypeface(AndroidUtilities.bold());
            title.setTextColor(textColor);
            title.setText(LocaleController.getString(R.string.DeleteSingleMessagesTitle));
            title.setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
            rows.addView(title, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 18, 0, 18, 8));
            for (String e : entries) {
                if (GAP.equals(e)) continue;
                LinearLayout row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(16), 0, dp(16), 0);
                CheckBoxSquare box = new CheckBoxSquare(context, true);
                box.setChecked(spec.previewVisible(e), false);
                TextView tv = new TextView(context);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
                tv.setTextColor(textColor);
                tv.setSingleLine(true);
                tv.setEllipsize(TextUtils.TruncateAt.END);
                tv.setText(spec.label(e));
                if (LocaleController.isRTL) {
                    tv.setGravity(Gravity.RIGHT);
                    row.addView(tv, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f, Gravity.CENTER_VERTICAL, 0, 0, 12, 0));
                    row.addView(box, LayoutHelper.createLinear(18, 18));
                } else {
                    row.addView(box, LayoutHelper.createLinear(18, 18));
                    row.addView(tv, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f, Gravity.CENTER_VERTICAL, 12, 0, 0, 0));
                }
                rows.addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 34));
            }
            LinearLayout buttons = new LinearLayout(context);
            buttons.setOrientation(LinearLayout.HORIZONTAL);
            buttons.setGravity((LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT) | Gravity.CENTER_VERTICAL);
            TextView cancel = new TextView(context);
            cancel.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
            cancel.setTypeface(AndroidUtilities.bold());
            cancel.setTextColor(accent());
            cancel.setText(LocaleController.getString(R.string.Cancel));
            TextView del = new TextView(context);
            del.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
            del.setTypeface(AndroidUtilities.bold());
            del.setTextColor(Theme.getColor(Theme.key_text_RedBold));
            del.setText(LocaleController.getString(R.string.Delete));
            buttons.addView(cancel, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 0, 0, 18, 0));
            buttons.addView(del, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
            rows.addView(buttons, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 36, 18, 8, 18, 0));
        }

        void rebuild() {
            Context context = getContext();
            iconBar.removeAllViews();
            rows.removeAllViews();
            int style = spec.previewStyle();
            if (style == 1) {
                rebuildActionBar(context);
                return;
            } else if (style == 2) {
                rebuildDeleteDialog(context);
                return;
            }
            int iconColor = Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon);
            int textColor = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText);
            int shown = 0;
            boolean lastWasGap = true;
            int compactCount = 0;
            for (String e : entries) {
                if (GAP.equals(e) || !spec.isShown(e) || !spec.canCompact(e) || !spec.isCompact(e)) continue;
                if (compactCount >= 6) break;
                ImageView iv = new ImageView(context);
                iv.setScaleType(ImageView.ScaleType.CENTER);
                int res = spec.icon(e);
                if (res != 0) iv.setImageResource(res);
                iv.setColorFilter(new PorterDuffColorFilter(iconColor, PorterDuff.Mode.MULTIPLY));
                iconBar.addView(iv, LayoutHelper.createLinear(0, 40, 1f));
                compactCount++;
            }
            iconBar.setVisibility(compactCount > 0 ? VISIBLE : GONE);
            if (compactCount > 0) {
                View sep = new View(context);
                sep.setBackgroundColor(Theme.getColor(Theme.key_divider));
                rows.addView(sep, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 1, 0, 2, 0, 4));
            }
            int more = 0;
            for (String e : entries) {
                if (GAP.equals(e)) {
                    if (!lastWasGap && shown < 7) {
                        View gap = new View(context);
                        gap.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
                        rows.addView(gap, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 6, 0, 3, 0, 3));
                        lastWasGap = true;
                    }
                    continue;
                }
                if (!spec.isShown(e)) continue;
                if (spec.canCompact(e) && spec.isCompact(e)) continue;
                if (shown >= 7) {
                    more++;
                    continue;
                }
                LinearLayout row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(14), 0, dp(14), 0);
                ImageView iv = new ImageView(context);
                iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                int res = spec.icon(e);
                if (res != 0) iv.setImageResource(res);
                iv.setColorFilter(new PorterDuffColorFilter(iconColor, PorterDuff.Mode.MULTIPLY));
                TextView tv = new TextView(context);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
                tv.setTextColor(textColor);
                tv.setSingleLine(true);
                tv.setEllipsize(TextUtils.TruncateAt.END);
                tv.setText(spec.label(e));
                if (LocaleController.isRTL) {
                    row.addView(tv, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f, Gravity.CENTER_VERTICAL, 0, 0, 12, 0));
                    row.addView(iv, LayoutHelper.createLinear(20, 20));
                    tv.setGravity(Gravity.RIGHT);
                } else {
                    row.addView(iv, LayoutHelper.createLinear(20, 20));
                    row.addView(tv, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f, Gravity.CENTER_VERTICAL, 12, 0, 0, 0));
                }
                rows.addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 36));
                shown++;
                lastWasGap = false;
            }
            if (more > 0) {
                TextView tv = new TextView(context);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
                tv.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2));
                tv.setGravity(Gravity.CENTER);
                tv.setText("+" + more);
                rows.addView(tv, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 24));
            }
        }
    }

    private class HeaderCell extends FrameLayout {
        final TextView title;
        final TextView counter;

        HeaderCell(Context context) {
            super(context);
            boolean rtl = LocaleController.isRTL;
            title = new TextView(context);
            title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
            title.setTypeface(AndroidUtilities.bold());
            title.setTextColor(accent());
            addView(title, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT,
                    (rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL, 20, 6, 20, 0));

            counter = new TextView(context);
            counter.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
            counter.setTypeface(AndroidUtilities.bold());
            counter.setPadding(dp(10), dp(3), dp(10), dp(3));
            addView(counter, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT,
                    (rtl ? Gravity.LEFT : Gravity.RIGHT) | Gravity.CENTER_VERTICAL, 18, 6, 18, 0));
        }

        void setTitle(CharSequence text, boolean withCounter) {
            title.setText(text);
            counter.setVisibility(withCounter ? VISIBLE : GONE);
            if (withCounter) bind();
        }

        void bind() {
            int a = accent();
            counter.setTextColor(a);
            counter.setBackground(Theme.createRoundRectDrawable(dp(11), ColorUtils.setAlphaComponent(a, 0x22)));
            counter.setText(LocaleController.formatString(R.string.ReorderShownCount, shownCount(), itemCount()));
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(dp(52), MeasureSpec.EXACTLY));
        }
    }

    private class ItemCell extends FrameLayout {
        final ImageView dragView;
        int textStartDp = 98;
        final FrameLayout iconTile;
        final ImageView iconView;
        final TextView textView;
        final TextView subView;
        final Switch switchView;
        final ImageView deleteView;
        final TextView chipView;
        final Paint dashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        RecyclerView.ViewHolder holder;
        String entry;
        boolean gap;
        boolean drawDivider;

        @SuppressLint("ClickableViewAccessibility")
        ItemCell(Context context) {
            super(context);
            setWillNotDraw(false);
            boolean rtl = LocaleController.isRTL;
            int side = rtl ? Gravity.RIGHT : Gravity.LEFT;
            int otherSide = rtl ? Gravity.LEFT : Gravity.RIGHT;

            dashPaint.setStyle(Paint.Style.STROKE);
            dashPaint.setStrokeWidth(dp(1.5f));
            dashPaint.setPathEffect(new DashPathEffect(new float[]{dp(6), dp(5)}, 0));

            dragView = new ImageView(context);
            dragView.setScaleType(ImageView.ScaleType.CENTER);
            dragView.setImageResource(R.drawable.list_reorder);
            dragView.setColorFilter(new PorterDuffColorFilter(Theme.getColor(Theme.key_stickers_menu), PorterDuff.Mode.MULTIPLY));
            dragView.setOnTouchListener((v, event) -> {
                if (event.getAction() == MotionEvent.ACTION_DOWN && holder != null) {
                    itemTouchHelper.startDrag(holder);
                }
                return false;
            });
            addView(dragView, LayoutHelper.createFrame(44, 60, side | Gravity.CENTER_VERTICAL, 4, 0, 4, 0));

            iconTile = new FrameLayout(context);
            int lead = spec.reorderable() ? 48 : 16;
            textStartDp = lead + 50;
            if (!spec.reorderable()) dragView.setVisibility(GONE);
            addView(iconTile, LayoutHelper.createFrame(36, 36, side | Gravity.CENTER_VERTICAL, rtl ? 0 : lead, 0, rtl ? lead : 0, 0));
            iconView = new ImageView(context);
            iconView.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            iconTile.addView(iconView, LayoutHelper.createFrame(22, 22, Gravity.CENTER));

            LinearLayout texts = new LinearLayout(context);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setGravity((rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
            addView(texts, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, side | Gravity.CENTER_VERTICAL, rtl ? 72 : textStartDp, 0, rtl ? textStartDp : 72, 0));

            textView = new TextView(context);
            textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            textView.setSingleLine(true);
            textView.setEllipsize(TextUtils.TruncateAt.END);
            textView.setGravity(rtl ? Gravity.RIGHT : Gravity.LEFT);
            texts.addView(textView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

            subView = new TextView(context);
            subView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
            subView.setSingleLine(true);
            subView.setGravity(rtl ? Gravity.RIGHT : Gravity.LEFT);
            subView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2));
            subView.setText(LocaleController.getString(R.string.ReorderHiddenHint));
            texts.addView(subView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 1, 0, 0));

            switchView = new Switch(context);
            switchView.setColors(Theme.key_switchTrack, Theme.key_switchTrackChecked, Theme.key_windowBackgroundWhite, Theme.key_windowBackgroundWhite);
            addView(switchView, LayoutHelper.createFrame(37, 20, otherSide | Gravity.CENTER_VERTICAL, 20, 0, 20, 0));

            deleteView = new ImageView(context);
            deleteView.setScaleType(ImageView.ScaleType.CENTER);
            deleteView.setImageResource(R.drawable.msg_close);
            deleteView.setColorFilter(new PorterDuffColorFilter(Theme.getColor(Theme.key_text_RedRegular), PorterDuff.Mode.MULTIPLY));
            deleteView.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector), Theme.RIPPLE_MASK_CIRCLE_20DP));
            deleteView.setOnClickListener(v -> {
                if (holder == null) return;
                int pos = holder.getAdapterPosition();
                int idx = entryIndex(pos);
                if (idx >= 0 && GAP.equals(entries.get(idx))) {
                    entries.remove(idx);
                    save();
                    updateRows();
                    adapter.notifyItemRemoved(pos);
                    listView.post(ReorderMenuActivity.this::refreshVisibleCards);
                    refreshPreviewAndHeader();
                }
            });
            addView(deleteView, LayoutHelper.createFrame(44, 44, otherSide | Gravity.CENTER_VERTICAL, 10, 0, 10, 0));

            chipView = new TextView(context);
            chipView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
            chipView.setTypeface(AndroidUtilities.bold());
            chipView.setGravity(Gravity.CENTER);
            chipView.setPadding(dp(10), 0, dp(10), 0);
            chipView.setOnClickListener(v -> {
                if (entry == null || !spec.canCompact(entry) || !spec.isShown(entry)) return;
                spec.setCompact(entry, !spec.isCompact(entry));
                updateChip();
                refreshPreviewAndHeader();
            });
            addView(chipView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 26, otherSide | Gravity.CENTER_VERTICAL, rtl ? 70 : 0, 0, rtl ? 0 : 70, 0));
        }

        void updateChip() {
            if (entry == null || gap || !spec.canCompact(entry)) {
                chipView.setVisibility(GONE);
                return;
            }
            chipView.setVisibility(VISIBLE);
            boolean compact = spec.isCompact(entry);
            boolean shown = spec.isShown(entry);
            chipView.setText(LocaleController.getString(compact ? R.string.MenuModeIcon : R.string.MenuModeText));
            int color = compact ? accent() : Theme.getColor(Theme.key_windowBackgroundWhiteGrayText);
            chipView.setTextColor(color);
            chipView.setBackground(Theme.createRoundRectDrawable(dp(13), ColorUtils.setAlphaComponent(color, 0x26)));
            chipView.setAlpha(shown ? 1f : 0.4f);
        }

        /** Dims a hidden item and shows the "Hidden" hint under its name. */
        void updateState(boolean animated) {
            if (gap) return;
            if (!spec.reorderable()) {
                iconTile.setAlpha(1f);
                textView.setAlpha(1f);
                subView.setVisibility(GONE);
                updateChip();
                return;
            }
            boolean shown = spec.isShown(entry);
            float alpha = shown ? 1f : 0.45f;
            if (animated) {
                iconTile.animate().alpha(alpha).setDuration(180).setInterpolator(CubicBezierInterpolator.DEFAULT).start();
                textView.animate().alpha(shown ? 1f : 0.6f).setDuration(180).start();
            } else {
                iconTile.setAlpha(alpha);
                textView.setAlpha(shown ? 1f : 0.6f);
            }
            subView.setVisibility(shown ? GONE : VISIBLE);
            updateChip();
        }

        void bind(String entry, boolean divider) {
            this.entry = entry;
            this.drawDivider = divider;
            gap = GAP.equals(entry);
            int a = accent();
            if (gap) {
                // entinyGram style: a divider is an ordinary row with a switch, nothing special drawn
                iconTile.setBackground(Theme.createRoundRectDrawable(dp(11), ColorUtils.setAlphaComponent(a, 0x1f)));
                iconView.setImageResource(R.drawable.msg_list);
                iconView.setColorFilter(new PorterDuffColorFilter(a, PorterDuff.Mode.SRC_IN));
                iconTile.setAlpha(1f);
                textView.setText(LocaleController.getString(R.string.DialogsMenuGap));
                textView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
                textView.setAlpha(1f);
                subView.setVisibility(GONE);
                switchView.setVisibility(VISIBLE);
                switchView.setChecked(true, false);
                deleteView.setVisibility(GONE);
                chipView.setVisibility(GONE);
                dashPaint.setColor(ColorUtils.setAlphaComponent(a, 0x80));
            } else {
                iconTile.setBackground(Theme.createRoundRectDrawable(dp(11), ColorUtils.setAlphaComponent(a, 0x1f)));
                int icon = spec.icon(entry);
                if (icon != 0) {
                    iconView.setImageResource(icon);
                } else {
                    iconView.setImageDrawable(null);
                }
                iconView.setColorFilter(new PorterDuffColorFilter(a, PorterDuff.Mode.SRC_IN));
                textView.setText(spec.label(entry));
                textView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
                switchView.setVisibility(VISIBLE);
                deleteView.setVisibility(GONE);
                switchView.setChecked(spec.isShown(entry), false);
                updateState(false);
            }
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            boolean rtl = LocaleController.isRTL;
            if (drawDivider) {
                Paint p = Theme.dividerPaint;
                if (p != null) {
                    canvas.drawLine(rtl ? 0 : dp(textStartDp), getMeasuredHeight() - 1, getMeasuredWidth() - (rtl ? dp(textStartDp) : 0), getMeasuredHeight() - 1, p);
                }
            }
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(dp(60), MeasureSpec.EXACTLY));
        }
    }

    private class ActionCell extends FrameLayout {
        final FrameLayout iconTile;
        final ImageView iconView;
        final TextView textView;

        ActionCell(Context context) {
            super(context);
            boolean rtl = LocaleController.isRTL;
            int side = rtl ? Gravity.RIGHT : Gravity.LEFT;
            iconTile = new FrameLayout(context);
            addView(iconTile, LayoutHelper.createFrame(36, 36, side | Gravity.CENTER_VERTICAL, 16, 0, 16, 0));
            iconView = new ImageView(context);
            iconView.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            iconTile.addView(iconView, LayoutHelper.createFrame(22, 22, Gravity.CENTER));
            textView = new TextView(context);
            textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            textView.setSingleLine(true);
            textView.setGravity((rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
            addView(textView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, side, rtl ? 16 : 66, 0, rtl ? 66 : 16, 0));
        }

        void set(int icon, CharSequence text, int color) {
            iconView.setImageResource(icon);
            iconView.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
            iconTile.setBackground(Theme.createRoundRectDrawable(dp(11), ColorUtils.setAlphaComponent(color, 0x1f)));
            textView.setText(text);
            textView.setTextColor(color);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(dp(56), MeasureSpec.EXACTLY));
        }
    }

    // ---------------------------------------------------------------- adapter

    private class ListAdapter extends RecyclerListView.SelectionAdapter {
        private final Context context;

        ListAdapter(Context context) {
            this.context = context;
        }

        @Override
        public int getItemCount() {
            return rCount;
        }

        @Override
        public int getItemViewType(int position) {
            if (position == rInfo) return TYPE_INFO;
            if (position == rPreview) return TYPE_PREVIEW;
            if (position == rHeader || position == rActionsHeader) return TYPE_HEADER;
            if (entryIndex(position) >= 0) return TYPE_ITEM;
            if (position == rAddGap || position == rShowAll || position == rReset) return TYPE_ACTION;
            return TYPE_SPACE;
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            int type = holder.getItemViewType();
            if (type == TYPE_ITEM) {
                return entryIndex(holder.getAdapterPosition()) >= 0;
            }
            return type == TYPE_ACTION;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view;
            RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT);
            switch (viewType) {
                case TYPE_ITEM:
                    view = new ItemCell(context);
                    lp.leftMargin = lp.rightMargin = dp(CARD_MARGIN);
                    break;
                case TYPE_ACTION:
                    view = new ActionCell(context);
                    lp.leftMargin = lp.rightMargin = dp(CARD_MARGIN);
                    break;
                case TYPE_HEADER:
                    view = new HeaderCell(context);
                    lp.leftMargin = lp.rightMargin = dp(CARD_MARGIN);
                    break;
                case TYPE_PREVIEW:
                    view = new PreviewCell(context);
                    lp.leftMargin = lp.rightMargin = dp(CARD_MARGIN);
                    break;
                case TYPE_INFO: {
                    TextView tv = new TextView(context);
                    tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
                    tv.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2));
                    tv.setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
                    tv.setPadding(dp(CARD_MARGIN + 6), dp(14), dp(CARD_MARGIN + 6), dp(14));
                    view = tv;
                    break;
                }
                default:
                    view = new View(context);
                    lp.height = dp(16);
                    break;
            }
            view.setLayoutParams(lp);
            RecyclerListView.Holder holder = new RecyclerListView.Holder(view);
            if (view instanceof ItemCell) {
                ((ItemCell) view).holder = holder;
            }
            return holder;
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            int type = holder.getItemViewType();
            if (type == TYPE_ITEM) {
                ItemCell cell = (ItemCell) holder.itemView;
                cell.holder = holder;
                int idx = entryIndex(position);
                boolean last = idx == entries.size() - 1;
                cell.bind(entries.get(idx), !(last && rAddGap < 0));
                applyCard(cell, position);
            } else if (type == TYPE_INFO) {
                ((TextView) holder.itemView).setText(spec.description());
            } else if (type == TYPE_PREVIEW) {
                ((PreviewCell) holder.itemView).rebuild();
            } else if (type == TYPE_HEADER) {
                HeaderCell cell = (HeaderCell) holder.itemView;
                if (position == rHeader) {
                    if (spec.reorderable()) {
                        cell.setTitle(LocaleController.getString(R.string.ReorderItems), true);
                    } else {
                        cell.setTitle(spec.title(), false);
                    }
                } else {
                    cell.setTitle(LocaleController.getString(R.string.ReorderActions), false);
                }
                applyCard(cell, position);
            } else if (type == TYPE_ACTION) {
                ActionCell cell = (ActionCell) holder.itemView;
                int a = accent();
                if (position == rAddGap) {
                    cell.set(R.drawable.msg_add, LocaleController.getString(R.string.DialogsMenuAddGap), a);
                } else if (position == rShowAll) {
                    cell.set(R.drawable.msg_view_file, LocaleController.getString(R.string.ReorderShowAll), a);
                } else {
                    cell.set(R.drawable.msg_reset, LocaleController.getString(R.string.DialogsMenuReset), Theme.getColor(Theme.key_text_RedRegular));
                }
                applyCard(cell, position);
            }
        }
    }

    // ---------------------------------------------------------------- drag

    private class TouchHelperCallback extends ItemTouchHelper.Callback {
        @Override
        public boolean isLongPressDragEnabled() {
            return spec.reorderable();
        }

        @Override
        public boolean isItemViewSwipeEnabled() {
            return false;
        }

        @Override
        public int getMovementFlags(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder) {
            if (viewHolder.getItemViewType() != TYPE_ITEM || !spec.reorderable()) {
                return makeMovementFlags(0, 0);
            }
            return makeMovementFlags(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0);
        }

        @Override
        public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder source, @NonNull RecyclerView.ViewHolder target) {
            if (source.getItemViewType() != TYPE_ITEM || target.getItemViewType() != TYPE_ITEM) {
                return false;
            }
            int fromPos = source.getAdapterPosition();
            int toPos = target.getAdapterPosition();
            int from = entryIndex(fromPos);
            int to = entryIndex(toPos);
            if (from < 0 || to < 0) {
                return false;
            }
            Collections.swap(entries, from, to);
            adapter.notifyItemMoved(fromPos, toPos);
            return true;
        }

        @Override
        public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
        }

        @Override
        public void onSelectedChanged(RecyclerView.ViewHolder viewHolder, int actionState) {
            if (actionState != ItemTouchHelper.ACTION_STATE_IDLE && viewHolder != null) {
                listView.cancelClickRunnables(false);
                View v = viewHolder.itemView;
                v.setPressed(true);
                v.setBackground(cardBackground(true, true));
                v.animate().scaleX(1.03f).scaleY(1.03f).translationZ(dp(8)).setDuration(160).setInterpolator(CubicBezierInterpolator.EASE_OUT).start();
                try {
                    v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                } catch (Exception ignore) {
                }
            }
            super.onSelectedChanged(viewHolder, actionState);
        }

        @Override
        public void clearView(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder) {
            super.clearView(recyclerView, viewHolder);
            View v = viewHolder.itemView;
            v.setPressed(false);
            v.animate().scaleX(1f).scaleY(1f).translationZ(0).setDuration(160).setInterpolator(CubicBezierInterpolator.EASE_OUT).start();
            save();
            listView.post(() -> {
                adapter.notifyItemRangeChanged(rFirstEntry, entries.size());
                refreshPreviewAndHeader();
            });
        }
    }
}

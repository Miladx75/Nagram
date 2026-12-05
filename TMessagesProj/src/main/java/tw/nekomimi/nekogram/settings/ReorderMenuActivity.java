package tw.nekomimi.nekogram.settings;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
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
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.ShadowSectionCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RLottieImageView;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.Switch;

import java.util.ArrayList;
import java.util.Collections;

import static org.telegram.messenger.AndroidUtilities.dp;

/**
 * Menu editor page, a copy of entinyGram's MenuOrderActivity / MenuOrderRow:
 * info text, an "Items" card with rows (drag handle, plain grey outline icon, title, switch),
 * "Add divider" in the same card where the menu supports dividers, then "Reset to default" in its own card.
 * Message-menu items that live in the quick icon bar carry entinyGram's "move back" button and are moved there
 * with a long press, like entinyGram's quick actions row.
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
        /** false = a plain switch page with the same cards (no drag, no dividers). */
        default boolean reorderable() { return true; }
        /** Kept for the specs; the entinyGram design has no live preview. */
        default int previewStyle() { return 0; }
        default boolean previewVisible(String key) { return isShown(key); }
    }

    private final Spec spec;

    public ReorderMenuActivity(Spec spec) {
        this.spec = spec;
    }

    private static final int TYPE_ITEM = 0;
    private static final int TYPE_BUTTON = 1;
    private static final int TYPE_SHADOW = 2;
    private static final int TYPE_INFO = 3;
    private static final int TYPE_HEADER = 4;

    /** entinyGram MenuOrderRow main height. */
    private static final int ROW_HEIGHT_DP = 50;

    private final ArrayList<String> entries = new ArrayList<>();
    private RecyclerListView listView;
    private ListAdapter adapter;
    private ItemTouchHelper itemTouchHelper;

    // info, header, entries..., [add divider], shadow, reset, shadow
    private int rInfo, rHeader, rFirstEntry, rAddGap, rResetShadow, rReset, rEndShadow, rCount;

    private void updateRows() {
        int r = 0;
        rInfo = r++;
        rHeader = r++;
        rFirstEntry = r;
        r += entries.size();
        rAddGap = spec.supportsDividers() ? r++ : -1;
        rResetShadow = r++;
        rReset = r++;
        rEndShadow = r++;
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

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    public boolean onFragmentCreate() {
        loadEntries();
        return super.onFragmentCreate();
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle(spec.title());
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        FrameLayout frameLayout = new FrameLayout(context);
        fragmentView = frameLayout;

        listView = new RecyclerListView(context);
        listView.setSectionsDrawBackground(true);
        listView.setSections();
        listView.setLayoutManager(new LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false));
        listView.setVerticalScrollBarEnabled(false);
        listView.setClipToPadding(false);
        adapter = new ListAdapter(context);
        listView.setAdapter(adapter);
        frameLayout.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        itemTouchHelper = new ItemTouchHelper(new TouchHelperCallback());
        itemTouchHelper.attachToRecyclerView(listView);

        listView.setOnItemClickListener((view, position, x, y) -> {
            int idx = entryIndex(position);
            if (idx >= 0) {
                String entry = entries.get(idx);
                MenuOrderRow row = (MenuOrderRow) view;
                if (row.isInActionButton(x)) {
                    return;
                }
                if (GAP.equals(entry)) {
                    // entinyGram: turning a divider off removes it right away, "Add divider" brings one back
                    row.setChecked(false);
                    listView.postDelayed(() -> removeGapAt(row), 180);
                    return;
                }
                boolean now = !spec.isShown(entry);
                spec.setShown(entry, now);
                row.setChecked(spec.isShown(entry));
            } else if (position == rAddGap) {
                // appended after the last row, like entinyGram's drawer menu dividers
                entries.add(GAP);
                save();
                updateRows();
                int at = rFirstEntry + entries.size() - 1;
                adapter.notifyItemInserted(at);
                if (at > rFirstEntry) adapter.notifyItemChanged(at - 1);
                listView.smoothScrollToPosition(Math.min(rCount - 1, at + 1));
            } else if (position == rReset) {
                // entinyGram resets right away (no confirmation)
                spec.reset();
                loadEntries();
                adapter.notifyDataSetChanged();
            }
        });
        listView.setOnItemLongClickListener((view, position) -> {
            int idx = entryIndex(position);
            if (idx < 0) return false;
            String entry = entries.get(idx);
            if (GAP.equals(entry) || !spec.canCompact(entry) || spec.isCompact(entry) || !spec.isShown(entry)) {
                return false;
            }
            // entinyGram message menu: long press > "Move to quick actions row"
            ItemOptions.makeOptions(this, view)
                    .setLongPressSelectionEnabled(false)
                    .add(R.drawable.msg_go_down, LocaleController.getString(R.string.MenuMoveToQuickRow), () -> {
                        spec.setCompact(entry, true);
                        adapter.notifyItemChanged(position);
                    })
                    .show();
            return true;
        });
        return fragmentView;
    }

    private void removeGapAt(MenuOrderRow row) {
        if (row.holder == null) return;
        int pos = row.holder.getAdapterPosition();
        int idx = entryIndex(pos);
        if (idx < 0 || !GAP.equals(entries.get(idx))) return;
        entries.remove(idx);
        save();
        updateRows();
        adapter.notifyItemRemoved(pos);
        if (pos - 1 >= rFirstEntry) adapter.notifyItemChanged(pos - 1);
    }

    // ---------------------------------------------------------------- row (entinyGram MenuOrderRow)

    private class MenuOrderRow extends FrameLayout {
        final ImageView handle;
        final RLottieImageView icon;
        final TextView text;
        final TextView subtitle;
        final Switch switchView;
        final ImageView moveBackButton;
        RecyclerView.ViewHolder holder;
        boolean needDivider;

        @SuppressLint("ClickableViewAccessibility")
        MenuOrderRow(Context context) {
            super(context);
            setWillNotDraw(false);
            final boolean rtl = LocaleController.isRTL;
            final boolean reorder = spec.reorderable();

            handle = new ImageView(context);
            handle.setScaleType(ImageView.ScaleType.CENTER);
            handle.setImageResource(R.drawable.list_reorder);
            handle.setColorFilter(new PorterDuffColorFilter(Theme.getColor(Theme.key_stickers_menu), PorterDuff.Mode.MULTIPLY));
            handle.setContentDescription(LocaleController.getString(R.string.FilterReorder));
            handle.setClickable(true);
            handle.setOnTouchListener((v, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN && holder != null) {
                    itemTouchHelper.startDrag(holder);
                }
                return false;
            });
            handle.setVisibility(reorder ? VISIBLE : GONE);
            addView(handle, LayoutHelper.createFrame(48, 48, (rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL, 4, 0, 4, 0));

            // without a handle the icon/text take TextCell's places (21dp / 71dp)
            final int iconStart = reorder ? 60 : 21;
            final int textStart = reorder ? 96 : 71;

            icon = new RLottieImageView(context);
            icon.setScaleType(ImageView.ScaleType.CENTER);
            icon.setColorFilter(new PorterDuffColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon), PorterDuff.Mode.MULTIPLY));
            addView(icon, LayoutHelper.createFrame(24, 24, (rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL, iconStart, 0, iconStart, 0));

            LinearLayout textBlock = new LinearLayout(context);
            textBlock.setOrientation(LinearLayout.VERTICAL);
            textBlock.setGravity(rtl ? Gravity.RIGHT : Gravity.LEFT);
            text = new TextView(context);
            text.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            text.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            text.setSingleLine(true);
            text.setEllipsize(TextUtils.TruncateAt.END);
            text.setGravity(rtl ? Gravity.RIGHT : Gravity.LEFT);
            subtitle = new TextView(context);
            subtitle.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
            subtitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
            subtitle.setSingleLine(true);
            subtitle.setEllipsize(TextUtils.TruncateAt.END);
            subtitle.setGravity(rtl ? Gravity.RIGHT : Gravity.LEFT);
            subtitle.setVisibility(GONE);
            textBlock.addView(text, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
            textBlock.addView(subtitle, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
            addView(textBlock, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT,
                    (rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL,
                    rtl ? 116 : textStart, 0, rtl ? textStart : 116, 0));

            switchView = new Switch(context);
            switchView.setColors(Theme.key_switchTrack, Theme.key_switchTrackChecked, Theme.key_windowBackgroundWhite, Theme.key_windowBackgroundWhite);
            // entiny: 24dp height prevents MD3 switch track from clipping
            addView(switchView, LayoutHelper.createFrame(37, 24, (rtl ? Gravity.LEFT : Gravity.RIGHT) | Gravity.CENTER_VERTICAL, 22, 0, 22, 0));

            moveBackButton = new ImageView(context);
            moveBackButton.setScaleType(ImageView.ScaleType.CENTER);
            moveBackButton.setImageResource(R.drawable.msg_go_up);
            moveBackButton.setColorFilter(new PorterDuffColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon), PorterDuff.Mode.MULTIPLY));
            moveBackButton.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector), Theme.RIPPLE_MASK_CIRCLE_20DP));
            moveBackButton.setContentDescription(LocaleController.getString(R.string.MenuMoveFromQuickRow));
            moveBackButton.setVisibility(GONE);
            addView(moveBackButton, LayoutHelper.createFrame(36, 36, (rtl ? Gravity.LEFT : Gravity.RIGHT) | Gravity.CENTER_VERTICAL, 16, 0, 16, 0));
        }

        void bind(String entry, boolean divider) {
            needDivider = divider;
            if (GAP.equals(entry)) {
                // entinyGram divider slot: msg_list + "Divider" + switch (on)
                icon.setImageResource(R.drawable.msg_list);
                text.setText(LocaleController.getString(R.string.DialogsMenuGap));
                subtitle.setVisibility(GONE);
                setMoveBack(null);
                switchView.setVisibility(VISIBLE);
                switchView.setChecked(true, false);
            } else {
                int res = spec.icon(entry);
                if (res != 0) {
                    icon.setImageResource(res);
                } else {
                    icon.setImageDrawable(null);
                }
                text.setText(spec.label(entry));
                switchView.setVisibility(VISIBLE);
                switchView.setChecked(spec.isShown(entry), false);
                if (spec.canCompact(entry) && spec.isCompact(entry) && spec.isShown(entry)) {
                    subtitle.setText(LocaleController.getString(R.string.MenuInQuickRow));
                    subtitle.setVisibility(VISIBLE);
                    setMoveBack(() -> {
                        spec.setCompact(entry, false);
                        if (holder != null && holder.getAdapterPosition() != RecyclerView.NO_POSITION) {
                            adapter.notifyItemChanged(holder.getAdapterPosition());
                        }
                    });
                } else {
                    subtitle.setVisibility(GONE);
                    setMoveBack(null);
                }
            }
            invalidate();
        }

        void setChecked(boolean checked) {
            switchView.setChecked(checked, isAttachedToWindow());
        }

        /** entinyGram setActionButton: the button sits where the switch was, the switch moves 44dp inwards. */
        void setMoveBack(Runnable onClick) {
            if (onClick == null) {
                moveBackButton.setVisibility(GONE);
                moveBackButton.setOnClickListener(null);
                moveBackButton.setClickable(false);
                switchView.setTranslationX(0);
            } else {
                moveBackButton.setVisibility(VISIBLE);
                moveBackButton.setOnClickListener(v -> onClick.run());
                switchView.setTranslationX(AndroidUtilities.dpf2(LocaleController.isRTL ? 44f : -44f));
            }
        }

        boolean isInActionButton(float x) {
            return moveBackButton.getVisibility() == VISIBLE && x >= moveBackButton.getLeft() && x <= moveBackButton.getRight();
        }

        @Override
        protected void onDraw(@NonNull android.graphics.Canvas canvas) {
            super.onDraw(canvas);
            if (needDivider && Theme.dividerPaint != null) {
                final int start = dp(spec.reorderable() ? 96 : 71);
                if (LocaleController.isRTL) {
                    canvas.drawLine(0, getMeasuredHeight() - 1, getMeasuredWidth() - start, getMeasuredHeight() - 1, Theme.dividerPaint);
                } else {
                    canvas.drawLine(start, getMeasuredHeight() - 1, getMeasuredWidth(), getMeasuredHeight() - 1, Theme.dividerPaint);
                }
            }
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(dp(ROW_HEIGHT_DP), MeasureSpec.EXACTLY));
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
            if (position == rHeader) return TYPE_HEADER;
            if (entryIndex(position) >= 0) return TYPE_ITEM;
            if (position == rAddGap || position == rReset) return TYPE_BUTTON;
            return TYPE_SHADOW;
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            int type = holder.getItemViewType();
            return type == TYPE_ITEM || type == TYPE_BUTTON;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view;
            switch (viewType) {
                case TYPE_ITEM:
                    view = new MenuOrderRow(context);
                    break;
                case TYPE_BUTTON:
                    view = new TextCell(context);
                    break;
                case TYPE_HEADER:
                    view = new HeaderCell(context);
                    break;
                case TYPE_INFO:
                    view = new TextInfoPrivacyCell(context);
                    break;
                default:
                    view = new ShadowSectionCell(context);
                    break;
            }
            view.setLayoutParams(new RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT));
            RecyclerListView.Holder holder = new RecyclerListView.Holder(view);
            if (view instanceof MenuOrderRow) {
                ((MenuOrderRow) view).holder = holder;
            }
            return holder;
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            int type = holder.getItemViewType();
            if (type == TYPE_ITEM) {
                MenuOrderRow row = (MenuOrderRow) holder.itemView;
                row.holder = holder;
                int idx = entryIndex(position);
                boolean last = idx == entries.size() - 1;
                row.bind(entries.get(idx), !last || rAddGap >= 0);
            } else if (type == TYPE_INFO) {
                TextInfoPrivacyCell cell = (TextInfoPrivacyCell) holder.itemView;
                CharSequence info = spec.description();
                if (TextUtils.isEmpty(info)) {
                    cell.setText(null);
                    cell.setFixedSize(12);
                } else {
                    cell.setFixedSize(0);
                    cell.setText(info);
                }
            } else if (type == TYPE_HEADER) {
                ((HeaderCell) holder.itemView).setText(spec.reorderable() ? LocaleController.getString(R.string.ReorderItems) : spec.title());
            } else if (type == TYPE_BUTTON) {
                TextCell cell = (TextCell) holder.itemView;
                cell.setColors(Theme.key_windowBackgroundWhiteGrayIcon, Theme.key_windowBackgroundWhiteBlackText);
                if (position == rAddGap) {
                    cell.setTextAndIcon(LocaleController.getString(R.string.DialogsMenuAddGap), R.drawable.msg_add, false);
                } else {
                    cell.setTextAndIcon(LocaleController.getString(R.string.ReorderResetDefault), R.drawable.msg_reset, false);
                }
            }
        }
    }

    // ---------------------------------------------------------------- drag (handle only, like entinyGram)

    private class TouchHelperCallback extends ItemTouchHelper.Callback {
        @Override
        public boolean isLongPressDragEnabled() {
            return false;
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
                viewHolder.itemView.setPressed(true);
                // the dragged row needs its own white background while it floats over the card
                viewHolder.itemView.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
            }
            super.onSelectedChanged(viewHolder, actionState);
        }

        @Override
        public void clearView(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder) {
            super.clearView(recyclerView, viewHolder);
            viewHolder.itemView.setPressed(false);
            viewHolder.itemView.setBackground(null);
            save();
            listView.post(() -> adapter.notifyItemRangeChanged(rFirstEntry, entries.size()));
        }
    }
}

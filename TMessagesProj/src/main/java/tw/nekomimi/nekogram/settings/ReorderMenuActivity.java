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
import org.telegram.ui.Cells.ShadowSectionCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.Switch;

import java.util.ArrayList;
import java.util.Collections;


/**
 * Full page menu editor (entinyGram style): drag handle to reorder, icon, title and a switch per item,
 * an optional Text / Icon chip, optional dividers that can be added, moved and removed, and reset.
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
    }

    private final Spec spec;

    public ReorderMenuActivity(Spec spec) {
        this.spec = spec;
    }

    private static final int TYPE_ITEM = 0;
    private static final int TYPE_ADD = 1;
    private static final int TYPE_SHADOW = 2;
    private static final int TYPE_RESET = 3;
    private static final int TYPE_INFO = 4;

    private final ArrayList<String> entries = new ArrayList<>();
    private RecyclerListView listView;
    private ListAdapter adapter;
    private ItemTouchHelper itemTouchHelper;

    private void loadEntries() {
        entries.clear();
        entries.addAll(spec.load());
    }

    private void save() {
        spec.save(entries);
    }

    // rows: [info], entries..., [add divider], shadow, reset, shadow
    private int infoRows() {
        return spec.description() != null ? 1 : 0;
    }

    private int firstEntryRow() {
        return infoRows();
    }

    private int addRow() {
        return spec.supportsDividers() ? infoRows() + entries.size() : -1;
    }

    private int resetRow() {
        return infoRows() + entries.size() + (spec.supportsDividers() ? 2 : 1);
    }

    private int rowCount() {
        return resetRow() + 2;
    }

    private int entryIndex(int position) {
        int i = position - firstEntryRow();
        return i >= 0 && i < entries.size() ? i : -1;
    }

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
        adapter = new ListAdapter(context);
        listView.setAdapter(adapter);
        frameLayout.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        itemTouchHelper = new ItemTouchHelper(new TouchHelperCallback());
        itemTouchHelper.attachToRecyclerView(listView);

        listView.setOnItemClickListener((view, position) -> {
            int idx = entryIndex(position);
            if (idx >= 0) {
                String entry = entries.get(idx);
                if (GAP.equals(entry)) {
                    return;
                }
                ItemCell cell = (ItemCell) view;
                boolean now = !cell.switchView.isChecked();
                cell.switchView.setChecked(now, true);
                spec.setShown(entry, now);
                cell.updateChip();
            } else if (position == addRow()) {
                entries.add(0, GAP);
                save();
                adapter.notifyItemInserted(firstEntryRow());
                listView.scrollToPosition(0);
            } else if (position == resetRow()) {
                spec.reset();
                loadEntries();
                adapter.notifyDataSetChanged();
            }
        });
        return fragmentView;
    }


    private class ItemCell extends FrameLayout {
        final ImageView dragView;
        final ImageView iconView;
        final TextView textView;
        final Switch switchView;
        final ImageView deleteView;
        final TextView chipView;
        RecyclerView.ViewHolder holder;
        String entry;

        @SuppressLint("ClickableViewAccessibility")
        ItemCell(Context context) {
            super(context);
            setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
            boolean rtl = LocaleController.isRTL;
            int side = rtl ? Gravity.RIGHT : Gravity.LEFT;
            int otherSide = rtl ? Gravity.LEFT : Gravity.RIGHT;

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
            addView(dragView, LayoutHelper.createFrame(48, 56, side | Gravity.CENTER_VERTICAL, 6, 0, 6, 0));

            iconView = new ImageView(context);
            iconView.setScaleType(ImageView.ScaleType.CENTER);
            iconView.setColorFilter(new PorterDuffColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon), PorterDuff.Mode.MULTIPLY));
            addView(iconView, LayoutHelper.createFrame(28, 28, side | Gravity.CENTER_VERTICAL, rtl ? 0 : 58, 0, rtl ? 58 : 0, 0));

            textView = new TextView(context);
            textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            textView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            textView.setLines(1);
            textView.setSingleLine(true);
            textView.setEllipsize(TextUtils.TruncateAt.END);
            textView.setGravity((rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
            addView(textView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, side | Gravity.CENTER_VERTICAL, rtl ? 70 : 102, 0, rtl ? 102 : 70, 0));

            switchView = new Switch(context);
            switchView.setColors(Theme.key_switchTrack, Theme.key_switchTrackChecked, Theme.key_windowBackgroundWhite, Theme.key_windowBackgroundWhite);
            addView(switchView, LayoutHelper.createFrame(37, 20, otherSide | Gravity.CENTER_VERTICAL, 22, 0, 22, 0));

            deleteView = new ImageView(context);
            deleteView.setScaleType(ImageView.ScaleType.CENTER);
            deleteView.setImageResource(R.drawable.msg_delete);
            deleteView.setColorFilter(new PorterDuffColorFilter(Theme.getColor(Theme.key_text_RedRegular), PorterDuff.Mode.MULTIPLY));
            deleteView.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector), Theme.RIPPLE_MASK_CIRCLE_20DP));
            deleteView.setOnClickListener(v -> {
                if (holder == null) return;
                int pos = holder.getAdapterPosition();
                int idx = entryIndex(pos);
                if (idx >= 0 && GAP.equals(entries.get(idx))) {
                    entries.remove(idx);
                    save();
                    adapter.notifyItemRemoved(pos);
                }
            });
            addView(deleteView, LayoutHelper.createFrame(48, 48, otherSide | Gravity.CENTER_VERTICAL, 10, 0, 10, 0));

            chipView = new TextView(context);
            chipView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
            chipView.setGravity(Gravity.CENTER);
            chipView.setPadding(AndroidUtilities.dp(8), 0, AndroidUtilities.dp(8), 0);
            chipView.setOnClickListener(v -> {
                if (entry == null || !spec.canCompact(entry)) return;
                spec.setCompact(entry, !spec.isCompact(entry));
                updateChip();
            });
            addView(chipView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 26, otherSide | Gravity.CENTER_VERTICAL, rtl ? 72 : 0, 0, rtl ? 0 : 72, 0));
        }

        void updateChip() {
            if (entry == null || GAP.equals(entry) || !spec.canCompact(entry)) {
                chipView.setVisibility(GONE);
                return;
            }
            chipView.setVisibility(VISIBLE);
            boolean compact = spec.isCompact(entry);
            boolean shown = spec.isShown(entry);
            chipView.setText(LocaleController.getString(compact ? R.string.MenuModeIcon : R.string.MenuModeText));
            int color = Theme.getColor(compact ? Theme.key_windowBackgroundWhiteBlueText4 : Theme.key_windowBackgroundWhiteGrayText);
            chipView.setTextColor(color);
            chipView.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(13), (color & 0x00FFFFFF) | 0x22000000));
            chipView.setAlpha(shown ? 1f : 0.4f);
            chipView.setEnabled(shown);
        }

        void bind(String entry) {
            this.entry = entry;
            boolean gap = GAP.equals(entry);
            if (gap) {
                iconView.setImageResource(R.drawable.msg_list);
                textView.setText(LocaleController.getString(R.string.DialogsMenuGap));
                textView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
                switchView.setVisibility(GONE);
                deleteView.setVisibility(VISIBLE);
            } else {
                int icon = spec.icon(entry);
                if (icon != 0) {
                    iconView.setImageResource(icon);
                } else {
                    iconView.setImageDrawable(null);
                }
                textView.setText(spec.label(entry));
                textView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
                switchView.setVisibility(VISIBLE);
                deleteView.setVisibility(GONE);
                switchView.setChecked(spec.isShown(entry), false);
            }
            updateChip();
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(AndroidUtilities.dp(56), MeasureSpec.EXACTLY));
        }
    }

    private class ListAdapter extends RecyclerListView.SelectionAdapter {
        private final Context context;

        ListAdapter(Context context) {
            this.context = context;
        }

        @Override
        public int getItemCount() {
            return rowCount();
        }

        @Override
        public int getItemViewType(int position) {
            if (infoRows() == 1 && position == 0) return TYPE_INFO;
            if (entryIndex(position) >= 0) return TYPE_ITEM;
            if (position == addRow()) return TYPE_ADD;
            if (position == resetRow()) return TYPE_RESET;
            return TYPE_SHADOW;
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            int type = holder.getItemViewType();
            if (type == TYPE_ITEM) {
                int idx = entryIndex(holder.getAdapterPosition());
                return idx >= 0 && !GAP.equals(entries.get(idx));
            }
            return type == TYPE_ADD || type == TYPE_RESET;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view;
            switch (viewType) {
                case TYPE_ITEM:
                    view = new ItemCell(context);
                    break;
                case TYPE_ADD:
                case TYPE_RESET:
                    view = new TextCell(context);
                    view.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
                    break;
                case TYPE_INFO:
                    view = new org.telegram.ui.Cells.TextInfoPrivacyCell(context);
                    break;
                default:
                    view = new ShadowSectionCell(context);
                    break;
            }
            view.setLayoutParams(new RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT));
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
                cell.bind(entries.get(entryIndex(position)));
            } else if (type == TYPE_INFO) {
                ((org.telegram.ui.Cells.TextInfoPrivacyCell) holder.itemView).setText(spec.description());
            } else if (type == TYPE_ADD) {
                TextCell cell = (TextCell) holder.itemView;
                cell.setColors(Theme.key_windowBackgroundWhiteBlueIcon, Theme.key_windowBackgroundWhiteBlueText4);
                cell.setTextAndIcon(LocaleController.getString(R.string.DialogsMenuAddGap), R.drawable.msg_add, false);
            } else if (type == TYPE_RESET) {
                TextCell cell = (TextCell) holder.itemView;
                cell.setColors(Theme.key_windowBackgroundWhiteGrayIcon, Theme.key_windowBackgroundWhiteBlackText);
                cell.setTextAndIcon(LocaleController.getString(R.string.DialogsMenuReset), R.drawable.msg_reset, false);
            }
        }
    }

    private class TouchHelperCallback extends ItemTouchHelper.Callback {
        @Override
        public boolean isLongPressDragEnabled() {
            return true;
        }

        @Override
        public boolean isItemViewSwipeEnabled() {
            return false;
        }

        @Override
        public int getMovementFlags(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder) {
            if (viewHolder.getItemViewType() != TYPE_ITEM) {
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
                viewHolder.itemView.setElevation(AndroidUtilities.dp(4));
            }
            super.onSelectedChanged(viewHolder, actionState);
        }

        @Override
        public void clearView(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder) {
            super.clearView(recyclerView, viewHolder);
            viewHolder.itemView.setPressed(false);
            viewHolder.itemView.setElevation(0);
            save();
        }
    }
}

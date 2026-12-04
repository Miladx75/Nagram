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

import tw.nekomimi.nekogram.helpers.DialogsMenuLayout;

/**
 * Full page editor for the main screen ⋮ menu (entinyGram style): drag handle to reorder,
 * icon, title and a switch per item, dividers that can be added, moved and removed, and reset.
 */
public class DialogsMenuSettingsActivity extends BaseFragment {

    private static final int TYPE_ITEM = 0;
    private static final int TYPE_ADD = 1;
    private static final int TYPE_SHADOW = 2;
    private static final int TYPE_RESET = 3;

    private final ArrayList<String> entries = new ArrayList<>();
    private final ArrayList<String> hiddenOnly = new ArrayList<>();
    private RecyclerListView listView;
    private ListAdapter adapter;
    private ItemTouchHelper itemTouchHelper;

    private void loadEntries() {
        entries.clear();
        hiddenOnly.clear();
        entries.addAll(DialogsMenuLayout.load());
        for (String e : entries) {
            if (!DialogsMenuLayout.GAP.equals(e) && !DialogsMenuLayout.hasOwnToggle(e) && !DialogsMenuLayout.isEnabled(e)) {
                hiddenOnly.add(e);
            }
        }
    }

    private void save() {
        DialogsMenuLayout.save(entries, hiddenOnly);
    }

    // rows: entries..., add divider, shadow, reset, shadow
    private int addRow() {
        return entries.size();
    }

    private int resetRow() {
        return entries.size() + 2;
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
        actionBar.setTitle(LocaleController.getString(R.string.DialogsMenuItems));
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
            if (position < entries.size()) {
                String entry = entries.get(position);
                if (DialogsMenuLayout.GAP.equals(entry)) {
                    return;
                }
                ItemCell cell = (ItemCell) view;
                boolean now = !cell.switchView.isChecked();
                cell.switchView.setChecked(now, true);
                setEnabled(entry, now);
            } else if (position == addRow()) {
                entries.add(0, DialogsMenuLayout.GAP);
                save();
                adapter.notifyItemInserted(0);
                listView.scrollToPosition(0);
            } else if (position == resetRow()) {
                DialogsMenuLayout.reset();
                loadEntries();
                adapter.notifyDataSetChanged();
            }
        });
        return fragmentView;
    }

    private void setEnabled(String entry, boolean enabled) {
        if (DialogsMenuLayout.hasOwnToggle(entry)) {
            DialogsMenuLayout.setOwnToggle(entry, enabled);
        } else if (enabled) {
            hiddenOnly.remove(entry);
        } else if (!hiddenOnly.contains(entry)) {
            hiddenOnly.add(entry);
        }
        save();
    }

    private boolean isEnabled(String entry) {
        return DialogsMenuLayout.hasOwnToggle(entry) ? DialogsMenuLayout.isEnabled(entry) : !hiddenOnly.contains(entry);
    }

    private class ItemCell extends FrameLayout {
        final ImageView dragView;
        final ImageView iconView;
        final TextView textView;
        final Switch switchView;
        final ImageView deleteView;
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
                if (pos >= 0 && pos < entries.size() && DialogsMenuLayout.GAP.equals(entries.get(pos))) {
                    entries.remove(pos);
                    save();
                    adapter.notifyItemRemoved(pos);
                }
            });
            addView(deleteView, LayoutHelper.createFrame(48, 48, otherSide | Gravity.CENTER_VERTICAL, 10, 0, 10, 0));
        }

        void bind(String entry) {
            this.entry = entry;
            boolean gap = DialogsMenuLayout.GAP.equals(entry);
            if (gap) {
                iconView.setImageResource(R.drawable.msg_list);
                textView.setText(LocaleController.getString(R.string.DialogsMenuGap));
                textView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
                switchView.setVisibility(GONE);
                deleteView.setVisibility(VISIBLE);
            } else {
                iconView.setImageResource(DialogsMenuLayout.icon(entry));
                textView.setText(DialogsMenuLayout.title(entry));
                textView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
                switchView.setVisibility(VISIBLE);
                deleteView.setVisibility(GONE);
                switchView.setChecked(isEnabled(entry), false);
            }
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
            return entries.size() + 4;
        }

        @Override
        public int getItemViewType(int position) {
            if (position < entries.size()) return TYPE_ITEM;
            if (position == addRow()) return TYPE_ADD;
            if (position == resetRow()) return TYPE_RESET;
            return TYPE_SHADOW;
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            int type = holder.getItemViewType();
            if (type == TYPE_ITEM) {
                int pos = holder.getAdapterPosition();
                return pos >= 0 && pos < entries.size() && !DialogsMenuLayout.GAP.equals(entries.get(pos));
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
                cell.bind(entries.get(position));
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
            int from = source.getAdapterPosition();
            int to = target.getAdapterPosition();
            if (from < 0 || to < 0 || from >= entries.size() || to >= entries.size()) {
                return false;
            }
            Collections.swap(entries, from, to);
            adapter.notifyItemMoved(from, to);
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

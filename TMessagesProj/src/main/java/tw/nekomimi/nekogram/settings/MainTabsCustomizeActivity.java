package tw.nekomimi.nekogram.settings;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.ClipData;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.text.TextUtils;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.RadioColorCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.glass.GlassTabView;
import org.telegram.ui.MainTabsConfigManager;

import java.util.ArrayList;

import tw.nekomimi.nekogram.config.CellGroup;
import tw.nekomimi.nekogram.config.cell.AbstractConfigCell;
import tw.nekomimi.nekogram.config.cell.ConfigCellCustom;
import tw.nekomimi.nekogram.config.cell.ConfigCellDivider;
import tw.nekomimi.nekogram.config.cell.ConfigCellHeader;
import xyz.nextalone.nagram.NaConfig;

/**
 * Port of Nagram XF "Customize Bottom Tabs": a preview of the bar (tap a tab to show or hide it,
 * long-press and drag to reorder, the search button at the end), tab titles, bottom bar display mode
 * and "Always search in chats".
 * The News tab is only in the preview while this account has News (MessagesController.newsFeedAllowed());
 * otherwise it keeps its saved place and state.
 */
public class MainTabsCustomizeActivity extends BaseNekoXfSettingsActivity {

    private static final int VIEW_TYPE_PREVIEW = 100;

    private ArrayList<MainTabsConfigManager.TabState> tabs = new ArrayList<>();
    private MainTabsPreviewCell previewCell;
    private ListAdapter listAdapter;

    private final CellGroup cellGroup = new CellGroup(this);
    private final AbstractConfigCell headerRow = cellGroup.appendCell(new ConfigCellHeader(getString(R.string.MainTabsCustomize)));
    private final AbstractConfigCell previewRow = cellGroup.appendCell(new ConfigCellCustom("MainTabsPreview", VIEW_TYPE_PREVIEW, false));
    private final AbstractConfigCell previewInfoRow = cellGroup.appendCell(new ConfigCellCustom("MainTabsCustomizeDesc", CellGroup.ITEM_TYPE_TEXT, false));
    private final AbstractConfigCell otherSettingsHeaderRow = cellGroup.appendCell(new ConfigCellHeader(getString(R.string.OtherSettings)));
    private final AbstractConfigCell showTabTitlesRow = cellGroup.appendCell(new ConfigCellCustom("MainTabsShowTitles", CellGroup.ITEM_TYPE_TEXT_CHECK, true));
    private final AbstractConfigCell bottomBarDisplayModeRow = cellGroup.appendCell(new ConfigCellCustom("MainTabsDisplayMode", CellGroup.ITEM_TYPE_TEXT_SETTINGS_CELL, true));
    private final AbstractConfigCell forceOpenChatsDividerRow = cellGroup.appendCell(new ConfigCellDivider());
    private final AbstractConfigCell forceOpenChatsRow = cellGroup.appendCell(new ConfigCellCustom("MainTabsForceOpenChats", CellGroup.ITEM_TYPE_TEXT_CHECK, true));
    private final AbstractConfigCell forceOpenChatsInfoRow = cellGroup.appendCell(new ConfigCellCustom("MainTabsForceOpenChatsDesc", CellGroup.ITEM_TYPE_TEXT, false));

    public MainTabsCustomizeActivity() {
        addRowsToMap(cellGroup);
    }

    @Override
    public boolean onFragmentCreate() {
        tabs = MainTabsConfigManager.copyTabs(MainTabsConfigManager.getAllTabs(currentAccount));
        return super.onFragmentCreate();
    }

    @Override
    protected RecyclerListView.SelectionAdapter getListAdapter() {
        return listAdapter;
    }

    @Override
    protected CellGroup getCellGroup() {
        return cellGroup;
    }

    @Override
    public View createView(Context context) {
        View view = super.createView(context);
        listAdapter = new ListAdapter(context);
        listView.setAdapter(listAdapter);
        setupDefaultListeners();
        return view;
    }

    @Override
    public void onFragmentDestroy() {
        saveAndNotify();
        super.onFragmentDestroy();
    }

    @Override
    public boolean onBackPressed(boolean invoked) {
        saveAndNotify();
        return super.onBackPressed(invoked);
    }

    @Override
    protected void onCustomCellClick(View view, int position, float x, float y) {
        if (position < 0 || position >= cellGroup.rows.size()) {
            return;
        }
        AbstractConfigCell row = cellGroup.rows.get(position);
        if (row == showTabTitlesRow) {
            boolean checked = !MainTabsConfigManager.isShowTitles();
            MainTabsConfigManager.setShowTitles(checked);
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(checked);
            }
            if (previewCell != null) {
                previewCell.refreshTabs(getContext());
            }
            NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.mainTabsLayoutChanged);
        } else if (row == bottomBarDisplayModeRow) {
            showBottomBarDisplayModeDialog();
        } else if (row == forceOpenChatsRow) {
            boolean checked = NaConfig.INSTANCE.getMainTabsForceOpenChats().toggleConfigBool();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(checked);
            }
        }
    }

    @Override
    public String getTitle() {
        return getString(R.string.MainTabsCustomize);
    }

    @Override
    protected String getSettingsPrefix() {
        return "maintabs";
    }

    @Override
    protected void styleTextInfoPrivacyCell(TextInfoPrivacyCell cell) {
        cell.setBackground(Theme.getThemedDrawable(cell.getContext(), R.drawable.greydivider, Theme.key_windowBackgroundGrayShadow));
    }

    private String getBottomBarDisplayModeTitle() {
        return getBottomBarDisplayModeName(MainTabsConfigManager.getBottomBarDisplayMode());
    }

    private void showBottomBarDisplayModeDialog() {
        if (getParentActivity() == null) {
            return;
        }

        final int[] modes = new int[]{
                MainTabsConfigManager.BOTTOM_BAR_MODE_SHOW,
                MainTabsConfigManager.BOTTOM_BAR_MODE_HIDE,
                MainTabsConfigManager.BOTTOM_BAR_MODE_FLOATING
        };
        final AlertDialog[] dialog = new AlertDialog[1];

        FrameLayout container = new FrameLayout(getParentActivity());
        container.setPadding(0, dp(8), 0, 0);

        LinearLayout linearLayout = new LinearLayout(getParentActivity());
        linearLayout.setOrientation(LinearLayout.VERTICAL);
        container.addView(linearLayout, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        for (final int mode : modes) {
            RadioColorCell cell = new RadioColorCell(getParentActivity(), getResourceProvider());
            cell.setPadding(dp(4), 0, dp(4), 0);
            cell.setCheckColor(Theme.getColor(Theme.key_dialogRadioBackground, getResourceProvider()), Theme.getColor(Theme.key_dialogRadioBackgroundChecked, getResourceProvider()));
            cell.setTextAndValue(getBottomBarDisplayModeName(mode), MainTabsConfigManager.getBottomBarDisplayMode() == mode);
            cell.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector, getResourceProvider()), Theme.RIPPLE_MASK_ALL));
            linearLayout.addView(cell);
            cell.setOnClickListener(v -> {
                if (MainTabsConfigManager.getBottomBarDisplayMode() != mode) {
                    MainTabsConfigManager.setBottomBarDisplayMode(mode);
                    NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.mainTabsLayoutChanged);
                    if (listAdapter != null) {
                        int rowIndex = cellGroup.rows.indexOf(bottomBarDisplayModeRow);
                        if (rowIndex >= 0) {
                            listAdapter.notifyItemChanged(rowIndex);
                        }
                        int titlesIndex = cellGroup.rows.indexOf(showTabTitlesRow);
                        if (titlesIndex >= 0) {
                            listAdapter.notifyItemChanged(titlesIndex);
                        }
                    }
                }
                if (dialog[0] != null) {
                    dialog[0].dismiss();
                }
            });
        }

        dialog[0] = new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                .setTitle(getString(R.string.MainTabsDisplayMode))
                .setView(container)
                .setNegativeButton(getString(R.string.Cancel), null)
                .create();
        showDialog(dialog[0]);
    }

    private String getBottomBarDisplayModeName(int mode) {
        if (mode == MainTabsConfigManager.BOTTOM_BAR_MODE_HIDE) {
            return getString(R.string.MainTabsDisplayModeHide);
        } else if (mode == MainTabsConfigManager.BOTTOM_BAR_MODE_FLOATING) {
            return getString(R.string.MainTabsDisplayModeFloating);
        }
        return getString(R.string.MainTabsDisplayModeShow);
    }

    private void saveAndNotify() {
        String oldValue = NaConfig.INSTANCE.getMainTabsOrder().String();
        MainTabsConfigManager.saveTabs(tabs);
        String newValue = NaConfig.INSTANCE.getMainTabsOrder().String();
        if (!TextUtils.equals(oldValue, newValue)) {
            NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.mainTabsLayoutChanged);
        }
    }

    private class ListAdapter extends BaseListAdapter {

        public ListAdapter(Context context) {
            super(context);
        }

        @Override
        protected void onBindCustomViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            AbstractConfigCell row = cellGroup.rows.get(position);
            if (row == previewRow) {
                if (holder.itemView instanceof PreviewRowCell) {
                    ((PreviewRowCell) holder.itemView).bind();
                }
            } else if (row == previewInfoRow) {
                TextInfoPrivacyCell cell = (TextInfoPrivacyCell) holder.itemView;
                cell.setText(getString(R.string.MainTabsCustomizeDesc));
                cell.setBackground(Theme.getThemedDrawable(mContext, R.drawable.greydivider, Theme.key_windowBackgroundGrayShadow));
            } else if (row == bottomBarDisplayModeRow) {
                TextSettingsCell cell = (TextSettingsCell) holder.itemView;
                cell.setTextAndValue(getString(R.string.MainTabsDisplayMode), getBottomBarDisplayModeTitle(), false);
            } else if (row == showTabTitlesRow) {
                TextCheckCell cell = (TextCheckCell) holder.itemView;
                cell.setTextAndCheck(getString(R.string.MainTabsShowTitles), MainTabsConfigManager.isShowTitles(), true);
            } else if (row == forceOpenChatsRow) {
                TextCheckCell cell = (TextCheckCell) holder.itemView;
                cell.setTextAndCheck(getString(R.string.MainTabsForceOpenChats), NaConfig.INSTANCE.getMainTabsForceOpenChats().Bool(), false);
            } else if (row == forceOpenChatsInfoRow) {
                TextInfoPrivacyCell cell = (TextInfoPrivacyCell) holder.itemView;
                cell.setText(getString(R.string.MainTabsForceOpenChatsDesc));
                cell.setBackground(Theme.getThemedDrawable(mContext, R.drawable.greydivider, Theme.key_windowBackgroundGrayShadow));
            }
        }

        @Override
        protected View onCreateCustomViewHolder(@NonNull ViewGroup parent, int viewType) {
            if (viewType == VIEW_TYPE_PREVIEW) {
                return new PreviewRowCell(mContext);
            }
            return null;
        }
    }

    private class PreviewRowCell extends FrameLayout {

        private final MainTabsPreviewCell tabsPreviewCell;

        public PreviewRowCell(Context context) {
            super(context);
            setBackgroundColor(getThemedColor(Theme.key_windowBackgroundWhite));

            PreviewContainer container = new PreviewContainer(context);
            addView(container, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

            tabsPreviewCell = new MainTabsPreviewCell(context);
            previewCell = tabsPreviewCell;
            container.setPreviewCell(tabsPreviewCell);
            container.addView(tabsPreviewCell, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 60, Gravity.CENTER, 6, 2, 6, 2));
            setPadding(0, 0, 0, dp(12));
        }

        public void bind() {
            tabsPreviewCell.setTabs(tabs, getContext(), getResourceProvider(), currentAccount);
            tabsPreviewCell.setOnTabsChangedListener(updatedTabs -> {
                tabs = updatedTabs;
                saveAndNotify();
            });
        }
    }

    private class PreviewContainer extends FrameLayout {

        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private MainTabsPreviewCell previewCell;

        public PreviewContainer(Context context) {
            super(context);
            setWillNotDraw(false);
            int base = Theme.getColor(Theme.key_switchTrack, getResourceProvider());
            bgPaint.setColor(Theme.multAlpha(base, 0.12f));
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(Math.max(2, dp(1)));
            strokePaint.setColor(Theme.multAlpha(base, 0.25f));
        }

        public void setPreviewCell(MainTabsPreviewCell previewCell) {
            this.previewCell = previewCell;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float stroke = strokePaint.getStrokeWidth() / 2f;
            if (previewCell != null && previewCell.getMeasuredWidth() > 0 && previewCell.getMeasuredHeight() > 0) {
                rect.set(
                        previewCell.getLeft() + stroke,
                        previewCell.getTop() + stroke,
                        previewCell.getRight() - stroke,
                        previewCell.getBottom() - stroke
                );
            } else {
                rect.set(dp(6) + stroke, dp(2) + stroke, getMeasuredWidth() - dp(6) - stroke, getMeasuredHeight() - dp(2) - stroke);
            }
            float radius = rect.height() / 2f;
            canvas.drawRoundRect(rect, radius, radius, bgPaint);
            canvas.drawRoundRect(rect, radius, radius, strokePaint);
        }
    }

    private static class MainTabsPreviewCell extends org.telegram.ui.MainTabsLayout {

        /** Every tab (News included even when this account has none), in saved order. */
        private ArrayList<MainTabsConfigManager.TabState> tabs = new ArrayList<>();
        private Theme.ResourcesProvider resourceProvider;
        private int currentAccount;
        private View draggingView;
        private OnTabsChangedListener onTabsChangedListener;

        public interface OnTabsChangedListener {
            void onTabsChanged(ArrayList<MainTabsConfigManager.TabState> tabs);
        }

        public MainTabsPreviewCell(Context context) {
            super(context, null);
            setPadding(dp(12), dp(6), dp(12), dp(6));
        }

        public void setOnTabsChangedListener(OnTabsChangedListener listener) {
            onTabsChangedListener = listener;
        }

        public void setTabs(ArrayList<MainTabsConfigManager.TabState> tabs, Context context, Theme.ResourcesProvider resourceProvider, int currentAccount) {
            this.tabs = MainTabsConfigManager.copyTabs(tabs);
            this.resourceProvider = resourceProvider;
            this.currentAccount = currentAccount;
            rebuildTabs(context);
        }

        public void refreshTabs(Context context) {
            rebuildTabs(context);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            if (View.MeasureSpec.getMode(widthMeasureSpec) == View.MeasureSpec.EXACTLY) {
                setMeasuredDimension(View.MeasureSpec.getSize(widthMeasureSpec), getMeasuredHeight());
            }
        }

        private boolean isShownInPreview(MainTabsConfigManager.TabState state, boolean newsAvailable) {
            return state.type != MainTabsConfigManager.TabType.NEWS || newsAvailable;
        }

        private void rebuildTabs(Context context) {
            setPadding(dp(12), dp(6), dp(12), dp(6));
            removeAllViews();
            final boolean showTitles = MainTabsConfigManager.isShowTitles();
            final boolean newsAvailable = MainTabsConfigManager.isNewsAvailable(currentAccount);
            for (int i = 0; i < tabs.size(); i++) {
                final MainTabsConfigManager.TabState state = tabs.get(i);
                if (!isShownInPreview(state, newsAvailable)) {
                    continue;
                }

                GlassTabView tabView = MainTabsConfigManager.createTabView(context, resourceProvider, currentAccount, state.type);
                if (!showTitles) {
                    tabView.enableTextFreeMode();
                }
                tabView.setSelected(false, false);
                tabView.setGestureSelectedOverride(0, false);
                applyEnabledVisual(tabView, state);

                addTabToIgnoreClick(tabView);
                tabView.setOnClickListener(v -> {
                    if (state.type == MainTabsConfigManager.TabType.CHATS) {
                        return;
                    }
                    if (state.enabled && getEnabledCount() <= 1) {
                        return;
                    }
                    state.enabled = !state.enabled;
                    applyEnabledVisual((GlassTabView) v, state);
                    dispatchTabsChanged();
                });
                tabView.setOnLongClickListener(v -> startDrag(state, v));

                addView(tabView);
                setViewVisible(tabView, true, false);
            }

            GlassTabView searchTab = GlassTabView.createMainTab(context, resourceProvider, GlassTabView.TabAnimation.CONTACTS, R.string.Search);
            addTabToIgnoreClick(searchTab);
            searchTab.setIcon(R.drawable.outline_header_search);
            if (!showTitles) {
                searchTab.enableTextFreeMode();
            }
            boolean searchEnabled = NaConfig.INSTANCE.getMainTabsShowSearchButton().Bool();
            applySearchButtonVisual(searchTab, searchEnabled);
            searchTab.setSelected(false, false);
            int dividerColor = Theme.multAlpha(Theme.getColor(Theme.key_switchTrack, resourceProvider), 63 / 255f);
            searchTab.setBackground(new SearchDividerDrawable(dividerColor));
            searchTab.setOnClickListener(v -> {
                boolean checked = NaConfig.INSTANCE.getMainTabsShowSearchButton().toggleConfigBool();
                applySearchButtonVisual(searchTab, checked);
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.mainTabsLayoutChanged);
            });
            addView(searchTab);
            setViewVisible(searchTab, true, false);

            requestLayout();
        }

        private int getEnabledCount() {
            final boolean newsAvailable = MainTabsConfigManager.isNewsAvailable(currentAccount);
            int count = 0;
            for (MainTabsConfigManager.TabState tab : tabs) {
                if (tab.enabled && isShownInPreview(tab, newsAvailable)) {
                    count++;
                }
            }
            return count;
        }

        private void applyEnabledVisual(GlassTabView tabView, MainTabsConfigManager.TabState state) {
            boolean enabled = state.type == MainTabsConfigManager.TabType.CHATS || state.enabled;
            tabView.setAlpha(enabled ? 1f : 0.4f);
            tabView.setTag(state);
        }

        private void applySearchButtonVisual(GlassTabView tabView, boolean enabled) {
            tabView.setAlpha(enabled ? 1f : 0.4f);
            tabView.setTag(Boolean.valueOf(enabled));
        }

        @Override
        protected void setChildVisibilityFactor(View view, float factor) {
            float scale = AndroidUtilities.lerp(0.7f, 1f, factor);
            float enabledAlpha = 1f;
            Object tag = view.getTag();
            if (tag instanceof MainTabsConfigManager.TabState) {
                MainTabsConfigManager.TabState state = (MainTabsConfigManager.TabState) tag;
                enabledAlpha = (state.type == MainTabsConfigManager.TabType.CHATS || state.enabled) ? 1f : 0.4f;
            } else if (tag instanceof Boolean) {
                enabledAlpha = (Boolean) tag ? 1f : 0.4f;
            }
            view.setTranslationX(view.getTranslationX() + getCenteredOffset());
            view.setTranslationY(0f);
            view.setAlpha(factor * enabledAlpha);
            view.setScaleX(scale);
            view.setScaleY(scale);
        }

        private float getCenteredOffset() {
            int availableWidth = getMeasuredWidth() - getPaddingLeft() - getPaddingRight();
            if (availableWidth <= 0) {
                return 0f;
            }
            float contentWidth = Math.min(availableWidth, getMetadata().getTotalWidth());
            return Math.max(0f, (availableWidth - contentWidth) / 2f);
        }

        private boolean startDrag(MainTabsConfigManager.TabState state, View view) {
            int index = tabs.indexOf(state);
            if (index < 0) {
                return false;
            }
            draggingView = view;
            ClipData clipData = ClipData.newPlainText("tab_index", String.valueOf(index));
            View.DragShadowBuilder shadow = new View.DragShadowBuilder(view);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                view.startDragAndDrop(clipData, shadow, null, 0);
            } else {
                view.startDrag(clipData, shadow, null, 0);
            }
            return true;
        }

        @Override
        public boolean onDragEvent(DragEvent event) {
            int action = event.getAction();
            if (action == DragEvent.ACTION_DRAG_STARTED) {
                if (draggingView != null) {
                    draggingView.setVisibility(INVISIBLE);
                }
                return true;
            } else if (action == DragEvent.ACTION_DROP) {
                try {
                    int fromIndex = Integer.parseInt(String.valueOf(event.getClipData().getItemAt(0).getText()));
                    int toIndex = findDropIndex(event.getX());
                    moveTab(fromIndex, toIndex);
                } catch (Exception ignore) {
                }
                return true;
            } else if (action == DragEvent.ACTION_DRAG_ENDED) {
                if (draggingView != null) {
                    draggingView.setVisibility(VISIBLE);
                    draggingView = null;
                }
                return true;
            }
            return true;
        }

        /** The index in {@link #tabs} of the tab under x (the search button and anything after the last tab map to the last tab). */
        private int findDropIndex(float x) {
            int lastTabIndex = -1;
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                Object tag = child.getTag();
                if (!(tag instanceof MainTabsConfigManager.TabState)) {
                    continue;
                }
                int index = tabs.indexOf(tag);
                if (index < 0) {
                    continue;
                }
                lastTabIndex = index;
                if (x < child.getRight()) {
                    return index;
                }
            }
            return lastTabIndex;
        }

        private void moveTab(int fromIndex, int toIndex) {
            if (fromIndex < 0 || fromIndex >= tabs.size() || toIndex < 0 || toIndex >= tabs.size() || fromIndex == toIndex) {
                return;
            }
            MainTabsConfigManager.TabState moving = tabs.remove(fromIndex);
            tabs.add(toIndex, moving);
            rebuildTabs(getContext());
            dispatchTabsChanged();
        }

        private void dispatchTabsChanged() {
            if (onTabsChangedListener != null) {
                onTabsChangedListener.onTabsChanged(MainTabsConfigManager.copyTabs(tabs));
            }
        }
    }

    private static class SearchDividerDrawable extends Drawable {

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float strokeWidth;
        private final float verticalInset;

        public SearchDividerDrawable(int color) {
            strokeWidth = dp(2);
            verticalInset = dp(6);
            paint.setColor(color);
            paint.setStrokeWidth(strokeWidth);
            paint.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            float x = strokeWidth / 2f;
            float bottom = getBounds().height() - verticalInset;
            canvas.drawLine(x, verticalInset, x, bottom, paint);
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
        }
    }
}

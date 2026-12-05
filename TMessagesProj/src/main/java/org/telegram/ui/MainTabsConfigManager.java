package org.telegram.ui;

import android.content.Context;

import androidx.annotation.NonNull;

import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.glass.GlassTabView;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import xyz.nextalone.nagram.MainTabsStyle;
import xyz.nextalone.nagram.NaConfig;

/**
 * Order and visibility of the bottom tabs (port of Nagram XF MainTabsConfigManager).
 * Stored in NaConfig.mainTabsOrder as "CHATS,CONTACTS,SETTINGS,!CALLS,PROFILE,NEWS" ("!" = hidden).
 * NEWS is Telegram's News feed tab: it is only shown while the server lets this account have it
 * (MessagesController.newsFeedAllowed()); otherwise it keeps its place and state but is left out.
 */
public class MainTabsConfigManager {

    public enum TabType {
        NEWS,
        CHATS,
        CONTACTS,
        SETTINGS,
        CALLS,
        PROFILE
    }

    public static final int BOTTOM_BAR_MODE_SHOW = 0;
    public static final int BOTTOM_BAR_MODE_HIDE = 1;
    public static final int BOTTOM_BAR_MODE_FLOATING = 2;

    public static class TabState {
        public TabType type;
        public boolean enabled;

        public TabState(TabType type, boolean enabled) {
            this.type = type;
            this.enabled = enabled;
        }

        public TabState(TabState other) {
            this(other.type, other.enabled);
        }
    }

    public static boolean isNewsAvailable(int account) {
        try {
            return MessagesController.getInstance(account).newsFeedAllowed();
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean callsTabShownByTelegram(int account) {
        try {
            return MessagesController.getInstance(account).callsTabShown();
        } catch (Exception e) {
            return false;
        }
    }

    /** What a fresh install shows: Telegram's own layout (News before Chats when the account has News, Calls instead of Settings when the user asked for it). */
    @NonNull
    private static ArrayList<TabState> defaultTabs(int account) {
        final boolean news = isNewsAvailable(account);
        final boolean calls = callsTabShownByTelegram(account);
        ArrayList<TabState> result = new ArrayList<>();
        result.add(new TabState(TabType.NEWS, true));
        result.add(new TabState(TabType.CHATS, true));
        result.add(new TabState(TabType.CONTACTS, !news));
        result.add(new TabState(TabType.SETTINGS, !calls));
        result.add(new TabState(TabType.CALLS, calls));
        result.add(new TabState(TabType.PROFILE, true));
        return result;
    }

    public static boolean isCustomized() {
        String value = NaConfig.INSTANCE.getMainTabsOrder().String();
        return value != null && !value.trim().isEmpty() && !value.startsWith("LOC_ERR");
    }

    /** Every tab, in order, with its state (NEWS included even when the account has no News). */
    @NonNull
    public static ArrayList<TabState> getAllTabs() {
        return getAllTabs(UserConfig.selectedAccount);
    }

    @NonNull
    public static ArrayList<TabState> getAllTabs(int account) {
        if (!isCustomized()) {
            return defaultTabs(account);
        }
        String value = NaConfig.INSTANCE.getMainTabsOrder().String();
        ArrayList<TabState> result = new ArrayList<>();
        EnumSet<TabType> missing = EnumSet.allOf(TabType.class);
        for (String rawPart : value.split(",")) {
            String part = rawPart == null ? "" : rawPart.trim();
            if (part.isEmpty()) {
                continue;
            }
            boolean enabled = !part.startsWith("!");
            String typeName = enabled ? part : part.substring(1);
            try {
                TabType type = TabType.valueOf(typeName);
                if (missing.contains(type)) {
                    result.add(new TabState(type, enabled));
                    missing.remove(type);
                }
            } catch (Exception ignore) {
            }
        }
        if (missing.contains(TabType.NEWS)) {
            // News arrived after the user saved a layout: it goes first, like in Telegram
            result.add(0, new TabState(TabType.NEWS, true));
            missing.remove(TabType.NEWS);
        }
        for (TabType tabType : TabType.values()) {
            if (missing.contains(tabType)) {
                result.add(new TabState(tabType, tabType != TabType.CALLS));
            }
        }
        ensureChatsEnabled(result);
        return result;
    }

    /** The tabs the bar shows now, in order: hidden ones and an unavailable News left out. */
    @NonNull
    public static ArrayList<TabState> getEnabledTabs(int account) {
        final boolean news = isNewsAvailable(account);
        ArrayList<TabState> enabled = new ArrayList<>();
        for (TabState state : getAllTabs(account)) {
            if (!state.enabled) continue;
            if (state.type == TabType.NEWS && !news) continue;
            enabled.add(new TabState(state));
        }
        if (enabled.isEmpty()) {
            enabled.add(new TabState(TabType.CHATS, true));
        }
        return enabled;
    }

    @NonNull
    public static ArrayList<TabState> copyTabs(List<TabState> tabs) {
        ArrayList<TabState> result = new ArrayList<>();
        for (TabState state : tabs) {
            result.add(new TabState(state));
        }
        return result;
    }

    public static void saveTabs(List<TabState> tabs) {
        ArrayList<TabState> copy = copyTabs(tabs);
        ensureChatsEnabled(copy);
        StringBuilder order = new StringBuilder();
        for (int i = 0; i < copy.size(); i++) {
            TabState state = copy.get(i);
            if (!state.enabled) {
                order.append('!');
            }
            order.append(state.type.name());
            if (i != copy.size() - 1) {
                order.append(',');
            }
        }
        NaConfig.INSTANCE.getMainTabsOrder().setConfigString(order.toString());
    }

    public static void resetTabs() {
        NaConfig.INSTANCE.getMainTabsOrder().setConfigString("");
    }

    /** Telegram's own "show Calls tab" switch changed: keep the saved layout in step with it. */
    public static void onTelegramCallsTabToggled(int account) {
        if (!isCustomized()) {
            return; // the default layout follows it by itself
        }
        ArrayList<TabState> tabs = getAllTabs(account);
        final boolean calls = callsTabShownByTelegram(account);
        for (TabState state : tabs) {
            if (state.type == TabType.CALLS) {
                state.enabled = calls;
            }
        }
        saveTabs(tabs);
    }

    public static int findTabIndex(List<TabState> tabs, TabType type) {
        for (int i = 0; i < tabs.size(); i++) {
            if (tabs.get(i).type == type) {
                return i;
            }
        }
        return -1;
    }

    public static boolean isTabEnabled(int account, TabType type) {
        return findTabIndex(getEnabledTabs(account), type) >= 0;
    }

    public static boolean isShowTitles() {
        return NaConfig.INSTANCE.getMainTabsStyle().Int() != MainTabsStyle.TEXT_FREE.getValue();
    }

    public static void setShowTitles(boolean show) {
        if (NaConfig.INSTANCE.getMainTabsStyle().Int() == MainTabsStyle.DISABLE.getValue()) {
            // the bar is hidden: remember the choice for when it comes back
            NaConfig.INSTANCE.getMainTabsHideTitlesWhenShown().setConfigBool(!show);
            return;
        }
        NaConfig.INSTANCE.getMainTabsStyle().setConfigInt(show ? MainTabsStyle.DEFAULT.getValue() : MainTabsStyle.TEXT_FREE.getValue());
    }

    public static int getBottomBarDisplayMode() {
        if (NaConfig.INSTANCE.getMainTabsStyle().Int() == MainTabsStyle.DISABLE.getValue()) {
            return BOTTOM_BAR_MODE_HIDE;
        }
        return NaConfig.INSTANCE.getMainTabsFloating().Bool() ? BOTTOM_BAR_MODE_FLOATING : BOTTOM_BAR_MODE_SHOW;
    }

    public static void setBottomBarDisplayMode(int mode) {
        final boolean wasHidden = NaConfig.INSTANCE.getMainTabsStyle().Int() == MainTabsStyle.DISABLE.getValue();
        if (mode == BOTTOM_BAR_MODE_HIDE) {
            if (!wasHidden) {
                NaConfig.INSTANCE.getMainTabsHideTitlesWhenShown().setConfigBool(NaConfig.INSTANCE.getMainTabsStyle().Int() == MainTabsStyle.TEXT_FREE.getValue());
                NaConfig.INSTANCE.getMainTabsStyle().setConfigInt(MainTabsStyle.DISABLE.getValue());
            }
            NaConfig.INSTANCE.getMainTabsFloating().setConfigBool(false);
            return;
        }
        if (wasHidden) {
            NaConfig.INSTANCE.getMainTabsStyle().setConfigInt(NaConfig.INSTANCE.getMainTabsHideTitlesWhenShown().Bool() ? MainTabsStyle.TEXT_FREE.getValue() : MainTabsStyle.DEFAULT.getValue());
        }
        NaConfig.INSTANCE.getMainTabsFloating().setConfigBool(mode == BOTTOM_BAR_MODE_FLOATING);
    }

    public static boolean isFloating() {
        return getBottomBarDisplayMode() == BOTTOM_BAR_MODE_FLOATING;
    }

    @NonNull
    public static GlassTabView createTabView(Context context, Theme.ResourcesProvider resourceProvider, int currentAccount, TabType type) {
        switch (type) {
            case NEWS:
                return GlassTabView.createMainTab(context, resourceProvider, GlassTabView.TabAnimation.NEWS, R.string.NewsTitle);
            case CONTACTS:
                return GlassTabView.createMainTab(context, resourceProvider, GlassTabView.TabAnimation.CONTACTS, R.string.MainTabsContacts);
            case SETTINGS:
                return GlassTabView.createMainTab(context, resourceProvider, GlassTabView.TabAnimation.SETTINGS, R.string.Settings);
            case CALLS:
                return GlassTabView.createMainTab(context, resourceProvider, GlassTabView.TabAnimation.CALLS, R.string.MainTabsCalls);
            case PROFILE:
                return GlassTabView.createAvatar(context, resourceProvider, currentAccount, R.string.MainTabsProfile);
            case CHATS:
            default:
                return GlassTabView.createMainTab(context, resourceProvider, GlassTabView.TabAnimation.CHATS, R.string.MainTabsChats);
        }
    }

    private static void ensureChatsEnabled(List<TabState> tabs) {
        for (TabState state : tabs) {
            if (state.type == TabType.CHATS) {
                state.enabled = true;
                return;
            }
        }
        tabs.add(0, new TabState(TabType.CHATS, true));
    }
}

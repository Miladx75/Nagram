/*
 * This is the source code of AyuGram for Android.
 *
 * We do not and cannot prevent the use of our code,
 * but be respectful and credit the original author.
 *
 * Copyright @Radolyn, 2023
 *
 * Ghost mode settings: Nagram's original screen merged with NagramX's GhostModeActivity
 * (locks, notices, status indicator, quick toggle, local last seen).
 */

package tw.nekomimi.nekogram.settings;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.radolyn.ayugram.utils.AyuState;
import com.radolyn.ayugram.utils.LastSeenHelper;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.CheckBoxCell;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextCheckCell2;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Components.BulletinFactory;

import java.util.Locale;

import tw.nekomimi.nekogram.NekoConfig;
import xyz.nextalone.nagram.NaConfig;

public class NekoGhostModeActivity extends BaseNekoSettingsActivity {

    private int ghostEssentialsHeaderRow;
    private int ghostModeToggleRow;

    private int sendReadMessagePacketsRow;
    private int sendReadStoryPacketsRow;
    private int sendOnlinePacketsRow;
    private int sendUploadProgressRow;
    private int sendOfflineAfterOnlineRow;
    private int ghostModeNoticeRow;

    private int markReadAfterSendRow;
    private int markReadAfterSendNoticeRow;

    private int sendWithoutSoundRow;
    private int sendWithoutSoundNoticeRow;

    private int saveLocalLastSeenRow;
    private int saveLocalLastSeenNoticeRow;

    private int showGhostToggleInDrawerRow;
    private int showGhostModeStatusRow;
    private int ghostOtherNoticeRow;

    private boolean ghostModeMenuExpanded;

    @Override
    protected void updateRows() {
        super.updateRows();

        ghostEssentialsHeaderRow = addRow();
        ghostModeToggleRow = addRow();
        if (ghostModeMenuExpanded) {
            sendReadMessagePacketsRow = addRow();
            sendReadStoryPacketsRow = addRow();
            sendOnlinePacketsRow = addRow();
            sendUploadProgressRow = addRow();
            sendOfflineAfterOnlineRow = addRow();
            ghostModeNoticeRow = addRow();
        } else {
            sendReadMessagePacketsRow = -1;
            sendReadStoryPacketsRow = -1;
            sendOnlinePacketsRow = -1;
            sendUploadProgressRow = -1;
            sendOfflineAfterOnlineRow = -1;
            ghostModeNoticeRow = -1;
        }
        markReadAfterSendRow = addRow();
        markReadAfterSendNoticeRow = addRow();
        sendWithoutSoundRow = addRow();
        sendWithoutSoundNoticeRow = addRow();
        saveLocalLastSeenRow = addRow();
        saveLocalLastSeenNoticeRow = addRow();
        showGhostToggleInDrawerRow = addRow();
        showGhostModeStatusRow = addRow();
        ghostOtherNoticeRow = addRow();
    }

    private void updateGhostViews() {
        var isActive = NekoConfig.isGhostModeActive();

        listAdapter.notifyItemChanged(ghostModeToggleRow, PARTIAL);
        if (ghostModeMenuExpanded) {
            listAdapter.notifyItemChanged(sendReadMessagePacketsRow, !isActive);
            listAdapter.notifyItemChanged(sendReadStoryPacketsRow, !isActive);
            listAdapter.notifyItemChanged(sendOnlinePacketsRow, !isActive);
            listAdapter.notifyItemChanged(sendUploadProgressRow, !isActive);
            listAdapter.notifyItemChanged(sendOfflineAfterOnlineRow, isActive);
        }

        NotificationCenter.getInstance(UserConfig.selectedAccount).postNotificationName(NotificationCenter.mainUserInfoChanged);
    }

    @Override
    protected void onItemClick(View view, int position, float x, float y) {
        if (position == ghostModeToggleRow) {
            ghostModeMenuExpanded ^= true;
            updateRows();
            listAdapter.notifyItemChanged(ghostModeToggleRow, PARTIAL);
            if (ghostModeMenuExpanded) {
                listAdapter.notifyItemRangeInserted(ghostModeToggleRow + 1, 6);
            } else {
                listAdapter.notifyItemRangeRemoved(ghostModeToggleRow + 1, 6);
            }
        } else if (position == sendReadMessagePacketsRow) {
            if (!view.isEnabled()) return;
            NekoConfig.putBoolean("sendReadMessagePackets", NekoConfig.sendReadMessagePackets ^= true);
            ((CheckBoxCell) view).setChecked(!NekoConfig.sendReadMessagePackets, true);
            AyuState.setAllowReadPacket(false, -1);
            updateGhostViews();
        } else if (position == sendReadStoryPacketsRow) {
            if (!view.isEnabled()) return;
            NekoConfig.putBoolean("sendReadStoryPackets", NekoConfig.sendReadStoryPackets ^= true);
            ((CheckBoxCell) view).setChecked(!NekoConfig.sendReadStoryPackets, true);
            updateGhostViews();
        } else if (position == sendOnlinePacketsRow) {
            if (!view.isEnabled()) return;
            NekoConfig.putBoolean("sendOnlinePackets", NekoConfig.sendOnlinePackets ^= true);
            ((CheckBoxCell) view).setChecked(!NekoConfig.sendOnlinePackets, true);
            updateGhostViews();
        } else if (position == sendUploadProgressRow) {
            if (!view.isEnabled()) return;
            NekoConfig.putBoolean("sendUploadProgress", NekoConfig.sendUploadProgress ^= true);
            ((CheckBoxCell) view).setChecked(!NekoConfig.sendUploadProgress, true);
            updateGhostViews();
        } else if (position == sendOfflineAfterOnlineRow) {
            if (!view.isEnabled()) return;
            NekoConfig.putBoolean("sendOfflineAfterOnline", NekoConfig.sendOfflineAfterOnline ^= true);
            ((CheckBoxCell) view).setChecked(NekoConfig.sendOfflineAfterOnline, true);
            updateGhostViews();
        } else if (position == markReadAfterSendRow) {
            NekoConfig.putBoolean("markReadAfterSend", NekoConfig.markReadAfterSend ^= true);
            ((TextCheckCell) view).setChecked(NekoConfig.markReadAfterSend);
            AyuState.setAllowReadPacket(false, -1);
        } else if (position == sendWithoutSoundRow) {
            NaConfig.INSTANCE.getSilentMessageByDefault().toggleConfigBool();
            ((TextCheckCell) view).setChecked(NaConfig.INSTANCE.getSilentMessageByDefault().Bool());
        } else if (position == saveLocalLastSeenRow) {
            NaConfig.INSTANCE.getSaveLocalLastSeen().toggleConfigBool();
            boolean enabled = NaConfig.INSTANCE.getSaveLocalLastSeen().Bool();
            ((TextCheckCell) view).setChecked(enabled);
            if (enabled) {
                LastSeenHelper.preload();
            }
        } else if (position == showGhostToggleInDrawerRow) {
            NekoConfig.putBoolean("showGhostToggleInDrawer", NekoConfig.showGhostToggleInDrawer ^= true);
            ((TextCheckCell) view).setChecked(NekoConfig.showGhostToggleInDrawer);
            NotificationCenter.getInstance(UserConfig.selectedAccount).postNotificationName(NotificationCenter.mainUserInfoChanged);
        } else if (position == showGhostModeStatusRow) {
            NekoConfig.putBoolean("showGhostModeStatus", NekoConfig.showGhostModeStatus ^= true);
            ((TextCheckCell) view).setChecked(NekoConfig.showGhostModeStatus);
            NotificationCenter.getInstance(UserConfig.selectedAccount).postNotificationName(NotificationCenter.mainUserInfoChanged);
        }
    }

    // Long-press an option to lock it: the master Ghost Mode switch will then leave it as it is.
    @Override
    protected boolean onItemLongClick(View view, int position, float x, float y) {
        String lockKey = null;
        boolean currentLocked = false;
        if (position == sendReadMessagePacketsRow) {
            lockKey = "sendReadMessagePacketsLocked";
            currentLocked = NekoConfig.sendReadMessagePacketsLocked;
        } else if (position == sendReadStoryPacketsRow) {
            lockKey = "sendReadStoryPacketsLocked";
            currentLocked = NekoConfig.sendReadStoryPacketsLocked;
        } else if (position == sendOnlinePacketsRow) {
            lockKey = "sendOnlinePacketsLocked";
            currentLocked = NekoConfig.sendOnlinePacketsLocked;
        } else if (position == sendUploadProgressRow) {
            lockKey = "sendUploadProgressLocked";
            currentLocked = NekoConfig.sendUploadProgressLocked;
        } else if (position == sendOfflineAfterOnlineRow) {
            lockKey = "sendOfflineAfterOnlineLocked";
            currentLocked = NekoConfig.sendOfflineAfterOnlineLocked;
        }
        if (lockKey != null) {
            if (!currentLocked && getGhostModeLockedCount() >= 4) {
                AndroidUtilities.shakeViewSpring(view, -4);
                return true;
            }
            boolean newLocked = !currentLocked;
            switch (lockKey) {
                case "sendReadMessagePacketsLocked":
                    NekoConfig.sendReadMessagePacketsLocked = newLocked;
                    break;
                case "sendReadStoryPacketsLocked":
                    NekoConfig.sendReadStoryPacketsLocked = newLocked;
                    break;
                case "sendOnlinePacketsLocked":
                    NekoConfig.sendOnlinePacketsLocked = newLocked;
                    break;
                case "sendUploadProgressLocked":
                    NekoConfig.sendUploadProgressLocked = newLocked;
                    break;
                case "sendOfflineAfterOnlineLocked":
                    NekoConfig.sendOfflineAfterOnlineLocked = newLocked;
                    break;
            }
            NekoConfig.putBoolean(lockKey, newLocked);
            view.setEnabled(!newLocked);
            listAdapter.notifyItemChanged(ghostModeToggleRow, PARTIAL);
            NotificationCenter.getInstance(UserConfig.selectedAccount).postNotificationName(NotificationCenter.mainUserInfoChanged);
            return true;
        }
        return super.onItemLongClick(view, position, x, y);
    }

    @Override
    protected String getActionBarTitle() {
        return getString(R.string.GhostMode);
    }

    @Override
    protected BaseListAdapter createAdapter(Context context) {
        return new ListAdapter(context);
    }

    private int getGhostModeSelectedCount() {
        int count = 0;
        if (!NekoConfig.sendReadMessagePackets) count++;
        if (!NekoConfig.sendReadStoryPackets) count++;
        if (!NekoConfig.sendOnlinePackets) count++;
        if (!NekoConfig.sendUploadProgress) count++;
        if (NekoConfig.sendOfflineAfterOnline) count++;
        return count;
    }

    private int getGhostModeLockedCount() {
        int count = 0;
        if (NekoConfig.sendReadMessagePacketsLocked) count++;
        if (NekoConfig.sendReadStoryPacketsLocked) count++;
        if (NekoConfig.sendOnlinePacketsLocked) count++;
        if (NekoConfig.sendUploadProgressLocked) count++;
        if (NekoConfig.sendOfflineAfterOnlineLocked) count++;
        return count;
    }

    private class ListAdapter extends BaseListAdapter {

        public ListAdapter(Context context) {
            super(context);
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            int type = holder.getItemViewType();
            if (type == TYPE_CHECKBOX2) {
                return holder.itemView.isEnabled();
            }
            return type == TYPE_CHECK || type == TYPE_CHECK2;
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position, boolean payload, boolean divider) {
            switch (holder.getItemViewType()) {
                case TYPE_SHADOW:
                    holder.itemView.setBackground(Theme.getThemedDrawable(mContext, R.drawable.greydivider, Theme.key_windowBackgroundGrayShadow));
                    break;
                case TYPE_HEADER:
                    HeaderCell headerCell = (HeaderCell) holder.itemView;
                    if (position == ghostEssentialsHeaderRow) {
                        headerCell.setText(getString(R.string.GhostEssentialsHeader));
                    }
                    break;
                case TYPE_CHECK:
                    TextCheckCell textCheckCell = (TextCheckCell) holder.itemView;
                    textCheckCell.setEnabled(true, null);
                    if (position == markReadAfterSendRow) {
                        textCheckCell.setTextAndCheck(getString(R.string.MarkReadAfterSend), NekoConfig.markReadAfterSend, false);
                    } else if (position == sendWithoutSoundRow) {
                        textCheckCell.setTextAndCheck(getString(R.string.SilentMessageByDefault), NaConfig.INSTANCE.getSilentMessageByDefault().Bool(), false);
                    } else if (position == saveLocalLastSeenRow) {
                        textCheckCell.setTextAndCheck(getString(R.string.SaveLocalLastSeen), NaConfig.INSTANCE.getSaveLocalLastSeen().Bool(), false);
                    } else if (position == showGhostToggleInDrawerRow) {
                        textCheckCell.setTextAndCheck(getString(R.string.GhostModeInDrawer), NekoConfig.showGhostToggleInDrawer, true);
                    } else if (position == showGhostModeStatusRow) {
                        textCheckCell.setTextAndCheck(getString(R.string.GhostModeStatusIndicator), NekoConfig.showGhostModeStatus, false);
                    }
                    break;
                case TYPE_INFO_PRIVACY:
                    TextInfoPrivacyCell cell = (TextInfoPrivacyCell) holder.itemView;
                    cell.setBackground(Theme.getThemedDrawable(mContext, R.drawable.greydivider, Theme.key_windowBackgroundGrayShadow));
                    if (position == ghostModeNoticeRow) {
                        cell.setText(getString(R.string.GhostModeNotice));
                    } else if (position == markReadAfterSendNoticeRow) {
                        cell.setText(getString(R.string.MarkReadAfterSendNotice));
                    } else if (position == sendWithoutSoundNoticeRow) {
                        cell.setText(getString(R.string.SendWithoutSoundRowNotice));
                    } else if (position == saveLocalLastSeenNoticeRow) {
                        cell.setText(getString(R.string.SaveLocalLastSeenNotice));
                    } else if (position == ghostOtherNoticeRow) {
                        cell.setText(getString(R.string.GhostModeInDrawerNotice));
                    }
                    break;
                case TYPE_CHECK2:
                    TextCheckCell2 checkCell = (TextCheckCell2) holder.itemView;
                    if (position == ghostModeToggleRow) {
                        int selectedCount = getGhostModeSelectedCount();
                        boolean isActive = NekoConfig.isGhostModeActive();
                        checkCell.setTextAndCheck(getString(R.string.GhostMode), isActive, true, true);
                        checkCell.setCollapseArrow(String.format(Locale.US, "%d/5", selectedCount), !ghostModeMenuExpanded, () -> {
                            boolean wasActive = NekoConfig.isGhostModeActive();
                            NekoConfig.toggleGhostMode();
                            BulletinFactory.of(NekoGhostModeActivity.this).createSuccessBulletin(wasActive
                                    ? getString(R.string.GhostModeDisabled)
                                    : getString(R.string.GhostModeEnabled)).show();
                            updateGhostViews();
                        });
                    }
                    checkCell.getCheckBox().setColors(Theme.key_switchTrack, Theme.key_switchTrackChecked, Theme.key_windowBackgroundWhite, Theme.key_windowBackgroundWhite);
                    checkCell.getCheckBox().setDrawIconType(0);
                    break;
                case TYPE_CHECKBOX2:
                    CheckBoxCell checkBoxCell = (CheckBoxCell) holder.itemView;
                    boolean checkValue = false;
                    boolean locked = false;
                    String title = "";
                    if (position == sendReadMessagePacketsRow) {
                        checkValue = !NekoConfig.sendReadMessagePackets;
                        locked = NekoConfig.sendReadMessagePacketsLocked;
                        title = getString(R.string.DontReadMessages);
                    } else if (position == sendReadStoryPacketsRow) {
                        checkValue = !NekoConfig.sendReadStoryPackets;
                        locked = NekoConfig.sendReadStoryPacketsLocked;
                        title = getString(R.string.DontReadStories);
                    } else if (position == sendOnlinePacketsRow) {
                        checkValue = !NekoConfig.sendOnlinePackets;
                        locked = NekoConfig.sendOnlinePacketsLocked;
                        title = getString(R.string.DontSendOnlinePackets);
                    } else if (position == sendUploadProgressRow) {
                        checkValue = !NekoConfig.sendUploadProgress;
                        locked = NekoConfig.sendUploadProgressLocked;
                        title = getString(R.string.DontSendUploadProgress);
                    } else if (position == sendOfflineAfterOnlineRow) {
                        checkValue = NekoConfig.sendOfflineAfterOnline;
                        locked = NekoConfig.sendOfflineAfterOnlineLocked;
                        title = getString(R.string.SendOfflinePacketAfterOnline);
                    }
                    checkBoxCell.setText(title, "", checkValue, true, true);
                    checkBoxCell.setEnabled(!locked);
                    checkBoxCell.setPad(1);
                    break;
            }
        }

        @Override
        public int getItemViewType(int position) {
            if (position == ghostEssentialsHeaderRow) {
                return TYPE_HEADER;
            } else if (position == ghostModeNoticeRow || position == markReadAfterSendNoticeRow
                    || position == saveLocalLastSeenNoticeRow || position == sendWithoutSoundNoticeRow || position == ghostOtherNoticeRow) {
                return TYPE_INFO_PRIVACY;
            } else if (position == ghostModeToggleRow) {
                return TYPE_CHECK2;
            } else if (position >= sendReadMessagePacketsRow && position <= sendOfflineAfterOnlineRow && sendReadMessagePacketsRow != -1) {
                return TYPE_CHECKBOX2;
            }
            return TYPE_CHECK;
        }
    }
}

package tw.nekomimi.nekogram.settings;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.radolyn.ayugram.AyuSaveExclusions;

import org.telegram.messenger.DialogObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.R;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextRadioCell;
import org.telegram.ui.Cells.UserCell;
import org.telegram.ui.DialogsActivity;
import org.telegram.ui.Components.RecyclerListView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * "Where to save deleted messages": save everywhere except / save only in, chat types and a list of
 * chats (ported from Nagram XF's AyuSaveExclusionsActivity, rebuilt on this fork's settings widgets).
 */
public class AyuSaveExclusionsActivity extends BaseNekoSettingsActivity {

    private static final int TYPE_CHAT = 100;

    private static final int[] CATEGORY_FLAGS = {
            AyuSaveExclusions.FLAG_USER,
            AyuSaveExclusions.FLAG_SECRET,
            AyuSaveExclusions.FLAG_BOT_USER,
            AyuSaveExclusions.FLAG_PRIVATE_GROUP,
            AyuSaveExclusions.FLAG_PUBLIC_GROUP,
            AyuSaveExclusions.FLAG_PRIVATE_CHANNEL,
            AyuSaveExclusions.FLAG_PUBLIC_CHANNEL,
            AyuSaveExclusions.FLAG_BOT_CHAT
    };
    private static final int[] CATEGORY_TITLES = {
            R.string.AyuSaveExclusionsPrivate,
            R.string.AyuSaveExclusionsSecret,
            R.string.AyuSaveExclusionsBots,
            R.string.AyuSaveExclusionsPrivateGroups,
            R.string.AyuSaveExclusionsPublicGroups,
            R.string.AyuSaveExclusionsPrivateChannels,
            R.string.AyuSaveExclusionsPublicChannels,
            R.string.AyuSaveExclusionsBotsInGroups
    };

    private int modeHeaderRow;
    private int modeAllRow;
    private int modeOnlyRow;
    private int modeInfoRow;
    private int typesHeaderRow;
    private int typesStartRow;
    private int typesEndRow;
    private int typesShadowRow;
    private int chatsHeaderRow;
    private int addChatsRow;
    private int chatsStartRow;
    private int chatsEndRow;
    private int chatsInfoRow;
    private int otherHeaderRow;
    private int otherStartRow;
    private int otherEndRow;
    private int otherInfoRow;

    private final ArrayList<Long> primaryIds = new ArrayList<>();
    private final ArrayList<Long> otherIds = new ArrayList<>();

    private boolean whitelist() {
        return AyuSaveExclusions.isWhitelist();
    }

    private static ArrayList<Long> sortedIds(Set<String> ids) {
        ArrayList<Long> list = new ArrayList<>();
        for (String id : ids) {
            try {
                list.add(Long.parseLong(id));
            } catch (NumberFormatException ignored) {
            }
        }
        Collections.sort(list);
        return list;
    }

    @Override
    protected void updateRows() {
        super.updateRows();
        boolean whitelist = whitelist();
        primaryIds.clear();
        primaryIds.addAll(sortedIds(AyuSaveExclusions.getIds(whitelist)));
        otherIds.clear();
        otherIds.addAll(sortedIds(AyuSaveExclusions.getIds(!whitelist)));

        modeHeaderRow = addRow();
        modeAllRow = addRow();
        modeOnlyRow = addRow();
        modeInfoRow = addRow();
        typesHeaderRow = addRow();
        typesStartRow = rowCount;
        rowCount += CATEGORY_FLAGS.length;
        typesEndRow = rowCount;
        typesShadowRow = addRow();
        chatsHeaderRow = addRow();
        addChatsRow = addRow();
        chatsStartRow = rowCount;
        rowCount += primaryIds.size();
        chatsEndRow = rowCount;
        chatsInfoRow = addRow();
        if (!otherIds.isEmpty()) {
            otherHeaderRow = addRow();
            otherStartRow = rowCount;
            rowCount += otherIds.size();
            otherEndRow = rowCount;
            otherInfoRow = addRow();
        } else {
            otherHeaderRow = otherInfoRow = -1;
            otherStartRow = otherEndRow = -1;
        }
    }

    private void reload() {
        updateRows();
        if (listAdapter != null) {
            listAdapter.notifyDataSetChanged();
        }
    }

    @Override
    protected void onItemClick(View view, int position, float x, float y) {
        boolean whitelist = whitelist();
        if (position == modeAllRow || position == modeOnlyRow) {
            boolean newValue = position == modeOnlyRow;
            if (newValue != whitelist) {
                AyuSaveExclusions.setWhitelist(newValue);
                reload();
            }
        } else if (position >= typesStartRow && position < typesEndRow) {
            int flag = CATEGORY_FLAGS[position - typesStartRow];
            boolean enabled = (AyuSaveExclusions.getFlags(whitelist) & flag) == flag;
            AyuSaveExclusions.setFlag(whitelist, flag, !enabled);
            if (!enabled) {
                // a kind can't be both saved and skipped
                AyuSaveExclusions.setFlag(!whitelist, flag, false);
            }
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(!enabled);
            }
            if (listAdapter != null) {
                listAdapter.notifyItemChanged(modeInfoRow);
            }
        } else if (position == addChatsRow) {
            openChatPicker(whitelist);
        } else if (position >= chatsStartRow && position < chatsEndRow) {
            confirmRemove(whitelist, primaryIds.get(position - chatsStartRow));
        } else if (otherStartRow >= 0 && position >= otherStartRow && position < otherEndRow) {
            confirmRemove(!whitelist, otherIds.get(position - otherStartRow));
        }
    }

    private void openChatPicker(boolean always) {
        Bundle args = new Bundle();
        args.putBoolean("onlySelect", true);
        args.putBoolean("checkCanWrite", false);
        args.putBoolean("allowGlobalSearch", false);
        args.putInt("dialogsType", DialogsActivity.DIALOGS_TYPE_DEFAULT);
        DialogsActivity fragment = new DialogsActivity(args);
        fragment.setDelegate((fragment1, dids, message, param, notify, scheduleDate, scheduleRepeatPeriod, topicsFragment) -> {
            HashSet<String> ids = new HashSet<>();
            for (MessagesStorage.TopicKey key : dids) {
                if (key.dialogId != 0) {
                    ids.add(String.valueOf(key.dialogId));
                }
            }
            if (!ids.isEmpty()) {
                AyuSaveExclusions.addIds(always, ids);
            }
            fragment1.finishFragment();
            reload();
            return true;
        });
        presentFragment(fragment);
    }

    private void confirmRemove(boolean always, long dialogId) {
        if (getParentActivity() == null) {
            return;
        }
        AlertDialog dialog = new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                .setTitle(getPeerName(dialogId))
                .setMessage(getString(R.string.AyuSaveExclusionsRemoveConfirm))
                .setPositiveButton(getString(R.string.AyuSaveExclusionsRemove), (d, w) -> {
                    AyuSaveExclusions.removeId(always, String.valueOf(dialogId));
                    reload();
                })
                .setNegativeButton(getString(R.string.Cancel), null)
                .create();
        showDialog(dialog);
        TextView button = (TextView) dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        if (button != null) {
            button.setTextColor(Theme.getColor(Theme.key_text_RedRegular));
        }
    }

    private TLObject getPeer(long dialogId) {
        MessagesController mc = getMessagesController();
        if (DialogObject.isEncryptedDialog(dialogId)) {
            TLRPC.EncryptedChat ec = mc.getEncryptedChat(DialogObject.getEncryptedChatId(dialogId));
            return ec != null ? mc.getUser(ec.user_id) : null;
        }
        if (dialogId > 0) {
            return mc.getUser(dialogId);
        }
        TLRPC.Chat chat = mc.getChat(-dialogId);
        if (chat == null) {
            // legacy ids were unsigned; a user with this id is more likely than a chat
            return mc.getUser(-dialogId);
        }
        return chat;
    }

    private String getPeerName(long dialogId) {
        TLObject peer = getPeer(dialogId);
        if (peer instanceof TLRPC.User) {
            return UserObject.getUserName((TLRPC.User) peer);
        } else if (peer instanceof TLRPC.Chat) {
            return ((TLRPC.Chat) peer).title;
        }
        return String.valueOf(dialogId);
    }

    private String getStatus(long dialogId, TLObject peer) {
        if (DialogObject.isEncryptedDialog(dialogId)) {
            return getString(R.string.AyuSaveExclusionsSecret);
        }
        if (peer instanceof TLRPC.User) {
            return ((TLRPC.User) peer).bot ? getString(R.string.AyuSaveExclusionsBots) : getString(R.string.AyuSaveExclusionsPrivate);
        } else if (peer instanceof TLRPC.Chat) {
            TLRPC.Chat chat = (TLRPC.Chat) peer;
            return org.telegram.messenger.ChatObject.isChannelAndNotMegaGroup(chat) ? getString(R.string.AyuSaveExclusionsChannels) : getString(R.string.AyuSaveExclusionsGroups);
        }
        return "";
    }

    @Override
    protected BaseListAdapter createAdapter(Context context) {
        return new ListAdapter(context);
    }

    @Override
    protected String getActionBarTitle() {
        return getString(R.string.AyuSaveExclusions);
    }

    private class ListAdapter extends BaseListAdapter {

        public ListAdapter(Context context) {
            super(context);
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            int type = holder.getItemViewType();
            return type == TYPE_RADIO || type == TYPE_CHECK || type == TYPE_TEXT || type == TYPE_CHAT;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            if (viewType == TYPE_CHAT) {
                UserCell cell = new UserCell(mContext, 6, 0, false, getResourceProvider());
                cell.setLayoutParams(new RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT));
                return new RecyclerListView.Holder(cell);
            }
            return super.onCreateViewHolder(parent, viewType);
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position, boolean partial, boolean divider) {
            boolean whitelist = whitelist();
            switch (holder.getItemViewType()) {
                case TYPE_HEADER: {
                    HeaderCell headerCell = (HeaderCell) holder.itemView;
                    if (position == modeHeaderRow) {
                        headerCell.setText(getString(R.string.AyuSaveExclusionsMode));
                    } else if (position == typesHeaderRow) {
                        headerCell.setText(getString(whitelist ? R.string.AyuSaveExclusionsTypesOnly : R.string.AyuSaveExclusionsTypesExcept));
                    } else if (position == chatsHeaderRow) {
                        headerCell.setText(getString(whitelist ? R.string.AyuSaveExclusionsChatsOnly : R.string.AyuSaveExclusionsChatsExcept));
                    } else if (position == otherHeaderRow) {
                        headerCell.setText(getString(whitelist ? R.string.AyuSaveExclusionsChatsExcept : R.string.AyuSaveExclusionsChatsOnly));
                    }
                    break;
                }
                case TYPE_RADIO: {
                    TextRadioCell radioCell = (TextRadioCell) holder.itemView;
                    if (position == modeAllRow) {
                        radioCell.setTextAndCheck(getString(R.string.AyuSaveExclusionsModeAll), !whitelist, true);
                    } else if (position == modeOnlyRow) {
                        radioCell.setTextAndCheck(getString(R.string.AyuSaveExclusionsModeOnly), whitelist, false);
                    }
                    break;
                }
                case TYPE_CHECK: {
                    TextCheckCell checkCell = (TextCheckCell) holder.itemView;
                    int index = position - typesStartRow;
                    int flag = CATEGORY_FLAGS[index];
                    checkCell.setTextAndCheck(getString(CATEGORY_TITLES[index]), (AyuSaveExclusions.getFlags(whitelist) & flag) == flag, divider);
                    break;
                }
                case TYPE_TEXT: {
                    TextCell textCell = (TextCell) holder.itemView;
                    textCell.setColors(Theme.key_windowBackgroundWhiteBlueIcon, Theme.key_windowBackgroundWhiteBlueButton);
                    textCell.setTextAndIcon(getString(R.string.AyuSaveExclusionsAddChats), R.drawable.msg_add, divider);
                    break;
                }
                case TYPE_CHAT: {
                    UserCell userCell = (UserCell) holder.itemView;
                    long dialogId = position >= chatsStartRow && position < chatsEndRow
                            ? primaryIds.get(position - chatsStartRow)
                            : otherIds.get(position - otherStartRow);
                    TLObject peer = getPeer(dialogId);
                    userCell.setData(peer, getPeerName(dialogId), getStatus(dialogId, peer), 0, divider);
                    break;
                }
                case TYPE_INFO_PRIVACY: {
                    TextInfoPrivacyCell cell = (TextInfoPrivacyCell) holder.itemView;
                    cell.setBackground(Theme.getThemedDrawable(mContext, R.drawable.greydivider, Theme.key_windowBackgroundGrayShadow));
                    if (position == modeInfoRow) {
                        String text = getString(whitelist ? R.string.AyuSaveExclusionsInfoOnly : R.string.AyuSaveExclusionsInfoAll);
                        if (whitelist && primaryIds.isEmpty() && AyuSaveExclusions.getFlags(true) == 0) {
                            text += "\n\n" + getString(R.string.AyuSaveExclusionsNothingSaved);
                        }
                        text += "\n\n" + getString(R.string.AyuSaveExclusionsEditsNote);
                        cell.setText(text);
                    } else if (position == chatsInfoRow) {
                        cell.setText(getString(R.string.AyuSaveExclusionsChatsInfo));
                    } else if (position == otherInfoRow) {
                        cell.setText(getString(whitelist ? R.string.AyuSaveExclusionsOtherInfoNever : R.string.AyuSaveExclusionsOtherInfoAlways));
                    }
                    break;
                }
                case TYPE_SHADOW:
                    break;
            }
        }

        @Override
        public int getItemViewType(int position) {
            if (position == modeHeaderRow || position == typesHeaderRow || position == chatsHeaderRow || position == otherHeaderRow) {
                return TYPE_HEADER;
            } else if (position == modeAllRow || position == modeOnlyRow) {
                return TYPE_RADIO;
            } else if (position >= typesStartRow && position < typesEndRow) {
                return TYPE_CHECK;
            } else if (position == typesShadowRow) {
                return TYPE_SHADOW;
            } else if (position == addChatsRow) {
                return TYPE_TEXT;
            } else if ((position >= chatsStartRow && position < chatsEndRow) || (otherStartRow >= 0 && position >= otherStartRow && position < otherEndRow)) {
                return TYPE_CHAT;
            }
            return TYPE_INFO_PRIVACY;
        }
    }
}

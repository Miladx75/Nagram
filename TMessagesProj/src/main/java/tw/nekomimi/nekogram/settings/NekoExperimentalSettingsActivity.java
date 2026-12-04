package tw.nekomimi.nekogram.settings;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.recyclerview.widget.RecyclerView;

import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.radolyn.ayugram.AyuConstants;
import com.radolyn.ayugram.database.AyuData;
import com.radolyn.ayugram.messages.AyuMessagesController;
import com.radolyn.ayugram.messages.DeletedDialogService;
import com.radolyn.ayugram.AyuSaveExclusions;
import tw.nekomimi.nekogram.helpers.TimeStringHelper;
import org.telegram.ui.Cells.CheckBoxCell;
import org.telegram.ui.LaunchActivity;
import tw.nekomimi.nekogram.helpers.AppRestartHelper;

import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.Cells.TextCheckBoxCell;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import tw.nekomimi.nekogram.utils.ShareUtil;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_account;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeDescription;
import org.telegram.ui.Cells.EmptyCell;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.NotificationsCheckCell;
import org.telegram.ui.Cells.ShadowSectionCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextDetailSettingsCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UndoView;
import org.telegram.ui.SettingsActivity;

import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.regex.Pattern;

import kotlin.Unit;

import tw.nekomimi.nekogram.NekoXConfig;
import tw.nekomimi.nekogram.ui.PopupBuilder;
import tw.nekomimi.nekogram.utils.FileUtil;
import tw.nekomimi.nekogram.utils.ZipUtil;
import tw.nekomimi.nekogram.NekoConfig;
import tw.nekomimi.nekogram.config.CellGroup;
import tw.nekomimi.nekogram.config.cell.AbstractConfigCell;
import tw.nekomimi.nekogram.config.cell.*;
import xyz.nextalone.nagram.NaConfig;
import xyz.nextalone.nagram.helper.ExternalStickerCacheHelper;

@SuppressLint("RtlHardcoded")
public class NekoExperimentalSettingsActivity extends BaseNekoXSettingsActivity {

    private AnimatorSet animatorSet;

    private boolean sensitiveCanChange = false;
    private boolean sensitiveEnabled = false;

    private final CellGroup a = cellGroup = new CellGroup(this);

    private final AbstractConfigCell header1 = cellGroup.appendCell(new ConfigCellHeader(LocaleController.getString("Experiment")));
    private final AbstractConfigCell localPremiumRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.localPremium));
//    private final AbstractConfigCell useSystemEmojiRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.useSystemEmoji));
//    private final AbstractConfigCell useCustomEmojiRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.useCustomEmoji));
    private final AbstractConfigCell localQuoteColorRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getUseLocalQuoteColor()));
    private final AbstractConfigCell channelAliasRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.channelAlias));
    private final AbstractConfigCell showChannelIconRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getShowChannelIcon()));
    private final AbstractConfigCell customCustomChannelLabelRow = cellGroup.appendCell(new ConfigCellTextInput(null, NaConfig.INSTANCE.getCustomChannelLabel(),
            null, null,
            (input) -> input.isEmpty() ? (String) NaConfig.INSTANCE.getCustomChannelLabel().defaultValue : input));

//    private final AbstractConfigCell smoothKeyboardRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.smoothKeyboard));
    private final AbstractConfigCell enhancedFileLoaderRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.enhancedFileLoader));
//    private final AbstractConfigCell proxyAutoSwitchRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.proxyAutoSwitch));
    private final AbstractConfigCell disableFilteringRow = cellGroup.appendCell(new ConfigCellCustom("SensitiveDisableFiltering", CellGroup.ITEM_TYPE_TEXT_CHECK, true));
    //    private final NekomuraTGCell ignoreContentRestrictionsRow = addNekomuraTGCell(nkmrCells.new NekomuraTGTextCheck(NekoConfig.ignoreContentRestrictions, LocaleController.getString("IgnoreContentRestrictionsNotice")));
    private final AbstractConfigCell unlimitedFavedStickersRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.unlimitedFavedStickers, LocaleController.getString("UnlimitedFavoredStickersAbout")));
    private final AbstractConfigCell unlimitedPinnedDialogsRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.unlimitedPinnedDialogs, LocaleController.getString("UnlimitedPinnedDialogsAbout")));
    private final AbstractConfigCell enableStickerPinRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.enableStickerPin, LocaleController.getString("EnableStickerPinAbout")));
    private final AbstractConfigCell useMediaStreamInVoipRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.useMediaStreamInVoip));
    private final AbstractConfigCell navigationAnimationSpringRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getNavigationAnimationSpring()));
    private final AbstractConfigCell useSystemPhotoPickerRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getUseSystemPhotoPicker(), LocaleController.getString(R.string.UseSystemPhotoPickerDesc)));
    private final AbstractConfigCell divider0 = cellGroup.appendCell(new ConfigCellDivider());

    // Save deleted messages & edits history (ported from NagramX / AyuGram)
    private final AbstractConfigCell headerAyuMoments = cellGroup.appendCell(new ConfigCellHeader("AyuMoments"));
    // Ghost mode: always visible (no longer a hidden feature) — opens the merged Nagram/NagramX ghost settings
    private final AbstractConfigCell ghostModeRow = cellGroup.appendCell(new ConfigCellText("GhostMode", () -> presentFragment(new NekoGhostModeActivity())));
    private final AbstractConfigCell saveLastSeenRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getSaveLocalLastSeen()));
    private final AbstractConfigCell enableSaveDeletedMessagesRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getEnableSaveDeletedMessages()));
    private final AbstractConfigCell enableSaveEditsHistoryRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getEnableSaveEditsHistory()));
    private final AbstractConfigCell saveExclusionsRow = cellGroup.appendCell(new ConfigCellText("AyuSaveExclusions", getExclusionsValue(), () -> presentFragment(new AyuSaveExclusionsActivity())));
    private final AbstractConfigCell messageSavingSaveMediaRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getMessageSavingSaveMedia(), LocaleController.getString(R.string.MessageSavingSaveMediaHint)));
    private final AbstractConfigCell saveMediaWiFiLimitRow = cellGroup.appendCell(new ConfigCellSelectBox(null, NaConfig.INSTANCE.getSaveMediaOnWiFiLimit(), sizeLabels(AyuMessagesController.MEDIA_SIZE_LIMITS), null));
    private final AbstractConfigCell saveMediaCellularLimitRow = cellGroup.appendCell(new ConfigCellSelectBox(null, NaConfig.INSTANCE.getSaveMediaOnCellularDataLimit(), sizeLabels(AyuMessagesController.MEDIA_SIZE_LIMITS), null));
    private final AbstractConfigCell attachmentFolderRow = cellGroup.appendCell(new ConfigCellText("AttachmentFolder", getAttachmentFolderValue(), this::showAttachmentFolderDialog));
    private final AbstractConfigCell attachmentFolderLimitRow = cellGroup.appendCell(new ConfigCellSelectBox(null, NaConfig.INSTANCE.getAttachmentFolderSizeLimit(), sizeLabels(AyuMessagesController.ATTACHMENT_FOLDER_LIMITS), null));
    private final AbstractConfigCell saveDeletedMessageForBotsUserRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getSaveDeletedMessageForBotUser()));
    private final AbstractConfigCell saveDeletedMessageInBotChatRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getSaveDeletedMessageForBot()));
    private final AbstractConfigCell keepDeletedDialogsRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getKeepDeletedDialogs(), LocaleController.getString(R.string.KeepDeletedDialogsHint)));
    private final AbstractConfigCell translucentDeletedMessagesRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getTranslucentDeletedMessages()));
    private final AbstractConfigCell useDeletedIconRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getUseDeletedIcon()));
    private final AbstractConfigCell deletedIconStyleRow = cellGroup.appendCell(new ConfigCellSelectBox(null, NaConfig.INSTANCE.getDeletedIconStyle(), new String[]{
            LocaleController.getString(R.string.DeletedIconStyleDefault),
            LocaleController.getString(R.string.DeletedIconStyleTrashBin),
            LocaleController.getString(R.string.DeletedIconStyleCross),
            LocaleController.getString(R.string.DeletedIconStyleEyeCrossed)
    }, null));
    private final AbstractConfigCell deletedIconColorRow = cellGroup.appendCell(new ConfigCellSelectBox(null, NaConfig.INSTANCE.getDeletedIconColor(), new String[]{
            LocaleController.getString(R.string.DeletedIconColorDefault),
            LocaleController.getString(R.string.DeletedIconColorRed),
            LocaleController.getString(R.string.DeletedIconColorCrimson),
            LocaleController.getString(R.string.DeletedIconColorPink),
            LocaleController.getString(R.string.DeletedIconColorFuchsia),
            LocaleController.getString(R.string.DeletedIconColorPurple),
            LocaleController.getString(R.string.DeletedIconColorIndigo),
            LocaleController.getString(R.string.DeletedIconColorBlue)
    }, null));
    private final AbstractConfigCell customDeletedMarkRow = cellGroup.appendCell(new ConfigCellTextInput(null, NaConfig.INSTANCE.getCustomDeletedMark(), "", null));
    private final AbstractConfigCell chatMenuItemViewDeletedRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getChatMenuItemViewDeleted(), null, LocaleController.getString(R.string.ViewDeleted)));
    private final AbstractConfigCell chatMenuItemClearDeletedRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getChatMenuItemClearDeleted(), null, LocaleController.getString(R.string.ClearDeleted)));
    private final AbstractConfigCell clearMessageDatabaseRow = cellGroup.appendCell(new ConfigCellText("ClearMessageDatabase", AyuData.totalSize > 0 ? AndroidUtilities.formatFileSize(AyuData.totalSize) : "...", this::showClearSavedDataDialog));
    private final AbstractConfigCell exportAyuDBRow = cellGroup.appendCell(new ConfigCellText("ExportAyuDB", this::showExportAyuDBDialog));
    private final AbstractConfigCell importAyuDBRow = cellGroup.appendCell(new ConfigCellText("ImportAyuDBFromFile", this::openImportAyuDBPicker));
    private final AbstractConfigCell dividerAyuStats = cellGroup.appendCell(new ConfigCellDivider());
    private final AbstractConfigCell headerAyuStats = cellGroup.appendCell(new ConfigCellHeader(LocaleController.getString(R.string.AyuStatsHeader)));
    private final AbstractConfigCell statsDeletedMessagesRow = cellGroup.appendCell(new ConfigCellText("AyuStatsDeletedMessages", "...", this::loadAyuStats));
    private final AbstractConfigCell statsEditedMessagesRow = cellGroup.appendCell(new ConfigCellText("AyuStatsEditedMessages", "...", this::loadAyuStats));
    private final AbstractConfigCell statsDeletedDialogsRow = cellGroup.appendCell(new ConfigCellText("AyuStatsDeletedDialogs", "...", this::loadAyuStats));
    private final AbstractConfigCell statsLastSeenRow = cellGroup.appendCell(new ConfigCellText("AyuStatsLastSeen", "...", this::loadAyuStats));
    private final AbstractConfigCell dividerAyuMoments = cellGroup.appendCell(new ConfigCellDivider());
    
    private final AbstractConfigCell header2 = cellGroup.appendCell(new ConfigCellHeader(LocaleController.getString("N_Config")));
    private final AbstractConfigCell disableSecondAddressRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getDisableSecondAddress()));
    private final AbstractConfigCell forceCopyRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getForceCopy()));
    private final AbstractConfigCell disableFlagSecureRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getDisableFlagSecure()));
    private final AbstractConfigCell audioEnhanceRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getNoiseSuppressAndVoiceEnhance()));
    private final AbstractConfigCell showRPCErrorRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getShowRPCError()));
    private final AbstractConfigCell customArtworkApiRow = cellGroup.appendCell(new ConfigCellTextInput(null, NaConfig.INSTANCE.getCustomArtworkApi(), "", null));
    private final AbstractConfigCell fakeHighPerformanceDeviceRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getFakeHighPerformanceDevice()));
    private final AbstractConfigCell disableEmojiDrawLimitRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getDisableEmojiDrawLimit()));
    private final AbstractConfigCell sendMp4DocumentAsVideoRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getSendMp4DocumentAsVideo()));
    private final AbstractConfigCell defaultHlsVideoQualityRow = cellGroup.appendCell(new ConfigCellSelectBox(null, NaConfig.INSTANCE.getPlayerDecoder(),
            new String[]{
                    LocaleController.getString(R.string.PlayerDecoderSoftware),
                    LocaleController.getString(R.string.PlayerDecoderHardware),
                    LocaleController.getString(R.string.PlayerDecoderPerferHW),
            }, null));
    private final AbstractConfigCell enhancedVideoBitrateRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getEnhancedVideoBitrate()));
    private final AbstractConfigCell hideProxySponsorChannelRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.hideProxySponsorChannel));
    private final AbstractConfigCell hideSponsoredMessageRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.hideSponsoredMessage));
    private final AbstractConfigCell ignoreBlockedRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.ignoreBlocked, LocaleController.getString("IgnoreBlockedAbout")));
    private final AbstractConfigCell ignoreBlockedRepliesRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getIgnoreBlockedReplies()));
    private final AbstractConfigCell regexFiltersEnabledRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getRegexFiltersEnabled()));
    private final AbstractConfigCell regexFiltersEnableInChatsRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getRegexFiltersEnableInChats()));
    private final AbstractConfigCell disableChatActionRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.disableChatAction));
    private final AbstractConfigCell disableChoosingStickerRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.disableChoosingSticker));
    private final AbstractConfigCell openUrlOutBotWebViewRegexRow = cellGroup.appendCell(new ConfigCellTextInput(null, NaConfig.INSTANCE.getOpenUrlOutBotWebViewRegex(),
            null, null,
            (input) -> {
                try {
                    Pattern.compile(input, Pattern.MULTILINE | Pattern.CASE_INSENSITIVE);
                    return input;
                } catch (Exception ignored) {
                    return "";
                }
            }));
    private final AbstractConfigCell useSystemAiServiceRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getUseSystemAiService(), LocaleController.getString(R.string.UseSystemAiServiceDesc)));
    private final AbstractConfigCell fixUrlPagePreviewRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getFixUrlPagePreview()));
    private final AbstractConfigCell forceVideoNewRewindMethodRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getForceVideoNewRewindMethod()));
    private final AbstractConfigCell useSystemNotificationColorRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getUseSystemNotificationColor()));
    private final AbstractConfigCell divider1 = cellGroup.appendCell(new ConfigCellDivider());

    // fixUrlAutoInlineBot
    private final AbstractConfigCell headerInlineBot = cellGroup.appendCell(new ConfigCellHeader(LocaleController.getString(R.string.FixUrlAutoInlineBot)));
    private final AbstractConfigCell fixUrlAutoInlineBotRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getFixUrlAutoInlineBot()));
    private final AbstractConfigCell fixUrlAutoInlineBotSkipMediaPreviewRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getFixUrlAutoInlineBotSkipMediaPreview(), LocaleController.getString(R.string.FixUrlAutoInlineBotSkipMediaPreviewDesc)));
    private final AbstractConfigCell inlineBotRulesRow = cellGroup.appendCell(new ConfigCellText("InlineBotRulesTitle", () -> presentFragment(new InlineBotRulesSettingActivity())));
    private final AbstractConfigCell dividerInlineBot = cellGroup.appendCell(new ConfigCellDivider());

    // Story
    private final AbstractConfigCell headerStory = cellGroup.appendCell(new ConfigCellHeader(LocaleController.getString("Story")));
    private final AbstractConfigCell disableStoriesRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getDisableStories()));
    private final AbstractConfigCell disableSendReadStoriesRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getDisableSendReadStories()));
    private final AbstractConfigCell dividerStory = cellGroup.appendCell(new ConfigCellDivider());

    // Sticker Cache
    private final AbstractConfigCell header3 = cellGroup.appendCell(new ConfigCellHeader(LocaleController.getString(R.string.ExternalStickerCache)));
    private final AbstractConfigCell externalStickerCacheRow = cellGroup.appendCell(new ConfigCellAutoTextCheck(
            NaConfig.INSTANCE.getExternalStickerCache(), LocaleController.getString(R.string.ExternalStickerCacheHint), this::onExternalStickerCacheButtonClick));
    private final AbstractConfigCell externalStickerCacheAutoSyncRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getExternalStickerCacheAutoRefresh(), LocaleController.getString(R.string.ExternalStickerCacheAutoRefreshHint)));
    private final AbstractConfigCell externalStickerCacheDirNameTypeRow = cellGroup.appendCell(new ConfigCellSelectBox(null, NaConfig.INSTANCE.getExternalStickerCacheDirNameType(), new String[]{ "Short name", "ID" }, null));
    private final AbstractConfigCell externalStickerCacheSyncAllRow = cellGroup.appendCell(new ConfigCellText("ExternalStickerCacheRefreshAll", ExternalStickerCacheHelper::syncAllCaches));
    private final AbstractConfigCell externalStickerCacheDeleteAllRow = cellGroup.appendCell(new ConfigCellText("ExternalStickerCacheDeleteAll", ExternalStickerCacheHelper::deleteAllCaches));
    private final AbstractConfigCell divider2 = cellGroup.appendCell(new ConfigCellDivider());

    // Pangu
    private final AbstractConfigCell header4 = cellGroup.appendCell(new ConfigCellHeader(LocaleController.getString(R.string.Pangu)));
    private final AbstractConfigCell enablePanguOnSendingRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getEnablePanguOnSending(), LocaleController.getString(R.string.PanguInfo)));
    private final AbstractConfigCell enablePanguOnEditingRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getEnablePanguOnEditing()));
    private final AbstractConfigCell enablePanguOnReceivingRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getEnablePanguOnReceiving()));
    private final AbstractConfigCell localeToDBCRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.localeToDBC));
    private final AbstractConfigCell divider3 = cellGroup.appendCell(new ConfigCellDivider());

    private static final int INTENT_PICK_CUSTOM_EMOJI_PACK = 114;
    private static final int INTENT_PICK_EXTERNAL_STICKER_DIRECTORY = 514;
    private static final int INTENT_PICK_AYU_DATABASE = 6970;
    private static final int INTENT_EXPORT_AYU_DATABASE = 6971;
    private static final int INTENT_PICK_ATTACHMENT_FOLDER = 6972;

    public NekoExperimentalSettingsActivity() {
        updateRows();
    }

    private void setExternalStickerCacheCellsEnabled(boolean enabled) {
        ((ConfigCellText) externalStickerCacheSyncAllRow).setEnabled(enabled);
        ((ConfigCellText) externalStickerCacheDeleteAllRow).setEnabled(enabled);
    }

    private void refreshExternalStickerStorageState() {
        ConfigCellAutoTextCheck cell = (ConfigCellAutoTextCheck) externalStickerCacheRow;
        setExternalStickerCacheCellsEnabled(!cell.getBindConfig().String().isEmpty());
        Context context = ApplicationLoader.applicationContext;
        ExternalStickerCacheHelper.checkUri(cell, context);
    }

    private void onExternalStickerCacheButtonClick(boolean isChecked) {
        if (isChecked) {
            // clear config
            setExternalStickerCacheCellsEnabled(false);
            ConfigCellAutoTextCheck cell = (ConfigCellAutoTextCheck) externalStickerCacheRow;
            cell.setSubtitle(null);
            NaConfig.INSTANCE.getExternalStickerCache().setConfigString("");
        } else {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            startActivityForResult(intent, INTENT_PICK_EXTERNAL_STICKER_DIRECTORY);
        }
    }

    @Override
    public boolean onFragmentCreate() {
        super.onFragmentCreate();

        updateRows();

        return true;
    }

    @SuppressLint("NewApi")
    @Override
    public View createView(Context context) {
        var superView = super.createView(context);

        refreshExternalStickerStorageState(); // Cell (externalStickerCacheRow): Refresh state

        listAdapter = new ListAdapter(context);

        listView.setAdapter(listAdapter);
        // Fragment: Set OnClick Callbacks
        listView.setOnItemClickListener((view, position, x, y) -> {
            AbstractConfigCell a = cellGroup.rows.get(position);
            if (a instanceof ConfigCellTextCheck) {
                if (position == cellGroup.rows.indexOf(regexFiltersEnabledRow) && (LocaleController.isRTL && x > AndroidUtilities.dp(76) || !LocaleController.isRTL && x < (view.getMeasuredWidth() - AndroidUtilities.dp(76)))) {
                    presentFragment(new RegexFiltersSettingActivity());
                    return;
                }
                if (position == cellGroup.rows.indexOf(messageSavingSaveMediaRow) && ((ConfigCellTextCheck) a).isEnabled() && (LocaleController.isRTL && x > AndroidUtilities.dp(76) || !LocaleController.isRTL && x < (view.getMeasuredWidth() - AndroidUtilities.dp(76)))) {
                    showSaveMediaBottomSheet();
                    return;
                }
                ((ConfigCellTextCheck) a).onClick((TextCheckCell) view);
            } else if (a instanceof ConfigCellSelectBox) {
                ((ConfigCellSelectBox) a).onClick(view);
            } else if (a instanceof WithOnClick) {
                ((WithOnClick) a).onClick();
            } else if (a instanceof ConfigCellTextInput) {
                ((ConfigCellTextInput) a).onClick();
            } else if (a instanceof ConfigCellAutoTextCheck) {
                ((ConfigCellAutoTextCheck) a).onClick();
            } else if (a instanceof ConfigCellTextDetail) {
                RecyclerListView.OnItemClickListener o = ((ConfigCellTextDetail) a).onItemClickListener;
                if (o != null) {
                    try {
                        o.onItemClick(view, position);
                    } catch (Exception e) {
                    }
                }
            } else if (a instanceof ConfigCellCustom) { // Custom onclick
                if (position == cellGroup.rows.indexOf(disableFilteringRow)) {
                    sensitiveEnabled = !sensitiveEnabled;
                    TL_account.setContentSettings req = new TL_account.setContentSettings();
                    req.sensitive_enabled = sensitiveEnabled;
                    AlertDialog progressDialog = new AlertDialog(getParentActivity(), 3);
                    progressDialog.show();
                    getConnectionsManager().sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                        progressDialog.dismiss();
                        if (error == null) {
                            if (response instanceof TLRPC.TL_boolTrue && view instanceof TextCheckCell) {
                                ((TextCheckCell) view).setChecked(sensitiveEnabled);
                            }
                        } else {
                            AndroidUtilities.runOnUIThread(() -> AlertsCreator.processError(currentAccount, error, this, req));
                        }
                    }));
                }
            }
        });
        listView.setOnItemLongClickListener((view, position, x, y) -> {
            var holder = listView.findViewHolderForAdapterPosition(position);
            if (holder != null && listAdapter.isEnabled(holder)) {
                createLongClickDialog(view, NekoExperimentalSettingsActivity.this, "experimental", position);
                return true;
            }
            return false;
        });

        // Cells: Set OnSettingChanged Callbacks
        cellGroup.callBackSettingsChanged = (key, newValue) -> {
            if (key.equals(NekoConfig.enableStickerPin.getKey())) {
                if ((boolean) newValue) {
                    tooltip.setInfoText(AndroidUtilities.replaceTags(LocaleController.formatString("EnableStickerPinTip", R.string.EnableStickerPinTip)));
                    tooltip.showWithAction(0, UndoView.ACTION_CACHE_WAS_CLEARED, null, null);
                }
            } else if (key.equals(NekoConfig.useCustomEmoji.getKey())) {
                // Check
                if (!(boolean) newValue) {
                    tooltip.showWithAction(0, UndoView.ACTION_NEED_RESATRT, null, null);
                    return;
                }
                NekoConfig.useCustomEmoji.setConfigBool(false);

                // Open picker
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("application/zip");
                Activity act = getParentActivity();
                act.startActivityFromChild(act, intent, INTENT_PICK_CUSTOM_EMOJI_PACK);
            } else if (key.equals(NekoConfig.localeToDBC.getKey())) {
                tooltip.showWithAction(0, UndoView.ACTION_NEED_RESATRT, null, null);
            } else if (key.equals(NaConfig.INSTANCE.getPlayerDecoder().getKey())) {
                tooltip.showWithAction(0, UndoView.ACTION_NEED_RESATRT, null, null);
            } else if (key.equals(NaConfig.INSTANCE.getDisableFlagSecure().getKey())) {
                NekoXConfig.disableFlagSecure = NaConfig.INSTANCE.getDisableFlagSecure().Bool();
            } else if (key.equals(NaConfig.INSTANCE.getNavigationAnimationSpring().getKey())) {
                tooltip.showWithAction(0, UndoView.ACTION_NEED_RESATRT, null, null);
            } else if (key.equals(NaConfig.INSTANCE.getDisableStories().getKey())) {
                tooltip.showWithAction(0, UndoView.ACTION_NEED_RESATRT, null, null);
            } else if (key.equals(NekoConfig.ignoreBlocked.getKey())) {
                ((ConfigCellTextCheck) ignoreBlockedRepliesRow).setEnabled((boolean) newValue);
                listAdapter.notifyItemChanged(cellGroup.rows.indexOf(ignoreBlockedRepliesRow));
            } else if (key.equals(NaConfig.INSTANCE.getShowChannelIcon().getKey())) {
                updateRows();
            } else if (key.equals(NaConfig.INSTANCE.getEnableSaveDeletedMessages().getKey())
                    || key.equals(NaConfig.INSTANCE.getUseDeletedIcon().getKey())
                    || key.equals(NaConfig.INSTANCE.getSaveDeletedMessageForBotUser().getKey())) {
                updateAyuRows(true);
            } else if (key.equals(NaConfig.INSTANCE.getDeletedIconStyle().getKey())
                    || key.equals(NaConfig.INSTANCE.getDeletedIconColor().getKey())) {
                TimeStringHelper.invalidateDeletedStyle();
            } else if (key.equals(NaConfig.INSTANCE.getAttachmentFolderSizeLimit().getKey())) {
                Utilities.globalQueue.postRunnable(() -> {
                    AyuMessagesController.trimAttachmentsFolderToLimit(null);
                    AyuData.loadSizes(this);
                });
            } else if (key.equals(NaConfig.INSTANCE.getKeepDeletedDialogs().getKey())) {
                if ((boolean) newValue) {
                    DeletedDialogService.loadAndRestore(currentAccount);
                }
            } else if (key.equals(NaConfig.INSTANCE.getUseSystemNotificationColor().getKey())) {
                tooltip.showWithAction(0, UndoView.ACTION_NEED_RESATRT, null, null);
            }
        };

        //Cells: Set ListAdapter
        cellGroup.setListAdapter(listView, listAdapter);
        updateAyuRows(false);
        AyuData.loadSizes(this);
        loadAyuStats();

        return superView;
    }

    @Override
    public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        if (requestCode == INTENT_EXPORT_AYU_DATABASE) {
            if (resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
                exportAyuDBToUri(data.getData());
            }
            return;
        }
        if (requestCode == INTENT_PICK_ATTACHMENT_FOLDER) {
            if (resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
                File folder = resolveTreeUriToFile(data.getData());
                if (folder == null) {
                    BulletinFactory.of(this).createErrorBulletin(LocaleController.getString(R.string.AttachmentFolderFailed)).show();
                } else {
                    applyAttachmentFolder(folder);
                }
            }
            return;
        }
        if (requestCode == INTENT_PICK_AYU_DATABASE) {
            if (resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
                confirmImportAyuDB(data.getData());
            }
            return;
        }
        if (requestCode == INTENT_PICK_CUSTOM_EMOJI_PACK && resultCode == Activity.RESULT_OK) {
            try {
                // copy emoji zip
                Uri uri = data.getData();
                String zipPath = MediaController.copyFileToCache(uri, "file");

                if (zipPath == null || zipPath.isEmpty()) {
                    throw new Exception("zip copy failed");
                }

                //dirs
                File dir = new File(ApplicationLoader.applicationContext.getFilesDir(), "custom_emoji");
                if (dir.exists()) {
                    FileUtil.deleteDirectory(dir);
                }
                dir.mkdir();

                //process zip
                File zipFile = new File(zipPath);
                ZipUtil.unzip(new FileInputStream(zipFile), dir);
                zipFile.delete();
                if (!new File(ApplicationLoader.applicationContext.getFilesDir(), "custom_emoji/emoji/0_0.png").exists()) {
                    throw new Exception(LocaleController.getString("useCustomEmojiInvalid"));
                }

                NekoConfig.useCustomEmoji.setConfigBool(true);
            } catch (Exception e) {
                FileLog.e(e);
                NekoConfig.useCustomEmoji.setConfigBool(false);
                Toast.makeText(ApplicationLoader.applicationContext, "Failed: " + e.toString(), Toast.LENGTH_LONG).show();
            }
            tooltip.showWithAction(0, UndoView.ACTION_NEED_RESATRT, null, null);
//            listAdapter.notifyItemChanged(cellGroup.rows.indexOf(useCustomEmojiRow));
        } else if (requestCode == INTENT_PICK_EXTERNAL_STICKER_DIRECTORY && resultCode == Activity.RESULT_OK) {
            Uri uri = data.getData();
            // reserve permissions
            int takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
            ApplicationLoader.applicationContext.getContentResolver().takePersistableUriPermission(uri, takeFlags);
            // save config
            NaConfig.INSTANCE.setExternalStickerCacheUri(uri);
            refreshExternalStickerStorageState();
            tooltip.showWithAction(0, UndoView.ACTION_NEED_RESATRT, null, null);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (listAdapter != null) {
            ((ConfigCellText) saveExclusionsRow).setValue(getExclusionsValue());
            checkSensitive();
            listAdapter.notifyDataSetChanged();
        }
    }

    @Override
    public int getBaseGuid() {
        return 11000;
    }

    @Override
    public int getDrawable() {
        return R.drawable.msg_fave;
    }

    @Override
    public String getTitle() {
        return LocaleController.getString("Experiment", R.string.Experiment);
    }

    @Override
    public ArrayList<ThemeDescription> getThemeDescriptions() {
        ArrayList<ThemeDescription> themeDescriptions = new ArrayList<>();
        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_CELLBACKGROUNDCOLOR, new Class[]{EmptyCell.class, TextSettingsCell.class, TextCheckCell.class, HeaderCell.class, TextDetailSettingsCell.class, NotificationsCheckCell.class}, null, null, null, Theme.key_windowBackgroundWhite));
        themeDescriptions.add(new ThemeDescription(fragmentView, ThemeDescription.FLAG_BACKGROUND, null, null, null, null, Theme.key_windowBackgroundGray));

        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_SELECTOR, null, null, null, null, Theme.key_listSelector));

        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{View.class}, Theme.dividerPaint, null, null, Theme.key_divider));

        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_BACKGROUNDFILTER, new Class[]{ShadowSectionCell.class}, null, null, null, Theme.key_windowBackgroundGrayShadow));

        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextSettingsCell.class}, new String[]{"textView"}, null, null, null, Theme.key_windowBackgroundWhiteBlackText));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextSettingsCell.class}, new String[]{"valueTextView"}, null, null, null, Theme.key_windowBackgroundWhiteValueText));

        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{NotificationsCheckCell.class}, new String[]{"textView"}, null, null, null, Theme.key_windowBackgroundWhiteBlackText));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{NotificationsCheckCell.class}, new String[]{"valueTextView"}, null, null, null, Theme.key_windowBackgroundWhiteGrayText2));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{NotificationsCheckCell.class}, new String[]{"checkBox"}, null, null, null, Theme.key_switchTrack));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{NotificationsCheckCell.class}, new String[]{"checkBox"}, null, null, null, Theme.key_switchTrackChecked));

        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextCheckCell.class}, new String[]{"textView"}, null, null, null, Theme.key_windowBackgroundWhiteBlackText));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextCheckCell.class}, new String[]{"valueTextView"}, null, null, null, Theme.key_windowBackgroundWhiteGrayText2));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextCheckCell.class}, new String[]{"checkBox"}, null, null, null, Theme.key_switchTrack));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextCheckCell.class}, new String[]{"checkBox"}, null, null, null, Theme.key_switchTrackChecked));

        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{HeaderCell.class}, new String[]{"textView"}, null, null, null, Theme.key_windowBackgroundWhiteBlueHeader));

        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextDetailSettingsCell.class}, new String[]{"textView"}, null, null, null, Theme.key_windowBackgroundWhiteBlackText));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextDetailSettingsCell.class}, new String[]{"valueTextView"}, null, null, null, Theme.key_windowBackgroundWhiteGrayText2));

        return themeDescriptions;
    }

    // --- Save deleted messages / edits history settings (NagramX port) ---
    private void updateAyuRows(boolean notify) {
        boolean saveDeleted = NaConfig.INSTANCE.getEnableSaveDeletedMessages().Bool();
        ((ConfigCellTextCheck) messageSavingSaveMediaRow).setEnabled(saveDeleted);
        ((ConfigCellTextCheck) saveDeletedMessageForBotsUserRow).setEnabled(saveDeleted);
        ((ConfigCellTextCheck) saveDeletedMessageInBotChatRow).setEnabled(saveDeleted && NaConfig.INSTANCE.getSaveDeletedMessageForBotUser().Bool());
        ((ConfigCellTextCheck) translucentDeletedMessagesRow).setEnabled(saveDeleted);
        ((ConfigCellTextCheck) useDeletedIconRow).setEnabled(saveDeleted);
        ((ConfigCellTextInput) customDeletedMarkRow).setEnabled(saveDeleted && !NaConfig.INSTANCE.getUseDeletedIcon().Bool());
        ((ConfigCellTextCheck) chatMenuItemViewDeletedRow).setEnabled(saveDeleted);
        ((ConfigCellText) saveExclusionsRow).setEnabled(saveDeleted);
        ((ConfigCellTextCheck) keepDeletedDialogsRow).setEnabled(saveDeleted);
        ((ConfigCellTextCheck) chatMenuItemClearDeletedRow).setEnabled(saveDeleted);
        if (notify && listAdapter != null) {
            int from = cellGroup.rows.indexOf(saveExclusionsRow);
            int to = cellGroup.rows.indexOf(chatMenuItemClearDeletedRow);
            if (from >= 0 && to >= from) {
                listAdapter.notifyItemRangeChanged(from, to - from + 1);
            }
        }
    }

    public void refreshAyuDataSize() {
        ((ConfigCellText) clearMessageDatabaseRow).setValue(AyuData.totalSize > 0 ? AndroidUtilities.formatFileSize(AyuData.totalSize) : "...");
        if (listAdapter != null) {
            listAdapter.notifyItemChanged(cellGroup.rows.indexOf(clearMessageDatabaseRow));
        }
    }

    private void showClearMessageDatabaseAlert() {
        if (getParentActivity() == null) return;
        AlertDialog dialog = new AlertDialog.Builder(getParentActivity())
                .setTitle(LocaleController.getString(R.string.ClearMessageDatabase))
                .setMessage(LocaleController.getString(R.string.AreYouSure))
                .setPositiveButton(LocaleController.getString(R.string.Clear), (d, which) -> {
                    AlertDialog progressDialog = new AlertDialog(getParentActivity(), AlertDialog.ALERT_TYPE_SPINNER);
                    progressDialog.setCanCancel(false);
                    progressDialog.show();
                    Utilities.globalQueue.postRunnable(() -> {
                        AyuMessagesController.getInstance().clean();
                        AndroidUtilities.runOnUIThread(() -> {
                            progressDialog.dismiss();
                            BulletinFactory.of(this).createSimpleBulletin(R.raw.done, LocaleController.getString(R.string.ClearMessageDatabaseNotification)).show();
                        });
                        AyuData.loadSizes(this);
                    });
                })
                .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
                .create();
        showDialog(dialog);
        TextView button = (TextView) dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        if (button != null) {
            button.setTextColor(Theme.getColor(Theme.key_text_RedRegular));
        }
    }

    private void exportAyuDB() {
        if (getParentActivity() == null) return;
        AlertDialog progressDialog = new AlertDialog(getParentActivity(), AlertDialog.ALERT_TYPE_SPINNER);
        progressDialog.setCanCancel(false);
        progressDialog.show();
        Utilities.globalQueue.postRunnable(() -> {
            try {
                File dbFile = ApplicationLoader.applicationContext.getDatabasePath(AyuConstants.AYU_DATABASE);
                File exportFile = new File(AndroidUtilities.getCacheDir(), AyuConstants.AYU_DATABASE_EXPORT);
                AyuData.checkpointDatabase();
                if (!AndroidUtilities.copyFile(dbFile, exportFile)) {
                    if (!exportFile.delete()) exportFile.deleteOnExit();
                    throw new IOException("Failed to copy Ayu database");
                }
                AndroidUtilities.runOnUIThread(() -> {
                    Context parentActivity = getParentActivity();
                    progressDialog.dismiss();
                    if (parentActivity != null) {
                        ShareUtil.shareFile(parentActivity, exportFile);
                    }
                });
            } catch (Exception e) {
                FileLog.e(e);
                AndroidUtilities.runOnUIThread(() -> {
                    progressDialog.dismiss();
                    if (getParentActivity() != null) {
                        BulletinFactory.of(this).createSimpleBulletin(R.raw.error, LocaleController.getString(R.string.ErrorOccurred)).show();
                    }
                });
            }
        });
    }

    // --- anti-delete extras (Nagram XF port) ---
    private static String[] sizeLabels(long[] presets) {
        String[] labels = new String[presets.length];
        for (int i = 0; i < presets.length; i++) {
            labels[i] = presets[i] <= 0 ? LocaleController.getString(R.string.MediaSizeNoLimit) : AndroidUtilities.formatFileSize(presets[i]);
        }
        return labels;
    }

    private static String getExclusionsValue() {
        try {
            return LocaleController.getString(AyuSaveExclusions.isWhitelist() ? R.string.AyuSaveExclusionsOnlyShort : R.string.AyuSaveExclusionsAllShort);
        } catch (Exception e) {
            return "";
        }
    }

    private void loadAyuStats() {
        Utilities.globalQueue.postRunnable(() -> {
            int deleted = 0, edited = 0, dialogs = 0, lastSeen = 0;
            try {
                if (AyuData.getDeletedMessageDao() != null) deleted = AyuData.getDeletedMessageDao().getTotalCount();
                if (AyuData.getEditedMessageDao() != null) edited = AyuData.getEditedMessageDao().getTotalCount();
                dialogs = DeletedDialogService.getCount();
                if (AyuData.getLastSeenDao() != null) lastSeen = AyuData.getLastSeenDao().getTotalCount();
            } catch (Exception e) {
                FileLog.e(e);
            }
            final int d = deleted, ed = edited, dd = dialogs, ls = lastSeen;
            AndroidUtilities.runOnUIThread(() -> {
                ((ConfigCellText) statsDeletedMessagesRow).setValue(String.valueOf(d));
                ((ConfigCellText) statsEditedMessagesRow).setValue(String.valueOf(ed));
                ((ConfigCellText) statsDeletedDialogsRow).setValue(String.valueOf(dd));
                ((ConfigCellText) statsLastSeenRow).setValue(String.valueOf(ls));
                if (listAdapter != null) {
                    int from = cellGroup.rows.indexOf(statsDeletedMessagesRow);
                    if (from >= 0) listAdapter.notifyItemRangeChanged(from, 4);
                }
            });
        });
    }

    private static String getAttachmentFolderValue() {
        try {
            if (android.text.TextUtils.isEmpty(NaConfig.INSTANCE.getAttachmentFolderPath().String())) {
                return LocaleController.getString(R.string.AttachmentFolderDefault);
            }
            File path = AyuMessagesController.attachmentsPath;
            return path.getName().isEmpty() ? path.getAbsolutePath() : path.getName();
        } catch (Exception e) {
            return "";
        }
    }

    private void showAttachmentFolderDialog() {
        if (getParentActivity() == null) return;
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity());
        builder.setTitle(LocaleController.getString(R.string.AttachmentFolder));
        builder.setMessage(AyuMessagesController.attachmentsPath.getAbsolutePath());
        builder.setPositiveButton(LocaleController.getString(R.string.AttachmentFolderPick), (d, w) -> {
            try {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
                intent.addCategory(Intent.CATEGORY_DEFAULT);
                startActivityForResult(intent, INTENT_PICK_ATTACHMENT_FOLDER);
            } catch (Exception e) {
                FileLog.e(e);
                BulletinFactory.of(this).createErrorBulletin(LocaleController.getString(R.string.AttachmentFolderFailed)).show();
            }
        });
        if (!android.text.TextUtils.isEmpty(NaConfig.INSTANCE.getAttachmentFolderPath().String())) {
            builder.setNeutralButton(LocaleController.getString(R.string.AttachmentFolderReset), (d, w) -> applyAttachmentFolder(null));
        }
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        showDialog(builder.create());
    }

    private void applyAttachmentFolder(File folder) {
        Utilities.globalQueue.postRunnable(() -> {
            boolean ok = AyuMessagesController.setAttachmentFolderPath(folder);
            AndroidUtilities.runOnUIThread(() -> {
                if (ok) {
                    ((ConfigCellText) attachmentFolderRow).setValue(getAttachmentFolderValue());
                    if (listAdapter != null) listAdapter.notifyItemChanged(cellGroup.rows.indexOf(attachmentFolderRow));
                    BulletinFactory.of(this).createSimpleBulletin(R.raw.done, LocaleController.getString(R.string.AttachmentFolderUpdated)).show();
                    AyuData.loadSizes(this);
                } else {
                    BulletinFactory.of(this).createErrorBulletin(LocaleController.getString(R.string.AttachmentFolderFailed)).show();
                }
            });
        });
    }

    private File resolveTreeUriToFile(Uri treeUri) {
        try {
            String docId = android.provider.DocumentsContract.getTreeDocumentId(treeUri);
            if (android.text.TextUtils.isEmpty(docId)) return null;
            String[] split = docId.split(":", 2);
            String volume = split[0];
            String relative = split.length > 1 ? split[1] : "";
            File base;
            if ("primary".equalsIgnoreCase(volume)) {
                base = android.os.Environment.getExternalStorageDirectory();
            } else if ("home".equalsIgnoreCase(volume)) {
                base = new File(android.os.Environment.getExternalStorageDirectory(), "Documents");
            } else {
                base = new File("/storage/" + volume);
            }
            return android.text.TextUtils.isEmpty(relative) ? base : new File(base, relative);
        } catch (Exception e) {
            FileLog.e(e);
            return null;
        }
    }

    private void showExportAyuDBDialog() {
        if (getParentActivity() == null) return;
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity());
        builder.setTitle(LocaleController.getString(R.string.ExportAyuDB));
        builder.setItems(new CharSequence[]{
                LocaleController.getString(R.string.ExportAyuDBShare),
                LocaleController.getString(R.string.ExportAyuDBToFile)
        }, (d, which) -> {
            if (which == 0) {
                exportAyuDB();
            } else {
                try {
                    Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("application/octet-stream");
                    intent.putExtra(Intent.EXTRA_TITLE, AyuConstants.AYU_DATABASE_EXPORT);
                    startActivityForResult(intent, INTENT_EXPORT_AYU_DATABASE);
                } catch (Exception e) {
                    FileLog.e(e);
                    BulletinFactory.of(this).createErrorBulletin(LocaleController.getString(R.string.ExportAyuDBFailed)).show();
                }
            }
        });
        showDialog(builder.create());
    }

    private void exportAyuDBToUri(Uri uri) {
        if (getParentActivity() == null) return;
        AlertDialog progressDialog = new AlertDialog(getParentActivity(), AlertDialog.ALERT_TYPE_SPINNER);
        progressDialog.setCanCancel(false);
        progressDialog.show();
        Utilities.globalQueue.postRunnable(() -> {
            boolean ok = false;
            try (java.io.OutputStream out = ApplicationLoader.applicationContext.getContentResolver().openOutputStream(uri)) {
                if (out != null) {
                    AyuData.exportDatabase(out);
                    ok = true;
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
            final boolean success = ok;
            AndroidUtilities.runOnUIThread(() -> {
                progressDialog.dismiss();
                if (success) {
                    BulletinFactory.of(this).createSimpleBulletin(R.raw.done, LocaleController.getString(R.string.ExportAyuDBDone)).show();
                } else {
                    BulletinFactory.of(this).createErrorBulletin(LocaleController.getString(R.string.ExportAyuDBFailed)).show();
                }
            });
        });
    }

    private void openImportAyuDBPicker() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            startActivityForResult(intent, INTENT_PICK_AYU_DATABASE);
        } catch (Exception e) {
            FileLog.e(e);
            BulletinFactory.of(this).createErrorBulletin(LocaleController.getString(R.string.ImportAyuDBFailed)).show();
        }
    }

    private File copyUriToTemp(Uri uri) {
        Context context = ApplicationLoader.applicationContext;
        File temp = new File(AndroidUtilities.getCacheDir(), "ayu_import_" + System.currentTimeMillis() + ".db");
        try (java.io.InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in != null && AyuData.writeStreamToFile(in, temp)) {
                return temp;
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        if (temp.exists() && !temp.delete()) temp.deleteOnExit();
        return null;
    }

    private void confirmImportAyuDB(Uri uri) {
        if (getParentActivity() == null) return;
        AlertDialog progressDialog = new AlertDialog(getParentActivity(), AlertDialog.ALERT_TYPE_SPINNER);
        progressDialog.setCanCancel(false);
        progressDialog.show();
        Utilities.globalQueue.postRunnable(() -> {
            File file = copyUriToTemp(uri);
            boolean canReplace = file != null && AyuData.canReplaceWith(file);
            AndroidUtilities.runOnUIThread(() -> {
                progressDialog.dismiss();
                if (getParentActivity() == null) return;
                if (file == null) {
                    BulletinFactory.of(this).createErrorBulletin(LocaleController.getString(R.string.ImportAyuDBFailed)).show();
                    return;
                }
                AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity())
                        .setTitle(LocaleController.getString(R.string.ImportAyuDBFromFile))
                        .setMessage(LocaleController.getString(canReplace ? R.string.ImportAyuDBMode : R.string.ImportAyuDBForeign))
                        .setPositiveButton(LocaleController.getString(R.string.ImportModeMerge), (d, w) -> runMergeAyuDB(file))
                        .setNegativeButton(LocaleController.getString(R.string.Cancel), (d, w) -> file.delete());
                if (canReplace) {
                    builder.setNeutralButton(LocaleController.getString(R.string.ImportModeReplace), (d, w) -> AyuData.importAyuDatabase(this, file));
                }
                showDialog(builder.create());
            });
        });
    }

    private void runMergeAyuDB(File file) {
        if (getParentActivity() == null) return;
        AlertDialog progressDialog = new AlertDialog(getParentActivity(), AlertDialog.ALERT_TYPE_SPINNER);
        progressDialog.setCanCancel(false);
        progressDialog.show();
        Utilities.globalQueue.postRunnable(() -> {
            int added = -1;
            try {
                added = AyuData.mergeDatabase(file);
            } catch (Exception e) {
                FileLog.e("mergeDatabase", e);
            } finally {
                if (!file.delete()) file.deleteOnExit();
            }
            final int result = added;
            AndroidUtilities.runOnUIThread(() -> {
                progressDialog.dismiss();
                if (result >= 0) {
                    BulletinFactory.of(this).createSimpleBulletin(R.raw.done, LocaleController.formatString(R.string.ImportMergeResult, result)).show();
                    AyuData.loadSizes(this);
                    loadAyuStats();
                } else {
                    BulletinFactory.of(this).createErrorBulletin(LocaleController.getString(R.string.ImportAyuDBFailed)).show();
                }
            });
        });
    }

    private void showClearSavedDataDialog() {
        Context context = getParentActivity();
        if (context == null) return;
        BottomSheet.Builder builder = new BottomSheet.Builder(context);
        builder.setApplyTopPadding(false);
        builder.setApplyBottomPadding(false);
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(LinearLayout.VERTICAL);
        builder.setCustomView(linearLayout);

        HeaderCell headerCell = new HeaderCell(context, Theme.key_dialogTextBlue2, 21, 15, false);
        headerCell.setText(LocaleController.getString(R.string.ClearMessageDatabase).toUpperCase());
        linearLayout.addView(headerCell, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        TextView infoView = new TextView(context);
        infoView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        infoView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
        infoView.setPadding(AndroidUtilities.dp(21), AndroidUtilities.dp(4), AndroidUtilities.dp(21), AndroidUtilities.dp(6));
        infoView.setText(LocaleController.getString(R.string.ClearSavedDataInfo));
        linearLayout.addView(infoView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        String[] titles = {
                LocaleController.getString(R.string.ClearSavedAttachments),
                LocaleController.getString(R.string.ClearAyuDatabase),
                LocaleController.getString(R.string.ClearTelegramDatabase)
        };
        String[] values = {
                AndroidUtilities.formatFileSize(Math.max(0, AyuData.attachmentsSize)),
                AndroidUtilities.formatFileSize(Math.max(0, AyuData.dbSize)),
                AndroidUtilities.formatFileSize(Math.max(0, getMessagesStorage().getDatabaseSize()))
        };
        CheckBoxCell[] cells = new CheckBoxCell[3];
        TextView[] clearButton = new TextView[1];
        for (int i = 0; i < cells.length; i++) {
            CheckBoxCell cell = new CheckBoxCell(context, CheckBoxCell.TYPE_CHECK_BOX_ROUND, 21, null);
            cell.setBackground(Theme.getSelectorDrawable(false));
            cell.setText(titles[i], values[i], false, i != cells.length - 1);
            cell.setOnClickListener(v -> {
                CheckBoxCell c = (CheckBoxCell) v;
                c.setChecked(!c.isChecked(), true);
                updateClearButton(clearButton[0], cells);
            });
            cells[i] = cell;
            linearLayout.addView(cell, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 50));
        }

        FrameLayout buttonsLayout = new FrameLayout(context);
        buttonsLayout.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8));
        linearLayout.addView(buttonsLayout, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 52));

        TextView cancel = sheetButton(context, LocaleController.getString(R.string.Cancel), Theme.key_dialogTextBlue2);
        buttonsLayout.addView(cancel, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 36, Gravity.TOP | Gravity.LEFT));
        cancel.setOnClickListener(v -> builder.getDismissRunnable().run());

        TextView clear = sheetButton(context, LocaleController.getString(R.string.Clear), Theme.key_text_RedRegular);
        clearButton[0] = clear;
        buttonsLayout.addView(clear, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 36, Gravity.TOP | Gravity.RIGHT));
        clear.setOnClickListener(v -> {
            if (!anyChecked(cells)) return;
            builder.getDismissRunnable().run();
            clearSavedData(cells[0].isChecked(), cells[1].isChecked(), cells[2].isChecked());
        });
        updateClearButton(clear, cells);
        showDialog(builder.create());
    }

    private TextView sheetButton(Context context, String text, int colorKey) {
        TextView textView = new TextView(context);
        textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        textView.setTextColor(Theme.getColor(colorKey));
        textView.setGravity(Gravity.CENTER);
        textView.setTypeface(AndroidUtilities.bold());
        textView.setText(text.toUpperCase());
        textView.setPadding(AndroidUtilities.dp(10), 0, AndroidUtilities.dp(10), 0);
        return textView;
    }

    private static boolean anyChecked(CheckBoxCell[] cells) {
        for (CheckBoxCell c : cells) {
            if (c != null && c.isChecked()) return true;
        }
        return false;
    }

    private static void updateClearButton(TextView button, CheckBoxCell[] cells) {
        if (button == null) return;
        boolean enabled = anyChecked(cells);
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1f : .5f);
    }

    private void clearSavedData(boolean attachments, boolean ayuDatabase, boolean telegramDatabase) {
        if (getParentActivity() == null) return;
        AlertDialog progressDialog = new AlertDialog(getParentActivity(), AlertDialog.ALERT_TYPE_SPINNER);
        progressDialog.setCanCancel(false);
        progressDialog.show();
        Utilities.globalQueue.postRunnable(() -> {
            try {
                if (attachments) AyuMessagesController.clearAttachments();
                if (ayuDatabase) AyuMessagesController.clearDatabase();
            } catch (Exception e) {
                FileLog.e(e);
            }
            AndroidUtilities.runOnUIThread(() -> {
                progressDialog.dismiss();
                if (telegramDatabase) {
                    getMessagesStorage().clearLocalDatabase();
                    BulletinFactory.of(this).createSimpleBulletin(R.raw.info, LocaleController.getString(R.string.ClearTelegramDatabaseRestart)).show();
                    AndroidUtilities.runOnUIThread(() -> AppRestartHelper.triggerRebirth(ApplicationLoader.applicationContext, new Intent(ApplicationLoader.applicationContext, LaunchActivity.class)), 3000);
                    return;
                }
                BulletinFactory.of(this).createSimpleBulletin(R.raw.done, LocaleController.getString(R.string.ClearMessageDatabaseNotification)).show();
                AyuData.loadSizes(this);
                loadAyuStats();
            });
        });
    }

    private void showSaveMediaBottomSheet() {
        if (getParentActivity() == null) {
            return;
        }
        BottomSheet.Builder builder = new BottomSheet.Builder(getParentActivity());
        builder.setApplyTopPadding(false);
        builder.setApplyBottomPadding(false);
        LinearLayout linearLayout = new LinearLayout(getParentActivity());
        linearLayout.setOrientation(LinearLayout.VERTICAL);
        builder.setCustomView(linearLayout);

        HeaderCell headerCell = new HeaderCell(getParentActivity(), Theme.key_dialogTextBlue2, 21, 15, false);
        headerCell.setText(LocaleController.getString(R.string.MessageSavingSaveMedia).toUpperCase());
        linearLayout.addView(headerCell, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        TextCheckBoxCell[] cells = new TextCheckBoxCell[5];
        for (int a = 0; a < cells.length; a++) {
            TextCheckBoxCell checkBoxCell = cells[a] = new TextCheckBoxCell(getParentActivity(), true, false);
            if (a == 0) {
                cells[a].setTextAndCheck(LocaleController.getString(R.string.MessageSavingSaveMediaInPrivateChats), NaConfig.INSTANCE.getSaveMediaInPrivateChats().Bool(), true);
            } else if (a == 1) {
                cells[a].setTextAndCheck(LocaleController.getString(R.string.MessageSavingSaveMediaInPublicChannels), NaConfig.INSTANCE.getSaveMediaInPublicChannels().Bool(), true);
            } else if (a == 2) {
                cells[a].setTextAndCheck(LocaleController.getString(R.string.MessageSavingSaveMediaInPrivateChannels), NaConfig.INSTANCE.getSaveMediaInPrivateChannels().Bool(), true);
            } else if (a == 3) {
                cells[a].setTextAndCheck(LocaleController.getString(R.string.MessageSavingSaveMediaInPublicGroups), NaConfig.INSTANCE.getSaveMediaInPublicGroups().Bool(), true);
            } else {
                cells[a].setTextAndCheck(LocaleController.getString(R.string.MessageSavingSaveMediaInPrivateGroups), NaConfig.INSTANCE.getSaveMediaInPrivateGroups().Bool(), true);
            }
            cells[a].setBackground(Theme.getSelectorDrawable(false));
            cells[a].setOnClickListener(v -> {
                if (!v.isEnabled()) {
                    return;
                }
                checkBoxCell.setChecked(!checkBoxCell.isChecked());
            });
            linearLayout.addView(cells[a], LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 50));
        }

        FrameLayout buttonsLayout = new FrameLayout(getParentActivity());
        buttonsLayout.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8));
        linearLayout.addView(buttonsLayout, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 52));

        TextView textView = new TextView(getParentActivity());
        textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        textView.setTextColor(Theme.getColor(Theme.key_dialogTextBlue2));
        textView.setGravity(Gravity.CENTER);
        textView.setTypeface(AndroidUtilities.bold());
        textView.setText(LocaleController.getString(R.string.Cancel).toUpperCase());
        textView.setPadding(AndroidUtilities.dp(10), 0, AndroidUtilities.dp(10), 0);
        buttonsLayout.addView(textView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 36, Gravity.TOP | Gravity.LEFT));
        textView.setOnClickListener(v14 -> builder.getDismissRunnable().run());

        textView = new TextView(getParentActivity());
        textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        textView.setTextColor(Theme.getColor(Theme.key_dialogTextBlue2));
        textView.setGravity(Gravity.CENTER);
        textView.setTypeface(AndroidUtilities.bold());
        textView.setText(LocaleController.getString(R.string.Save).toUpperCase());
        textView.setPadding(AndroidUtilities.dp(10), 0, AndroidUtilities.dp(10), 0);
        buttonsLayout.addView(textView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 36, Gravity.TOP | Gravity.RIGHT));
        textView.setOnClickListener(v1 -> {
            NaConfig.INSTANCE.getSaveMediaInPrivateChats().setConfigBool(cells[0].isChecked());
            NaConfig.INSTANCE.getSaveMediaInPublicChannels().setConfigBool(cells[1].isChecked());
            NaConfig.INSTANCE.getSaveMediaInPrivateChannels().setConfigBool(cells[2].isChecked());
            NaConfig.INSTANCE.getSaveMediaInPublicGroups().setConfigBool(cells[3].isChecked());
            NaConfig.INSTANCE.getSaveMediaInPrivateGroups().setConfigBool(cells[4].isChecked());
            builder.getDismissRunnable().run();
        });
        showDialog(builder.create());
    }

    private void checkSensitive() {
        TL_account.getContentSettings req = new TL_account.getContentSettings();
        getConnectionsManager().sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (error == null) {
                TL_account.contentSettings settings = (TL_account.contentSettings) response;
                sensitiveEnabled = settings.sensitive_enabled;
                sensitiveCanChange = settings.sensitive_can_change;
                int count = listView.getChildCount();
                ArrayList<Animator> animators = new ArrayList<>();
                for (int a = 0; a < count; a++) {
                    View child = listView.getChildAt(a);
                    RecyclerListView.Holder holder = (RecyclerListView.Holder) listView.getChildViewHolder(child);
                    int position = holder.getAdapterPosition();
                    if (position == cellGroup.rows.indexOf(disableFilteringRow)) {
                        TextCheckCell checkCell = (TextCheckCell) holder.itemView;
                        checkCell.setChecked(sensitiveEnabled);
                        checkCell.setEnabled(sensitiveCanChange, animators);
                        if (sensitiveCanChange) {
                            if (!animators.isEmpty()) {
                                if (animatorSet != null) {
                                    animatorSet.cancel();
                                }
                                animatorSet = new AnimatorSet();
                                animatorSet.playTogether(animators);
                                animatorSet.addListener(new AnimatorListenerAdapter() {
                                    @Override
                                    public void onAnimationEnd(Animator animator) {
                                        if (animator.equals(animatorSet)) {
                                            animatorSet = null;
                                        }
                                    }
                                });
                                animatorSet.setDuration(150);
                                animatorSet.start();
                            }
                        }
                    }
                }
            } else {
                AndroidUtilities.runOnUIThread(() -> AlertsCreator.processError(currentAccount, error, this, req));
            }
        }));
    }

    //impl ListAdapter
    private class ListAdapter extends BaseListAdapter {

        public ListAdapter(Context context) {
            super(context);
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position, boolean partial, boolean divider) {
            AbstractConfigCell a = cellGroup.rows.get(position);
            if (a != null) {
                if (a instanceof ConfigCellCustom) {
                    // Custom binds
                    if (holder.itemView instanceof TextCheckCell) {
                        TextCheckCell textCell = (TextCheckCell) holder.itemView;
                        textCell.setEnabled(true, null);
                        if (position == cellGroup.rows.indexOf(disableFilteringRow)) {
                            textCell.setTextAndValueAndCheck(LocaleController.getString(R.string.SensitiveDisableFiltering), LocaleController.getString(R.string.SensitiveAbout), sensitiveEnabled, true, divider);
                            textCell.setEnabled(sensitiveCanChange, null);
                        }
                    } else if (holder.itemView instanceof TextSettingsCell) {
                        TextSettingsCell textCell = (TextSettingsCell) holder.itemView;
                        textCell.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
                    }
                } else {
                    // Default binds
                    a.onBindViewHolder(holder);
//                    if (position == cellGroup.rows.indexOf(smoothKeyboardRow) && AndroidUtilities.isTablet()) {
//                        holder.itemView.setVisibility(View.GONE);
//                    }
                }
            }
        }
    }

    @Override
    protected void setCanNotChange() {
        super.setCanNotChange();

        ((ConfigCellTextCheck) ignoreBlockedRepliesRow).setEnabled(NekoConfig.ignoreBlocked.Bool());
        cellGroup.rows.remove(customCustomChannelLabelRow);
        if (!NaConfig.INSTANCE.getShowChannelIcon().Bool()) {
            cellGroup.rows.add(cellGroup.rows.indexOf(showChannelIconRow) + 1, customCustomChannelLabelRow);
        }

        if (!NaConfig.INSTANCE.getShowHiddenFeature().Bool()) {
            cellGroup.rows.remove(localPremiumRow);
            cellGroup.rows.remove(localQuoteColorRow);
            cellGroup.rows.remove(enhancedFileLoaderRow);
            cellGroup.rows.remove(disableFilteringRow);
            cellGroup.rows.remove(unlimitedFavedStickersRow);
            cellGroup.rows.remove(unlimitedPinnedDialogsRow);
            cellGroup.rows.remove(enableStickerPinRow);

            cellGroup.rows.remove(forceCopyRow);
            cellGroup.rows.remove(disableFlagSecureRow);
            cellGroup.rows.remove(hideSponsoredMessageRow);
            cellGroup.rows.remove(ignoreBlockedRow);
            cellGroup.rows.remove(ignoreBlockedRepliesRow);
            cellGroup.rows.remove(regexFiltersEnabledRow);
            cellGroup.rows.remove(regexFiltersEnableInChatsRow);
            cellGroup.rows.remove(disableChatActionRow);
            cellGroup.rows.remove(disableChoosingStickerRow);

            cellGroup.rows.remove(headerStory);
            cellGroup.rows.remove(disableStoriesRow);
            cellGroup.rows.remove(disableSendReadStoriesRow);
            cellGroup.rows.remove(dividerStory);

            NekoConfig.localPremium.setConfigBool(false);
            NaConfig.INSTANCE.getForceCopy().setConfigBool(false);
            NaConfig.INSTANCE.getDisableFlagSecure().setConfigBool(false);
            NekoXConfig.disableFlagSecure = false;
            NekoConfig.hideSponsoredMessage.setConfigBool(false);
            NekoConfig.ignoreBlocked.setConfigBool(false);
            NaConfig.INSTANCE.getIgnoreBlockedReplies().setConfigBool(false);
            NaConfig.INSTANCE.getRegexFiltersEnabled().setConfigBool(false);
            NekoConfig.disableChatAction.setConfigBool(false);
            NekoConfig.disableChoosingSticker.setConfigBool(false);
            NaConfig.INSTANCE.getDisableSendReadStories().setConfigBool(false);
        }

        addRowsToMap();
    }
}

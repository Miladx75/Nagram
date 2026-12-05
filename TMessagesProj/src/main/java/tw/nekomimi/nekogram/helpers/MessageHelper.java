package tw.nekomimi.nekogram.helpers;

import android.text.TextUtils;

import org.telegram.messenger.BaseController;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_keyboard;

import java.util.ArrayList;


public class MessageHelper extends BaseController {
    public MessageHelper(int num) {
        super(num);
    }

    public static String getDCLocation(int dc) {
        switch (dc) {
            case 1:
            case 3:
                return "Miami";
            case 2:
            case 4:
                return "Amsterdam";
            case 5:
                return "Singapore";
            default:
                return "Unknown";
        }
    }

    public static String getDCName(int dc) {
        switch (dc) {
            case 1:
                return "Pluto";
            case 2:
                return "Venus";
            case 3:
                return "Aurora";
            case 4:
                return "Vesta";
            case 5:
                return "Flora";
            default:
                return "Unknown";
        }
    }

    private static void appendFilterPlainText(StringBuilder text, MessageObject messageObject) {
        if (text == null || messageObject == null || messageObject.messageOwner == null) {
            return;
        }
        CharSequence messageText = messageObject.messageText;
        if (!TextUtils.isEmpty(messageText)
            && !TextUtils.equals(messageText, LocaleController.getString(R.string.AttachVideo))
            && !TextUtils.equals(messageText, LocaleController.getString(R.string.AttachPhoto))
            && !TextUtils.equals(messageText, LocaleController.getString(R.string.Album))) {
            text.append(messageText);
            text.append("\n");
        }
        if (!TextUtils.isEmpty(messageObject.caption)) {
            text.append(messageObject.caption);
            text.append("\n");
        }
        if (!TextUtils.isEmpty(messageObject.getVoiceTranscription())) {
            text.append(messageObject.getVoiceTranscription());
            text.append("\n");
        }
        String restrictionReason = MessagesController.getInstance(messageObject.currentAccount).getRestrictionReason(messageObject.messageOwner.restriction_reason);
        if (!TextUtils.isEmpty(restrictionReason)) {
            text.append(restrictionReason);
            text.append("\n");
        }
    }

    public static CharSequence getMessageFilterMatchText(MessageObject messageObject, MessageObject.GroupedMessages messageGroup) {
        StringBuilder text = new StringBuilder();
        if (messageGroup != null && messageGroup.messages != null) {
            for (var groupedMessage : messageGroup.messages) {
                appendFilterPlainText(text, groupedMessage);
            }
        } else {
            appendFilterPlainText(text, messageObject);
        }

        if (messageObject != null && messageObject.messageOwner != null) {
            if (messageObject.isPoll()) {
                TLRPC.Poll poll = ((TLRPC.TL_messageMediaPoll) messageObject.messageOwner.media).poll;
                StringBuilder pollText = new StringBuilder(poll.question.text).append("\n");
                for (TLRPC.PollAnswer answer : poll.answers) {
                    pollText.append("\n\uD83D\uDD18 ");
                    pollText.append(answer.text.text);
                }
                text.append(pollText);
                text.append("\n");
            }

            ArrayList<TLRPC.MessageEntity> entities = messageObject.messageOwner.entities;
            if (entities != null && !entities.isEmpty()) {
                for (TLRPC.MessageEntity entity : entities) {
                    if (entity instanceof TLRPC.TL_messageEntityTextUrl && !TextUtils.isEmpty(entity.url)) {
                        text.append("\n");
                        text.append(entity.url);
                    }
                }
                text.append("\n");
            }

            if (messageObject.messageOwner.reply_markup instanceof TLRPC.TL_replyKeyboardMarkup keyboardMarkup) {
                if (!keyboardMarkup.rows.isEmpty()) {
                    text.append("\n");
                    for (TL_keyboard.KeyboardButtonRow row : keyboardMarkup.rows) {
                        if (row == null || row.buttons == null) {
                            continue;
                        }
                        for (TL_keyboard.KeyboardButton button : row.buttons) {
                            if (button == null) {
                                continue;
                            }
                            text.append("<button>");
                            if (!TextUtils.isEmpty(button.getText())) {
                                text.append(button.getText());
                            }
                            if (!TextUtils.isEmpty(button.getUrl())) {
                                text.append(" ");
                                text.append(button.getUrl());
                            }
                            text.append("</button>\n");
                        }
                    }
                }
            } else if (messageObject.messageOwner.reply_markup instanceof TLRPC.TL_replyInlineMarkup inlineMarkup) {
                if (!inlineMarkup.rows.isEmpty()) {
                    text.append("\n");
                    for (TL_keyboard.KeyboardInlineButtonRow row : inlineMarkup.rows) {
                        if (row == null || row.buttons == null) {
                            continue;
                        }
                        for (TL_keyboard.KeyboardInlineButton button : row.buttons) {
                            if (button == null) {
                                continue;
                            }
                            text.append("<button>");
                            if (!TextUtils.isEmpty(button.getText())) {
                                text.append(button.getText());
                            }
                            if (!TextUtils.isEmpty(button.getUrl())) {
                                text.append(" ");
                                text.append(button.getUrl());
                            }
                            text.append("</button>\n");
                        }
                    }
                }
            }

            text.append("\n<type>");
            text.append(messageObject.type);
            text.append("</type>");
        }
        return text.toString();
    }
}

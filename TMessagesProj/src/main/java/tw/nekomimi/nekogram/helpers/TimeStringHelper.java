package tw.nekomimi.nekogram.helpers;

import static org.telegram.messenger.LocaleController.getString;

import android.graphics.drawable.Drawable;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;

import androidx.core.content.ContextCompat;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.R;
import org.telegram.ui.Components.ColoredImageSpan;

import java.util.Objects;

import xyz.nextalone.nagram.NaConfig;

public class TimeStringHelper {
    public static Drawable forwardsDrawable;
    public static Drawable channelDrawable;
    // --- AyuGram: deleted message mark
    public static Drawable deletedDrawable;
    public static SpannableStringBuilder deletedSpan;

    public static Drawable getForwardsDrawable() {
        if (forwardsDrawable == null) {
            forwardsDrawable = Objects.requireNonNull(ContextCompat.getDrawable(ApplicationLoader.applicationContext, R.drawable.forwards_solar)).mutate();
        }
        return forwardsDrawable;
    }

    public static Drawable getChannelDrawable() {
        if (channelDrawable == null) {
            channelDrawable = Objects.requireNonNull(ContextCompat.getDrawable(ApplicationLoader.applicationContext, R.drawable.menu_broadcast)).mutate();
        }
        return channelDrawable;
    }

    public static SpannableStringBuilder getDeletedSpan() {
        if (deletedDrawable == null) {
            deletedDrawable = Objects.requireNonNull(ContextCompat.getDrawable(ApplicationLoader.applicationContext, R.drawable.msg_delete_solar)).mutate();
        }
        if (deletedSpan == null) {
            deletedSpan = new SpannableStringBuilder("\u200B");
            deletedSpan.setSpan(new ColoredImageSpan(deletedDrawable), 0, 1, 0);
        }
        return deletedSpan;
    }

    public static String getDeletedMarkText() {
        String deletedStr = NaConfig.INSTANCE.getCustomDeletedMark().String();
        return TextUtils.isEmpty(deletedStr) ? getString(R.string.DeletedMessage) : deletedStr;
    }
}

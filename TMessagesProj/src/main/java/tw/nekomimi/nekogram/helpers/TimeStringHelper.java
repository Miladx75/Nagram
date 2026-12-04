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

    // Deleted mark style/color (ported from Nagram XF): style 0 = default trash (this fork's original icon)
    public static final int[] DELETED_COLORS = {
            0xFFFF0000,
            0xFFDC2626,
            0xFFDB2777,
            0xFFC026D3,
            0xFF9333EA,
            0xFF4F46E5,
            0xFF2563EB
    };
    private static int cachedDeletedStyle = Integer.MIN_VALUE;
    private static int cachedDeletedColor = Integer.MIN_VALUE;

    public static int getDeletedIconRes(int style) {
        switch (style) {
            case 1:
                return R.drawable.ayu_trash_bin;
            case 2:
                return R.drawable.ayu_cross;
            case 3:
                return R.drawable.ayu_eye_crossed;
            default:
                return R.drawable.msg_delete_solar;
        }
    }

    public static int getDeletedColor(int colorId) {
        if (colorId <= 0 || colorId > DELETED_COLORS.length) {
            return 0;
        }
        return DELETED_COLORS[colorId - 1];
    }

    public static void invalidateDeletedStyle() {
        deletedDrawable = null;
        deletedSpan = null;
        cachedDeletedStyle = Integer.MIN_VALUE;
        cachedDeletedColor = Integer.MIN_VALUE;
    }

    public static SpannableStringBuilder getDeletedSpan() {
        int style = NaConfig.INSTANCE.getDeletedIconStyle().Int();
        int colorId = NaConfig.INSTANCE.getDeletedIconColor().Int();
        if (style != cachedDeletedStyle || colorId != cachedDeletedColor) {
            deletedDrawable = null;
            deletedSpan = null;
            cachedDeletedStyle = style;
            cachedDeletedColor = colorId;
        }
        if (deletedDrawable == null) {
            deletedDrawable = Objects.requireNonNull(ContextCompat.getDrawable(ApplicationLoader.applicationContext, getDeletedIconRes(style))).mutate();
        }
        if (deletedSpan == null) {
            deletedSpan = new SpannableStringBuilder("\u200B");
            ColoredImageSpan span = new ColoredImageSpan(deletedDrawable);
            int color = getDeletedColor(colorId);
            if (color != 0) {
                deletedDrawable.setColorFilter(new android.graphics.PorterDuffColorFilter(color, android.graphics.PorterDuff.Mode.SRC_IN));
                span.recolorDrawable = false;
            }
            deletedSpan.setSpan(span, 0, 1, 0);
        }
        return deletedSpan;
    }

    public static String getDeletedMarkText() {
        String deletedStr = NaConfig.INSTANCE.getCustomDeletedMark().String();
        return TextUtils.isEmpty(deletedStr) ? getString(R.string.DeletedMessage) : deletedStr;
    }
}

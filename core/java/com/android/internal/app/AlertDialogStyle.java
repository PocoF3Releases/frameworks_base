/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.app;

import android.Manifest;
import android.annotation.DrawableRes;
import android.annotation.Nullable;
import android.annotation.StyleRes;
import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Process;
import android.os.SystemProperties;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;

import com.android.internal.R;
import com.android.internal.annotations.VisibleForTesting;
import com.android.internal.widget.ButtonBarLayout;

/**
 * The look of the dialogs of the system: their corners, their place and their buttons. The values
 * are those of com.android.systemui.style.SystemStyle, and there is none for the stock look.
 *
 * <p>Corners, margins and buttons come from a theme overlay. What a theme cannot tell is done here.
 * Texts, buttons and their order stay as the dialog has them.
 */
@VisibleForTesting
public enum AlertDialogStyle {
    COLOR_OS(2, R.style.ThemeOverlay_DialogStyle_ColorOs,
            R.drawable.dialog_style_background_coloros, 18, 13, 16, 8, 2, 16, 16, true),
    ONE_UI(7, R.style.ThemeOverlay_DialogStyle_OneUi,
            R.drawable.dialog_style_background_oneui, 17, 14, 17, 8, 3, 24, 20, false),
    HYPER_OS(8, R.style.ThemeOverlay_DialogStyle_HyperOs,
            R.drawable.dialog_style_background_hyperos, 18, 16, 17, 12, 2, 24, 24, true);

    private static final String TAG = "AlertDialogStyle";

    /** The style of the dialogs, a secure setting of each user. */
    private static final String SETTING = "dialog_style";
    /** The style of the whole system, which the dialogs take while they have none of their own. */
    private static final String SETTING_SYSTEM_STYLE = "system_style";
    private static final int FOLLOW = -1;

    /** From here on the other systems have their dialogs in the middle too. */
    private static final int TABLET_WIDTH_DP = 600;
    private static final int BUTTON_BAR_TOP_DP = 16;
    /** One UI has a line between its buttons. */
    private static final int BUTTON_LINE_HEIGHT_DP = 16;
    private static final int ONE_UI_BUTTON_HEIGHT_DP = 48;

    private final int mValue;
    private final @StyleRes int mOverlay;
    private final @DrawableRes int mBackground;
    private final int mTitleSp;
    private final int mMessageSp;
    private final int mButtonSp;
    private final int mButtonSpacingDp;
    private final int mMaxButtonsInRow;
    /** From the buttons to the edge of the dialog. */
    private final int mButtonSideDp;
    private final int mButtonBottomDp;
    /** Whether the title and a message of one line are in the middle. */
    private final boolean mIsCentered;

    AlertDialogStyle(int value, @StyleRes int overlay, @DrawableRes int background,
            int titleSp, int messageSp, int buttonSp, int buttonSpacingDp, int maxButtonsInRow,
            int buttonSideDp, int buttonBottomDp, boolean isCentered) {
        mValue = value;
        mOverlay = overlay;
        mBackground = background;
        mTitleSp = titleSp;
        mMessageSp = messageSp;
        mButtonSp = buttonSp;
        mButtonSpacingDp = buttonSpacingDp;
        mMaxButtonsInRow = maxButtonsInRow;
        mButtonSideDp = buttonSideDp;
        mButtonBottomDp = buttonBottomDp;
        mIsCentered = isCentered;
    }

    /** The style for a dialog with the theme of {@code context}, or null for the stock look. */
    @Nullable
    static AlertDialogStyle of(Context context) {
        if (!hasSystemTheme(context)) return null;
        // The first dialogs of the system come before there are settings.
        if (Process.myUid() == Process.SYSTEM_UID
                && !SystemProperties.getBoolean("sys.boot_completed", false)) {
            return null;
        }
        try {
            // SystemUI and the system show dialogs for the user in front.
            final int user = context.checkCallingOrSelfPermission(
                    Manifest.permission.INTERACT_ACROSS_USERS_FULL)
                    == PackageManager.PERMISSION_GRANTED
                            ? UserHandle.USER_CURRENT : context.getUserId();
            final ContentResolver resolver = context.getContentResolver();
            final int own = Settings.Secure.getIntForUser(resolver, SETTING, FOLLOW, user);
            return of(own == FOLLOW
                    ? Settings.Secure.getIntForUser(resolver, SETTING_SYSTEM_STYLE, 0, user) : own);
        } catch (RuntimeException e) {
            // Not every process can read settings.
            Log.w(TAG, "Using the stock look", e);
            return null;
        }
    }

    @VisibleForTesting
    @Nullable
    public static AlertDialogStyle of(int value) {
        for (AlertDialogStyle style : values()) {
            if (style.mValue == value) return style;
        }
        return null;
    }

    /** Whether this is the dialog of the system, and not one that an app gave its own look. */
    @VisibleForTesting
    public static boolean hasSystemTheme(Context context) {
        final int background = resolveId(context, R.attr.windowBackground);
        for (AlertDialogStyle style : values()) {
            // A builder can make several dialogs with one theme.
            if (style.mBackground == background) return true;
        }
        return background == R.drawable.dialog_background_material
                && resolveId(context, R.attr.dialogCornerRadius)
                        == R.dimen.config_dialogCornerRadius;
    }

    private static int resolveId(Context context, int attr) {
        final TypedValue value = new TypedValue();
        return context.getTheme().resolveAttribute(attr, value, true) ? value.resourceId : 0;
    }

    /** To be called before the window reads its theme. */
    void applyTheme(Context context) {
        context.getTheme().applyStyle(mOverlay, true);
    }

    /**
     * Finishes the views that the theme started. A view that the dialog does not have is null.
     *
     * @param hasIcon whether there is an icon at the title
     */
    void setUpViews(@Nullable TextView title, boolean hasIcon, @Nullable TextView message,
            Button... buttons) {
        if (title != null) {
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, mTitleSp);
            if (!hasIcon) {
                title.setTextAlignment(mIsCentered
                        ? View.TEXT_ALIGNMENT_CENTER : View.TEXT_ALIGNMENT_VIEW_START);
            }
        }
        if (message != null) {
            message.setTextSize(TypedValue.COMPLEX_UNIT_SP, mMessageSp);
            message.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
            message.setGravity(Gravity.START);
            if (mIsCentered) {
                message.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) ->
                        message.setGravity(message.getLineCount() > 1
                                ? Gravity.START : Gravity.CENTER_HORIZONTAL));
            }
        }
        for (Button button : buttons) {
            button.setTextSize(TypedValue.COMPLEX_UNIT_SP, mButtonSp);
        }
        if (buttons.length > 0 && buttons[0].getParent() instanceof ButtonBarLayout bar) {
            setUpButtonBar(bar);
        }
    }

    private void setUpButtonBar(ButtonBarLayout bar) {
        bar.setEqualButtons(dp(bar, mButtonSpacingDp), mMaxButtonsInRow);
        if (this == ONE_UI) {
            bar.setDividerDrawable(bar.getContext().getDrawable(R.drawable.dialog_style_button_line));
            bar.setDividerPadding((dp(bar, ONE_UI_BUTTON_HEIGHT_DP)
                    - dp(bar, BUTTON_LINE_HEIGHT_DP)) / 2);
        }
        // In the layout of SystemUI the space lies around the bar.
        if (bar.getPaddingStart() == 0) return;
        final int side = dp(bar, mButtonSideDp);
        bar.setPaddingRelative(side, dp(bar, BUTTON_BAR_TOP_DP), side, dp(bar, mButtonBottomDp));
        ((View) bar.getParent()).setPadding(0, 0, 0, 0);
    }

    private static int dp(View view, int dp) {
        return Math.round(dp * view.getResources().getDisplayMetrics().density);
    }

    /** Moves the window to the bottom of a phone, unless the dialog has a place of its own. */
    void place(Window window) {
        final WindowManager.LayoutParams params = window.getAttributes();
        final boolean isFullScreen = params.width == WindowManager.LayoutParams.MATCH_PARENT
                && params.height == WindowManager.LayoutParams.MATCH_PARENT;
        if (isFullScreen || (params.gravity != Gravity.NO_GRAVITY
                && params.gravity != Gravity.CENTER)
                || window.getContext().getResources().getConfiguration().smallestScreenWidthDp
                        >= TABLET_WIDTH_DP) {
            return;
        }
        window.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        window.setWindowAnimations(R.style.Animation_InputMethod);
        final int adjust = params.softInputMode
                & WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST;
        if (adjust != WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING) {
            // The keyboard would cover the buttons.
            params.setFitInsetsTypes(params.getFitInsetsTypes() | WindowInsets.Type.ime());
            window.setAttributes(params);
        }
    }
}

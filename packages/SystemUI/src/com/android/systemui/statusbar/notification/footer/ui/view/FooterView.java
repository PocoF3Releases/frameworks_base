/*
 * Copyright (C) 2014 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.statusbar.notification.footer.ui.view;

import androidx.constraintlayout.widget.ConstraintLayout;
import com.android.systemui.qs.shared.style.LiquidGlassShade;
import static android.graphics.PorterDuff.Mode.SRC_ATOP;

import static com.android.systemui.Flags.notificationFooterBackgroundTintOptimization;
import static com.android.systemui.Flags.notificationShadeBlur;
import static com.android.systemui.util.ColorUtilKt.hexColorString;

import static androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_LONG_CLICK;

import android.annotation.ColorInt;
import android.annotation.DrawableRes;
import android.annotation.StringRes;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Insets;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.IndentingPrintWriter;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;

import com.android.internal.graphics.ColorUtils;
import com.android.systemui.common.shared.colors.SurfaceEffectColors;
import com.android.systemui.dump.util.DumpUtilsKt;
import com.android.systemui.qs.shared.style.NotificationGlass;
import com.android.systemui.res.R;
import com.android.systemui.scene.shared.flag.SceneContainerFlag;
import com.android.systemui.statusbar.notification.ColorUpdateLogger;
import com.android.systemui.statusbar.notification.row.FooterViewButton;
import com.android.systemui.statusbar.notification.row.StackScrollerDecorView;
import com.android.systemui.statusbar.notification.stack.AnimationProperties;
import com.android.systemui.statusbar.notification.stack.ExpandableViewState;
import com.android.systemui.statusbar.notification.stack.ViewState;
import com.android.systemui.style.NotificationCardStyle;
import com.android.systemui.style.ShadeFrame;
import com.android.systemui.style.ShadeLabel;
import com.android.systemui.style.ShadeLabelView;
import com.android.systemui.util.DrawableDumpKt;

import java.io.PrintWriter;
import java.util.function.Consumer;

public class FooterView extends StackScrollerDecorView {
    /** The texts of One UI. */
    private static final ShadeLabel BUTTON_LABEL =
            new ShadeLabel(/* size= */ 13f, /* weight= */ 400, /* alpha= */ 1f,
                    /* height= */ 0, /* start= */ 0);

    private FooterViewButton mClearAllButton;
    private FooterViewButton mSettingsButton;
    private FooterViewButton mHistoryButton;
    private boolean mShouldBeHidden;
    private boolean mIsBlurSupported;

    // Footer label
    private TextView mSeenNotifsFooterTextView;

    private @StringRes int mClearAllButtonTextId;
    private @StringRes int mClearAllButtonDescriptionId;
    private @StringRes int mMessageStringId;
    private @DrawableRes int mMessageIconId;

    private OnClickListener mClearAllButtonClickListener;

    /** What a system style makes of the footer, null for the stock one. */
    @Nullable private FooterFrame mFrame;
    /** Whether a card scrolls below the footer. */
    private boolean mIsOverCards;
    @Nullable private OnClickListener mSettingsClickListener;
    @Nullable private OnClickListener mHistoryClickListener;
    private boolean mSettingsButtonVisible = true;
    private boolean mHistoryButtonVisible = true;
    /** What the stock buttons have, for when a style goes. */
    private ConstraintLayout.LayoutParams mClearAllParams;
    private ConstraintLayout.LayoutParams mSettingsParams;
    private Drawable[] mSettingsIcon;
    private Insets mClearAllPadding;
    private Insets mSettingsPadding;
    private ShadeLabelView mClearAllLabel;
    private ShadeLabelView mSettingsLabel;

    public FooterView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected View findContentView() {
        return findViewById(R.id.content);
    }

    @Override
    protected View findSecondaryView() {
        return findViewById(R.id.dismiss_text);
    }

    @Override
    protected void finalizeSecondaryViewVisibilityAfterAnimation() {
        if (!isSecondaryVisible() && mSecondaryView != null
                && mSecondaryView.getVisibility() != View.INVISIBLE) {
            mSecondaryView.setVisibility(View.INVISIBLE);
        }
    }

    /** Whether the "Clear all" button is currently visible. */
    public boolean isClearAllButtonVisible() {
        return isSecondaryVisible();
    }

    /** See {@link this#setClearAllButtonVisible(boolean, boolean, Consumer)}. */
    public void setClearAllButtonVisible(boolean visible, boolean animate) {
        setClearAllButtonVisible(visible, animate, /* onAnimationEnded = */ null);
    }

    /** Set the visibility of the Settings button to {@code visible}. */
    public void setSettingsButtonVisible(boolean visible) {
        mSettingsButtonVisible = visible;
        updateButtonVisibility();
    }

    /** Set the visibility of the History button to {@code visible}. */
    public void setHistoryButtonVisible(boolean visible) {
        mHistoryButtonVisible = visible;
        updateButtonVisibility();
    }

    private void updateButtonVisibility() {
        final boolean hasSettings = mFrame == null || !mFrame.getHasRoundClear();
        mSettingsButton.setVisibility(
                mSettingsButtonVisible && hasSettings ? View.VISIBLE : View.GONE);
        mHistoryButton.setVisibility(
                mHistoryButtonVisible && mFrame == null ? View.VISIBLE : View.GONE);
    }

    /** Lays the buttons out as the style of the shade has them, or back as the stock ones. */
    private void updateFrame() {
        final ShadeFrame frame = LiquidGlassShade.isColorOsShade(mContext)
                ? ShadeFrame.COLOR_OS : ShadeFrame.of(NotificationCardStyle.getShade());
        if (frame == (mFrame == null ? null : mFrame.getFrame())) return;
        mFrame = frame == null ? null : new FooterFrame(mContext, frame);
        final boolean hasTexts = mFrame != null && !mFrame.getHasRoundClear();

        mClearAllButton.setLayoutParams(mFrame != null ? mFrame.clearParams()
                : new ConstraintLayout.LayoutParams(mClearAllParams));
        mSettingsButton.setLayoutParams(hasTexts ? mFrame.settingsParams()
                : new ConstraintLayout.LayoutParams(mSettingsParams));
        if (hasTexts) {
            mSettingsButton.setText(R.string.notification_settings_button_description);
            mSettingsButton.setMaxLines(1);
            mSettingsButton.setEllipsize(TextUtils.TruncateAt.END);
            mSettingsButton.setCompoundDrawablesRelative(null, null, null, null);
        } else {
            mSettingsButton.setText(null);
            mSettingsButton.setCompoundDrawablesRelative(
                    mSettingsIcon[0], mSettingsIcon[1], mSettingsIcon[2], mSettingsIcon[3]);
        }
        if (mFrame == null) {
            setPadding(mClearAllButton, mClearAllPadding);
            setPadding(mSettingsButton, mSettingsPadding);
        }
        mClearAllLabel.update(hasTexts ? frame : null, hasTexts ? BUTTON_LABEL : null);
        mSettingsLabel.update(hasTexts ? frame : null, hasTexts ? BUTTON_LABEL : null);

        updateButtonVisibility();
        updateClearAllButtonText();
        updateLongClicks();
    }

    /** The padding of a button, with its start at the left. */
    private static Insets paddingOf(View button) {
        return Insets.of(button.getPaddingStart(), button.getPaddingTop(),
                button.getPaddingEnd(), button.getPaddingBottom());
    }

    private static void setPadding(View button, Insets padding) {
        button.setPaddingRelative(padding.left, padding.top, padding.right, padding.bottom);
    }

    /**
     * A style has no button for the history, and some have none for the settings. A long press on
     * the button that is there opens them.
     */
    private void updateLongClicks() {
        final boolean hasRoundClear = mFrame != null && mFrame.getHasRoundClear();
        setLongClick(mClearAllButton, hasRoundClear ? mSettingsClickListener : null,
                R.string.notification_settings_button_description);
        setLongClick(mSettingsButton,
                mFrame != null && !hasRoundClear ? mHistoryClickListener : null,
                R.string.notification_history_button_description);
    }

    private void setLongClick(View button, @Nullable OnClickListener listener,
            @StringRes int label) {
        if (listener == null) {
            if (!button.isLongClickable()) return;
            button.setOnLongClickListener(null);
            button.setLongClickable(false);
            ViewCompat.removeAccessibilityAction(button, ACTION_LONG_CLICK.getId());
            return;
        }
        button.setOnLongClickListener(v -> {
            // The button to clear everything still gets touches while it is faded out.
            if (v == mClearAllButton && !isClearAllButtonVisible()) return false;
            listener.onClick(v);
            return true;
        });
        ViewCompat.replaceAccessibilityAction(button, ACTION_LONG_CLICK,
                getContext().getString(label), /* command= */ null);
    }

    /** Sets whether a card scrolls below the footer, whose buttons cover it then. */
    private void setOverCards(boolean isOverCards) {
        if (mIsOverCards == isOverCards) return;
        mIsOverCards = isOverCards;
        if (mFrame != null) updateColors();
    }

    /**
     * Set the visibility of the "Clear all" button to {@code visible}. Animate the change if
     * {@code animate} is true.
     */
    public void setClearAllButtonVisible(boolean visible, boolean animate,
            Consumer<Boolean> onAnimationEnded) {
        setSecondaryVisible(visible, animate, onAnimationEnded);
        if (mClearAllButton != null) {
            mClearAllButton.setFocusable(visible);
        }
    }

    /** See {@link this#setShouldBeHidden} below. */
    public boolean shouldBeHidden() {
        return mShouldBeHidden;
    }

    /**
     * Whether this view's visibility should be set to INVISIBLE. Note that this is different from
     * the {@link StackScrollerDecorView#setVisible} method, which in turn handles visibility
     * transitions between VISIBLE and GONE.
     */
    public void setShouldBeHidden(boolean hide) {
        mShouldBeHidden = hide;
    }

    @Override
    public void dump(PrintWriter pwOriginal, String[] args) {
        IndentingPrintWriter pw = DumpUtilsKt.asIndenting(pwOriginal);
        super.dump(pw, args);
        DumpUtilsKt.withIncreasedIndent(pw, () -> {
            pw.println("visibility: " + DumpUtilsKt.visibilityString(getVisibility()));
            if (mHistoryButton != null) {
                pw.println("mHistoryButton visibility: "
                        + DumpUtilsKt.visibilityString(mHistoryButton.getVisibility()));
            }
            if (mClearAllButton != null) {
                pw.println("mClearAllButton visibility: "
                        + DumpUtilsKt.visibilityString(mClearAllButton.getVisibility()));
            }
            if (mSettingsButton != null) {
                pw.println("mSettingsButton visibility: "
                        + DumpUtilsKt.visibilityString(mSettingsButton.getVisibility()));
            }
            if (mSeenNotifsFooterTextView != null) {
                pw.println("mSeenNotifsFooterTextView visibility: "
                        + DumpUtilsKt.visibilityString(mSeenNotifsFooterTextView.getVisibility()));
            }
        });
    }

    /** Set the text label for the "Clear all" button. */
    public void setClearAllButtonText(@StringRes int textId) {
        if (mClearAllButtonTextId == textId) {
            return; // nothing changed
        }
        mClearAllButtonTextId = textId;
        updateClearAllButtonText();
    }

    private void updateClearAllButtonText() {
        if (mClearAllButtonTextId == 0) {
            return; // not initialized yet
        }
        // The round X has no text, its description still says what it does.
        if (mFrame == null) {
            mClearAllButton.setText(getContext().getString(mClearAllButtonTextId));
        } else {
            mClearAllButton.setText(mFrame.getHasRoundClear()
                    ? "" : getContext().getString(R.string.shade_clear));
        }
    }

    /** Set the accessibility content description for the "Clear all" button. */
    public void setClearAllButtonDescription(@StringRes int contentDescriptionId) {
        if (mClearAllButtonDescriptionId == contentDescriptionId) {
            return; // nothing changed
        }
        mClearAllButtonDescriptionId = contentDescriptionId;
        updateClearAllButtonDescription();
    }

    private void updateClearAllButtonDescription() {
        if (mClearAllButtonDescriptionId == 0) {
            return; // not initialized yet
        }
        mClearAllButton.setContentDescription(getContext().getString(mClearAllButtonDescriptionId));
    }

    /** Set the string for a message to be shown instead of the buttons. */
    public void setMessageString(@StringRes int messageId) {
        if (mMessageStringId == messageId) {
            return; // nothing changed
        }
        mMessageStringId = messageId;
        updateMessageString();
    }

    private void updateMessageString() {
        if (mMessageStringId == 0) {
            return; // not initialized yet
        }
        String messageString = getContext().getString(mMessageStringId);
        mSeenNotifsFooterTextView.setText(messageString);
    }

    /** Set the icon to be shown before the message (see {@link #setMessageString(int)}). */
    public void setMessageIcon(@DrawableRes int iconId) {
        if (mMessageIconId == iconId) {
            return; // nothing changed
        }
        mMessageIconId = iconId;
        updateMessageIcon();
    }

    private void updateMessageIcon() {
        if (mMessageIconId == 0) {
            return; // not initialized yet
        }
        int unlockIconSize = getResources()
                .getDimensionPixelSize(R.dimen.notifications_unseen_footer_icon_size);
        @SuppressLint("UseCompatLoadingForDrawables")
        Drawable messageIcon = getContext().getDrawable(mMessageIconId);
        if (messageIcon != null) {
            messageIcon.setBounds(0, 0, unlockIconSize, unlockIconSize);
            mSeenNotifsFooterTextView
                    .setCompoundDrawablesRelative(messageIcon, null, null, null);
        }
    }

    @Override
    protected void onFinishInflate() {
        ColorUpdateLogger colorUpdateLogger = ColorUpdateLogger.getInstance();
        if (colorUpdateLogger != null) {
            colorUpdateLogger.logTriggerEvent("Footer.onFinishInflate()");
        }
        super.onFinishInflate();
        mClearAllButton = (FooterViewButton) findSecondaryView();
        if (mClearAllButton != null) {
            mClearAllButton.setFocusable(isClearAllButtonVisible());
        }
        mClearAllParams = new ConstraintLayout.LayoutParams(
                (ConstraintLayout.LayoutParams) mClearAllButton.getLayoutParams());
        mSettingsButton = findViewById(R.id.settings_button);
        mSettingsParams = new ConstraintLayout.LayoutParams(
                (ConstraintLayout.LayoutParams) mSettingsButton.getLayoutParams());
        mSettingsIcon = mSettingsButton.getCompoundDrawablesRelative();
        mClearAllPadding = paddingOf(mClearAllButton);
        mSettingsPadding = paddingOf(mSettingsButton);
        mClearAllLabel = new ShadeLabelView(mClearAllButton);
        mSettingsLabel = new ShadeLabelView(mSettingsButton);
        mHistoryButton = findViewById(R.id.history_button);
        mSeenNotifsFooterTextView = findViewById(R.id.unlock_prompt_footer);
        updateContent();
        updateColors();
    }

    /** Show a message instead of the footer buttons. */
    public void setFooterLabelVisible(boolean isVisible) {
        // Note: hiding the buttons is handled in the FooterViewModel
        if (isVisible) {
            mSeenNotifsFooterTextView.setVisibility(View.VISIBLE);
        } else {
            mSeenNotifsFooterTextView.setVisibility(View.GONE);
        }
    }

    /** Set onClickListener for the notification settings button. */
    public void setSettingsButtonClickListener(OnClickListener listener) {
        mSettingsButton.setOnClickListener(listener);
        mSettingsClickListener = listener;
        updateLongClicks();
    }

    /** Set onClickListener for the notification history button. */
    public void setHistoryButtonClickListener(OnClickListener listener) {
        mHistoryButton.setOnClickListener(listener);
        mHistoryClickListener = listener;
        updateLongClicks();
    }

    /** Set onClickListener for the clear all (end) button. */
    public void setClearAllButtonClickListener(OnClickListener listener) {
        if (mClearAllButtonClickListener == listener) return;
        mClearAllButtonClickListener = listener;
        mClearAllButton.setOnClickListener(listener);
    }

    /**
     * Whether the touch is outside the Clear all button.
     */
    public boolean isOnEmptySpace(float touchX, float touchY) {
        SceneContainerFlag.assertInLegacyMode();
        return touchX < mContent.getX()
                || touchX > mContent.getX() + mContent.getWidth()
                || touchY < mContent.getY()
                || touchY > mContent.getY() + mContent.getHeight();
    }

    private void updateContent() {
        updateClearAllButtonText();
        updateClearAllButtonDescription();
        updateMessageString();
        updateMessageIcon();
    }

    @Override
    protected void onConfigurationChanged(Configuration newConfig) {
        ColorUpdateLogger colorUpdateLogger = ColorUpdateLogger.getInstance();
        if (colorUpdateLogger != null) {
            colorUpdateLogger.logTriggerEvent("Footer.onConfigurationChanged()");
        }
        super.onConfigurationChanged(newConfig);
        updateColors();
        updateContent();
    }

    /**
     * Update the text and background colors for the current color palette and night mode setting.
     */
    public void updateColors() {
        final Context colors = NotificationGlass.cardContext(mContext);
        Resources.Theme theme = colors.getTheme();
        updateFrame();
        // The buttons lie on the glass of the shade, not on a card.
        final boolean onGlass = mIsBlurSupported && NotificationGlass.isShadeOnGlass(mContext);
        final @ColorInt int onSurface = colors.getColor(
                com.android.internal.R.color.materialColorOnSurface);
        // Same resource, separate drawables to prevent touch effects from showing on the wrong
        // button.
        final Drawable clearAllBg = theme.getDrawable(R.drawable.notif_footer_btn_background);
        final Drawable settingsBg = theme.getDrawable(R.drawable.notif_footer_btn_background);
        final Drawable historyBg = theme.getDrawable(R.drawable.notif_footer_btn_background);
        final @ColorInt int scHigh;

        if (!notificationFooterBackgroundTintOptimization()) {
            if (notificationShadeBlur()) {
                if (mIsBlurSupported) {
                    Color backgroundColor = Color.valueOf(onGlass
                            ? NotificationGlass.surface(mContext, /* ownBlur= */ false)
                            : NotificationCardStyle.fill(/* isHeadsUp= */ false,
                                    NotificationCardStyle.Place.SHADE,
                                    colors.getResources().getConfiguration().isNightModeActive(),
                                    SurfaceEffectColors.surfaceEffect1(colors)));
                    scHigh = ColorUtils.setAlphaComponent(backgroundColor.toArgb(), 0xFF);
                    // Apply alpha on background drawables.
                    int backgroundAlpha = (int) (backgroundColor.alpha() * 0xFF);
                    clearAllBg.setAlpha(backgroundAlpha);
                    settingsBg.setAlpha(backgroundAlpha);
                    if (historyBg != null) {
                        historyBg.setAlpha(backgroundAlpha);
                    }
                } else {
                    scHigh = colors.getColor(
                            com.android.internal.R.color.materialColorSurfaceContainer);
                }
            } else {
                scHigh = colors.getColor(
                        com.android.internal.R.color.materialColorSurfaceContainerHigh);
            }
            if (scHigh != 0) {
                final ColorFilter bgColorFilter = new PorterDuffColorFilter(scHigh, SRC_ATOP);
                clearAllBg.setColorFilter(bgColorFilter);
                settingsBg.setColorFilter(bgColorFilter);
                historyBg.setColorFilter(bgColorFilter);
            }
        } else {
            scHigh = 0;
        }

        // On the backdrop of a frame, which is dark in both themes.
        final @ColorInt int onFrame = mFrame != null && mFrame.getFrame() != ShadeFrame.COLOR_OS
                ? Color.WHITE : onSurface;
        mClearAllButton.setBackground(
                mFrame != null ? mFrame.background(onFrame, mIsOverCards) : clearAllBg);
        mClearAllButton.setTextColor(mFrame != null ? Color.WHITE : onSurface);

        mSettingsButton.setBackground(
                mFrame != null ? mFrame.background(onFrame, mIsOverCards) : settingsBg);
        if (mFrame != null) {
            final int padding = mFrame.getHasRoundClear() ? 0 : mFrame.getTextPadding();
            mClearAllButton.setPaddingRelative(padding, 0, padding, 0);
            mSettingsButton.setPaddingRelative(padding, 0, padding, 0);
            mSettingsButton.setTextColor(Color.WHITE);
        }
        mSettingsButton.setCompoundDrawableTintList(ColorStateList.valueOf(onSurface));

        mHistoryButton.setBackground(historyBg);
        mHistoryButton.setCompoundDrawableTintList(ColorStateList.valueOf(onSurface));

        mSeenNotifsFooterTextView.setTextColor(onFrame);
        mSeenNotifsFooterTextView.setCompoundDrawableTintList(ColorStateList.valueOf(onFrame));

        ColorUpdateLogger colorUpdateLogger = ColorUpdateLogger.getInstance();
        if (colorUpdateLogger != null) {
            colorUpdateLogger.logEvent("Footer.updateColors()",
                    "textColor(onSurface)=" + hexColorString(onSurface)
                            + " backgroundTint(surfaceContainerHigh)=" + hexColorString(scHigh)
                            + " background=" + DrawableDumpKt.dumpToString(settingsBg));
        }
    }

    public void setIsBlurSupported(boolean isBlurSupported) {
        if (notificationShadeBlur()) {
            if (mIsBlurSupported == isBlurSupported) {
                return;
            }
            mIsBlurSupported = isBlurSupported;
            updateColors();
        }
    }

    @Override
    @NonNull
    public ExpandableViewState createExpandableViewState() {
        return new FooterViewState();
    }

    public class FooterViewState extends ExpandableViewState {
        /**
         * used to hide the content of the footer to animate.
         * #hide is applied without animation, but #hideContent has animation.
         */
        public boolean hideContent;

        /**
         * When true, skip animating Y on the next #animateTo.
         * Once true, remains true until reset in #animateTo.
         */
        public boolean resetY = false;

        /** Whether a card is below the footer, which a style keeps at the bottom. */
        public boolean overCards;

        @Override
        public void copyFrom(ViewState viewState) {
            super.copyFrom(viewState);
            if (viewState instanceof FooterViewState) {
                hideContent = ((FooterViewState) viewState).hideContent;
                overCards = ((FooterViewState) viewState).overCards;
            }
        }

        @Override
        public void applyToView(View view) {
            super.applyToView(view);
            if (view instanceof FooterView) {
                FooterView footerView = (FooterView) view;
                footerView.setContentVisibleAnimated(!hideContent);
                footerView.setOverCards(overCards);
            }
        }

        @Override
        public void animateTo(View child, AnimationProperties properties) {
            if (child instanceof FooterView) {
                // Must set animateY=false before super.animateTo, which checks for animateY
                if (resetY) {
                    properties.getAnimationFilter().animateY = false;
                    resetY = false;
                }
                ((FooterView) child).setOverCards(overCards);
            }
            super.animateTo(child, properties);
        }
    }
}

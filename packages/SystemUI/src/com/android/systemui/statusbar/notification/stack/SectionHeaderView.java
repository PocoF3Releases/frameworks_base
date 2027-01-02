/*
 * Copyright (C) 2019 The Android Open Source Project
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

package com.android.systemui.statusbar.notification.stack;

import static androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_CLICK;

import android.annotation.ColorInt;
import android.annotation.Nullable;
import android.annotation.StringRes;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.view.ViewCompat;

import com.android.systemui.res.R;
import com.android.systemui.statusbar.notification.row.StackScrollerDecorView;
import com.android.systemui.statusbar.notification.shared.NotificationSectionClearButtonHoverFix;
import com.android.systemui.style.NotificationCardStyle;
import com.android.systemui.style.ShadeFrame;
import com.android.systemui.style.ShadeLabel;
import com.android.systemui.style.ShadeLabelView;

/**
 * Header displayed above a notification section in the shade. Currently used for Alerting and
 * Silent sections.
 */
public class SectionHeaderView extends StackScrollerDecorView {

    private static final int CLEAR_BUTTON_CIRCLE = 0x24FFFFFF;

    private ViewGroup mContents;
    private TextView mLabelView;
    private ImageView mClearAllButton;
    /** What the style of the shade makes of the header, null for the stock look. */
    @Nullable private ShadeFrame mFrame;
    private ShadeLabelView mStyledLabel;
    private int mStockLabelStart;
    @Nullable private Drawable mStockClearBackground;
    @StringRes @Nullable private Integer mLabelTextId;
    @Nullable private View.OnClickListener mLabelClickListener = null;
    @Nullable private View.OnClickListener mOnClearClickListener = null;

    public SectionHeaderView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onFinishInflate() {
        mContents = requireViewById(R.id.content);
        bindContents();
        super.onFinishInflate();
        setVisible(true /* visible */, false /* animate */);
    }

    private void bindContents() {
        mLabelView = requireViewById(R.id.header_label);
        mStyledLabel = new ShadeLabelView(mLabelView);
        mStockLabelStart = mLabelView.getPaddingStart();

        mClearAllButton = requireViewById(
                NotificationSectionClearButtonHoverFix.isEnabled()
                        ? R.id.btn_clear_all_with_hover_state
                        : R.id.btn_clear_all);

        mStockClearBackground = mClearAllButton.getBackground();

        if (mOnClearClickListener != null) {
            mClearAllButton.setOnClickListener(mOnClearClickListener);
        }
        if (mLabelClickListener != null) {
            mLabelView.setOnClickListener(mLabelClickListener);
        }
        if (mLabelTextId != null) {
            mLabelView.setText(mLabelTextId);
        }
        mLabelView.setAccessibilityHeading(true);
        ViewCompat.replaceAccessibilityAction(
                mLabelView,
                ACTION_CLICK,
                getResources().getString(
                        R.string.accessibility_notification_section_header_open_settings),
                null
        );
    }

    @Override
    protected View findContentView() {
        return mContents;
    }

    @Override
    protected View findSecondaryView() {
        return null;
    }

    @Override
    public boolean isTransparent() {
        return true;
    }

    /**
     * Show the clear section [X] button
     * @param enabled
     */
    public void setClearSectionButtonEnabled(boolean enabled) {
        mClearAllButton.setVisibility(enabled ? View.VISIBLE : View.GONE);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        return super.onInterceptTouchEvent(ev);
    }

    /**
     * Fired whenever the user clicks on the body of the header (e.g. no sub-buttons or anything).
     */
    public void setOnHeaderClickListener(View.OnClickListener listener) {
        mLabelClickListener = listener;
        mLabelView.setOnClickListener(listener);
    }

    @Override
    protected void applyContentTransformation(float contentAlpha, float translationY) {
        super.applyContentTransformation(contentAlpha, translationY);
        mLabelView.setAlpha(contentAlpha);
        mLabelView.setTranslationY(translationY);
        mClearAllButton.setAlpha(contentAlpha);
        mClearAllButton.setTranslationY(translationY);
    }

    /** Fired when the user clicks on the "X" button on the far right of the header. */
    public void setOnClearAllClickListener(View.OnClickListener listener) {
        mOnClearClickListener = listener;
        mClearAllButton.setOnClickListener(listener);
    }

    @Override
    public boolean needsClippingToShelf() {
        return true;
    }

    /** Sets text to be displayed in the header */
    public void setHeaderText(@StringRes int resId) {
        mLabelTextId = resId;
        mLabelView.setText(resId);
    }

    void setForegroundColors(@ColorInt int onSurface, @ColorInt int onSurfaceVariant) {
        mLabelView.setTextColor(onSurface);
        mClearAllButton.setImageTintList(ColorStateList.valueOf(onSurfaceVariant));
        updateFrame();
    }

    /** Gives the header the look that the style of the shade has for it, or the stock one back. */
    private void updateFrame() {
        final ShadeFrame frame = ShadeFrame.of(NotificationCardStyle.getShade());
        final ShadeLabel label = frame == null ? null : frame.getSection();
        mStyledLabel.update(frame, label);
        if (frame != null) mClearAllButton.setImageTintList(ColorStateList.valueOf(Color.WHITE));
        if (frame == mFrame) return;
        mFrame = frame;

        mLabelView.setPaddingRelative(
                label == null ? mStockLabelStart
                        : Math.max(0, dpToPx(label.getStart()) - getPaddingStart()),
                mLabelView.getPaddingTop(), mLabelView.getPaddingEnd(),
                mLabelView.getPaddingBottom());
        mClearAllButton.setBackground(
                frame == ShadeFrame.COLOR_OS ? createClearButtonCircle() : mStockClearBackground);
        final ViewGroup.LayoutParams params = getLayoutParams();
        if (params != null) {
            params.height = label != null && label.getHeight() > 0 ? dpToPx(label.getHeight())
                    : getResources().getDimensionPixelSize(
                            R.dimen.notification_section_header_height);
            setLayoutParams(params);
        }
    }

    /** The button of ColorOS is a faint circle, which is smaller than what reacts to a touch. */
    private Drawable createClearButtonCircle() {
        final GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(CLEAR_BUTTON_CIRCLE);
        return new InsetDrawable(circle, dpToPx(11));
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }
}

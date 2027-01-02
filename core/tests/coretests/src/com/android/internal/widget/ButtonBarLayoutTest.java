/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.widget;

import static com.google.common.truth.Truth.assertThat;

import android.content.Context;
import android.view.View;
import android.view.View.MeasureSpec;
import android.widget.Button;
import android.widget.LinearLayout;

import androidx.test.annotation.UiThreadTest;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SmallTest;

import org.junit.Test;
import org.junit.runner.RunWith;

@SmallTest
@UiThreadTest
@RunWith(AndroidJUnit4.class)
public class ButtonBarLayoutTest {
    private static final int SPACING = 20;

    private final Context mContext = ApplicationProvider.getApplicationContext();
    private final ButtonBarLayout mBar = new ButtonBarLayout(mContext, null);

    @Test
    public void equalButtons_shareTheRow() {
        final Button first = addButton(100);
        final Button second = addButton(200);
        mBar.setEqualButtons(SPACING, 2);

        layout(1020);

        assertThat(mBar.getOrientation()).isEqualTo(LinearLayout.HORIZONTAL);
        assertThat(first.getWidth()).isEqualTo(500);
        assertThat(second.getWidth()).isEqualTo(500);
        assertThat(second.getLeft() - first.getRight()).isEqualTo(SPACING);
    }

    @Test
    public void equalButtons_aHiddenOneTakesNoRoom() {
        final Button first = addButton(100);
        addButton(100).setVisibility(View.GONE);
        mBar.setEqualButtons(SPACING, 2);

        layout(1000);

        assertThat(first.getWidth()).isEqualTo(1000);
    }

    @Test
    public void equalButtons_areStackedIfOneIsTooWide() {
        final Button first = addButton(100);
        final Button second = addButton(600);
        mBar.setEqualButtons(SPACING, 2);

        layout(1020);

        assertThat(mBar.getOrientation()).isEqualTo(LinearLayout.VERTICAL);
        assertThat(first.getWidth()).isEqualTo(1020);
        assertThat(second.getWidth()).isEqualTo(1020);
        // The main button is the last one in a row and the first one in a stack.
        assertThat(first.getTop() - second.getBottom()).isEqualTo(SPACING);
    }

    @Test
    public void equalButtons_areStackedIfThereAreTooMany() {
        addButton(50);
        addButton(50);
        addButton(50);
        mBar.setEqualButtons(SPACING, 2);
        layout(1000);
        assertThat(mBar.getOrientation()).isEqualTo(LinearLayout.VERTICAL);

        mBar.setEqualButtons(SPACING, 3);
        layout(1000);
        assertThat(mBar.getOrientation()).isEqualTo(LinearLayout.HORIZONTAL);
    }

    private Button addButton(int width) {
        final Button button = new Button(mContext);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(width, 0, 0, 0);
        mBar.addView(button, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return button;
    }

    private void layout(int width) {
        mBar.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        mBar.layout(0, 0, mBar.getMeasuredWidth(), mBar.getMeasuredHeight());
    }
}

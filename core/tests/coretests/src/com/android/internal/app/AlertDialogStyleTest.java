/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.app;

import static com.google.common.truth.Truth.assertThat;

import android.content.Context;
import android.view.ContextThemeWrapper;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SmallTest;

import com.android.internal.R;

import org.junit.Test;
import org.junit.runner.RunWith;

@SmallTest
@RunWith(AndroidJUnit4.class)
public class AlertDialogStyleTest {

    private final Context mContext = ApplicationProvider.getApplicationContext();

    @Test
    public void of_hasTheValuesOfTheSystemStyle() {
        assertThat(AlertDialogStyle.of(2)).isEqualTo(AlertDialogStyle.COLOR_OS);
        assertThat(AlertDialogStyle.of(7)).isEqualTo(AlertDialogStyle.ONE_UI);
        assertThat(AlertDialogStyle.of(8)).isEqualTo(AlertDialogStyle.HYPER_OS);
    }

    @Test
    public void of_anythingElseIsStock() {
        assertThat(AlertDialogStyle.of(0)).isNull();
        assertThat(AlertDialogStyle.of(-1)).isNull();
        assertThat(AlertDialogStyle.of(3)).isNull();
    }

    @Test
    public void hasSystemTheme_deviceDefaultDialogs() {
        assertThat(hasSystemTheme(R.style.Theme_DeviceDefault_Dialog_Alert)).isTrue();
        assertThat(hasSystemTheme(R.style.Theme_DeviceDefault_Light_Dialog_Alert)).isTrue();
    }

    @Test
    public void hasSystemTheme_notForOtherThemes() {
        assertThat(hasSystemTheme(R.style.Theme_Material_Dialog_Alert)).isFalse();
        assertThat(hasSystemTheme(R.style.Theme_Holo_Dialog_Alert)).isFalse();
        assertThat(hasSystemTheme(R.style.Theme_DeviceDefault)).isFalse();
    }

    @Test
    public void hasSystemTheme_afterTheStyleWasApplied() {
        final Context dialog =
                new ContextThemeWrapper(mContext, R.style.Theme_DeviceDefault_Dialog_Alert);
        for (AlertDialogStyle style : AlertDialogStyle.values()) {
            style.applyTheme(dialog);
            assertThat(AlertDialogStyle.hasSystemTheme(dialog)).isTrue();
        }
    }

    private boolean hasSystemTheme(int theme) {
        return AlertDialogStyle.hasSystemTheme(new ContextThemeWrapper(mContext, theme));
    }
}

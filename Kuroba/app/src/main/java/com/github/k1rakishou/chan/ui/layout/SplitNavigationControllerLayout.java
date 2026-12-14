/*
 * KurobaEx - *chan browser https://github.com/K1rakishou/Kuroba-Experimental/
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.github.k1rakishou.chan.ui.layout;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static com.github.k1rakishou.chan.utils.AppModuleAndroidUtils.dp;

import android.content.Context;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.window.layout.FoldingFeature;

import com.github.k1rakishou.chan.core.manager.WindowLayoutMetricsManager;
import com.github.k1rakishou.chan.utils.AppModuleAndroidUtils;
import com.github.k1rakishou.core_themes.ThemeEngine;

import javax.inject.Inject;

public class SplitNavigationControllerLayout extends LinearLayout implements ThemeEngine.ThemeChangesListener {

    @Inject
    ThemeEngine themeEngine;
    @Inject
    WindowLayoutMetricsManager windowLayoutMetricsManager;

    private final int baseDividerWidth;
    private final int minimumLeftWidth;
    private final double ratio;
    private final int[] locationInWindow = new int[2];

    private ViewGroup leftView;
    private ViewGroup rightView;
    private View divider;

    public SplitNavigationControllerLayout(Context context) {
        this(context, null);
    }

    public SplitNavigationControllerLayout(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public SplitNavigationControllerLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);

        AppModuleAndroidUtils.extractActivityComponent(getContext())
                .inject(this);

        setOrientation(LinearLayout.HORIZONTAL);

        baseDividerWidth = dp(1);
        minimumLeftWidth = dp(300);
        ratio = 0.35;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        themeEngine.addListener(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        themeEngine.removeListener(this);
    }

    @Override
    public void onThemeChanged() {
        if (divider != null) {
            divider.setBackgroundColor(themeEngine.getChanTheme().getOutlineVariantColor());
        }
    }

    public void setLeftView(ViewGroup leftView) {
        this.leftView = leftView;
    }

    public void setRightView(ViewGroup rightView) {
        this.rightView = rightView;
    }

    public void setDivider(View divider) {
        this.divider = divider;
    }

    public void build() {
        addView(leftView, new LinearLayout.LayoutParams(0, MATCH_PARENT));
        addView(divider, new LinearLayout.LayoutParams(baseDividerWidth, MATCH_PARENT));
        addView(rightView, new LinearLayout.LayoutParams(0, MATCH_PARENT));

        onThemeChanged();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int widthSize = MeasureSpec.getSize(widthMeasureSpec);
        int effectiveDividerWidth = baseDividerWidth;
        int leftWidth = -1;

        FoldingFeature foldingFeature = windowLayoutMetricsManager != null
                ? windowLayoutMetricsManager.foldingFeatureNow()
                : null;

        if (foldingFeature != null
                && foldingFeature.getOrientation() == FoldingFeature.Orientation.VERTICAL
                && foldingFeature.isSeparating()) {
            Rect hingeBounds = foldingFeature.getBounds();
            getLocationInWindow(locationInWindow);
            int localHingeLeft = hingeBounds.left - locationInWindow[0];
            int hingeWidth = Math.max(baseDividerWidth, hingeBounds.width());
            int minPane = Math.min(dp(240), widthSize / 3);

            if (localHingeLeft >= minPane && (widthSize - localHingeLeft - hingeWidth) >= minPane) {
                leftWidth = localHingeLeft;
                effectiveDividerWidth = hingeWidth;
            }
        }

        if (leftWidth < 0) {
            int minWidth = Math.min(minimumLeftWidth, widthSize / 2);
            leftWidth = Math.max(minWidth, (int) (widthSize * ratio));
        }

        int rightWidth = Math.max(0, widthSize - effectiveDividerWidth - leftWidth);
        leftView.getLayoutParams().width = leftWidth;
        divider.getLayoutParams().width = effectiveDividerWidth;
        rightView.getLayoutParams().width = rightWidth;

        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }
}

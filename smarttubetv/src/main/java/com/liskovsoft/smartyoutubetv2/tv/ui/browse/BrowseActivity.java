package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.os.Bundle;
import android.view.FocusFinder;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;

import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity;

public class BrowseActivity extends LeanbackActivity {
    private static final String TAG = BrowseActivity.class.getSimpleName();

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            setContentView(R.layout.fragment_main);
        } catch (NoClassDefFoundError e) {
            // Failed resolution of: Landroidx/lifecycle/ViewTreeLifecycleOwner;
            MessageHelpers.showMessage(this, e.getMessage());
        }
    }

    @Override
    protected void initTheme() {
        int browseThemeResId = MainUIData.instance(this).getColorScheme().browseThemeResId;
        if (browseThemeResId > 0) {
            setTheme(browseThemeResId);
        }
    }

    /**
     * RootTube top bar focus bridge.
     *
     * The search pill and mic live in an overlay sibling of the Leanback
     * browse frame (lb_browse_fragment.xml), so Leanback focus search,
     * which is scoped to the browse frame, never finds them and D-pad Up
     * from the first row goes nowhere. Bridge it here with a geometric
     * search over the whole window: Up only jumps to the pill or mic when
     * they are truly the next focusable above the current focus, so Up
     * between rows keeps its normal behavior. Down and Back from the top
     * bar return focus to the content below.
     */
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            int keyCode = event.getKeyCode();
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP
                    || keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                    || keyCode == KeyEvent.KEYCODE_BACK) {
                View focused = getCurrentFocus();
                View pill = findViewById(R.id.roottube_search_pill);
                View mic = findViewById(R.id.roottube_mic_button);
                if (focused != null && pill != null && mic != null
                        && pill.getVisibility() == View.VISIBLE) {
                    boolean inTopBar = focused == pill || focused == mic;
                    if (keyCode == KeyEvent.KEYCODE_DPAD_UP && !inTopBar) {
                        View next = findNextFocus(focused, View.FOCUS_UP);
                        if ((next == pill || next == mic) && next.requestFocus()) {
                            return true;
                        }
                    } else if (inTopBar && keyCode != KeyEvent.KEYCODE_DPAD_UP) {
                        // Down or Back from the top bar goes back to content.
                        View next = findNextFocus(focused, View.FOCUS_DOWN);
                        if (next != null && next != pill && next != mic
                                && next.requestFocus()) {
                            return true;
                        }
                        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                            return true;
                        }
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private View findNextFocus(View focused, int direction) {
        View decor = getWindow() != null ? getWindow().getDecorView() : null;
        if (!(decor instanceof ViewGroup)) {
            return null;
        }
        return FocusFinder.getInstance().findNextFocus((ViewGroup) decor, focused, direction);
    }
}

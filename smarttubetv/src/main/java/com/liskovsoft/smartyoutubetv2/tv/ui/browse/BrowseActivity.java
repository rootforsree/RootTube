package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.os.Bundle;
import android.view.FocusFinder;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;

import androidx.leanback.widget.VerticalGridView;
import androidx.recyclerview.widget.RecyclerView;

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
                        // Row index decides, never screen position: after
                        // scrolling, row 2 sits where row 1 sat, and a
                        // position band mistook it for the first row, so
                        // Up jumped to Search instead of the row above.
                        int rowIndex = contentRowIndex(focused);
                        if (rowIndex > 0) {
                            // Normal Leanback Up to the row above.
                            return super.dispatchKeyEvent(event);
                        }
                        if (rowIndex == 0 || isFirstContentRow(focused, pill)) {
                            int[] pillLoc = new int[2];
                            int[] micLoc = new int[2];
                            int[] focusLoc = new int[2];
                            pill.getLocationOnScreen(pillLoc);
                            mic.getLocationOnScreen(micLoc);
                            focused.getLocationOnScreen(focusLoc);
                            int focusCenterX = focusLoc[0] + focused.getWidth() / 2;
                            int pillCenterX = pillLoc[0] + pill.getWidth() / 2;
                            int micCenterX = micLoc[0] + mic.getWidth() / 2;
                            View target = Math.abs(focusCenterX - micCenterX)
                                    < Math.abs(focusCenterX - pillCenterX) ? mic : pill;
                            if (target.requestFocus()) {
                                return true;
                            }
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


    /**
     * Adapter row index of the focused content card, or -1 when the
     * focus is not in a content row (sidebar, top bar, dialogs).
     * MultipleRows: VerticalGridView items are rows (1 column).
     * Grid sections: items are cards, row = position / columns.
     */
    public static int contentRowIndex(View focused) {
        if (focused == null) {
            return -1;
        }
        int row = -1;
        boolean inContent = false;
        View child = focused;
        ViewParent parent = focused.getParent();
        while (parent instanceof View) {
            View parentView = (View) parent;
            if (parentView.getId() == R.id.browse_headers_dock) {
                return -1;
            }
            if (parentView.getId() == R.id.scale_frame) {
                inContent = true;
            }
            if (row == -1 && parentView instanceof VerticalGridView) {
                int position = ((RecyclerView) parentView).getChildAdapterPosition(child);
                if (position != RecyclerView.NO_POSITION) {
                    int columns = Math.max(1, ((VerticalGridView) parentView).getNumColumns());
                    row = position / columns;
                }
            }
            child = parentView;
            parent = parentView.getParent();
        }
        return inContent ? row : -1;
    }

    private boolean isFirstContentRow(View focused, View pill) {
        float density = getResources().getDisplayMetrics().density;
        int[] focusLoc = new int[2];
        int[] pillLoc = new int[2];
        focused.getLocationOnScreen(focusLoc);
        pill.getLocationOnScreen(pillLoc);
        // Right of the collapsed rail (72dp) and top edge within the
        // first row band below the top bar. Fallback only, for views
        // with no row index; row index is the primary test above.
        return focusLoc[0] > 72 * density
                && focusLoc[1] > pillLoc[1]
                && focusLoc[1] < pillLoc[1] + pill.getHeight() + 90 * density;
    }

    private View findNextFocus(View focused, int direction) {
        View decor = getWindow() != null ? getWindow().getDecorView() : null;
        if (!(decor instanceof ViewGroup)) {
            return null;
        }
        return FocusFinder.getInstance().findNextFocus((ViewGroup) decor, focused, direction);
    }
}

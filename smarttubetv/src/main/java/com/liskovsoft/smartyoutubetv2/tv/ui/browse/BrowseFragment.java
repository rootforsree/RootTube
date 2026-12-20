package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.animation.ValueAnimator;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;
import androidx.leanback.app.BrowseSupportFragment;
import androidx.leanback.app.HeadersSupportFragment;
import androidx.leanback.widget.ArrayObjectAdapter;
import androidx.leanback.widget.HeaderItem;
import androidx.leanback.widget.ListRowPresenter;
import androidx.leanback.widget.PageRow;
import androidx.leanback.widget.Presenter;
import androidx.leanback.widget.PresenterSelector;
import androidx.leanback.widget.TitleHelper;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.ErrorFragmentData;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SplashPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.BrowseView;
import com.liskovsoft.smartyoutubetv2.common.misc.CrashRestorer;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.presenter.IconHeaderItemPresenter;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.dialog.ErrorDialogFragment;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.headers.ExtendedHeadersSupportFragment;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.misc.ProgressBarManager;

import java.util.HashMap;
import java.util.Map;

/*
 * Main class to show BrowseFragment with header and rows of videos
 */
public class BrowseFragment extends BrowseSupportFragment implements BrowseView {
    private static final String TAG = BrowseFragment.class.getSimpleName();
    private ArrayObjectAdapter mSectionRowAdapter;
    private BrowsePresenter mBrowsePresenter;
    private Map<Integer, BrowseSection> mSections;
    private BrowseSectionFragmentFactory mSectionFragmentFactory;
    private Handler mHandler;
    private ProgressBarManager mProgressBarManager;
    private boolean mIsFragmentCreated;
    private boolean mFocusOnContent;
    private CrashRestorer mCrashRestorer;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(null);

        if (getContext() == null) {
            return;
        }
        
        mCrashRestorer = new CrashRestorer(getContext(), savedInstanceState);
        mIsFragmentCreated = true;

        mSections = new HashMap<>();
        mHandler = new Handler();
        mBrowsePresenter = BrowsePresenter.instance(getContext());
        mBrowsePresenter.setView(this);
        mProgressBarManager = new ProgressBarManager();

        setupAdapter();
        setupFragmentFactory();
        setupUi();

        enableMainFragmentScaling(false);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);

        // Called when the activity is paused
        mCrashRestorer.persistHeaderIndex(outState, getSelectedPosition());
        mCrashRestorer.persistVideo(outState, mBrowsePresenter.getCurrentVideo());
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View root = super.onCreateView(inflater, container, savedInstanceState);

        mProgressBarManager.setRootView((ViewGroup) root);

        // RootTube v2.1 glass sidebar: one glass layer for the whole
        // headers column, content full-bleed underneath. Null-guarded:
        // the headers view may not exist yet on some configurations.
        try {
            if (getHeadersSupportFragment() != null && getHeadersSupportFragment().getView() != null) {
                getHeadersSupportFragment().getView().setBackgroundColor(0x00000000); // transparent: rail must not cover content
            }
        } catch (Exception e) {
            // Glass drawable not delivered yet; sidebar keeps its solid color.
        }

        // RootTube v2.2 sidebar entrance: the headers panel glides in once
        // on browse creation (250ms, locked roottube_anim_medium). Guarded
        // the same way: a missing view or failed animation must never
        // break browse, and the animation ends at alpha 1 / offset 0 so
        // no residual transform survives it.
        try {
            if (getHeadersSupportFragment() != null && getHeadersSupportFragment().getView() != null) {
                View headersView = getHeadersSupportFragment().getView();
                headersView.setAlpha(0f);
                headersView.setTranslationX(-32f);
                headersView.animate()
                        .alpha(1f)
                        .translationX(0f)
                        .setDuration(getResources().getInteger(R.integer.roottube_anim_medium))
                        .setInterpolator(new DecelerateInterpolator())
                        .start();
            }
        } catch (Exception e) {
            // Sidebar shows without entrance animation.
        }

        setupTopBar(root);

        // Headers child fragment view is created async; retry until it exists.
        root.postDelayed(() -> setupSidebarCollapse(root), 500);
        root.postDelayed(() -> setupSidebarCollapse(root), 2000);

        return root;
    }

    private boolean mSidebarExpanded = true;
    private boolean mSidebarCollapseSetup = false;
    private View mRootView;
    private ValueAnimator mSidebarAnimator;

    private Handler mClockHandler;
    private Runnable mClockTicker;
    private android.animation.ObjectAnimator mLiveDotPulse;

    private void setupTopBar(View root) {
        mRootView = root;
        applyFastDefaultsOnce();
        setupClock(root);
        View pill = root.findViewById(R.id.roottube_search_pill);
        if (pill != null) {
            pill.setOnClickListener(v -> SearchPresenter.instance(getContext()).startSearch(null));
        }
        View mic = root.findViewById(R.id.roottube_mic_button);
        if (mic != null) {
            mic.setOnClickListener(v -> SearchPresenter.instance(getContext()).startVoice());
        }
        setupTopBarAutoHide(root);
    }

    private boolean mTopBarShown = true;

    /**
     * Real YouTube behavior: search, mic, clock, and logo hide once
     * you scroll below the first row, and return at the top. Row
     * index decides, never screen position. Sidebar focus keeps the
     * current state, so opening the rail while scrolled does not
     * bring the top bar back over the content.
     */
    private void setupTopBarAutoHide(View root) {
        root.getViewTreeObserver().addOnGlobalFocusChangeListener((oldFocus, newFocus) -> {
            if (newFocus == null) {
                return;
            }
            int id = newFocus.getId();
            if (id == R.id.roottube_search_pill || id == R.id.roottube_mic_button) {
                setTopBarShown(root, true);
                return;
            }
            int row = BrowseActivity.contentRowIndex(newFocus);
            if (row == 0) {
                setTopBarShown(root, true);
            } else if (row > 0) {
                setTopBarShown(root, false);
            }
        });
    }

    private void setTopBarShown(View root, boolean shown) {
        if (shown == mTopBarShown
                && root.findViewById(R.id.roottube_top_bar) != null
                && (root.findViewById(R.id.roottube_top_bar).getVisibility() == View.VISIBLE) == shown) {
            return;
        }
        mTopBarShown = shown;
        int[] ids = {R.id.roottube_top_bar, R.id.roottube_top_logo};
        for (int id : ids) {
            View view = root.findViewById(id);
            if (view == null) {
                continue;
            }
            view.animate().cancel();
            if (shown) {
                view.setVisibility(View.VISIBLE);
                view.setAlpha(0f);
                view.animate().alpha(1f).setDuration(180).start();
            } else {
                view.animate().alpha(0f).setDuration(150)
                        .withEndAction(() -> {
                            if (!mTopBarShown) {
                                view.setVisibility(View.INVISIBLE);
                            }
                        }).start();
            }
        }
        View clock = root.findViewById(R.id.roottube_clock_block);
        if (clock != null) {
            clock.animate().cancel();
            if (shown && !mSidebarExpanded) {
                clock.setVisibility(View.VISIBLE);
                clock.setAlpha(0f);
                clock.animate().alpha(1f).setDuration(180).start();
            } else {
                clock.animate().alpha(0f).setDuration(150)
                        .withEndAction(() -> {
                            if (!mTopBarShown || mSidebarExpanded) {
                                clock.setVisibility(View.INVISIBLE);
                            }
                        }).start();
            }
        }
    }


    /**
     * Live clock + date + greeting in the gap between mic and logo.
     * Chosen over weather: fully offline, no API key, never stale or
     * wrong, and it fills the empty top bar without clutter. Updates
     * every 20 seconds, dot pulses like a live indicator. The block
     * is not focusable and hides while the sidebar is expanded, when
     * the wider search pill reaches the logo.
     */
    private void setupClock(View root) {
        final android.widget.TextView greeting = root.findViewById(R.id.roottube_clock_greeting);
        final android.widget.TextView time = root.findViewById(R.id.roottube_clock_time);
        if (greeting == null || time == null) {
            return;
        }
        if (mClockHandler == null) {
            mClockHandler = new Handler(Looper.getMainLooper());
        }
        if (mClockTicker != null) {
            mClockHandler.removeCallbacks(mClockTicker);
        }
        mClockTicker = new Runnable() {
            @Override
            public void run() {
                java.util.Calendar now = java.util.Calendar.getInstance();
                int hour = now.get(java.util.Calendar.HOUR_OF_DAY);
                greeting.setText(hour < 12 ? "Good morning"
                        : hour < 17 ? "Good afternoon" : "Good evening");
                java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat(
                        "h:mm a  \u00b7  EEE, MMM d", java.util.Locale.US);
                time.setText(fmt.format(now.getTime()));
                mClockHandler.postDelayed(this, 20000);
            }
        };
        mClockTicker.run();
        View dot = root.findViewById(R.id.roottube_live_dot);
        if (dot != null && mLiveDotPulse == null) {
            mLiveDotPulse = android.animation.ObjectAnimator.ofFloat(dot, "alpha", 1f, 0.2f);
            mLiveDotPulse.setDuration(900);
            mLiveDotPulse.setRepeatMode(android.animation.ValueAnimator.REVERSE);
            mLiveDotPulse.setRepeatCount(android.animation.ValueAnimator.INFINITE);
            mLiveDotPulse.start();
        }
    }


    /**
     * One-time fast defaults: Cronet network engine (HTTP/3 to Google CDN)
     * and Highest video buffer. Runs once, user can change both in
     * Settings afterwards and the choice sticks.
     */
    private void applyFastDefaultsOnce() {
        try {
            android.content.SharedPreferences prefs = getContext()
                    .getSharedPreferences("roottube_fast_defaults", android.content.Context.MODE_PRIVATE);
            if (!prefs.getBoolean("applied_v1", false)) {
                PlayerTweaksData.instance(getContext())
                        .setPlayerDataSource(PlayerTweaksData.PLAYER_DATA_SOURCE_CRONET);
                PlayerData.instance(getContext()).setVideoBufferType(PlayerData.BUFFER_HIGHEST);
                prefs.edit().putBoolean("applied_v1", true).apply();
            }
        } catch (Exception ignored) {
        }
    }

    /**
     * YouTube TV sidebar behavior: icon rail when focus is in content,
     * expanded labeled sidebar when focus moves into the sidebar.
     * Width animates; labels fade with it.
     */
    private void setupSidebarCollapse(View root) {
        try {
            if (mSidebarCollapseSetup) return;
            if (getHeadersSupportFragment() == null) return;
            final View headersView = getHeadersSupportFragment().getView();
            if (headersView == null) return;
            mSidebarCollapseSetup = true;
            headersView.setBackgroundColor(0x00000000);
            // Initial state: content holds focus on launch, no focus-change
            // event fires, so collapse to rail explicitly.
            headersView.post(() -> setSidebarExpanded(headersView, false));
            headersView.postDelayed(() -> { if (!mSidebarExpanded) setSidebarExpanded(headersView, false); }, 1500);
            root.getViewTreeObserver().addOnGlobalFocusChangeListener((oldFocus, newFocus) -> {
                boolean inSidebar = false;
                View v = newFocus;
                while (v != null) {
                    if (v == headersView) { inSidebar = true; break; }
                    v = v.getParent() instanceof View ? (View) v.getParent() : null;
                }
                setSidebarExpanded(headersView, inSidebar);
            });
        } catch (Exception ignored) {
        }
    }

    private void setSidebarExpanded(View headersView, boolean expanded) {
        if (expanded == mSidebarExpanded && headersView.getLayoutParams() != null
                && headersView.getLayoutParams().width > 0) {
            // still sync labels on first call
        }
        mSidebarExpanded = expanded;
        float density = headersView.getResources().getDisplayMetrics().density;
        int target = (int) ((expanded ? 260 : 84) * density);
        int current = headersView.getWidth();
        if (current <= 0) current = target;
        // Content shifts with the sidebar: content x 80dp collapsed
        // (72 margin + 8 row padding) to 264dp expanded (256 + 8).
        // Search pill x 128dp collapsed to 312dp expanded.
        final int contentFrom = currentContentMargin(density, expanded);
        final int contentTo = (int) ((expanded ? 268 : 84) * density);
        final int pillFrom = currentPillMargin(density, expanded);
        final int pillTo = (int) ((expanded ? 324 : 140) * density);
        if (mSidebarAnimator != null) {
            mSidebarAnimator.cancel();
        }
        if (current == target && contentFrom == contentTo) {
            applyHeadersWidth(headersView, target);
            applyContentMargin(contentTo);
            applyPillMargin(pillTo);
        } else {
            ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
            mSidebarAnimator = animator;
            animator.setDuration(220);
            animator.setInterpolator(new DecelerateInterpolator());
            final int fromWidth = current;
            animator.addUpdateListener(a -> {
                float f = (float) a.getAnimatedValue();
                applyHeadersWidth(headersView, (int) (fromWidth + (target - fromWidth) * f));
                applyContentMargin((int) (contentFrom + (contentTo - contentFrom) * f));
                applyPillMargin((int) (pillFrom + (pillTo - pillFrom) * f));
            });
            animator.start();
        }
        setHeaderLabelsVisible(headersView, expanded);
        if (mRootView != null) {
            View clock = mRootView.findViewById(R.id.roottube_clock_block);
            if (clock != null) {
                clock.setVisibility(expanded || !mTopBarShown ? View.INVISIBLE : View.VISIBLE);
            }
        }
    }

    private int currentContentMargin(float density, boolean expanded) {
        if (mRootView != null) {
            View scale = mRootView.findViewById(R.id.scale_frame);
            if (scale != null && scale.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                return ((ViewGroup.MarginLayoutParams) scale.getLayoutParams()).getMarginStart();
            }
        }
        return (int) ((expanded ? 84 : 268) * density);
    }

    private int currentPillMargin(float density, boolean expanded) {
        if (mRootView != null) {
            View bar = mRootView.findViewById(R.id.roottube_top_bar);
            if (bar != null && bar.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                return ((ViewGroup.MarginLayoutParams) bar.getLayoutParams()).getMarginStart();
            }
        }
        return (int) ((expanded ? 140 : 324) * density);
    }

    private void applyContentMargin(int margin) {
        if (mRootView == null) return;
        View scale = mRootView.findViewById(R.id.scale_frame);
        if (scale != null && scale.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) scale.getLayoutParams();
            if (lp.getMarginStart() != margin) {
                lp.setMarginStart(margin);
                scale.setLayoutParams(lp);
            }
        }
    }

    private void applyPillMargin(int margin) {
        if (mRootView == null) return;
        View bar = mRootView.findViewById(R.id.roottube_top_bar);
        if (bar != null && bar.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) bar.getLayoutParams();
            if (lp.getMarginStart() != margin) {
                lp.setMarginStart(margin);
                bar.setLayoutParams(lp);
            }
        }
    }

    private void applyHeadersWidth(View headersView, int width) {
        ViewGroup.LayoutParams lp = headersView.getLayoutParams();
        if (lp != null && lp.width != width) {
            lp.width = width;
            headersView.setLayoutParams(lp);
        }
        int gridId = headersView.getResources().getIdentifier(
                "browse_headers", "id", headersView.getContext().getPackageName());
        View grid = gridId != 0 ? headersView.findViewById(gridId) : null;
        if (grid != null) {
            ViewGroup.LayoutParams glp = grid.getLayoutParams();
            if (glp != null && glp.width != width) {
                glp.width = width;
                grid.setLayoutParams(glp);
            }
        }
        headersView.requestLayout();
    }

    private void setHeaderLabelsVisible(View view, boolean visible) {
        if (view.getId() == R.id.header_label) {
            view.setVisibility(visible ? View.VISIBLE : View.GONE);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                setHeaderLabelsVisible(group.getChildAt(i), visible);
            }
        }
    }

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        setupEventListeners();

        prepareEntranceTransition();

        mBrowsePresenter.onViewInitialized();

        // Restore state after crash
        mCrashRestorer.restoreHeader((idx, video) -> {
            selectSection(idx, true);
            selectSectionItem(video);
        });
        mCrashRestorer.restorePlayback();
    }

    @Override
    public HeadersSupportFragment onCreateHeadersSupportFragment() {
        return new ExtendedHeadersSupportFragment();
    }

    private void setupEventListeners() {
        getHeadersSupportFragment().setOnHeaderClickedListener(
                (viewHolder, row) -> {
                    long headerId = row.getHeaderItem().getId();
                    int newPosition = indexOf(headerId);

                    if (getHeadersSupportFragment().getSelectedPosition() != newPosition) {
                        // touch screen support
                        getHeadersSupportFragment().setSelectedPosition(newPosition);
                    } else {
                        // update section when clicked or pressed
                        mBrowsePresenter.onSectionFocused((int) headerId);
                        startHeadersTransitionSafe(false);
                    }
                }
        );

        ((ExtendedHeadersSupportFragment) getHeadersSupportFragment()).setOnHeaderLongPressedListener(
                (viewHolder, row) -> {
                    long headerId = row.getHeaderItem().getId();

                    mBrowsePresenter.onSectionLongPressed((int) headerId);
                }
        );

        setOnSearchClickedListener(view -> SearchPresenter.instance(getContext()).startSearch(null));
    }

    private void setupFragmentFactory() {
        mSectionFragmentFactory = new BrowseSectionFragmentFactory(
                (row) -> {
                    focusOnContentIfNeeded();
                    mBrowsePresenter.onSectionFocused(getSelectedHeaderId());
                }
        );

        getMainFragmentRegistry().registerFragment(PageRow.class, mSectionFragmentFactory);
    }

    private int indexOf(long headerId) {
        for (int i = 0; i < mSectionRowAdapter.size(); i++) {
            PageRow row = (PageRow) mSectionRowAdapter.get(i);
            HeaderItem header = row.getHeaderItem();
            if (header.getId() == headerId) {
                return i;
            }
        }

        return 0;
    }

    private void setupAdapter() {
        // Map category results from the database to ListRow objects.
        // This Adapter is used to render the MainFragment sidebar labels.
        mSectionRowAdapter = new ArrayObjectAdapter(new ListRowPresenter());
        setAdapter(mSectionRowAdapter);
    }

    private void setupUi() {
        if (getContext() == null) {
            return;
        }

        setHeadersState(HEADERS_ENABLED);
        setHeadersTransitionOnBackEnabled(true);

        int brandColorRes = Helpers.getThemeAttr(getContext(), R.attr.brandColor);
        int brandAccentColorRes = Helpers.getThemeAttr(getContext(), R.attr.brandAccentColor);

        updateBadge();

        // This title replaces badge in case one is null
        //setTitle(getString(R.string.browse_title));

        // Set fastLane (or headers) background color
        setBrandColor(ContextCompat.getColor(getContext(), brandColorRes));

        // Set search icon color.
        setSearchAffordanceColor(ContextCompat.getColor(getContext(), brandAccentColorRes));

        setHeaderPresenterSelector(new PresenterSelector() {
            private final Map<Integer, Presenter> mPresenterMap = new HashMap<>();

            @Override
            public Presenter getPresenter(Object o) {
                Presenter presenter = mPresenterMap.get(o.hashCode());

                if (presenter == null) {
                    presenter = new IconHeaderItemPresenter(getHeaderResId(o), getIconUrl(o));
                    mPresenterMap.put(o.hashCode(), presenter);
                }

                return presenter;
            }

            private int getHeaderResId(Object o) {
                if (o instanceof PageRow) {
                    return ((SectionHeaderItem) ((PageRow) o).getHeaderItem()).getResId();
                }

                return -1;
            }

            private String getIconUrl(Object o) {
                if (o instanceof PageRow) {
                    return ((SectionHeaderItem) ((PageRow) o).getHeaderItem()).getIconUrl();
                }

                return null;
            }
        });
    }

    private int getSelectedHeaderId() {
        if (getSelectedPosition() >= mSectionRowAdapter.size()) {
            return -1;
        }

        return (int) ((PageRow) mSectionRowAdapter.get(getSelectedPosition())).getHeaderItem().getId();
    }
    
    public void updateErrorIfEmpty(ErrorFragmentData data) {
        mHandler.postDelayed(() -> showErrorIfEmpty(data), 500); // need delay because header may be not updated
    }

    @Override
    public void showError(ErrorFragmentData data) {
        replaceMainFragment(new ErrorDialogFragment(data));
    }

    private void showErrorIfEmpty(ErrorFragmentData data) {
        if (isEmpty()) {
            replaceMainFragment(new ErrorDialogFragment(data));
        }
    }

    private void replaceMainFragment(Fragment fragment) {
        //Object mainFragment = Helpers.getField(this,"mMainFragment");
        Fragment mainFragment = getMainFragment();

        if (mainFragment != null && fragment != null && mainFragment != fragment) {
            Helpers.setField(this, "mMainFragment", fragment);

            FragmentTransaction ft = getChildFragmentManager().beginTransaction();
            ft.replace(R.id.scale_frame, fragment);
            //mFocusOnContent = !isShowingHeaders(); // Fix focus lost when error fragment shown and sidebar is hidden
            mFocusOnContent = hasFocus(); // Maintain focus
            ft.runOnCommit(this::focusOnContentIfNeeded);
            ft.commitAllowingStateLoss(); // FIX: "Can not perform this action after onSaveInstanceState"
        }
    }

    @Override
    public void addSection(int index, BrowseSection section) {
        if (section == null) {
            return;
        }

        if (mSections.get(section.getId()) != null && (index == -1 || indexOf(section.getId()) == index)) {
            return;
        }

        removeSection(section);

        mSections.put(section.getId(), section);
        createHeader(index, section);
    }

    @Override
    public void removeSection(BrowseSection section) {
        if (section == null) {
            return;
        }

        mSections.remove(section.getId());
        removeHeader(section);
    }

    @Override
    public void removeAllSections() {
        mSections.clear();
        mSectionRowAdapter.clear();
    }

    @Override
    public void updateSection(VideoGroup group) {
        restoreMainFragment();

        mSectionFragmentFactory.updateCurrentFragment(group);

        fixInvisibleSearchOrb();
    }

    @Override
    public void updateSection(SettingsGroup group) {
        restoreMainFragment();

        mSectionFragmentFactory.updateCurrentFragment(group);
    }

    @Override
    public void selectSection(int index, boolean focusOnContent) {
        if (index >= 0 && mSectionRowAdapter.size() > 0) {
            mFocusOnContent = focusOnContent; // focus after header transition

            // Fix refresh current section
            if (getSelectedPosition() == index) {
                // update section manually
                // headers transition event not fired on the same index
                focusOnContentIfNeeded();
                mBrowsePresenter.onSectionFocused(getSelectedHeaderId());
            }

            // Need select again if current header is removed previously (can't check for it right now)
            // Fallback to the last section if index above size
            setSelectedPosition(index < mSectionRowAdapter.size() ? index : mSectionRowAdapter.size() - 1, false);
        }
    }

    @Override
    public void focusOnContent() {
        startHeadersTransitionSafe(false);
        if (getMainFragment() != null && getMainFragment().getView() != null) {
            getMainFragment().getView().requestFocus();
        }
    }

    /**
     * Usually called after header transition or fragment transaction
     */
    private void focusOnContentIfNeeded() {
        if (mFocusOnContent) {
            focusOnContent();
            mFocusOnContent = false;
        }
    }

    private boolean hasFocus() {
        if (getMainFragment() == null || getMainFragment().getView() == null) {
            return false;
        }

        return getMainFragment().getView().hasFocus();
    }

    @Override
    public void selectSectionItem(int index) {
        if (index >= 0) {
            mSectionFragmentFactory.setCurrentFragmentItemIndex(index);
        }
    }

    @Override
    public void selectSectionItem(Video item) {
        if (item != null) {
            mSectionFragmentFactory.selectCurrentFragmentItem(item);
        }
    }

    /**
     * Fix: IllegalStateException: "Can not perform this action after onSaveInstanceState"
     */
    private void startHeadersTransitionSafe(boolean withHeaders) {
        // Fix: IllegalStateException: "Can not perform this action after onSaveInstanceState"
        if (!Utils.checkActivity(getActivity())) {
            return;
        }

        try {
            startHeadersTransition(withHeaders);
        } catch (IllegalStateException e) {
            // NOP
        }
    }

    /**
     * Restore after the error fragment
     */
    private void restoreMainFragment() {
        Fragment currentFragment = mSectionFragmentFactory.getCurrentFragment();

        if (currentFragment != null) {
            replaceMainFragment(currentFragment);
        }
    }

    private void createHeader(int index, BrowseSection header) {
        HeaderItem headerItem = new SectionHeaderItem(header);

        PageRow pageRow = new PageRow(headerItem);
        if (index == -1 || mSectionRowAdapter.size() < index) {
            mSectionRowAdapter.add(pageRow); // add to the end
        } else {
            mSectionRowAdapter.add(index, pageRow);
        }
    }

    private void removeHeader(BrowseSection header) {
        Object foundHeader = null;

        for (Object item : mSectionRowAdapter.unmodifiableList()) {
            if (((PageRow) item).getHeaderItem().getId() == header.getId()) {
                foundHeader = item;
                break;
            }
        }

        if (foundHeader != null) {
            mSectionRowAdapter.remove(foundHeader);
        }
    }

    @Override
    public void clearSection(BrowseSection section) {
        mSectionFragmentFactory.clearCurrentFragment();
    }

    @Override
    public void onDestroyView() {
        if (mClockHandler != null && mClockTicker != null) {
            mClockHandler.removeCallbacks(mClockTicker);
        }
        if (mLiveDotPulse != null) {
            mLiveDotPulse.cancel();
            mLiveDotPulse = null;
        }
        mSectionFragmentFactory.cleanup();

        super.onDestroyView();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        mBrowsePresenter.onViewDestroyed();
    }

    @Override
    public void onPause() {
        super.onPause();

        if (!mIsFragmentCreated) {
            mBrowsePresenter.onViewPaused();
        }
    }

    @Override
    public void onResume() {
        super.onResume();

        if (!mIsFragmentCreated) {
            mBrowsePresenter.onViewResumed();
        }

        mIsFragmentCreated = false;
    }

    /**
     * Fix suddenly invisible search orb<br/>
     * Could happen on topmost category when the page partially scrolled<br/>
     * More info: {@link TitleHelper}
     */
    private void fixInvisibleSearchOrb() {
        if (isShowingTitle() && getTitleView() != null && getTitleView().getVisibility() != View.VISIBLE) {
            getTitleView().setVisibility(View.VISIBLE);
        }
    }

    @Override
    public void showProgressBar(boolean show) {
        Runnable callback;

        if (show) {
            callback = mProgressBarManager::show;
        } else {
            callback = mProgressBarManager::hide;
        }

        // Essential. Need to run on the main thread.
        new Handler(Looper.getMainLooper()).post(callback);
    }

    @Override
    public boolean isProgressBarShowing() {
        return mProgressBarManager.isShowing();
    }

    @Override
    public boolean isEmpty() {
        return mSectionFragmentFactory == null || mSectionFragmentFactory.isEmpty();
    }

    @Override
    public void updateBadge() {
        if (getContext() == null) {
            return;
        }

        SplashPresenter splashPresenter = SplashPresenter.instance(getContext());

        if (splashPresenter == null) {
            return;
        }

        int appLogoRes = Helpers.getThemeAttr(getContext(), R.attr.appLogo);

        Drawable bridgeIcon = Utils.getDrawable(getContext(), splashPresenter.getBridgePackageName(), "app_icon");

        // Logo lives in the top bar overlay at exact spec position.
        // No badge, no clock beside it.
        setBadgeDrawable(null);
    }
}

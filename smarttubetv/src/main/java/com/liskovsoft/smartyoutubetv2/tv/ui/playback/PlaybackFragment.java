package com.liskovsoft.smartyoutubetv2.tv.ui.playback;

import android.media.session.PlaybackState;
import android.os.Build.VERSION;
import android.os.Bundle;
import android.support.v4.media.MediaMetadataCompat;
import android.support.v4.media.session.MediaSessionCompat;
import android.support.v4.media.session.PlaybackStateCompat;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewStub;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.leanback.app.RowsSupportFragment;
import androidx.leanback.media.PlayerAdapter;
import androidx.leanback.widget.ArrayObjectAdapter;
import androidx.leanback.widget.ClassPresenterSelector;
import androidx.leanback.widget.HeaderItem;
import androidx.leanback.widget.ListRow;
import androidx.leanback.widget.ListRowPresenter;
import androidx.leanback.widget.ObjectAdapter;
import androidx.leanback.widget.OnItemViewSelectedListener;
import androidx.leanback.widget.Presenter;
import androidx.leanback.widget.Row;
import androidx.leanback.widget.RowPresenter;
import androidx.leanback.widget.RowPresenter.ViewHolder;

import com.github.vkay94.dtpv.DoubleTapPlayerAdapter;
import com.github.vkay94.dtpv.DoubleTapPlayerView;
import com.github.vkay94.dtpv.youtube.YouTubeOverlay;
import com.github.vkay94.dtpv.youtube.YouTubeOverlay.PerformListener;
import com.google.android.exoplayer2.ControlDispatcher;
import com.google.android.exoplayer2.DefaultControlDispatcher;
import com.google.android.exoplayer2.DefaultRenderersFactory;
import com.google.android.exoplayer2.Player;
import com.google.android.exoplayer2.SimpleExoPlayer;
import com.google.android.exoplayer2.ext.leanback.LeanbackPlayerAdapter;
import com.google.android.exoplayer2.ext.mediasession.MediaSessionConnector;
import com.google.android.exoplayer2.trackselection.AdaptiveTrackSelection;
import com.google.android.exoplayer2.trackselection.DefaultTrackSelector;
import com.google.android.exoplayer2.util.Util;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerUI;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.ChatReceiver;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.SeekBarSegment;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.controller.ExoPlayerController;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.DebugInfoManager;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.ExoPlayerInitializer;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.SubtitleManager;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.FormatItem;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.versions.renderer.CustomOverridesRenderersFactory;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.versions.selector.RestoreTrackSelector;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.CustomListRowPresenter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.ShortsCardPresenter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.VideoCardPresenter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.OnItemLongPressedListener;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.GridFragmentHelper;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.UriBackgroundManager;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.misc.ProgressBarManager;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks.PlaybackTransportRowPresenter;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.mod.SeekModePlaybackFragment;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.mod.surface.SurfacePlaybackFragmentGlueHost;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.other.BackboneQueueNavigator;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.other.VideoPlayerGlue;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.other.VideoPlayerGlue.OnActionClickedListener;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.previewtimebar.StoryboardSeekDataProvider;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.chat.LiveChatView;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.time.DateTimeView;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.time.EndingTimeView;
import com.liskovsoft.googlecommon.common.helpers.YouTubeHelper;

import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Plays selected video, loads playlist and related videos, and delegates playback to
 * {@link VideoPlayerGlue}.
 */
public class PlaybackFragment extends SeekModePlaybackFragment implements PlaybackView {
    private static final String TAG = PlaybackFragment.class.getSimpleName();
    private static final String SELECTED_VIDEO_ID = "SelectedVideoId";
    private static final int UPDATE_DELAY_MS = 100;
    private static final int SUGGESTIONS_START_INDEX = 1;
    private VideoPlayerGlue mPlayerGlue;
    private SimpleExoPlayer mPlayer;
    private PlaybackPresenter mPlaybackPresenter;
    private ArrayObjectAdapter mRowsAdapter;
    private ListRowPresenter mRowPresenter;
    private VideoCardPresenter mCardPresenter;
    private ShortsCardPresenter mShortsPresenter;
    private Map<Integer, VideoGroupObjectAdapter> mVideoGroupAdapters;
    private ExoPlayerController mExoPlayerController;
    private ExoPlayerInitializer mPlayerInitializer;
    private SubtitleManager mSubtitleManager;
    private DebugInfoManager mDebugInfoManager;
    private UriBackgroundManager mBackgroundManager;
    private RowsSupportFragment mRowsSupportFragment;
    private boolean mIsUIAnimationsEnabled = false;
    private boolean mIsEngineBlocked;
    private MediaSessionCompat mMediaSession;
    private MediaSessionConnector mMediaSessionConnector;
    private DoubleTapPlayerAdapter mDoubleTapPlayerAdapter;
    private YouTubeOverlay mYouTubeOverlay;
    private Boolean mIsControlsShownPreviously;
    private Video mPendingFocus;
    private String mSelectedVideoId;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(null); // trying to fix bug with presets

        if (getContext() == null) {
            throw new IllegalStateException("Can't create PlaybackFragment: the context is null");
        }

        mSelectedVideoId = savedInstanceState != null ? savedInstanceState.getString(SELECTED_VIDEO_ID, null) : null;
        mVideoGroupAdapters = new HashMap<>();
        mBackgroundManager = getLeanbackActivity().getBackgroundManager();
        mBackgroundManager.setBackgroundColor(ContextCompat.getColor(getContext(), R.color.player_background));
        mPlayerInitializer = new ExoPlayerInitializer(getContext());

        mPlaybackPresenter = PlaybackPresenter.instance(getContext());
        mPlaybackPresenter.setView(this);
        mExoPlayerController = new ExoPlayerController(getContext(), mPlaybackPresenter);

        // Fix open previous video
        if (mPlaybackPresenter.getVideo() != null) {
            mSelectedVideoId = null;
        }

        initPresenters();
        setupEventListeners();
    }

    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        mPlaybackPresenter.onViewInitialized();

        if (mSelectedVideoId != null) {
            mPlaybackPresenter.openVideo(mSelectedVideoId);
        }
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View root = super.onCreateView(inflater, container, savedInstanceState);

        // We should use internal progress manager because it's used in many places like Exo engine etc.
        // ProgressBar.setRootView already called at this moment.
        ProgressBarManager.setup(getProgressBarManager(), (ViewGroup) root);

        return root;
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);

        // Store position in case activity is crashed
        outState.putString(SELECTED_VIDEO_ID, getVideo() != null ? getVideo().videoId : null);
    }

    /**
     * Update background depending what's shown: controls or suggestions
     */
    private void updatePlayerBackground() {
        if (mNextVideosMode) {
            // Next-videos mode: video plays behind, no dark wash.
            setBackgroundResource(android.R.color.transparent);
            return;
        }
        if (isOverlayShown()) {
            setBackgroundResource(isSuggestionsShown() ? R.drawable.player_background_suggestions : R.drawable.player_background_controls);
        }
    }

    // NOTE: depending of SDK version Start/Stop may be called with delay (SDK_INT > 23) or not called at all (PIP/Dialogs)!

    /**
     * Not called when using PIP or Dialogs on API >= 24
     */
    @Override
    public void onStart() {
        super.onStart();

        // Fix controls pop-up on Activity start/resume.
        // Should be called on earlier stage.
        hideControlsOverlay(true);

        if (Util.SDK_INT > 23) {
            initializePlayer();
        }
    }

    /**
     * Not called when using PIP or Dialogs on API >= 24
     */
    @Override
    public void onStop() {
        super.onStop();

        if (Util.SDK_INT > 23) {
            maybeReleasePlayer();
        }
    }

    @Override
    public void onResume() {
        super.onResume();

        if ((Util.SDK_INT <= 23 || mPlayer == null)) {
            initializePlayer();
        }

        // NOTE: don't move this into another place! Multiple components rely on it.
        mPlaybackPresenter.onViewResumed();

        showHideWidgets(true); // PIP mode fix
        blockEngine(false); // reset bg mode
        //ExoPlayerInitializer.enableAudioFocus(mPlayer, true); // Restore focus after PIP
    }

    @Override
    public void onPause() {
        super.onPause();

        // NOTE: don't move this into another place! Multiple components rely on it.
        mPlaybackPresenter.onViewPaused();

        if (Util.SDK_INT <= 23) {
            maybeReleasePlayer();
        }

        showHideWidgets(false); // PIP mode fix
        //ExoPlayerInitializer.enableAudioFocus(mPlayer, false); // Disable focus in PIP
    }

    /**
     * RootTube player navigation, matching real YouTube TV.
     *
     * The visible toolbar (transport circles + action pills) and the
     * recommendations peek row live in an overlay sibling of the Leanback
     * dock, so Leanback row focus jumps seek -> suggestions and never
     * lands on the toolbar. Bridge the zones here, in activity dispatch,
     * before Leanback sees the key:
     *   Down: seek -> toolbar -> next videos -> suggestions rows
     *   Up:   suggestions -> toolbar -> seek -> hide overlay
     * Left/Right walk the toolbar in visual order; on the seek bar they
     * keep their normal seek behavior, OK keeps pause/play.
     * Returns true when the key was consumed.
     */
    private static final int[] TOOLBAR_IDS = {
            R.id.player_channel_avatar, R.id.player_pill_description,
            R.id.player_pill_subscribe, R.id.player_btn_prev,
            R.id.player_btn_play_pause, R.id.player_btn_next,
            R.id.player_pill_like, R.id.player_pill_dislike,
            R.id.player_pill_cc, R.id.player_pill_speed,
            R.id.player_pill_quality
    };
    private int mLastToolbarId = R.id.player_btn_play_pause;
    private long mControlsShownAtMs;
    // Next-videos mode: Down from the toolbar hides every control
    // (seek, toolbar, title, scrim) and leaves only the next-videos
    // row over the playing video. Up brings the toolbar back.
    private boolean mNextVideosMode;
    private boolean mNextFullSuggestions;
    private int mLastRecIndex;

    public boolean onDispatchKeyEvent(KeyEvent event) {
        if (event.getAction() != KeyEvent.ACTION_DOWN || getView() == null) {
            return false;
        }
        View controlsOverlay = getView().findViewById(R.id.player_controls_overlay);
        boolean overlayVisible = isOverlayShown()
                || (controlsOverlay != null
                    && controlsOverlay.getVisibility() == View.VISIBLE);
        if (!overlayVisible) {
            // Leanback overlay state lags the visible toolbar for a
            // beat after showControls, so a quick second Down used to
            // re-show the seek bar instead of landing on the toolbar.
            // Within 15s of showing controls, Down means toolbar and
            // Left/Right walk it, whatever the overlay flag says.
            int kc = event.getKeyCode();
            boolean justShown = System.currentTimeMillis() - mControlsShownAtMs < 15000;
            View focusedNow = getActivity() != null ? getActivity().getCurrentFocus() : null;
            int zoneNow = playerZone(focusedNow);
            if (justShown && kc == KeyEvent.KEYCODE_DPAD_DOWN && zoneNow == ZONE_SEEK) {
                showControlsOverlay(true);
                return focusToolbar();
            }
            if (justShown && zoneNow == ZONE_TOOLBAR
                    && (kc == KeyEvent.KEYCODE_DPAD_LEFT || kc == KeyEvent.KEYCODE_DPAD_RIGHT
                        || kc == KeyEvent.KEYCODE_DPAD_DOWN || kc == KeyEvent.KEYCODE_DPAD_UP)) {
                showControlsOverlay(true);
                // fall through to normal zone handling below
            } else if (kc == KeyEvent.KEYCODE_DPAD_DOWN || kc == KeyEvent.KEYCODE_DPAD_UP) {
                // Down/Up with controls hidden: show controls on the
                // seek bar first, like real YouTube. Without this
                // Leanback jumps straight to chapters/suggestions.
                mControlsShownAtMs = System.currentTimeMillis();
                showControls(true);
                getView().post(this::focusSeek);
                return true;
            } else {
                return false;
            }
        }
        int keyCode = event.getKeyCode();
        if (keyCode != KeyEvent.KEYCODE_DPAD_DOWN
                && keyCode != KeyEvent.KEYCODE_DPAD_UP
                && keyCode != KeyEvent.KEYCODE_DPAD_LEFT
                && keyCode != KeyEvent.KEYCODE_DPAD_RIGHT
                && keyCode != KeyEvent.KEYCODE_BACK) {
            return false;
        }
        View focused = getActivity() != null ? getActivity().getCurrentFocus() : null;
        int zone = playerZone(focused);
        Log.d(TAG, "RootTubeKey key=" + keyCode + " zone=" + zone
                + " next=" + mNextVideosMode + " focus="
                + (focused != null ? focused.getId() : -1));
        if (zone == ZONE_NONE && mNextVideosMode) {
            // Focus was lost while chrome hid; keys still mean the
            // next-videos row, never a dead end.
            zone = mNextFullSuggestions ? ZONE_SUGGESTIONS : ZONE_RECS;
        }
        if (zone == ZONE_NONE) {
            return false;
        }
        if (zone == ZONE_TOOLBAR) {
            mLastToolbarId = focused.getId();
        }
        if (zone == ZONE_TOOLBAR || zone == ZONE_RECS
                || (mNextVideosMode && zone == ZONE_SUGGESTIONS)) {
            // Re-show on every key: Leanback's pending auto-hide
            // runnable still fires after disabling auto-hide, which
            // hid the toolbar ~2s into walking it and dumped focus
            // back on the seek bar. Showing again resets its timer.
            setOverlayAutoHide(false);
            tickle();
            // PlayerUIController runs its own UI auto-hide timer,
            // started by onControlsShown(true). Bridge keys never
            // reach its onKeyDown, so reset that timer here or it
            // hides the toolbar ~3s into walking it.
            if (mPlaybackPresenter != null) {
                mPlaybackPresenter.onControlsShown(true);
            }
        }
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (zone == ZONE_SEEK) {
                    return focusToolbar();
                }
                if (zone == ZONE_TOOLBAR) {
                    return focusNextVideos();
                }
                if (zone == ZONE_RECS) {
                    // Below the next-videos row are the full
                    // suggestion rows. Controls stay hidden there.
                    if (!isSuggestionsEmpty()) {
                        mNextFullSuggestions = true;
                        syncPlayerScrim(true);
                        if (mRowsSupportFragment != null
                                && mRowsSupportFragment.getVerticalGridView() != null) {
                            androidx.leanback.widget.VerticalGridView grid =
                                    mRowsSupportFragment.getVerticalGridView();
                            grid.post(() -> {
                                grid.requestFocus();
                                grid.setSelectedPosition(1);
                            });
                        } else {
                            setPlayerRowIndex(1);
                        }
                    }
                    return true;
                }
                return false;
            case KeyEvent.KEYCODE_DPAD_UP:
                if (zone == ZONE_RECS) {
                    return focusToolbar();
                }
                if (zone == ZONE_SUGGESTIONS) {
                    if (getPlayerRowIndex() <= 1) {
                        exitNextVideosMode();
                        setPlayerRowIndex(0);
                        getView().post(this::focusToolbar);
                        return true;
                    }
                    return false;
                }
                if (zone == ZONE_TOOLBAR) {
                    return focusSeek();
                }
                if (zone == ZONE_SEEK) {
                    setOverlayAutoHide(true);
                    hideControlsOverlay(true);
                    return true;
                }
                return false;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (zone == ZONE_TOOLBAR) {
                    return moveInToolbar(keyCode == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
                }
                if (zone == ZONE_RECS) {
                    return moveInRecs(focused, keyCode == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
                }
                return false;
            case KeyEvent.KEYCODE_BACK:
                if (zone == ZONE_TOOLBAR || zone == ZONE_RECS) {
                    return focusSeek();
                }
                return false;
            default:
                return false;
        }
    }

    private static final int ZONE_NONE = 0;
    private static final int ZONE_SEEK = 1;
    private static final int ZONE_TOOLBAR = 2;
    private static final int ZONE_RECS = 3;
    private static final int ZONE_SUGGESTIONS = 4;

    private int playerZone(View focused) {
        if (focused == null) {
            // Overlay up but nothing focused yet: treat as seek zone so
            // Down still lands on the toolbar instead of suggestions.
            return getPlayerRowIndex() == 0 ? ZONE_SEEK : ZONE_SUGGESTIONS;
        }
        int id = focused.getId();
        if (id == R.id.playback_progress || id == R.id.top_edge) {
            return ZONE_SEEK;
        }
        for (int toolbarId : TOOLBAR_IDS) {
            if (id == toolbarId) {
                return ZONE_TOOLBAR;
            }
        }
        View recsRow = getView().findViewById(R.id.player_recs_row);
        if (recsRow != null && isDescendant(focused, recsRow)) {
            return ZONE_RECS;
        }
        View dock = getView().findViewById(R.id.playback_controls_dock);
        if (dock != null && isDescendant(focused, dock)) {
            return getPlayerRowIndex() == 0 ? ZONE_SEEK : ZONE_SUGGESTIONS;
        }
        return ZONE_NONE;
    }

    private boolean isDescendant(View view, View ancestor) {
        View current = view;
        while (current != null) {
            if (current == ancestor) {
                return true;
            }
            android.view.ViewParent parent = current.getParent();
            current = parent instanceof View ? (View) parent : null;
        }
        return false;
    }

    private void setOverlayAutoHide(boolean enable) {
        // Keys consumed by this bridge never reach Leanback, so its
        // auto-hide timer keeps running while the user walks the
        // toolbar. Hold the overlay open in toolbar/recs zones.
        if (mPlayerGlue != null) {
            mPlayerGlue.setControlsOverlayAutoHideEnabled(enable);
        }
        // Glue path only reaches the host when its host is set; call
        // the fragment method directly so mFadingEnabled really flips.
        setControlsOverlayAutoHideEnabled(enable);
    }

    private boolean focusToolbar() {
        exitNextVideosMode();
        showControlsOverlay(true);
        mControlsShownAtMs = System.currentTimeMillis();
        setOverlayAutoHide(false);
        View target = getView().findViewById(mLastToolbarId);
        if (target == null || target.getVisibility() != View.VISIBLE) {
            target = getView().findViewById(R.id.player_btn_play_pause);
        }
        if (target == null) {
            return false;
        }
        final View t = target;
        t.post(() -> t.requestFocus());
        return true;
    }

    private boolean focusSeek() {
        exitNextVideosMode();
        showControlsOverlay(true);
        mControlsShownAtMs = System.currentTimeMillis();
        setOverlayAutoHide(true);
        setPlayerRowIndex(0);
        View seek = getView().findViewById(R.id.playback_progress);
        if (seek != null && seek.requestFocus()) {
            return true;
        }
        // Seek view may need a layout pass after the row scrolls back.
        getView().post(() -> {
            View s = getView() != null ? getView().findViewById(R.id.playback_progress) : null;
            if (s != null) {
                s.requestFocus();
            }
        });
        return true;
    }

    private boolean focusNextVideos() {
        // Down from toolbar: hide ALL controls, show only the
        // next-videos row, video keeps playing behind it.
        android.widget.LinearLayout recsRow = getView().findViewById(R.id.player_recs_row);
        boolean hasRecs = recsRow != null && recsRow.getChildCount() > 0;
        if (!hasRecs && isSuggestionsEmpty()) {
            return true; // nothing below, stay on the toolbar
        }
        mNextVideosMode = true;
        mNextFullSuggestions = !hasRecs;
        setOverlayAutoHide(false);
        if (hasRecs) {
            // Move focus onto the card first, while the toolbar is
            // still visible, so hiding the toolbar group cannot
            // drop focus and trigger a controls re-show.
            focusRecCard(mLastRecIndex);
        }
        showControlsOverlay(true);
        syncPlayerScrim(true);
        Log.d(TAG, "RootTubeNext enter hasRecs=" + hasRecs);
        // Re-apply once after layout: timers or focus watchdogs that
        // re-show controls in the first beat must not win.
        if (getView() != null) {
            getView().postDelayed(() -> {
                if (mNextVideosMode) {
                    syncPlayerScrim(true);
                    if (!mNextFullSuggestions) {
                        View f = getActivity() != null
                                ? getActivity().getCurrentFocus() : null;
                        View row = getView() != null
                                ? getView().findViewById(R.id.player_recs_row) : null;
                        if (f == null || row == null || !isDescendant(f, row)) {
                            focusRecCard(mLastRecIndex);
                        }
                    }
                }
            }, 350);
        }
        if (!hasRecs && mRowsSupportFragment != null
                && mRowsSupportFragment.getVerticalGridView() != null) {
            androidx.leanback.widget.VerticalGridView grid =
                    mRowsSupportFragment.getVerticalGridView();
            grid.post(() -> {
                grid.requestFocus();
                grid.setSelectedPosition(1);
            });
        }
        return true;
    }

    private void exitNextVideosMode() {
        if (!mNextVideosMode) {
            return;
        }
        mNextVideosMode = false;
        mNextFullSuggestions = false;
        syncPlayerScrim(true);
    }

    private void focusRecCard(int index) {
        android.widget.LinearLayout recsRow = getView().findViewById(R.id.player_recs_row);
        if (recsRow == null || recsRow.getChildCount() == 0) {
            return;
        }
        int clamped = Math.max(0, Math.min(recsRow.getChildCount() - 1, index));
        mLastRecIndex = clamped;
        View card = recsRow.getChildAt(clamped);
        boolean ok = card.requestFocus();
        Log.d(TAG, "RootTubeNext focusRec " + clamped + " ok=" + ok);
        card.post(() -> {
            card.requestFocus();
            View scroll = getView() != null
                    ? getView().findViewById(R.id.player_recs_scroll) : null;
            if (scroll instanceof android.widget.HorizontalScrollView) {
                float density = getResources().getDisplayMetrics().density;
                ((android.widget.HorizontalScrollView) scroll).smoothScrollTo(
                        Math.max(0, card.getLeft() - (int) (52 * density)), 0);
            }
        });
    }

    private boolean moveInToolbar(int delta) {
        int current = -1;
        for (int i = 0; i < TOOLBAR_IDS.length; i++) {
            if (TOOLBAR_IDS[i] == mLastToolbarId) {
                current = i;
                break;
            }
        }
        int next = Math.max(0, Math.min(TOOLBAR_IDS.length - 1, current + delta));
        View target = getView().findViewById(TOOLBAR_IDS[next]);
        if (target != null) {
            mLastToolbarId = TOOLBAR_IDS[next];
            final View t = target;
            t.post(() -> t.requestFocus());
        }
        return true;
    }

    private boolean moveInRecs(View focused, int delta) {
        android.widget.LinearLayout recsRow = getView().findViewById(R.id.player_recs_row);
        if (recsRow == null) {
            return false;
        }
        int current = recsRow.indexOfChild(focused);
        if (current < 0) {
            current = mLastRecIndex;
        }
        focusRecCard(current + delta);
        return true;
    }

    public void onDispatchTouchEvent(MotionEvent event) {
        if (mDoubleTapPlayerAdapter != null && !isOverlayShown()) {
            boolean handled = mDoubleTapPlayerAdapter.onTouchEvent(event);

            if (handled)
                return;
        }

        applyTickle(event);
    }

    public void onDispatchGenericMotionEvent(MotionEvent event) {
        applyTickle(event);
    }

    private void applyTickle(MotionEvent event) {
        if (getView() != null && !isOverlayShown()) {
            getView().requestFocus(); // fix mouse DPAD emulation on API 28+
        }

        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            tickle(); // show Player UI
        }

        mPlaybackPresenter.onKeyDown(-1); // reset ui timer
    }

    public void onFinish() {
        if (Util.SDK_INT > 23) {
            maybeReleasePlayer();
        }

        mPlaybackPresenter.onFinish();
    }

    public void onPIPChanged(boolean isInPIP) {
        if (!isInPIP) {
            // Fix partially disappeared buttons after exit from PIP???
            notifyPlaybackRowChanged();
        }
    }

    @Override
    protected void onSeekPositionChanged(long positionMs) {
        mPlaybackPresenter.onSeekPositionChanged(positionMs);
    }

    public void skipToNext() {
        if (mPlayerGlue != null) {
            mPlayerGlue.next();
        }
    }

    public void skipToPrevious() {
        if (mPlayerGlue != null) {
            mPlayerGlue.previous();
        }
    }

    public void rewind() {
        if (mPlayerGlue != null) {
            mPlayerGlue.rewind();
        }
    }

    public void fastForward() {
        if (mPlayerGlue != null) {
            mPlayerGlue.fastForward();
        }
    }

    private int getPlayerRowIndex() {
        int selectedPosition = 0;

        if (mRowsSupportFragment != null && mRowsSupportFragment.getVerticalGridView() != null) {
            selectedPosition = mRowsSupportFragment.getVerticalGridView().getSelectedPosition();
        }

        return selectedPosition;
    }

    private void setPlayerRowIndex(int index) {
        if (mRowsSupportFragment != null && mRowsSupportFragment.getVerticalGridView() != null) {
            mRowsSupportFragment.getVerticalGridView().setSelectedPosition(index);
        }
    }

    @Override
    public void restartEngine() {
        if (isDetached() || getContext() == null) {
            Log.e(TAG, "Can't restart engine. Seems that player activity is being destroyed.");
            return;
        }

        releasePlayer();
        // Improve memory usage??? Player may hangs on a second after close
        //Runtime.getRuntime().gc();
        initializePlayer();
    }

    @Override
    public void reloadPlayback() {
        if (mPlayer != null) {
            mPlaybackPresenter.onEngineReleased();
            mPlaybackPresenter.onEngineInitialized();
        }
    }

    /**
     * Internal method. Intended for enclosed Activity.
     */
    public void maybeReleasePlayer() {
        if (isEngineBlocked()) {
            Log.d(TAG, "releasePlayer: Playback activity is blocked. Exiting...");
            return;
        }

        releasePlayer();
    }

    private void releasePlayer() {
        if (mPlayer != null) {
            Log.d(TAG, "releasePlayer: Start releasing player engine...");
            mPlaybackPresenter.onEngineReleased();
            destroyPlayerObjects();
        }
    }

    private void initializePlayer() {
        if (mPlayer != null) {
            Log.d(TAG, "Skip player initialization.");
            return;
        }

        createPlayerObjects();

        mPlaybackPresenter.setView(this); // replaced by the embed player?
        mPlaybackPresenter.onEngineInitialized();
    }

    private void destroyPlayerObjects() {
        setAdapter(null); // PlayerGlue->LeanbackPlayerAdapter->Context memory leak fix
        if (mRowsAdapter != null) {
            mRowsAdapter.clear();
            mRowsAdapter = null;
        }
        // pollution exo SegmentBase.SegmentTimelineElement 3 million allocation and grown after the player reinstantiation
        setPlaybackRow(null);
        setOnPlaybackItemViewClickedListener(null);
        setHostCallback(null);
        setPlaybackSeekUiClient(null);
        setPlaybackRowPresenter(null);
        setOnKeyInterceptListener(null);
        if (mRowsSupportFragment != null && mRowsSupportFragment.getVerticalGridView() != null) {
            mRowsSupportFragment.getVerticalGridView().setAdapter(null);
            mRowsSupportFragment.getBridgeAdapter().clear();
            mRowsSupportFragment.getBridgeAdapter().getPresenterMapper().clear();
            mRowsSupportFragment = null;
        }
        if (mMediaSessionConnector != null) {
            mMediaSessionConnector.setPlayer(null);
            mMediaSessionConnector.setControlDispatcher(null);
            mMediaSessionConnector.setMediaMetadataProvider(null);
            mMediaSessionConnector.setQueueNavigator(null);
            mMediaSessionConnector = null;
        }
        if (mMediaSession != null) {
            mMediaSession.setActive(false);
            mMediaSession.release();
            mMediaSession = null;
        }
        if (mPlayerGlue != null) {
            ((PlaybackTransportRowPresenter) mPlayerGlue.getPlaybackRowPresenter()).setOnActionLongClickedListener(null);
            ((PlaybackTransportRowPresenter) mPlayerGlue.getPlaybackRowPresenter()).setOnActionClickedListener(null);
            mPlayerGlue.getPlayerAdapter().onDetachedFromHost();
            mPlayerGlue.setHost(null);
            mPlayerGlue = null;
        }
        if (mDebugInfoManager != null) {
            mDebugInfoManager.show(false);
            mDebugInfoManager = null;
        }
        mPlayerInitializer.release();
        // Fix access calls when player isn't initialized
        mExoPlayerController.release();
        mPlayer = null;
        mSubtitleManager = null;
        if (mYouTubeOverlay != null) {
            mYouTubeOverlay
                    .player(null)
                    .playerView(null)
                    .performListener(null);
        }
        mDoubleTapPlayerAdapter = null;
    }

    private void createPlayerObjects() {
        // NOTE: position matters!

        createPlayer();

        createPlayerGlue();

        //createSubtitleManager();

        //createDebugManager();

        createMediaSession();

        initializePlayerRows();

        initializeGlobalClock();

        initializeGlobalEndingTime();

        initializePixelRatio();

        initializeDoubleTapHandler();
    }

    private void createPlayer() {
        // Use default or pass your bandwidthMeter here: bandwidthMeter = new DefaultBandwidthMeter.Builder(getContext()).build()
        DefaultTrackSelector trackSelector = new RestoreTrackSelector(new AdaptiveTrackSelection.Factory());
        mExoPlayerController.setTrackSelector(trackSelector);

        DefaultRenderersFactory renderersFactory = new CustomOverridesRenderersFactory(getContext());
        mPlayer = mPlayerInitializer.createPlayer(getContext(), renderersFactory, trackSelector);

        mExoPlayerController.setPlayer(mPlayer);
    }

    private void createPlayerGlue() {
        PlayerAdapter playerAdapter = new LeanbackPlayerAdapter(getContext(), mPlayer, UPDATE_DELAY_MS); // NOTE: possible context memory leak

        OnActionClickedListener playerActionListener = new PlayerActionListener();
        mPlayerGlue = new VideoPlayerGlue(getContext(), playerAdapter, playerActionListener); // NOTE: possible context memory leak
        mPlayerGlue.setHost(new SurfacePlaybackFragmentGlueHost(this));
        mPlayerGlue.setSeekEnabled(true);
        // Static sabr timeline doesn't know the live stream state. Ask the controller when needed (like dash does)
        mPlayerGlue.setLiveStateProvider(mExoPlayerController);
        mPlayerGlue.setControlsOverlayAutoHideEnabled(false); // don't show controls on some player events like play/pause/end
        StoryboardSeekDataProvider.setSeekProvider(mPlayerGlue);
        hideControlsOverlay(true); // fix player ui not synced correctly

        mIsUIAnimationsEnabled = getPlayerTweaksData().isUIAnimationsEnabled();

        mExoPlayerController.setPlayerView(mPlayerGlue);
    }

    private void createSubtitleManager() {
        if (getView() == null || mPlayer == null) {
            return;
        }

        if (mSubtitleManager == null) {
            mSubtitleManager = new SubtitleManager(getView().findViewById(R.id.leanback_subtitles));

            // subs renderer
            if (mPlayer.getTextComponent() != null) {
                mPlayer.getTextComponent().addTextOutput(mSubtitleManager);
            }
        }
    }

    private void createDebugManager() {
        if (getView() == null) {
            return;
        }

        if (mDebugInfoManager == null) {
            mDebugInfoManager = new DebugInfoManager(getView().findViewById(R.id.debug_view_group), mPlayer, mPlayerInitializer);
        }
    }

    private void initializeGlobalClock() {
        if (getView() == null) {
            return;
        }

        DateTimeView clock = getView().findViewById(R.id.global_time);
        clock.showDate(false);
        clock.setVisibility(getPlayerData().isGlobalClockEnabled() ? View.VISIBLE : View.GONE);
    }

    private void initializeGlobalEndingTime() {
        if (getView() == null) {
            return;
        }

        EndingTimeView endingTime = getView().findViewById(R.id.global_ending_time);
        endingTime.setVisibility(getPlayerData().isGlobalEndingTimeEnabled() ? View.VISIBLE : View.GONE);
    }

    private void initializePixelRatio() {
        setPixelRatio(getPlayerTweaksData().getPixelRatio());
    }

    private void initializeDoubleTapHandler() {
        if (getContext() == null || getView() == null || !Helpers.isTouchSupported(getContext())) {
            return;
        }

        if (mYouTubeOverlay == null) {
            ViewStub youTubeOverlayStub = getView().findViewById(R.id.youtube_overlay_stub);
            if (youTubeOverlayStub != null) {
                mYouTubeOverlay = (YouTubeOverlay) youTubeOverlayStub.inflate();
            } else {
                mYouTubeOverlay = getView().findViewById(R.id.youtube_overlay);
            }
        }

        mDoubleTapPlayerAdapter = new DoubleTapPlayerAdapter(getView());
        mDoubleTapPlayerAdapter.onSingleTap(this::applyTickle);
        mDoubleTapPlayerAdapter.controller(mYouTubeOverlay);
        mYouTubeOverlay
                .player(mPlayer)
                .playerView(mDoubleTapPlayerAdapter)
                .seekSeconds(getPlayerData().getSeekIncrementMs() / 1_000)
                .performListener(new PerformListener() {
            @Override
            public void onAnimationStart() {
                mYouTubeOverlay.setVisibility(View.VISIBLE);
            }

            @Override
            public void onAnimationEnd() {
                mYouTubeOverlay.setVisibility(View.GONE);
            }

            @Override
            public Boolean shouldForward(@NonNull Player player, @NonNull DoubleTapPlayerView playerView, float posX) {
                if (player.getPlaybackState() == PlaybackState.STATE_ERROR ||
                        player.getPlaybackState() == PlaybackState.STATE_NONE ||
                        player.getPlaybackState() == PlaybackState.STATE_STOPPED) {

                    playerView.cancelInDoubleTapMode();
                    return false;
                }

                if (player.getCurrentPosition() > 500 && posX < playerView.getPlayerWidth() * 0.35)
                    return false;

                if (player.getCurrentPosition() < player.getDuration() && posX > playerView.getPlayerWidth() * 0.65)
                    return true;

                return false;
            }
        });
    }

    private void createMediaSession() {
        if (VERSION.SDK_INT <= 19 || getContext() == null) {
            // Fix Android 4.4 bug: java.lang.IllegalArgumentException: MediaButtonReceiver component may not be null
            return;
        }

        // NOTE: No way to disable only a notifications. We need to disable the media session instead.
        boolean disableNotifications = getPlayerTweaksData().isPlaybackNotificationsDisabled();
        mMediaSession = new MediaSessionCompat(getContext().getApplicationContext(), getContext().getPackageName()); // NOTE: mem leak fix (SegmentTimelineElement)
        mMediaSession.setActive(!disableNotifications);
        mMediaSessionConnector = new MediaSessionConnector(mMediaSession);

        try {
            mMediaSessionConnector.setPlayer(mPlayer);
        } catch (NoSuchMethodError e) {
            // Android 9, Sony
            // No virtual method setState(IJFJ)Landroid/media/session/PlaybackState$Builder;
            // in class Landroid/media/session/PlaybackState$Builder;
            return;
        }

        // NOTE: Don't set to null. This won't disable a notifications but makes them empty.
        mMediaSessionConnector.setMediaMetadataProvider(player -> {
            if (getVideo() == null) {
                return null;
            }

            MediaMetadataCompat.Builder metadataBuilder = new MediaMetadataCompat.Builder();

            metadataBuilder.putString(MediaMetadataCompat.METADATA_KEY_MEDIA_ID, getVideo().videoId);
            metadataBuilder.putString(MediaMetadataCompat.METADATA_KEY_TITLE, getVideo().getTitleFull());
            metadataBuilder.putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_TITLE, getVideo().getTitleFull());
            metadataBuilder.putString(MediaMetadataCompat.METADATA_KEY_ARTIST, getVideo().getAuthor());
            metadataBuilder.putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_SUBTITLE, Helpers.toString(getVideo().getSecondTitleFull()));
            metadataBuilder.putString(MediaMetadataCompat.METADATA_KEY_ALBUM_ART_URI, getVideo().getCardImageUrl());
            metadataBuilder.putLong(MediaMetadataCompat.METADATA_KEY_DURATION, getDurationMs());

            return metadataBuilder.build();
        });

        mMediaSessionConnector.setQueueNavigator(new BackboneQueueNavigator() {
            @Override
            public long getSupportedQueueNavigatorActions(Player player) {
                return PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS | PlaybackStateCompat.ACTION_SKIP_TO_NEXT;
            }

            @Override
            public void onSkipToPrevious(Player player, ControlDispatcher controlDispatcher) {
                mPlaybackPresenter.onPreviousClicked();
            }

            @Override
            public void onSkipToNext(Player player, ControlDispatcher controlDispatcher) {
                mPlaybackPresenter.onNextClicked();
            }
        });

        // Fix exoplayer pause when switching AFR. The code seems buggy.
        mMediaSessionConnector.setControlDispatcher(new DefaultControlDispatcher() {
            @Override
            public boolean dispatchSetPlayWhenReady(Player player, boolean playWhenReady) {
                // Fix exoplayer pause after activity is resumed (AFR switching).
                // It's tied to activity state transitioning because window has different mode.
                // NOTE: may be a problems with background playback or bluetooth button events
                if (System.currentTimeMillis() - getPlayerData().getAfrSwitchTimeMs() < 5_000) {
                    return false;
                }

                return super.dispatchSetPlayWhenReady(player, playWhenReady);
            }
        });
    }

    private void initializePlayerRows() {
        mRowsSupportFragment = (RowsSupportFragment) getChildFragmentManager().findFragmentById(
                R.id.playback_controls_dock);

        /*
         * To add a new row to the mPlayerAdapter and not lose the controls row that is provided by the
         * glue, we need to compose a new row with the controls row and our related videos row.
         *
         * We start by creating a new {@link ClassPresenterSelector}. Then add the controls row from
         * the media player glue, then add the related videos row.
         */
        ClassPresenterSelector presenterSelector = new ClassPresenterSelector();
        presenterSelector.addClassPresenter(
                mPlayerGlue.getControlsRow().getClass(), mPlayerGlue.getPlaybackRowPresenter());
        presenterSelector.addClassPresenter(ListRow.class, mRowPresenter);

        mRowsAdapter = new ArrayObjectAdapter(presenterSelector);

        // player controls row
        mRowsAdapter.add(mPlayerGlue.getControlsRow());

        setAdapter(mRowsAdapter);
    }

    private void initPresenters() {
        mRowPresenter = new CustomListRowPresenter() {
            @Override
            protected void onBindRowViewHolder(RowPresenter.ViewHolder holder, Object item) {
                super.onBindRowViewHolder(holder, item);

                focusPendingSuggestedItem(holder);
            }

            @Override
            protected void onRowViewSelected(RowPresenter.ViewHolder holder, boolean selected) {
                super.onRowViewSelected(holder, selected);

                updatePlayerBackground();

                // Don't select the pending item here because multiple items will be focused.
                //if (selected) {
                //    focusPendingSuggestedItem();
                //}
            }
        };
        mRowPresenter.enableChildRoundedCorners(getMainUIData().isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS));

        mCardPresenter = new VideoCardPresenter();
        mShortsPresenter = new ShortsCardPresenter();
    }

    private void setupEventListeners() {
        setOnItemViewClickedListener(new ItemViewClickedListener());
        setOnItemViewSelectedListener(new ItemViewSelectedListener());
        mCardPresenter.setOnItemViewLongPressedListener(new ItemViewLongPressedListener());
        mShortsPresenter.setOnItemViewLongPressedListener(new ItemViewLongPressedListener());
    }

    private final class ItemViewLongPressedListener implements OnItemLongPressedListener {
        @Override
        public void onItemLongPressed(
                Presenter.ViewHolder itemViewHolder,
                Object item) {

            if (item instanceof Video) {
                mPlaybackPresenter.onSuggestionItemLongClicked((Video) item);
            }
        }
    }

    private final class ItemViewClickedListener implements androidx.leanback.widget.OnItemViewClickedListener {
        @Override
        public void onItemClicked(
                Presenter.ViewHolder itemViewHolder,
                Object item,
                RowPresenter.ViewHolder rowViewHolder,
                Row row) {

            if (item instanceof Video) {
                mPlaybackPresenter.onSuggestionItemClicked((Video) item);
            }
        }
    }

    private final class ItemViewSelectedListener implements OnItemViewSelectedListener {
        @Override
        public void onItemSelected(Presenter.ViewHolder itemViewHolder, Object item,
                                   RowPresenter.ViewHolder rowViewHolder, Row row) {
            if (item instanceof Video) {
                mBackgroundManager.setBackgroundFrom((Video) item);

                checkScrollEnd((Video)item);
            }
        }

        private void checkScrollEnd(Video item) {
            for (VideoGroupObjectAdapter adapter : mVideoGroupAdapters.values()) {
                int index = adapter.indexOf(item);

                if (index != -1) {
                    int size = adapter.size();
                    if (index > (size - 4)) {
                        mPlaybackPresenter.onScrollEnd(item);
                    }
                    break;
                }
            }
        }
    }

    private class PlayerActionListener implements VideoPlayerGlue.OnActionClickedListener {
        @Override
        public void onPrevious() {
            mPlaybackPresenter.onPreviousClicked();
        }

        @Override
        public void onNext() {
            mPlaybackPresenter.onNextClicked();
        }

        @Override
        public void onPlay() {
            mPlaybackPresenter.onPlayClicked();
        }

        @Override
        public void onPause() {
            mPlaybackPresenter.onPauseClicked();
        }

        @Override
        public void onAction(int actionId, int actionIndex) {
            mPlaybackPresenter.onButtonClicked(actionId, actionIndex);
        }

        @Override
        public void onLongAction(int actionId, int actionIndex) {
            mPlaybackPresenter.onButtonLongClicked(actionId, actionIndex);
        }

        @Override
        public void onTopEdgeFocused() {
            showOverlay(false);
        }

        @Override
        public boolean onKeyDown(int keyCode) {
            return mPlaybackPresenter.onKeyDown(keyCode);
        }
    }

    // Begin Ui events

    @Override
    public void setVideo(Video video) {
        mExoPlayerController.setVideo(video);

        if (mPlayerGlue != null && video != null) {
            // Preserve player formatting
            mPlayerGlue.setTitle(video.getTitleFull() != null ? video.getTitleFull() : "...");
            mPlayerGlue.setSubtitle(video.getSecondTitleFull() != null ? createSubtitle(video) : "...");
            mPlayerGlue.setVideo(video);
            if (getView() != null) {
                android.widget.TextView t = getView().findViewById(R.id.player_overlay_title);
                android.widget.TextView m = getView().findViewById(R.id.player_overlay_metadata);
                if (t != null) t.setText(video.getTitleFull() != null ? video.getTitleFull() : "");
                if (m != null) m.setText(video.getSecondTitleFull() != null ? video.getSecondTitleFull() : "");
            }
        }
    }

    @Override
    public void showBackground(String url) {
        mBackgroundManager.showBackground(url);
    }

    @Override
    public void showBackgroundColor(int colorResId) {
        mBackgroundManager.showBackgroundColor(colorResId);
    }

    private CharSequence createSubtitle(Video video) {
        CharSequence result = video.getSecondTitleFull();

        if (getContext() != null && video.isLive) {
            result = TextUtils.concat( result, " ", Video.TERTIARY_TEXT_DELIM, " ", Utils.color(getContext().getString(R.string.badge_live), ContextCompat.getColor(getContext(), R.color.red)));
        }

        if (getContext() != null && video.likeCount != null) {
            result = TextUtils.concat(result, " ", Video.TERTIARY_TEXT_DELIM, " ", video.likeCount, Helpers.NON_BREAKING_SPACE, Helpers.THUMB_UP); // color of thumb cannot be changed
        }

        if (getContext() != null && video.dislikeCount != null) {
            result = TextUtils.concat(result, " ", Video.TERTIARY_TEXT_DELIM, " ", video.dislikeCount, Helpers.NON_BREAKING_SPACE, Helpers.THUMB_DOWN); // color of thumb cannot be changed
        }

        if (getContext() != null && video.subscriberCount != null) {
            result = TextUtils.concat(result, " ", Video.TERTIARY_TEXT_DELIM, " ", video.subscriberCount.replace(" ", Helpers.NON_BREAKING_SPACE));
        }

        return result;
    }

    private CharSequence createNextTitle(Video video) {
        CharSequence result = null;

        if (video != null) {
            result = YouTubeHelper.createInfo(video.getTitle(), video.getAuthor());
        }

        return result;
    }

    @Override
    public void loadStoryboard() {
        if (mPlayerGlue.getSeekProvider() instanceof StoryboardSeekDataProvider) {
            ((StoryboardSeekDataProvider) mPlayerGlue.getSeekProvider()).init(getVideo(), mExoPlayerController.getDurationMs());
        }
    }

    @Override
    public void setTitle(String title) {
        mPlayerGlue.setTitle(title);
    }

    @Override
    public void showProgressBar(boolean show) {
        if (getProgressBarManager() == null) {
            return;
        }

        // Fix interrupted progress (by suggestions, etc). The video player can handle these states correctly.
        if (mExoPlayerController.isLoading() || mExoPlayerController.isBuffering()) {
            return;
        }

        if (show) {
            getProgressBarManager().show();
        } else {
            getProgressBarManager().hide();
        }
    }

    @Override
    public void setSeekBarSegments(List<SeekBarSegment> segments) {
        if (mPlayerGlue != null) {
            mPlayerGlue.setSeekBarSegments(segments);
        }
    }

    @Override
    public void updateEndingTime() {
        if (getView() != null) {
            EndingTimeView endingTime = getView().findViewById(R.id.global_ending_time);
            endingTime.update();
        }
    }

    @Override
    public void setChatReceiver(ChatReceiver chatReceiver) {
        if (getView() != null) {
            LiveChatView liveChat = getView().findViewById(R.id.live_chat);
            liveChat.setChatReceiver(chatReceiver);
        }
    }

    // End Ui events

    // Begin Engine Events

    @Override
    public void openSabr(MediaItemFormatInfo formatInfo) {
        mExoPlayerController.openSabr(formatInfo);
    }

    @Override
    public void openDash(MediaItemFormatInfo formatInfo) {
        mExoPlayerController.openDash(formatInfo);
    }

    @Override
    public void openDash(InputStream dashManifest) {
        mExoPlayerController.openDash(dashManifest);
    }

    @Override
    public void openDashUrl(String dashManifestUrl) {
        mExoPlayerController.openDashUrl(dashManifestUrl);
    }

    @Override
    public void openHlsUrl(String hlsPlaylistUrl) {
        mExoPlayerController.openHlsUrl(hlsPlaylistUrl);
    }

    @Override
    public void openUrlList(List<String> urlList) {
        mExoPlayerController.openUrlList(urlList);
    }

    @Override
    public void openMerged(MediaItemFormatInfo formatInfo, String hlsPlaylistUrl) {
        mExoPlayerController.openMerged(formatInfo, hlsPlaylistUrl);
    }

    @Override
    public void openMerged(InputStream dashManifest, String hlsPlaylistUrl) {
        mExoPlayerController.openMerged(dashManifest, hlsPlaylistUrl);
    }

    @Override
    public long getPositionMs() {
        return mExoPlayerController.getPositionMs();
    }

    @Override
    public void setPositionMs(long positionMs) {
        mExoPlayerController.setPositionMs(positionMs);
    }

    @Override
    public long getDurationMs() {
        return mExoPlayerController.getDurationMs();
    }

    @Override
    public void setPlayWhenReady(boolean play) {
        mExoPlayerController.setPlayWhenReady(play);
    }

    @Override
    public boolean getPlayWhenReady() {
        return mExoPlayerController.getPlayWhenReady();
    }

    @Override
    public boolean isPlaying() {
        return mExoPlayerController.isPlaying();
    }

    @Override
    public boolean isLoading() {
        return mExoPlayerController.isLoading();
    }

    @Override
    public List<FormatItem> getVideoFormats() {
        return mExoPlayerController.getVideoFormats();
    }

    @Override
    public List<FormatItem> getAudioFormats() {
        return mExoPlayerController.getAudioFormats();
    }

    @Override
    public List<FormatItem> getSubtitleFormats() {
        return mExoPlayerController.getSubtitleFormats();
    }

    @Override
    public void setFormat(FormatItem formatItem) {
        // Android 4.4 fix for format selection dialog (player destroyed when dialog is focused)
        mExoPlayerController.selectFormat(formatItem);
    }

    @Override
    public FormatItem getVideoFormat() {
        return mExoPlayerController.getVideoFormat();
    }

    @Override
    public FormatItem getAudioFormat() {
        return mExoPlayerController.getAudioFormat();
    }

    @Override
    public FormatItem getSubtitleFormat() {
        return mExoPlayerController.getSubtitleFormat();
    }

    @Override
    public boolean isEngineInitialized() {
        return mPlayer != null;
    }

    @Override
    public void blockEngine(boolean block) {
        mIsEngineBlocked = block;
    }

    @Override
    public boolean isEngineBlocked() {
        return mIsEngineBlocked;
    }

    @Override
    public boolean isInPIPMode() {
        PlaybackActivity playbackActivity = (PlaybackActivity) getActivity();

        if (playbackActivity == null) {
            return false;
        }

        // Old api fix
        return playbackActivity.isInPipMode();
    }

    @Override
    public boolean containsMedia() {
        return mExoPlayerController.containsMedia();
    }

    @Override
    public float getSpeed() {
        return mExoPlayerController.getSpeed();
    }

    @Override
    public void setSpeed(float speed) {
        mExoPlayerController.setSpeed(speed);
        // NOTE: Real speed isn't changed immediately, so use supplied speed data
        setButtonState(R.id.action_video_speed, speed != 1.0f ? PlayerUI.BUTTON_ON : PlayerUI.BUTTON_OFF);
    }

    @Override
    public float getPitch() {
        return mExoPlayerController.getPitch();
    }

    @Override
    public void setPitch(float pitch) {
        mExoPlayerController.setPitch(pitch);
    }

    @Override
    public float getVolume() {
        return mExoPlayerController.getVolume();
    }

    @Override
    public void setVolume(float volume) {
        mExoPlayerController.setVolume(volume);
    }

    @Override
    public int getResizeMode() {
        return getResize();
    }

    @Override
    public void setResizeMode(int mode) {
        setResize(mode);
    }

    @Override
    public void setZoomPercents(int percents) {
        setZoom(percents);
    }

    @Override
    public void setAspectRatio(float ratio) {
        setAspect(ratio);
    }

    @Override
    public void setRotationAngle(int angle) {
        setRotation(angle);
    }

    @Override
    public void setVideoFlipEnabled(boolean enabled) {
        setFlipEnabled(enabled);
    }

    @Override
    public void setVideoGravity(int gravity) {
        setGravity(gravity);
    }

    // End Engine Events

    @Override
    public void onDestroy() {
        super.onDestroy();

        Log.d(TAG, "Destroying PlaybackFragment...");

        // Fix situations when engine didn't properly destroyed.
        // E.g. after closing dialogs.
        releasePlayer();

        if (mPlaybackPresenter.getView() == this) {
            mPlaybackPresenter.onViewDestroyed();
        }
    }

    @Override
    public Video getVideo() {
        if (mExoPlayerController == null) {
            return null;
        }

        return mExoPlayerController.getVideo();
    }

    @Override
    public void finish() {
        LeanbackActivity activity = getLeanbackActivity();

        if (activity != null) {
            activity.finish();
        }
    }

    /**
     * Force finish (PIP etc)
     */
    @Override
    public void finishReally() {
        LeanbackActivity activity = getLeanbackActivity();

        if (activity != null) {
            activity.finishReally();
        }
    }

    @Override
    public boolean isOverlayShown() {
        return isControlsOverlayVisible();
    }

    @Override
    public boolean isSuggestionsShown() {
        return isControlsOverlayVisible() && getPlayerRowIndex() != 0;
    }

    @Override
    public boolean isControlsShown() {
        return isControlsOverlayVisible() && getPlayerRowIndex() == 0;
    }

    @Override
    public void showControlsOverlay(boolean runAnimation) {
        super.showControlsOverlay(mIsUIAnimationsEnabled);
        syncPlayerScrim(true);

        // Do throttle. Called so many times. Rely on boxing because initial state is unknown.
        if (mIsControlsShownPreviously != null && mIsControlsShownPreviously) {
            return;
        }

        updatePlayerBackground();

        if (mPlayerGlue != null) {
            mPlayerGlue.setControlsVisibility(true);
        }

        if (mPlaybackPresenter != null) {
            mPlaybackPresenter.onControlsShown(true);
        }

        mIsControlsShownPreviously = true;
    }

    @Override
    public void hideControlsOverlay(boolean runAnimation) {
        if (mNextVideosMode) {
            // Next-videos row stays until the user presses Up or
            // Back. Auto-hide timers must not kill the mode and
            // dump the user back on the seek bar.
            Log.d(TAG, "RootTubeNext hide ignored");
            return;
        }
        super.hideControlsOverlay(mIsUIAnimationsEnabled);
        syncPlayerScrim(false);

        // Do throttle. Called so many times. Rely on boxing because initial state is unknown.
        if (mIsControlsShownPreviously != null && !mIsControlsShownPreviously) {
            return;
        }

        if (mPlayerGlue != null) {
            mPlayerGlue.setControlsVisibility(false);
        }

        if (mPlaybackPresenter != null) {
            mPlaybackPresenter.onControlsShown(false);
        }

        mIsControlsShownPreviously = false;
    }

    /**
     * RootTube glass scrim: visible exactly while the controls overlay is
     * shown, so the top/bottom edge gradients protect the glass bars and
     * never dim the video during plain watching. Pure presentation; the
     * leanback super still owns the dock fade animation. Null-guarded:
     * show/hide can run before the view exists.
     */
    private void syncPlayerScrim(boolean controlsShown) {
        if (getView() == null) {
            return;
        }
        if (!controlsShown) {
            // Overlay fully hidden: next mode ends, chrome resets so
            // the next Down/Up shows the seek bar first as before.
            mNextVideosMode = false;
            mNextFullSuggestions = false;
        }
        boolean next = controlsShown && mNextVideosMode;
        boolean full = next && mNextFullSuggestions;

        View scrim = getView().findViewById(R.id.player_scrim);
        if (scrim != null) {
            scrim.setVisibility(controlsShown && !next ? View.VISIBLE : View.GONE);
        }
        View titleOverlay = getView().findViewById(R.id.player_title_overlay);
        if (titleOverlay != null) {
            titleOverlay.setVisibility(controlsShown && !next ? View.VISIBLE : View.GONE);
        }
        View controlsOverlay = getView().findViewById(R.id.player_controls_overlay);
        if (controlsOverlay != null) {
            controlsOverlay.setVisibility(controlsShown ? View.VISIBLE : View.GONE);
            if (controlsShown) {
                setupPlayerOverlay(controlsOverlay);
            }
        }
        // Toolbar groups hide in next mode; the recs row stays.
        int toolbarVis = next ? View.GONE : View.VISIBLE;
        int[] toolbarGroups = {R.id.player_toolbar_center,
                R.id.player_toolbar_start, R.id.player_toolbar_end};
        for (int id : toolbarGroups) {
            View group = getView().findViewById(id);
            if (group != null) {
                group.setVisibility(toolbarVis);
            }
        }
        View recsScroll = getView().findViewById(R.id.player_recs_scroll);
        if (recsScroll != null) {
            recsScroll.setVisibility(full ? View.GONE : View.VISIBLE);
            // Peek position under the toolbar normally; in next mode
            // the row rises so the whole card and title are visible
            // at the bottom of the screen.
            if (recsScroll.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                float density = getResources().getDisplayMetrics().density;
                ViewGroup.MarginLayoutParams lp =
                        (ViewGroup.MarginLayoutParams) recsScroll.getLayoutParams();
                int top = (int) ((next && !full ? 348 : 488) * density);
                if (lp.topMargin != top) {
                    lp.topMargin = top;
                    recsScroll.setLayoutParams(lp);
                }
            }
        }
        // The Leanback dock holds the seek row and the suggestion
        // rows. Hide it in next peek mode so no seek bar survives;
        // in full-suggestions mode keep the dock but hide the seek
        // transport row inside it.
        View dock = getView().findViewById(R.id.playback_controls_dock);
        if (dock != null) {
            dock.setVisibility(next && !full ? View.GONE : View.VISIBLE);
        }
        View transportRow = getView().findViewById(R.id.transport_row);
        if (transportRow != null) {
            transportRow.setVisibility(full ? View.GONE : View.VISIBLE);
        }
        updatePlayerBackground();
    }

    private boolean mPlayerOverlaySetup;

    private void setupPlayerOverlay(View overlay) {
        updatePlayPauseIcon(overlay);
        if (mPlayerOverlaySetup) {
            return;
        }
        mPlayerOverlaySetup = true;
        View prev = overlay.findViewById(R.id.player_btn_prev);
        if (prev != null) prev.setOnClickListener(v -> { if (mPlayerGlue != null) mPlayerGlue.previous(); });
        View next = overlay.findViewById(R.id.player_btn_next);
        if (next != null) next.setOnClickListener(v -> { if (mPlayerGlue != null) mPlayerGlue.next(); });
        View playPause = overlay.findViewById(R.id.player_btn_play_pause);
        if (playPause != null) playPause.setOnClickListener(v -> {
            if (mPlayerGlue != null) {
                mPlayerGlue.togglePlayback();
                v.postDelayed(() -> updatePlayPauseIcon(overlay), 300);
            }
        });
        bindPill(overlay, R.id.player_channel_avatar, R.id.action_channel);
        bindPill(overlay, R.id.player_pill_description, R.id.action_info);
        bindPill(overlay, R.id.player_pill_subscribe, R.id.action_subscribe);
        bindPill(overlay, R.id.player_pill_like, R.id.action_thumbs_up);
        bindPill(overlay, R.id.player_pill_dislike, R.id.action_thumbs_down);
        bindPill(overlay, R.id.player_pill_cc, R.id.lb_control_closed_captioning);
        bindPill(overlay, R.id.player_pill_speed, R.id.action_video_speed);
        bindPill(overlay, R.id.player_pill_quality, R.id.lb_control_high_quality);
    }

    private void bindPill(View overlay, int viewId, int actionId) {
        View pill = overlay.findViewById(viewId);
        if (pill != null) {
            pill.setOnClickListener(v -> {
                if (mPlayerGlue != null) mPlayerGlue.performActionById(actionId);
            });
        }
    }

    private void updatePlayPauseIcon(View overlay) {
        android.widget.ImageButton btn = overlay.findViewById(R.id.player_btn_play_pause);
        if (btn != null && mPlayerGlue != null) {
            btn.setImageResource(mPlayerGlue.isPlaying() ? R.drawable.lb_ic_pause : R.drawable.lb_ic_play);
        }
    }

    private String mRecsForVideoId;

    // Recommendations peek row: 256x144dp cards, 10dp gap, real
    // suggestions only. Chapters arrive as their own group and must
    // not fill the next-videos row.
    private void populateRecommendations(VideoGroup group) {
        try {
            if (getView() == null || getContext() == null || group == null || group.getVideos() == null) {
                return;
            }
            if (group.getType() != com.liskovsoft.mediaserviceinterfaces.data.MediaGroup.TYPE_SUGGESTIONS) {
                return;
            }
            android.widget.LinearLayout row = getView().findViewById(R.id.player_recs_row);
            if (row == null) {
                return;
            }
            String videoId = getVideo() != null ? getVideo().videoId : null;
            if (row.getChildCount() > 0 && videoId != null && videoId.equals(mRecsForVideoId)) {
                return;
            }
            mRecsForVideoId = videoId;
            row.removeAllViews();
            float density = getResources().getDisplayMetrics().density;
            int cardW = (int) (256 * density);
            int cardH = (int) (144 * density);
            int gap = (int) (10 * density);
            int count = Math.min(10, group.getVideos().size());
            for (int i = 0; i < count; i++) {
                final Video video = group.getVideos().get(i);
                android.widget.LinearLayout card = new android.widget.LinearLayout(getContext());
                card.setOrientation(android.widget.LinearLayout.VERTICAL);
                android.widget.LinearLayout.LayoutParams lp =
                        new android.widget.LinearLayout.LayoutParams(cardW, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.setMarginEnd(gap);
                card.setLayoutParams(lp);
                card.setFocusable(true);
                card.setFocusableInTouchMode(true);
                card.setBackgroundResource(R.drawable.roottube_rec_card);
                // Foreground ring: background ring hides behind the thumb.
                if (android.os.Build.VERSION.SDK_INT >= 23) {
                    card.setForeground(getContext().getDrawable(R.drawable.roottube_rec_card));
                }
                android.widget.ImageView thumb = new android.widget.ImageView(getContext());
                thumb.setLayoutParams(new android.widget.LinearLayout.LayoutParams(cardW, cardH));
                thumb.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
                if (video.getCardImageUrl() != null) {
                    com.bumptech.glide.Glide.with(getContext()).load(video.getCardImageUrl())
                            .placeholder(R.drawable.card_placeholder)
                            .override(512, 288).centerCrop().into(thumb);
                }
                card.addView(thumb);
                android.widget.TextView title = new android.widget.TextView(getContext());
                title.setText(video.getTitle());
                title.setTextColor(0xFFFFFFFF);
                title.setTextSize(13);
                title.setMaxLines(2);
                title.setEllipsize(android.text.TextUtils.TruncateAt.END);
                title.setShadowLayer(3f, 1f, 1f, 0xCC000000);
                card.addView(title);
                card.setOnClickListener(v -> mPlaybackPresenter.onSuggestionItemClicked(video));
                card.setOnLongClickListener(v -> {
                    mPlaybackPresenter.onSuggestionItemLongClicked(video);
                    return true;
                });
                row.addView(card);
            }
        } catch (Exception ignored) {
        }
    }

    /**
     * Show controls or suggestions: depending what has been shown last.
     */
    @Override
    public void showOverlay(boolean show) {
        if (forbidShowOverlay(show)) {
            return;
        }

        if (show) {
            showControlsOverlay(true);
        } else {
            hideControlsOverlay(true);
        }
    }

    @Override
    public void showSuggestions(boolean show) {
        if (forbidShowOverlay(show)) {
            return;
        }

        showOverlay(show);

        if (show && !isSuggestionsShown() && !isSuggestionsEmpty()) {
            setPlayerRowIndex(1);
        }
    }

    /**
     * The same as {@link #showOverlay(boolean)} but scrolls from suggestions to controls if needed.
     */
    @Override
    public void showControls(boolean show) {
        if (forbidShowOverlay(show)) {
            return;
        }

        showOverlay(show);

        setPlayerRowIndex(0);
    }

    @Override
    public int getButtonState(int buttonId) {
        if (mPlayerGlue == null) {
            return -1;
        }

        return mPlayerGlue.getButtonState(buttonId);
    }

    @Override
    public void setButtonState(int buttonId, int buttonState) {
        if (mPlayerGlue != null) {
            mPlayerGlue.setButtonState(buttonId, buttonState);
        }
    }

    @Override
    public void setChannelIcon(String iconUrl) {
        if (mPlayerGlue != null) {
            mPlayerGlue.setChannelIcon(iconUrl);
        }
        if (iconUrl != null && getView() != null && getContext() != null) {
            android.widget.ImageButton avatar = getView().findViewById(R.id.player_channel_avatar);
            if (avatar != null) {
                avatar.setPadding(0, 0, 0, 0);
                com.bumptech.glide.Glide.with(getContext()).load(iconUrl).circleCrop().into(avatar);
            }
        }
    }

    @Override
    public void setSeekPreviewTitle(String title) {
        if (mPlayerGlue != null) {
            mPlayerGlue.setSeekPreviewTitle(title); // seeking ui
            // NOTE: setBody re-renders ui on change
            //mPlayerGlue.setBody(title); // full ui
        }
    }

    @Override
    public void setNextTitle(Video nextVideo) {
        if (mPlayerGlue != null) {
            mPlayerGlue.setNextTitle(createNextTitle(nextVideo));
        }
    }

    @Override
    public void showDebugInfo(boolean show) {
        createDebugManager();
        if (mDebugInfoManager != null) {
            mDebugInfoManager.show(show);
        }
    }

    @Override
    public void showSubtitles(boolean show) {
        createSubtitleManager();
        if (mSubtitleManager != null) {
            mSubtitleManager.show(show);
        }
    }

    public boolean isDebugInfoShown() {
        createDebugManager();
        return mDebugInfoManager != null && mDebugInfoManager.isShown();
    }

    @Override
    public void updateSuggestions(VideoGroup group) {
        if (mRowsAdapter == null) {
            Log.e(TAG, "Related videos row not initialized yet.");
            return;
        }

        if (group == null || group.isEmpty()) {
            Log.e(TAG, "Suggestions row is empty!");
            return;
        }

        populateRecommendations(group);

        if (group.getAction() == VideoGroup.ACTION_SYNC) {
            VideoGroupObjectAdapter adapter = mVideoGroupAdapters.get(group.getId());
            if (adapter != null) {
                adapter.sync(group);
            }
            return;
        } else if (group.getAction() == VideoGroup.ACTION_REPLACE) {
            VideoGroupObjectAdapter adapter = mVideoGroupAdapters.get(group.getId());
            if (adapter != null) {
                adapter.clear();
                adapter.add(group);
                return;
            }
        }

        VideoGroupObjectAdapter existingAdapter = GridFragmentHelper.findRelatedAdapter(mVideoGroupAdapters, group, this::freeze);

        if (existingAdapter == null) {
            HeaderItem rowHeader = new HeaderItem(group.getTitle());
            int videoGroupId = group.getId(); // Create unique int from category.

            VideoGroupObjectAdapter videoGroupAdapter = new VideoGroupObjectAdapter(group, group.isShorts() ? mShortsPresenter : mCardPresenter);

            mVideoGroupAdapters.put(videoGroupId, videoGroupAdapter);

            ListRow row = new ListRow(rowHeader, videoGroupAdapter);

            int newPosition = group.getPosition() + SUGGESTIONS_START_INDEX;
            if (group.getPosition() == -1 || newPosition > mRowsAdapter.size()) {
                mRowsAdapter.add(row);
            } else {
                mRowsAdapter.add(newPosition, row);
            }
        } else {
            Log.d(TAG, "Continue row %s %s", group.getTitle(), System.currentTimeMillis());

            freeze(true);

            existingAdapter.add(group); // continue

            freeze(false);
        }
    }

    @Override
    public void removeSuggestions(VideoGroup group) {
        if (group == null) {
            return;
        }

        VideoGroupObjectAdapter adapter = mVideoGroupAdapters.get(group.getId());

        if (adapter != null) {
            adapter.remove(group);

            if (adapter.isEmpty()) {
                int position = getSuggestionsIndex(group);
                if (position != -1) {
                    mVideoGroupAdapters.remove(group.getId());
                    mRowsAdapter.removeItems(position + SUGGESTIONS_START_INDEX, 1);
                }
            }
        }
    }

    @Override
    public int getSuggestionsIndex(VideoGroup group) {
        if (mRowsAdapter == null) {
            Log.e(TAG, "Related videos row not initialized yet.");
            return -1;
        }

        VideoGroupObjectAdapter existingAdapter = mVideoGroupAdapters.get(group.getId());

        int index = getRowAdapterIndex(existingAdapter);

        return index != -1 ? index - SUGGESTIONS_START_INDEX : -1;
    }

    private int getRowAdapterIndex(VideoGroupObjectAdapter adapter) {
        int index = -1;

        for (int i = 0; i < mRowsAdapter.size(); i++) {
            Object row = mRowsAdapter.get(i);

            if (row instanceof ListRow) {
                ObjectAdapter current = ((ListRow) row).getAdapter();

                if (current == adapter) {
                    index = mRowsAdapter.indexOf(row);
                    break;
                }
            }
        }

        return index;
    }

    @Override
    public VideoGroup getSuggestionsByIndex(int rowIndex) {
        if (getVideo() == null || !getVideo().hasVideo()) {
            return null;
        }

        // NOTE: skip first row. It's PlaybackControlsRow
        int realIndex = rowIndex + SUGGESTIONS_START_INDEX;
        Object row = mRowsAdapter != null && mRowsAdapter.size() > realIndex ? mRowsAdapter.get(realIndex) : null;

        VideoGroup result = null;

        if (row instanceof ListRow) {
            VideoGroupObjectAdapter adapter = (VideoGroupObjectAdapter) ((ListRow) row).getAdapter();
            result = VideoGroup.from(adapter.getAll());
        }

        return result;
    }

    @Override
    public void focusSuggestedItem(int index) {
        if (mRowsSupportFragment != null) {
            ViewHolder vh = mRowsSupportFragment.getRowViewHolder(SUGGESTIONS_START_INDEX);
            // Skip PlaybackRowPresenter.ViewHolder
            if (vh instanceof ListRowPresenter.ViewHolder) {
                ((ListRowPresenter.ViewHolder) vh).getGridView().setSelectedPosition(index);
            }
        }
    }

    @Override
    public void focusSuggestedItem(Video video) {
        if (mPendingFocus != null || video == null || video.getGroup() == null) {
            return;
        }

        mPendingFocus = video;

        focusPendingSuggestedItem(null);
    }

    private void focusPendingSuggestedItem(ViewHolder holder) {
        if (mPendingFocus == null || mPendingFocus.getGroup() == null || mRowsSupportFragment == null) {
            return;
        }

        VideoGroupObjectAdapter existingAdapter = mVideoGroupAdapters.get(mPendingFocus.getGroup().getId());

        if (existingAdapter == null) {
            mPendingFocus = null; // probably a leftover from the previous player instance
            return;
        }

        ViewHolder rowViewHolder;

        if (holder != null && holder.getRow() instanceof ListRow && ((ListRow) holder.getRow()).getAdapter() == existingAdapter) {
            rowViewHolder = holder;
        } else {
            int rowIndex = getRowAdapterIndex(existingAdapter);
            rowViewHolder = mRowsSupportFragment.getRowViewHolder(rowIndex);
        }

        // Skip PlaybackRowPresenter.ViewHolder
        if (rowViewHolder instanceof ListRowPresenter.ViewHolder) {
            int index = existingAdapter.indexOf(mPendingFocus);
            ((ListRowPresenter.ViewHolder) rowViewHolder).getGridView().setSelectedPosition(index);
            mPendingFocus = null;
        }
    }

    @Override
    public void resetSuggestedPosition() {
        setPlayerRowIndex(0);
    }

    @Override
    public void clearSuggestions() {
        if (mRowsAdapter != null && mRowsAdapter.size() > 1) {
            mRowsAdapter.removeItems(SUGGESTIONS_START_INDEX, mRowsAdapter.size() - 1);
        }

        mVideoGroupAdapters.clear();
        mPendingFocus = null;
    }

    @Override
    public boolean isSuggestionsEmpty() {
        // Ignore first row. It's player controls row.
        return mRowsAdapter == null || mRowsAdapter.size() <= SUGGESTIONS_START_INDEX;
    }

    /**
     * Disable scrolling on partially updated rows. This prevent controls from misbehaving.
     */
    private void freeze(boolean freeze) {
        // Disable scrolling on partially updated rows. This prevent controls from misbehaving.
        if (mRowPresenter != null && mRowsSupportFragment != null) {
            ViewHolder vh = mRowsSupportFragment.getRowViewHolder(mRowsSupportFragment.getSelectedPosition());
            // Skip PlaybackRowPresenter.ViewHolder
            if (vh instanceof ListRowPresenter.ViewHolder) {
                mRowPresenter.freeze(vh, freeze);
            }
        }
    }

    /* End PlayerController */

    private LeanbackActivity getLeanbackActivity() {
        return (LeanbackActivity) getActivity();
    }

    /**
     * Simply recreates exoplayer objects (silently) if prev track (current from this perspective) isn't empty<br/>
     * Fixes video artifacts when switching to the next video.<br/>
     * Also could help with memory leaks(??)<br/>
     * Without this also you'll have problems with track quality switching(??).
     */
    @Override
    public void resetPlayerState() {
        mExoPlayerController.resetPlayerState();
        // Hide last frame of the previous video
        showBackgroundColor(R.color.player_background);
        setChatReceiver(null);
        setSeekBarSegments(null);
        setSeekPreviewTitle(null);
    }

    @Override
    public boolean isEmbed() {
        return false;
    }

    /**
     * PIP mode fix
     */
    private void showHideWidgets(boolean show) {
        View root = getView();

        if (root != null) {
            View overlay = root.findViewById(R.id.player_overlay_wrapper);

            if (overlay != null) {
                overlay.setVisibility(show ? View.VISIBLE : View.GONE);
            }

            View liveChat = root.findViewById(R.id.live_chat_wrapper);

            if (liveChat != null) {
                liveChat.setVisibility(show ? View.VISIBLE : View.GONE);
            }
        }
    }

    /**
     * UI couldn't be properly displayed in PIP mode<br/>
     * Also UI may auto hide if user holds seek (< or > buttons).
     */
    private boolean forbidShowOverlay(boolean show) {
        boolean showUiInPip = show && isInPIPMode();
        boolean hideUiSeeking = !show && mPlayerGlue != null && mPlayerGlue.isSeeking();
        return showUiInPip || hideUiSeeking;
    }

    private MainUIData getMainUIData() {
        return MainUIData.instance(getContext());
    }

    private PlayerData getPlayerData() {
        return PlayerData.instance(getContext());
    }

    private PlayerTweaksData getPlayerTweaksData() {
        return PlayerTweaksData.instance(getContext());
    }
}

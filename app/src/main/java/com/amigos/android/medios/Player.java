package com.amigos.android.medios;

import android.content.ComponentName;
import android.content.Intent;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.HapticFeedbackConstants;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.media3.common.MediaItem;
import androidx.media3.common.util.Util;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;

import com.bumptech.glide.Glide;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

/** The now playing screen: a remote control for {@link PlaybackService}. */
public class Player extends AppCompatActivity implements View.OnClickListener, View.OnLongClickListener, View.OnTouchListener {
    /** The song to start with. Without it, this is the first one of the list in the data URI. */
    static final String EXTRA_SONG_ID = "songId";
    /** Whether to play the list in random order, starting with any of the songs. */
    static final String EXTRA_SHUFFLE = "shuffle";
    private static final String STATE_PLAY_REQUESTED = "playRequested";
    private static final long LOADING_SIGN_DELAY_MS = 500;

    private ListenableFuture<MediaController> controllerFuture;
    // Null until connected to PlaybackService
    private MediaController controller;
    // True until the songs picked in a list have been handed to PlaybackService
    private boolean playRequested;
    private String shownMediaId;

    SeekBar sb;
    private View loadingSign;
    private boolean isLoading;
    private final Runnable showLoadingSign = () -> loadingSign.setVisibility(View.VISIBLE);
    ImageButton btPlay, btNxt, btPv;
    private ImageButton btShuffle, btRepeat;
    ImageView sImage;
    TextView timer1, timer2;

    private Handler repeatUpdateHandler = new Handler(Looper.getMainLooper());
    private boolean mAutoIncrement = false;
    private boolean mAutoDecrement = false;
    static int REP_DELAY = 50;
    private boolean onLongClickSoNoClick = false;

    /** Refreshes the seek bar and elapsed time on the main thread every half second. */
    private final Runnable updateSeekBar = new Runnable() {
        @Override
        public void run() {
            int currentPosition = (int) controller.getCurrentPosition();
            sb.setProgress(currentPosition);
            timer1.setText(time(currentPosition));
            repeatUpdateHandler.postDelayed(this, 500);
        }
    };

    private final androidx.media3.common.Player.Listener playerListener =
            new androidx.media3.common.Player.Listener() {
        @Override
        public void onEvents(@NonNull androidx.media3.common.Player player,
                @NonNull androidx.media3.common.Player.Events events) {
            showPlaybackState();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player);
        SystemBarInsets.applyAsPadding(findViewById(android.R.id.content));
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        btPlay = (ImageButton) findViewById(R.id.btPlay);
        btNxt = (ImageButton) findViewById(R.id.btNxt);
        btPv = (ImageButton) findViewById(R.id.btPv);
        sImage = (ImageView) findViewById(R.id.songImage);
        btPlay.setOnClickListener(this);
        btNxt.setOnClickListener(this);
        btPv.setOnClickListener(this);
        findViewById(R.id.btBack).setOnClickListener(this);
        findViewById(R.id.btForward).setOnClickListener(this);

        btShuffle = findViewById(R.id.btShuffle);
        btRepeat = findViewById(R.id.btRepeat);
        btShuffle.setOnClickListener(this);
        btRepeat.setOnClickListener(this);

        btNxt.setOnLongClickListener(this);
        btPv.setOnLongClickListener(this);
        btNxt.setOnTouchListener(this);
        btPv.setOnTouchListener(this);

        loadingSign = findViewById(R.id.loadingSign);
        sb = (SeekBar) findViewById(R.id.seekBar);

        timer1 = (TextView) findViewById(R.id.timer1);
        timer2 = (TextView) findViewById(R.id.timer2);

        playRequested = savedInstanceState == null
                ? getIntent().getData() != null
                : savedInstanceState.getBoolean(STATE_PLAY_REQUESTED);

        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {

            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {

            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                if (controller != null) {
                    controller.seekTo(seekBar.getProgress());
                }
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        SessionToken service = new SessionToken(this, new ComponentName(this, PlaybackService.class));
        ListenableFuture<MediaController> connection =
                new MediaController.Builder(this, service).buildAsync();
        controllerFuture = connection;
        connection.addListener(() -> {
            if (connection.isCancelled()) {
                return;
            }
            try {
                onControllerConnected(connection.get());
            } catch (ExecutionException | InterruptedException e) {
                Log.e(Player.class.getSimpleName(), "Could not connect to PlaybackService", e);
                Toast.makeText(this, R.string.playback_error, Toast.LENGTH_SHORT).show();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    @Override
    protected void onStop() {
        // Playback carries on in PlaybackService
        repeatUpdateHandler.removeCallbacksAndMessages(null);
        mAutoIncrement = false;
        mAutoDecrement = false;
        controller = null;
        MediaController.releaseFuture(controllerFuture);
        super.onStop();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_PLAY_REQUESTED, playRequested);
    }

    private void onControllerConnected(MediaController connected) {
        controller = connected;
        if (playRequested) {
            playRequested = false;
            Uri songs = getIntent().getData();
            List<MediaItem> playlist = Playlist.load(this, songs);
            if (playlist.isEmpty()) {
                // The songs were removed just now
                openSongList();
                return;
            }
            boolean shuffle = getIntent().getBooleanExtra(EXTRA_SHUFFLE, false);
            int index = shuffle ? new Random().nextInt(playlist.size())
                    : Playlist.indexOf(playlist,
                            String.valueOf(getIntent().getLongExtra(EXTRA_SONG_ID, -1)));
            LastPlayed.saveList(this, songs);
            controller.setShuffleModeEnabled(shuffle);
            controller.setMediaItems(playlist, Math.max(0, index), 0);
            controller.prepare();
            controller.play();
        } else if (controller.getMediaItemCount() == 0) {
            // The service was stopped, so there is nothing to show here
            openSongList();
            return;
        }
        controller.addListener(playerListener);
        showPlaybackState();
        repeatUpdateHandler.post(updateSeekBar);
    }

    /** Goes back to the song list, which is missing if this was opened from the notification. */
    private void openSongList() {
        if (isTaskRoot()) {
            startActivity(new Intent(this, MainActivity.class));
        }
        finish();
    }

    // Functionality of Back button on Action Bar
    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {
            case android.R.id.home:
                openSongList();
                return true;
            default:
                return super.onOptionsItemSelected(item);
        }
    }

    private boolean isPlayingOrBuffering() {
        int state = controller.getPlaybackState();
        return controller.getPlayWhenReady()
                && state != androidx.media3.common.Player.STATE_IDLE
                && state != androidx.media3.common.Player.STATE_ENDED;
    }

    /** Shows that the song is loading, but not if that only takes a moment. */
    private void setLoading(boolean loading) {
        if (loading == isLoading) {
            return;
        }
        isLoading = loading;
        loadingSign.removeCallbacks(showLoadingSign);
        if (loading) {
            loadingSign.postDelayed(showLoadingSign, LOADING_SIGN_DELAY_MS);
        } else {
            loadingSign.setVisibility(View.INVISIBLE);
        }
    }

    private static int getNextRepeatMode(int mode) {
        switch (mode) {
            case androidx.media3.common.Player.REPEAT_MODE_ALL:
                return androidx.media3.common.Player.REPEAT_MODE_ONE;
            case androidx.media3.common.Player.REPEAT_MODE_ONE:
                return androidx.media3.common.Player.REPEAT_MODE_OFF;
            default:
                return androidx.media3.common.Player.REPEAT_MODE_ALL;
        }
    }

    private void showPlayOrder() {
        boolean shuffled = controller.getShuffleModeEnabled();
        btShuffle.setSelected(shuffled);
        btShuffle.setContentDescription(
                getString(shuffled ? R.string.shuffle_on : R.string.shuffle_off));

        int repeatMode = controller.getRepeatMode();
        boolean one = repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE;
        boolean off = repeatMode == androidx.media3.common.Player.REPEAT_MODE_OFF;
        btRepeat.setSelected(!off);
        btRepeat.setImageResource(one ? R.drawable.ic_repeat_one : R.drawable.ic_repeat);
        btRepeat.setContentDescription(getString(off ? R.string.repeat_off
                : one ? R.string.repeat_one : R.string.repeat_all));
    }

    private void showPlaybackState() {
        showPlayOrder();
        btPlay.setImageResource(isPlayingOrBuffering() ? R.drawable.ic_media_pause : R.drawable.ic_media_play);
        setLoading(controller.getPlayWhenReady() && controller.getPlaybackState()
                == androidx.media3.common.Player.STATE_BUFFERING);

        // The duration is unknown until the song has loaded
        int duration = (int) Math.max(0, controller.getDuration());
        sb.setMax(duration);
        timer2.setText(time(duration));

        MediaItem song = controller.getCurrentMediaItem();
        if (song != null && !song.mediaId.equals(shownMediaId)) {
            shownMediaId = song.mediaId;
            setTitle(song.mediaMetadata.title);
            if (Playlist.isFile(song.requestMetadata.mediaUri)) {
                showAlbumArt(song.requestMetadata.mediaUri);
            } else {
                Glide.with(this).load(song.mediaMetadata.artworkUri)
                        .placeholder(R.drawable.defaultalbumart)
                        .error(R.drawable.defaultalbumart)
                        .into(sImage);
            }
        }
    }

    private void showAlbumArt(Uri songUri) {
        // The cover of the previous song may still be loading
        Glide.with(this).clear(sImage);
        byte[] artBytes = null;
        MediaMetadataRetriever mmr = new MediaMetadataRetriever();
        try {
            mmr.setDataSource(songUri.getPath());
            artBytes = mmr.getEmbeddedPicture();
        } catch (RuntimeException e) {
            // Thrown when the file is missing or unreadable. The player reports that error.
            Log.w(Player.class.getSimpleName(), "Could not read album art", e);
        }
        if (artBytes != null) {
            sImage.setImageBitmap(BitmapFactory.decodeByteArray(artBytes, 0, artBytes.length));
        } else {
            sImage.setImageResource(R.drawable.defaultalbumart);
        }
    }

    /**
     * This method to calculate song duration and current position in munite format
     * @param millis takes timeunit in milli second
     * @return ":" seperaterd strings i.e min:sec
     */
    public static String time( int millis ) {
        long minutes = TimeUnit.MILLISECONDS.toMinutes(millis);
        millis -= TimeUnit.MINUTES.toMillis(minutes);
        long seconds = TimeUnit.MILLISECONDS.toSeconds(millis);
        return String.format("%d:%02d",minutes, seconds);
    }


    @Override
    public void onClick(View v) {
        if (controller == null) {
            return;
        }
        int id = v.getId();
        if (id == R.id.btShuffle) {
            controller.setShuffleModeEnabled(!controller.getShuffleModeEnabled());
            return;
        } else if (id == R.id.btRepeat) {
            controller.setRepeatMode(getNextRepeatMode(controller.getRepeatMode()));
            return;
        }
        if (id == R.id.btPlay) {
            if (isPlayingOrBuffering()) {
                controller.pause();
            } else {
                Util.handlePlayButtonAction(controller);
            }
        } else if (id == R.id.btBack) {
            controller.seekBack();
        } else if (id == R.id.btForward) {
            controller.seekForward();
        } else if (id == R.id.btNxt && !onLongClickSoNoClick) {
            controller.seekToNextMediaItem();
        } else if (id == R.id.btPv && !onLongClickSoNoClick) {
            controller.seekToPreviousMediaItem();
        }
        // Needed to load a song after an error; does nothing otherwise
        controller.prepare();
        onLongClickSoNoClick = false;
    }

    @Override
    public boolean onLongClick(View v) {
        int id = v.getId();
        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        if (id == R.id.btNxt) {
            mAutoIncrement = true;
        } else if (id == R.id.btPv) {
            mAutoDecrement = true;
        }
        onLongClickSoNoClick = true;
        repeatUpdateHandler.post(new RptUpdater());
        return false;
    }

    @Override
    public boolean onTouch(View v, MotionEvent event) {
        if ((event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) && mAutoIncrement) {
            mAutoIncrement = false;
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        }
        if ((event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) && mAutoDecrement) {
            mAutoDecrement = false;
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        }
        return false;
    }

    private class RptUpdater implements Runnable {
        public void run() {
            if (controller == null) {
                return;
            }
            if (mAutoIncrement) {
                controller.seekTo(controller.getCurrentPosition() + 750);
                repeatUpdateHandler.postDelayed(new RptUpdater(), REP_DELAY);
            } else if (mAutoDecrement) {
                controller.seekTo(Math.max(0, controller.getCurrentPosition() - 750));
                repeatUpdateHandler.postDelayed(new RptUpdater(), REP_DELAY);
            }
        }
    }
}

package com.aastream;

import android.content.Context;
import android.os.Build;
import android.os.Environment;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ImageButton;

import android.widget.SeekBar;

import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;



import org.videolan.libvlc.LibVLC;
import org.videolan.libvlc.Media;
import org.videolan.libvlc.MediaPlayer;
import org.videolan.libvlc.util.VLCVideoLayout;



import java.io.File;
import java.util.ArrayList;

import java.time.Instant;
import java.time.Duration;

public class CarAppVideoPlayer extends CarAppModule {
	
	private View screen;		

	private MediaPlayer mediaPlayer = null;
	private LibVLC libVLC = null;	
	private Media media = null;	
	private File mediaFile = null;

	private OnPlayerClosed playerClosedCallback = null;

	private Instant lastShowedUI = null;
	private Instant lastSeeked = null;
	private View controlsUI = null;

	private static final int uiTimeoutSeconds = 3;
	private static final int seekCooldown = 3;	
	
	private TextView videoTitle = null;
	private ImageButton togglePlaybackButton = null;	
	private SeekBar seekBar = null;	
	private ImageButton backButton = null;
		
	private AudioManager audioManager;
	private AudioFocusRequest audioFocusRequest;
		
		
	private Boolean audioEnabled;

	public static class VideoMetadata {

		public VideoMetadata(File file, Long milis, String asceptRatio) {
			this.file = file;
			this.milis = milis;
			this.asceptRatio = asceptRatio;	
		}

		public File file;
		public Long milis;
		public String asceptRatio;
	}

	public interface OnPlayerClosed {
		void onPlayerClosed();	
	}

	public CarAppVideoPlayer(Context context, ViewGroup containerRoot, Boolean audioEnabled, OnPlayerClosed playerClosedCallback) {
		super(context, containerRoot);

		this.audioEnabled = audioEnabled;
		this.playerClosedCallback = playerClosedCallback;

		// UI manager thread
		new Thread(() ->{	
			
			if (screen != null) {	
				getMainThreadHandler().post(() -> {
					controlsUI = screen.findViewById(R.id.controls_overlay);					
				});
			
				if (controlsUI == null) {
					Log.e("CarAppVideoPlayer", "Error in controls overlay grab, its null");
				}			
			}

			while (true) {
				try {Thread.sleep(500);} catch (Exception e) {
					Log.e("CarAppVideoPlayer", "Error sleeping in UI thread" + e);
					throw new RuntimeException("Error sleeping in UI thread" + e);
				}
			
				if (screen == null) {
					continue;			
				}
				
				if (lastShowedUI != null ) {
					int controlsState = controlsUI.getVisibility();
					boolean timeoutHasPassed = Instant.now().isAfter(lastShowedUI.plus(Duration.ofSeconds(uiTimeoutSeconds)));
					//Essentailly checks if UI has been showing for more than uiTimeoutSeconds seconds (its 3 rn)

					if (timeoutHasPassed && controlsState == View.VISIBLE) {
						
						getMainThreadHandler().post(() -> {
							controlsUI.setVisibility(View.GONE);
						});
					}
				}
				
				if (seekBar != null && mediaPlayer != null && mediaPlayer.isPlaying()) {
					int currentPercentage = (int) (mediaPlayer.getPosition() * 100);
				
					boolean seekCooldownOver = Instant.now().isAfter(lastSeeked.plus(Duration.ofSeconds(seekCooldown)));
					if (lastSeeked != null && seekCooldownOver) {	
						getMainThreadHandler().post(() -> {
								seekBar.setProgress(currentPercentage, false);
							});
						}
					}					


				
			}
		}).start();		
		
	}

	private void showControls() {
		if (controlsUI == null) { 	
			controlsUI = screen.findViewById(R.id.controls_overlay);
		}		
		
		if (controlsUI == null) { 
			Log.e("CarAppVideoPlayer", "Error in controls overlay grab, its null");
			return;
		}

		controlsUI.setVisibility(View.VISIBLE);		
		lastShowedUI = Instant.now();
	}


	public void playVideo(File videoFile) {
		if (videoFile == null) {
		    Log.e("CarAppVideoPlayer", "Cannot play video: videoFile is null");
		    return;
		}

		if (screen == null && libVLC == null && mediaPlayer == null) {
		    Log.e("CarAppVideoPlayer", "You must call open() first before calling playVideo()");
		    return;
		}

		if (mediaFile == null || !mediaFile.equals(videoFile)) {
		    if (media != null) {
		        Log.d("CarAppVideoPlayer", "Releasing old media");
		        media.release();
		        media = null;
		    }

		    Log.d("CarAppVideoPlayer", "Creating new media object for: " + videoFile.getAbsolutePath());
		    media = new Media(libVLC, videoFile.getAbsolutePath());
		    media.setHWDecoderEnabled(true, false);
		    mediaPlayer.setMedia(media);
			mediaPlayer.setAspectRatio(null);
				
			if (videoTitle != null) {
				videoTitle.setText(videoFile.getName());			
			} 			
			
		    mediaFile = videoFile;
		}

		Log.d("CarAppVideoPlayer", "Playing video");
	
		if (audioEnabled) {
			requestAudioFocus();
		} else {
			mediaPlayer.setVolume(0);		
		}

		mediaPlayer.play();
	}


	public void pauseVideo() {
		if (mediaPlayer != null && mediaPlayer.isPlaying()) {
			Log.d("CarAppVideoPlayer", "Pausing video");
			
			if (audioEnabled) {
				releaseAudioFocus();
			} else {
				mediaPlayer.setVolume(0);
			}
			
			mediaPlayer.pause();

		} else {
			Log.e("CarAppVideoPlayer", "Cannot pause video! Either mediaPlayer is null or isnt playing");
		}
	}

	public void seekVideo(Long milis) {
		if (mediaPlayer != null && mediaPlayer.isSeekable()) {
			Log.d("CarAppVideoPlayer", "Seeking to milis" + milis);
			mediaPlayer.setTime(milis);		
						
		} else {
			Log.e("CarAppVideoPlayer", "Cannot seek video! Either mediaPlayer is null or isnt seekable");
		}
	}

	public Long getMediaLength() {
		return mediaPlayer.getLength();		
	}
	
	public Long getPlaybackTime() {
		return mediaPlayer.getTime();
	}
		


	private boolean requestAudioFocus() {
		if (audioManager == null) {
		    audioManager = (AudioManager) getContext().getSystemService(Context.AUDIO_SERVICE);
		}
	
		if (audioManager == null) {	
			return false;
		}

		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
		    if (audioFocusRequest == null) {
		        AudioAttributes attrs = new AudioAttributes.Builder()
		                .setUsage(AudioAttributes.USAGE_MEDIA)
		                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
		                .build();
		        audioFocusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
		                .setAudioAttributes(attrs)
		                .setOnAudioFocusChangeListener(focus -> {
		                    Log.d("CarAppAudioFocus", "Focus changed: " + focus);
		                    if (focus == AudioManager.AUDIOFOCUS_LOSS || focus == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
		                        pauseVideo();
		                    }
		                })
		                .build();
		    }
		    int res = audioManager.requestAudioFocus(audioFocusRequest);
		    Log.d("CarAppAudioFocus", "Request result: " + res);
		    return res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
		} else {
		    int res = audioManager.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
		    Log.d("CarAppAudioFocus", "Legacy request result: " + res);
		    return res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
		}
	}

	private void releaseAudioFocus() {
		if (audioManager == null) return;
		Log.d("AudioFocus", "Releasing audio focus");
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest != null) {
		    audioManager.abandonAudioFocusRequest(audioFocusRequest);
		} else {
		    audioManager.abandonAudioFocus(null);
		}
	}


	@Override
	public void open() {
		if (screen == null) {
		    Log.d("CarAppVideoPlayer", "Inflating screen");
		    screen = inflateScreen(R.layout.carapp_video_player_screen);
		}

		if (screen == null) {
		    Log.e("CarAppVideoPlayer", "Cannot open video player: screen inflation failed");
		    return;
		}

		if (libVLC == null) {
		    Log.d("CarAppVideoPlayer", "Starting libVLC");
		    ArrayList<String> options = new ArrayList<>();
		    options.add("--vout=android-display");
			
			if (audioEnabled) {
		    	options.add("--aout=android_audiotrack");
			} else {
				options.add("--aout=dummy");
			}
		    libVLC = new LibVLC(getContext(), options);
		}

		if (mediaPlayer == null) {
		    Log.d("CarAppVideoPlayer", "Starting media player");
		    VLCVideoLayout vlcLayout = screen.findViewById(R.id.vlc_video_layout);
		    if (vlcLayout == null) {
		        Log.e("CarAppVideoPlayer", "Cannot attach views: vlc_video_layout not found");
		        return;
		    }
		    mediaPlayer = new MediaPlayer(libVLC);
		    mediaPlayer.attachViews(vlcLayout, null, false, false);
		}
		
		togglePlaybackButton = screen.findViewById(R.id.toggle_playback_button);		


		togglePlaybackButton.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View v) {
				// handle video playing logic	
				if (mediaPlayer == null) {
					Log.e("CarAppMediaPlayer", "The button was clicked even tho the VLC media player was not started yet!");
					return;		
				}				
					
				if (mediaPlayer.isPlaying()) {
					mediaPlayer.pause();
					togglePlaybackButton.setImageResource(android.R.drawable.ic_media_play);
				} else {
					mediaPlayer.play();
					togglePlaybackButton.setImageResource(android.R.drawable.ic_media_pause);
				}
			}
		});
		
		seekBar = screen.findViewById(R.id.video_seek_bar);
		videoTitle = screen.findViewById(R.id.video_title);
		backButton =  screen.findViewById(R.id.back_button);
	

		backButton.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View v) {
				if (playerClosedCallback != null) {
					close();
					playerClosedCallback.onPlayerClosed();		
				}
			}
		});
		//
		
		
		getContainerRoot().setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View v) {
				showControls();
			}
		});

		showControls();
	}
	
	@Override
	public void close() {
		Log.d("CarAppVideoPlayer", "Releasing video player resources");

		if (mediaPlayer != null) {
		    mediaPlayer.setEventListener(null);
		    if (mediaPlayer.isPlaying()) {
		        mediaPlayer.stop();
		    }
		    mediaPlayer.detachViews();
		    mediaPlayer.release();
		    mediaPlayer = null;
		}

		if (media != null) {
		    media.release();
		    media = null;
		}

		if (libVLC != null) {
		    libVLC.release();
		    libVLC = null;
		}

		mediaFile = null;
		screen = null;	
		
		getContainerRoot().removeAllViews();
		getContainerRoot().setOnClickListener(null);
	}



}

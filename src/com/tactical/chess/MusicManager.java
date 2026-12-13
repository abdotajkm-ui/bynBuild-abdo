package com.tactical.chess;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.media.MediaPlayer;
import android.net.Uri;
import android.provider.OpenableColumns;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class MusicManager {

    public static class SongItem {
        public String title;
        public String uriString;

        public SongItem(String title, String uriString) {
            this.title = title;
            this.uriString = uriString;
        }
    }

    public interface OnTrackChangedListener {
        void onTrackChanged(String title, boolean isPlaying);
    }

    private static final String PREFS_NAME = "tactical_chess_music";
    private static final String KEY_PLAYLIST = "playlist_json";

    private final Context context;
    private final List<SongItem> playlist = new ArrayList<SongItem>();
    private MediaPlayer mediaPlayer;
    private int currentIndex = -1;
    private boolean isPlaying = false;
    private OnTrackChangedListener listener;

    public MusicManager(Context context) {
        this.context = context.getApplicationContext();
        loadPlaylist();
    }

    public void setListener(OnTrackChangedListener listener) {
        this.listener = listener;
    }

    public List<SongItem> getPlaylist() {
        return playlist;
    }

    public void addSong(Uri uri) {
        String title = getFileName(uri);
        for (SongItem item : playlist) {
            if (item.uriString.equals(uri.toString())) return;
        }
        playlist.add(new SongItem(title, uri.toString()));
        savePlaylist();
        if (currentIndex == -1) {
            playAt(0);
        }
    }

    public void removeSong(int index) {
        if (index < 0 || index >= playlist.size()) return;
        boolean wasCurrent = (index == currentIndex);
        playlist.remove(index);
        savePlaylist();

        if (playlist.isEmpty()) {
            stop();
            currentIndex = -1;
            notifyListener();
        } else if (wasCurrent) {
            currentIndex = index % playlist.size();
            playAt(currentIndex);
        } else if (index < currentIndex) {
            currentIndex--;
        }
    }

    public void playAt(int index) {
        if (playlist.isEmpty() || index < 0 || index >= playlist.size()) return;
        currentIndex = index;
        SongItem song = playlist.get(index);
        try {
            if (mediaPlayer != null) {
                mediaPlayer.release();
            }
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setDataSource(context, Uri.parse(song.uriString));
            mediaPlayer.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer mp) {
                    next();
                }
            });
            mediaPlayer.prepare();
            mediaPlayer.start();
            isPlaying = true;
            notifyListener();
        } catch (Exception e) {
            isPlaying = false;
            notifyListener();
        }
    }

    public void togglePlayPause() {
        if (playlist.isEmpty()) return;
        if (mediaPlayer == null) {
            playAt(currentIndex >= 0 ? currentIndex : 0);
            return;
        }
        if (mediaPlayer.isPlaying()) {
            mediaPlayer.pause();
            isPlaying = false;
        } else {
            mediaPlayer.start();
            isPlaying = true;
        }
        notifyListener();
    }

    public void next() {
        if (playlist.isEmpty()) return;
        currentIndex = (currentIndex + 1) % playlist.size();
        playAt(currentIndex);
    }

    public void previous() {
        if (playlist.isEmpty()) return;
        currentIndex = (currentIndex - 1 + playlist.size()) % playlist.size();
        playAt(currentIndex);
    }

    public void stop() {
        if (mediaPlayer != null) {
            try { mediaPlayer.stop(); } catch (Exception ignored) {}
            mediaPlayer.release();
            mediaPlayer = null;
        }
        isPlaying = false;
    }

    public String getCurrentTitle() {
        if (currentIndex >= 0 && currentIndex < playlist.size()) {
            return playlist.get(currentIndex).title;
        }
        return "لا توجد أغنية مشغلة";
    }

    public boolean isPlaying() {
        return isPlaying;
    }

    private void notifyListener() {
        if (listener != null) {
            listener.onTrackChanged(getCurrentTitle(), isPlaying);
        }
    }

    private String getFileName(Uri uri) {
        String result = "أغنية مضافة";
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(uri, null, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) result = cursor.getString(idx);
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) cursor.close();
        }
        return result;
    }

    private void savePlaylist() {
        try {
            JSONArray arr = new JSONArray();
            for (SongItem item : playlist) {
                JSONObject obj = new JSONObject();
                obj.put("title", item.title);
                obj.put("uri", item.uriString);
                arr.put(obj);
            }
            SharedPreferences sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            sp.edit().putString(KEY_PLAYLIST, arr.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    private void loadPlaylist() {
        try {
            SharedPreferences sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            String json = sp.getString(KEY_PLAYLIST, "[]");
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                playlist.add(new SongItem(obj.getString("title"), obj.getString("uri")));
            }
        } catch (Exception ignored) {
        }
    }
}

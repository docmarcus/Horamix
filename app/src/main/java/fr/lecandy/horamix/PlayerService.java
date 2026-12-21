package fr.lecandy.horamix;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.AudioManager;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.media.audiofx.LoudnessEnhancer;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.Process;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Le cœur de l'appli : lecture aléatoire, fondus, normalisation, analyse en arrière-plan.
 * Tout se passe sur le fil principal, sauf le parcours du dossier, l'analyse et la lecture des jaquettes.
 */
public class PlayerService extends Service implements MediaPlayer.OnPreparedListener,
        MediaPlayer.OnCompletionListener, MediaPlayer.OnErrorListener {

    static final String A_START = "start";       // réveil de début de plage
    static final String A_END = "end";           // réveil de fin de plage
    static final String A_APPLY = "apply";       // réglages changés / ouverture / redémarrage
    static final String A_TOGGLE = "toggle";     // bouton lecture-pause
    static final String A_NEXT = "next";         // bouton suivant
    static final String A_FOLDER = "folder";     // nouveau dossier choisi
    static final String A_SETTINGS = "settings"; // normalisation ou volume changés

    /** Cible de niveau sonore (dB RMS mesuré par Analyzer). */
    private static final float TARGET_DB = -16f;
    private static final float MAX_CUT_DB = -14f;
    private static final float MAX_BOOST_DB = 9f;
    private static final int NOTIF_ID = 1;

    static volatile PlayerService instance;

    static void send(Context c, String action) {
        Intent i = new Intent(c, PlayerService.class).setAction(action);
        c.startService(i);
    }

    private final Handler h = new Handler(Looper.getMainLooper());
    private MediaPlayer mp;
    private LoudnessEnhancer enhancer;
    private PowerManager.WakeLock wakeLock;

    // État de la session de lecture (lu par l'écran principal)
    volatile boolean session, playing, manual;
    private boolean preparing;
    private List<File> all = new ArrayList<>();
    private String loadedFolder;
    private boolean loading;
    private final List<Runnable> afterLoad = new ArrayList<>();
    private List<File> queue;
    private int qi = -1;
    private int errors;
    File current;
    String title = "", artist = "", album = "";
    Bitmap cover;
    String message;

    // Fondu
    private float fade = 1f;
    private float gainLin = 1f;
    private Runnable fadeStep;

    // Analyse
    volatile boolean analyzing;
    volatile int analyzedCount, analyzeTotal;
    private volatile boolean stopAnalysis;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "horamix:session");
        wakeLock.setReferenceCounted(false);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String a = intent != null && intent.getAction() != null ? intent.getAction() : A_APPLY;
        switch (a) {
            case A_START:
                if (!session) startSession(false);
                else if (!playing) resume();
                else manual = false;
                break;
            case A_END:
                stopSession(true);
                break;
            case A_TOGGLE:
                if (!session) startSession(!Schedule.inWindow(this));
                else if (playing) pause();
                else resume();
                break;
            case A_NEXT:
                if (session) playNext();
                break;
            case A_FOLDER:
                Library.invalidate();
                loadedFolder = null;
                withLibrary(() -> {
                    if (session) {
                        queue = null;
                        playNext();
                    }
                    startAnalysis();
                    stopIfIdle();
                });
                break;
            case A_SETTINGS:
                if (session) {
                    if (Prefs.forceVolume(this)) maxVolume();
                    applyGain();
                }
                withLibrary(() -> {
                    startAnalysis();
                    stopIfIdle();
                });
                break;
            case A_APPLY:
            default:
                boolean in = Schedule.inWindow(this);
                if (in && !session) startSession(false);
                else if (!in && session && !manual) stopSession(true);
                withLibrary(() -> {
                    startAnalysis();
                    stopIfIdle();
                });
                break;
        }
        Schedule.reschedule(this);
        return START_STICKY;
    }

    // ---------------------------------------------------------------- bibliothèque

    /** Charge (hors du fil principal) les morceaux du dossier choisi, puis lance {@code then}. */
    private void withLibrary(Runnable then) {
        String folder = Prefs.folder(this);
        if (folder.equals(loadedFolder) && !loading) {
            then.run();
            return;
        }
        afterLoad.add(then);
        if (loading) return;
        loading = true;
        new Thread(() -> {
            final List<File> l = Library.load(folder);
            h.post(() -> {
                all = l;
                loadedFolder = folder;
                loading = false;
                List<Runnable> todo = new ArrayList<>(afterLoad);
                afterLoad.clear();
                for (Runnable r : todo) r.run();
            });
        }, "horamix-scan").start();
    }

    int total() {
        return all.size();
    }

    int index() {
        return qi + 1;
    }

    // ---------------------------------------------------------------- session

    private void startSession(boolean manualStart) {
        session = true;
        manual = manualStart;
        message = null;
        wakeLock.acquire();
        goForeground();
        if (Prefs.forceVolume(this)) maxVolume();
        fade = Prefs.fade(this) ? 0f : 1f;
        errors = 0;
        withLibrary(() -> {
            if (!session) return;
            if (all.isEmpty()) {
                message = "Aucun morceau dans le dossier";
                finishStop();
                return;
            }
            playNext();
        });
    }

    private void stopSession(boolean withFade) {
        if (!session) return;
        if (withFade && playing && Prefs.fade(this)) {
            fadeTo(0f, Prefs.fadeSeconds(this), this::finishStop);
        } else {
            finishStop();
        }
    }

    private void finishStop() {
        cancelFade();
        if (mp != null) {
            try { mp.reset(); } catch (Throwable ignored) {}
        }
        session = false;
        playing = false;
        manual = false;
        preparing = false;
        current = null;
        cover = null;
        title = artist = album = "";
        if (wakeLock.isHeld()) wakeLock.release();
        if (analyzing) updateNotification();
        stopIfIdle();
    }

    private void stopIfIdle() {
        if (!session && !analyzing && !loading) {
            stopForeground(true);
            stopSelf();
        }
    }

    private void pause() {
        if (mp == null || preparing) return;
        cancelFade();
        fade = 1f;
        applyVolume();
        try { mp.pause(); } catch (Throwable ignored) {}
        playing = false;
        updateNotification();
    }

    private void resume() {
        if (mp == null || preparing || current == null) {
            playNext();
            return;
        }
        try { mp.start(); } catch (Throwable ignored) {}
        playing = true;
        updateNotification();
    }

    private void maxVolume() {
        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
        am.setStreamVolume(AudioManager.STREAM_MUSIC, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC), 0);
    }

    /** Morceau suivant : la liste est mélangée, et chaque morceau passe une fois avant les répétitions. */
    private void playNext() {
        if (all.isEmpty()) {
            finishStop();
            return;
        }
        qi++;
        if (queue == null || qi >= queue.size()) {
            File last = current;
            queue = new ArrayList<>(all);
            Collections.shuffle(queue);
            if (queue.size() > 1 && queue.get(0).equals(last)) Collections.swap(queue, 0, queue.size() - 1);
            qi = 0;
        }
        current = queue.get(qi);
        title = stripExt(current.getName());
        artist = "";
        album = "";
        cover = null;
        loadMeta(current);
        prepare(current);
    }

    private void prepare(File f) {
        if (mp == null) createPlayer();
        try {
            mp.reset();
            mp.setDataSource(f.getAbsolutePath());
            preparing = true;
            playing = false;
            mp.prepareAsync();
        } catch (Throwable t) {
            skipAfterError();
        }
    }

    private void createPlayer() {
        mp = new MediaPlayer();
        mp.setAudioStreamType(AudioManager.STREAM_MUSIC);
        mp.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
        mp.setOnPreparedListener(this);
        mp.setOnCompletionListener(this);
        mp.setOnErrorListener(this);
        try {
            enhancer = new LoudnessEnhancer(mp.getAudioSessionId());
        } catch (Throwable t) {
            enhancer = null;
        }
    }

    private void skipAfterError() {
        preparing = false;
        errors++;
        if (errors > Math.min(all.size(), 20)) {
            message = "Impossible de lire les morceaux";
            finishStop();
            return;
        }
        h.postDelayed(() -> { if (session) playNext(); }, 300);
    }

    @Override
    public void onPrepared(MediaPlayer p) {
        preparing = false;
        if (!session) return;
        errors = 0;
        applyGain();
        p.start();
        playing = true;
        if (fade < 1f && fadeStep == null) fadeTo(1f, Prefs.fadeSeconds(this), null);
        updateNotification();
    }

    @Override
    public void onCompletion(MediaPlayer p) {
        if (session && !preparing) playNext();
    }

    @Override
    public boolean onError(MediaPlayer p, int what, int extra) {
        if (session) skipAfterError();
        return true;
    }

    int position() {
        if (mp == null || preparing || current == null) return -1;
        try { return mp.getCurrentPosition(); } catch (Throwable t) { return -1; }
    }

    int duration() {
        if (mp == null || preparing || current == null) return -1;
        try { return mp.getDuration(); } catch (Throwable t) { return -1; }
    }

    // ---------------------------------------------------------------- volume, fondu, normalisation

    private void applyGain() {
        float db = 0f;
        if (Prefs.normalize(this) && current != null) {
            float m = GainStore.get(this, current);
            if (!Float.isNaN(m)) db = Math.max(MAX_CUT_DB, Math.min(MAX_BOOST_DB, TARGET_DB - m));
        }
        gainLin = db < 0 ? (float) Math.pow(10, db / 20.0) : 1f;
        if (enhancer != null) {
            try {
                if (db > 0.5f) {
                    enhancer.setTargetGain(Math.round(db * 100));
                    enhancer.setEnabled(true);
                } else {
                    enhancer.setEnabled(false);
                }
            } catch (Throwable ignored) {}
        }
        applyVolume();
    }

    private void applyVolume() {
        if (mp == null) return;
        float v = gainLin * fade * fade; // courbe douce pour l'oreille
        try { mp.setVolume(v, v); } catch (Throwable ignored) {}
    }

    private void fadeTo(final float target, int seconds, final Runnable done) {
        cancelFade();
        final float from = fade;
        final long t0 = System.currentTimeMillis();
        final long len = Math.max(1, seconds) * 1000L;
        fadeStep = new Runnable() {
            @Override
            public void run() {
                float t = Math.min(1f, (System.currentTimeMillis() - t0) / (float) len);
                fade = from + (target - from) * t;
                applyVolume();
                if (t < 1f) {
                    h.postDelayed(this, 50);
                } else {
                    fadeStep = null;
                    if (done != null) done.run();
                }
            }
        };
        h.post(fadeStep);
    }

    private void cancelFade() {
        if (fadeStep != null) {
            h.removeCallbacks(fadeStep);
            fadeStep = null;
        }
    }

    // ---------------------------------------------------------------- analyse en arrière-plan

    private void startAnalysis() {
        if (analyzing || !Prefs.normalize(this) || all.isEmpty()) return;
        final List<File> files = new ArrayList<>(all);
        int done = 0;
        for (File f : files) if (GainStore.has(this, f)) done++;
        if (done >= files.size()) return;
        analyzeTotal = files.size();
        analyzedCount = done;
        analyzing = true;
        stopAnalysis = false;
        goForeground();
        new Thread(() -> {
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
            while (!stopAnalysis && Prefs.normalize(this)) {
                File f = nextToAnalyze(files);
                if (f == null) break;
                float db = Analyzer.measure(f);
                GainStore.put(this, f, db);
                analyzedCount++;
            }
            h.post(() -> {
                analyzing = false;
                if (session) updateNotification();
                else stopIfIdle();
            });
        }, "horamix-analyse").start();
    }

    /** Priorité au morceau en cours et au suivant, puis le reste du dossier. */
    private File nextToAnalyze(List<File> files) {
        List<File> q = queue;
        int i = qi;
        if (q != null && i >= 0) {
            for (int k = i; k <= i + 1 && k < q.size(); k++) {
                File f = q.get(k);
                if (!GainStore.has(this, f)) return f;
            }
        }
        for (File f : files) if (!GainStore.has(this, f)) return f;
        return null;
    }

    // ---------------------------------------------------------------- titre, artiste, jaquette

    private void loadMeta(final File f) {
        new Thread(() -> {
            String t = null, ar = null, al = null;
            Bitmap bmp = null;
            MediaMetadataRetriever r = new MediaMetadataRetriever();
            try {
                r.setDataSource(f.getAbsolutePath());
                t = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE);
                ar = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST);
                al = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM);
                byte[] art = r.getEmbeddedPicture();
                if (art != null) bmp = decode(art, null);
            } catch (Throwable ignored) {
            } finally {
                try { r.release(); } catch (Throwable ignored) {}
            }
            if (bmp == null) bmp = folderCover(f.getParentFile());
            final String ft = t, far = ar, fal = al;
            final Bitmap fb = bmp;
            h.post(() -> {
                if (f.equals(current)) {
                    if (ft != null && !ft.trim().isEmpty()) title = ft.trim();
                    artist = far == null ? "" : far.trim();
                    album = fal == null ? "" : fal.trim();
                    cover = fb;
                    updateNotification();
                }
            });
        }, "horamix-meta").start();
    }

    private static Bitmap folderCover(File dir) {
        if (dir == null) return null;
        File[] files = dir.listFiles();
        if (files == null) return null;
        String[] names = {"cover.jpg", "folder.jpg", "front.jpg", "cover.png", "folder.png", "albumart.jpg"};
        for (String n : names) {
            for (File f : files) {
                if (f.getName().equalsIgnoreCase(n)) {
                    Bitmap b = decode(null, f);
                    if (b != null) return b;
                }
            }
        }
        return null;
    }

    /** Décode une image réduite (environ 720 px, la largeur de l'écran) pour ménager la mémoire. */
    private static Bitmap decode(byte[] data, File file) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            if (data != null) BitmapFactory.decodeByteArray(data, 0, data.length, o);
            else BitmapFactory.decodeFile(file.getAbsolutePath(), o);
            int s = 1;
            while (Math.max(o.outWidth, o.outHeight) / (s * 2) >= 720) s *= 2;
            o = new BitmapFactory.Options();
            o.inSampleSize = s;
            return data != null ? BitmapFactory.decodeByteArray(data, 0, data.length, o)
                    : BitmapFactory.decodeFile(file.getAbsolutePath(), o);
        } catch (Throwable t) {
            return null;
        }
    }

    private static String stripExt(String n) {
        int d = n.lastIndexOf('.');
        return d > 0 ? n.substring(0, d) : n;
    }

    // ---------------------------------------------------------------- notification

    private Notification buildNotification() {
        String text;
        if (session && current != null) {
            text = (playing ? "En lecture : " : "En pause : ") + title;
        } else if (analyzing) {
            text = "Analyse du niveau sonore : " + analyzedCount + " sur " + analyzeTotal;
        } else {
            text = "Programmation active";
        }
        Intent open = new Intent(this, MainActivity.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, flags);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            nm.createNotificationChannel(new NotificationChannel("lecture", "Lecture", NotificationManager.IMPORTANCE_LOW));
            b = new Notification.Builder(this, "lecture");
        } else {
            b = new Notification.Builder(this);
        }
        return b.setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("Horamix")
                .setContentText(text)
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
    }

    private void goForeground() {
        startForeground(NOTIF_ID, buildNotification());
    }

    private void updateNotification() {
        if (!session && !analyzing) return;
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.notify(NOTIF_ID, buildNotification());
    }

    @Override
    public void onDestroy() {
        stopAnalysis = true;
        cancelFade();
        if (mp != null) {
            try { mp.release(); } catch (Throwable ignored) {}
            mp = null;
        }
        if (enhancer != null) {
            try { enhancer.release(); } catch (Throwable ignored) {}
            enhancer = null;
        }
        if (wakeLock.isHeld()) wakeLock.release();
        instance = null;
        super.onDestroy();
    }
}

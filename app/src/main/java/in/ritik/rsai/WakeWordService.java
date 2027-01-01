package in.ritik.rsai;

import android.app.*;
import android.content.*;
import android.os.*;
import android.speech.*;
import java.util.*;

public class WakeWordService extends Service implements RecognitionListener {
    private SpeechRecognizer recognizer;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean running = false;
    private boolean paused = false;
    private long lastTrigger = 0L;
    private static final String CHANNEL = "rs_ai_wake_word";
    private static final int NOTIFICATION_ID = 7401;
    private static final String ACTION_PAUSE = "in.ritik.rsai.action.PAUSE_WAKE_WORD";
    private static final String ACTION_RESUME = "in.ritik.rsai.action.RESUME_WAKE_WORD";
    private static final String ACTION_STOP = "in.ritik.rsai.action.STOP_WAKE_WORD";
    private final Runnable restartTask = this::startRecognition;

    @Override public void onCreate() {
        super.onCreate();
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(new NotificationChannel(
                CHANNEL, "RS AI Wake Word", NotificationManager.IMPORTANCE_LOW));
        }
        startForeground(NOTIFICATION_ID, buildNotification());
    }

    private PendingIntent serviceAction(String action, int requestCode) {
        Intent intent = new Intent(this, WakeWordService.class).setAction(action);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getService(this, requestCode, intent, flags);
    }

    private Notification buildNotification() {
        boolean isPaused = paused;
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        builder.setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(isPaused ? "RS AI • Wake Word रुका हुआ है" : "RS AI • Hey RS चालू है")
            .setContentText(isPaused
                ? "माइक्रोफोन सुनना रुका है। Resume दबाकर फिर चालू करें।"
                : "Hey RS सुन रहा है। Pause या Stop चुनें।")
            .setOngoing(true)
            .addAction(new Notification.Action.Builder(
                null, isPaused ? "RESUME" : "PAUSE",
                serviceAction(isPaused ? ACTION_RESUME : ACTION_PAUSE, 7402)).build())
            .addAction(new Notification.Action.Builder(
                null, "STOP",
                serviceAction(ACTION_STOP, 7403)).build());
        return builder.build();
    }

    private void refreshNotification() {
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.notify(NOTIFICATION_ID, buildNotification());
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_PAUSE.equals(action)) {
            paused = true;
            handler.removeCallbacks(restartTask);
            if (recognizer != null) {
                try { recognizer.cancel(); } catch (Exception ignored) {}
            }
            refreshNotification();
            return START_STICKY;
        }
        if (ACTION_RESUME.equals(action)) {
            paused = false;
            refreshNotification();
            startRecognition();
            return START_STICKY;
        }
        if (ACTION_STOP.equals(action)) {
            running = false;
            paused = false;
            handler.removeCallbacksAndMessages(null);
            getSharedPreferences("rs_ai_app_settings", MODE_PRIVATE)
                .edit().putBoolean("wake_word_on", false).apply();
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            getSharedPreferences("rs_ai_app_settings", MODE_PRIVATE)
                .edit().putBoolean("wake_word_on", false).apply();
            stopSelf();
            return START_NOT_STICKY;
        }
        running = true;
        paused = false;
        handler.removeCallbacks(restartTask);
        refreshNotification();
        startRecognition();
        return START_STICKY;
    }

    private void startRecognition() {
        if (!running || paused) return;
        try {
            if (recognizer == null) {
                recognizer = SpeechRecognizer.createSpeechRecognizer(this);
                recognizer.setRecognitionListener(this);
            }
            Intent request = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            request.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            String wakeLanguage = getSharedPreferences("rs_ai_app_settings", MODE_PRIVATE)\n                .getString("speech_language", "hi-IN");\n            request.putExtra(RecognizerIntent.EXTRA_LANGUAGE,\n                "en-IN".equals(wakeLanguage) ? "en-IN" : "hi-IN");
            request.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
            recognizer.startListening(request);
        } catch (Exception e) {
            scheduleRestart();
        }
    }

    private void scheduleRestart() {
        if (running && !paused) {
            handler.removeCallbacks(restartTask);
            handler.postDelayed(restartTask, 1200);
        }
    }

    @Override public void onResults(Bundle results) {
        ArrayList<String> phrases = results == null ? null
            : results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        boolean found = false;
        if (phrases != null) {
            for (String phrase : phrases) {
                String value = phrase.toLowerCase(Locale.ROOT)
                    .replaceAll("[\\s\\p{Punct}\\p{Z}]+", "");
                if (value.contains("heyrs") || value.contains("heyarees")
                    || value.contains("हेआरएस") || value.contains("हेआर")) {
                    found = true;
                    break;
                }
            }
        }

        if (found && System.currentTimeMillis() - lastTrigger > 8000) {
            lastTrigger = System.currentTimeMillis();
            Intent launch = getPackageManager().getLaunchIntentForPackage(getPackageName());
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                launch.putExtra("rs_wake_word_triggered", true);
                handler.removeCallbacks(restartTask);
                running = false;
                if (recognizer != null) {
                    recognizer.destroy();
                    recognizer = null;
                }
                stopSelf();
                startActivity(launch);
                return;
            }
        }
        scheduleRestart();
    }

    @Override public void onError(int error) { scheduleRestart(); }
    @Override public void onReadyForSpeech(Bundle p) {}
    @Override public void onBeginningOfSpeech() {}
    @Override public void onRmsChanged(float r) {}
    @Override public void onBufferReceived(byte[] b) {}
    @Override public void onEndOfSpeech() {}
    @Override public void onPartialResults(Bundle b) {}
    @Override public void onEvent(int e, Bundle b) {}

    @Override public void onDestroy() {
        running = false;
        handler.removeCallbacksAndMessages(null);
        if (recognizer != null) {
            recognizer.destroy();
            recognizer = null;
        }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
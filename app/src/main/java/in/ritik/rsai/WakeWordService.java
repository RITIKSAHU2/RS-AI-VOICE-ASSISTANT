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
    private long lastTrigger = 0L;
    private static final String CHANNEL = "rs_ai_wake_word";
    @Override public void onCreate() {
        super.onCreate();
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(new NotificationChannel(CHANNEL, "RS AI Wake Word", NotificationManager.IMPORTANCE_LOW));
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        Notification notification = builder.setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("RS AI • Hey RS चालू है").setContentText("माइक्रोफोन wake word सुन रहा है। बंद करने के लिए Settings में जाएँ।").setOngoing(true).build();
        if (Build.VERSION.SDK_INT >= 29) startForeground(7401, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE); else startForeground(7401, notification);
    }
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { stopSelf(); return START_NOT_STICKY; }
        running = true; startRecognition(); return START_STICKY;
    }
    private void startRecognition() {
        if (!running) return;
        try {
            if (recognizer == null) { recognizer = SpeechRecognizer.createSpeechRecognizer(this); recognizer.setRecognitionListener(this); }
            Intent request = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            request.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            request.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN");
            request.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
            recognizer.startListening(request);
        } catch (Exception e) { restart(); }
    }
    private void restart() { if (running) handler.postDelayed(this::startRecognition, 1400); }
    @Override public void onResults(Bundle results) {
        ArrayList<String> phrases = results == null ? new ArrayList<>() : results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        boolean found = false;
        if (phrases != null) for (String phrase : phrases) {
            String value = phrase.toLowerCase(Locale.ROOT).replace(" ", "").replace("-", "");
            if (value.contains("heyrs") || value.contains("heyarees") || value.contains("हेआरएस") || value.contains("हेआर")) found = true;
        }
        if (found && System.currentTimeMillis() - lastTrigger > 8000) {
            lastTrigger = System.currentTimeMillis();
            Intent launch = getPackageManager().getLaunchIntentForPackage(getPackageName());
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                launch.putExtra("rs_wake_word_triggered", true);
                stopSelf();
                startActivity(launch);
            }
        }
        restart();
    }
    @Override public void onError(int error) { restart(); }
    @Override public void onReadyForSpeech(Bundle p) {} @Override public void onBeginningOfSpeech() {} @Override public void onRmsChanged(float r) {} @Override public void onBufferReceived(byte[] b) {} @Override public void onEndOfSpeech() { restart(); } @Override public void onPartialResults(Bundle b) {} @Override public void onEvent(int e, Bundle b) {}
    @Override public void onDestroy() { running = false; handler.removeCallbacksAndMessages(null); if (recognizer != null) recognizer.destroy(); recognizer = null; super.onDestroy(); }
    @Override public IBinder onBind(Intent intent) { return null; }
}

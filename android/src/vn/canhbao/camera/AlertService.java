package vn.canhbao.camera;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.location.*;
import android.media.*;
import android.os.*;
import android.speech.tts.TextToSpeech;
import java.util.*;
import org.json.*;

public class AlertService extends Service implements LocationListener {
  private TextToSpeech tts;
  private boolean ttsReady, running;
  private final List<String> waiting = new ArrayList<>();
  private PowerManager.WakeLock lock;
  private ToneGenerator tone;
  private Location prev;
  private Double heading;
  private final Map<Long, long[]> warned = new HashMap<>(); // {lần báo, lần nhắc quá tốc độ}

  @Override public IBinder onBind(Intent i) { return null; }

  @Override public void onCreate() {
    super.onCreate();
    tts = new TextToSpeech(this, status -> {
      if (status != TextToSpeech.SUCCESS) return;
      tts.setLanguage(new Locale("vi", "VN"));
      tts.setAudioAttributes(new AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE).build());
      ttsReady = true;
      for (String s : waiting) speak(s);
      waiting.clear();
    });
    try { tone = new ToneGenerator(AudioManager.STREAM_MUSIC, 90); } catch (RuntimeException e) { tone = null; }
  }

  private void speak(String text) { tts.speak(text, TextToSpeech.QUEUE_ADD, null, "a" + System.nanoTime()); }
  private void say(String text) {
    if (tone != null) tone.startTone(ToneGenerator.TONE_PROP_BEEP, 250);
    if (ttsReady) speak(text); else waiting.add(text);
  }

  @Override public int onStartCommand(Intent intent, int flags, int startId) {
    String action = intent == null ? null : intent.getAction();
    if ("stop".equals(action)) { stopSelf(); MainActivity.close(); return START_NOT_STICKY; }
    if ("say".equals(action)) {
      say(intent.getStringExtra("text"));
      // chỉ đọc thử thì không giữ dịch vụ chạy
      if (!running) new Handler(Looper.getMainLooper()).postDelayed(() -> { if (!running) stopSelf(); }, 8000);
      return START_NOT_STICKY;
    }
    if (running) return START_NOT_STICKY;
    NotificationManager nm = getSystemService(NotificationManager.class);
    nm.createNotificationChannel(new NotificationChannel("run", "Đang theo dõi", NotificationManager.IMPORTANCE_LOW));
    PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
    PendingIntent stop = PendingIntent.getService(this, 1,
        new Intent(this, AlertService.class).setAction("stop"), PendingIntent.FLAG_IMMUTABLE);
    Notification n = new Notification.Builder(this, "run")
        .setSmallIcon(android.R.drawable.ic_menu_mylocation)
        .setContentTitle("M-camera cảnh báo đang chạy").setContentIntent(open).setOngoing(true)
        .addAction(new Notification.Action.Builder(null, "Dừng", stop).build()).build();
    try {
      if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
      else startForeground(1, n);
      getSystemService(LocationManager.class)
          .requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this, Looper.getMainLooper());
    } catch (SecurityException e) { stopSelf(); return START_NOT_STICKY; }
    lock = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "camera:gps");
    lock.acquire();
    running = true;
    return START_NOT_STICKY;
  }

  private List<Geo.Point> points() {
    List<Geo.Point> out = new ArrayList<>();
    try {
      JSONArray a = new JSONArray(getSharedPreferences("data", 0).getString("points", "[]"));
      for (int i = 0; i < a.length(); i++) {
        JSONObject o = a.getJSONObject(i);
        Geo.Point p = new Geo.Point();
        p.id = o.optLong("id"); p.lat = o.getDouble("lat"); p.lng = o.getDouble("lng");
        p.heading = o.isNull("heading") ? null : o.getDouble("heading");
        p.type = o.getString("type"); p.limit = o.optInt("limit");
        out.add(p);
      }
    } catch (JSONException e) { android.util.Log.w("camera", e); }
    return out;
  }

  @Override public void onLocationChanged(Location l) {
    float acc = l.getAccuracy();
    MainActivity.push(l);
    if (acc > 60) return;
    double moved = prev == null ? 0 : prev.distanceTo(l);
    double speed = l.hasSpeed() ? l.getSpeed() * 3.6
        : prev == null ? 0 : moved / Math.max(1, (l.getTime() - prev.getTime()) / 1000.0) * 3.6;
    if (speed > 7) {
      if (l.hasBearing()) heading = (double) l.getBearing();
      else if (moved > 8) heading = Geo.bearing(prev.getLatitude(), prev.getLongitude(), l.getLatitude(), l.getLongitude());
    }
    if (prev == null || moved > 8) prev = l;
    Geo.Group hit = Geo.nextGroup(l.getLatitude(), l.getLongitude(), heading, points(), 500);
    if (hit == null) return;
    long t = l.getTime(), lastT = 0, lastOver = 0;
    for (Geo.Point p : hit.items) {
      long[] w = warned.get(p.id);
      if (w != null) { lastT = Math.max(lastT, w[0]); lastOver = Math.max(lastOver, w[1]); }
    }
    long d = Math.round(hit.d / 10) * 10;
    if (t - lastT > 60000) {
      say(hit.text + " phía trước " + d + " mét." + (hit.limit > 0 ? " Giới hạn " + hit.limit : ""));
      lastT = t;
    } else if (hit.limit > 0 && speed > hit.limit && t - lastOver > 8000) {
      say("Bạn đang chạy quá tốc độ"); lastOver = t;
    }
    for (Geo.Point p : hit.items) warned.put(p.id, new long[] { lastT, lastOver });
  }
  @Override public void onProviderEnabled(String p) {}
  @Override public void onProviderDisabled(String p) { say("Định vị đã bị tắt"); }
  @Override public void onStatusChanged(String p, int s, Bundle b) {}

  @Override public void onDestroy() {
    getSystemService(LocationManager.class).removeUpdates(this);
    if (lock != null && lock.isHeld()) lock.release();
    if (tts != null) tts.shutdown();
    if (tone != null) tone.release();
    super.onDestroy();
  }
}

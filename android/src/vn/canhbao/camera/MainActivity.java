package vn.canhbao.camera;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.location.Location;
import android.net.Uri;
import android.os.*;
import android.webkit.*;
import java.util.Locale;

public class MainActivity extends Activity {
  private static MainActivity current;
  private WebView web;
  private ValueCallback<Uri[]> picker;

  @Override protected void onCreate(Bundle state) {
    super.onCreate(state);
    current = this;
    web = new WebView(this);
    web.getSettings().setJavaScriptEnabled(true);
    web.getSettings().setDomStorageEnabled(true);
    web.addJavascriptInterface(new Bridge(), "Android");
    web.setWebViewClient(new WebViewClient());
    web.setWebChromeClient(new WebChromeClient() {
      @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
        if (picker != null) picker.onReceiveValue(null);
        picker = cb;
        startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("*/*"), 2);
        return true;
      }
    });
    web.setFitsSystemWindows(true);
    setContentView(web);
    web.loadUrl("file:///android_asset/index.html");
  }
  @Override protected void onDestroy() { if (current == this) current = null; super.onDestroy(); }
  @Override protected void onActivityResult(int code, int result, Intent data) {
    if (code != 2 || picker == null) return;
    picker.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result, data));
    picker = null;
  }

  static void close() { if (current != null) current.finishAndRemoveTask(); }
  static void push(Location l) {
    if (current == null) return;
    String js = String.format(Locale.US,
        "window._loc&&_loc({timestamp:%d,coords:{latitude:%.7f,longitude:%.7f,accuracy:%.1f,speed:%s,heading:%s}})",
        l.getTime(), l.getLatitude(), l.getLongitude(), l.getAccuracy(),
        l.hasSpeed() ? String.valueOf(l.getSpeed()) : "null", l.hasBearing() ? String.valueOf(l.getBearing()) : "null");
    current.web.evaluateJavascript(js, null);
  }

  private void startAlerts() {
    if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
      requestPermissions(Build.VERSION.SDK_INT >= 33
          ? new String[] { Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS }
          : new String[] { Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION }, 1);
      return;
    }
    startForegroundService(new Intent(this, AlertService.class));
  }
  @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
    if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) startAlerts();
    else web.evaluateJavascript("window._denied&&_denied({code:1})", null);
  }

  class Bridge {
    @JavascriptInterface public void start() { runOnUiThread(() -> startAlerts()); }
    @JavascriptInterface public void say(String text) {
      runOnUiThread(() -> startService(new Intent(MainActivity.this, AlertService.class).setAction("say").putExtra("text", text)));
    }
    @JavascriptInterface public void setPoints(String json) {
      getSharedPreferences("data", 0).edit().putString("points", json).apply();
    }
  }
}

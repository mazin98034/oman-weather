package com.omanweather.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.RemoteViews;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import java.util.concurrent.TimeUnit;

public class WeatherWidget extends AppWidgetProvider {

  // Every 30 min, only with internet and battery not low. The system batches it, so no extra wake-ups.
  static void schedule(Context c) {
    Constraints k = new Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .setRequiresBatteryNotLow(true).build();
    PeriodicWorkRequest r = new PeriodicWorkRequest.Builder(WeatherWorker.class, 30, TimeUnit.MINUTES)
        .setConstraints(k).build();
    WorkManager.getInstance(c).enqueueUniquePeriodicWork("ow-30", ExistingPeriodicWorkPolicy.KEEP, r);
  }

  static void now(Context c) {
    Constraints k = new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
    WorkManager.getInstance(c).enqueueUniqueWork("ow-now", ExistingWorkPolicy.REPLACE,
        new OneTimeWorkRequest.Builder(WeatherWorker.class).setConstraints(k).build());
  }

  @Override public void onEnabled(Context c) { schedule(c); }

  // No widget on the home screen = no background updates at all.
  @Override public void onDisabled(Context c) { WorkManager.getInstance(c).cancelUniqueWork("ow-30"); }

  @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { schedule(c); render(c); now(c); }

  static int t(float v, boolean f) { return Math.round(f ? v * 9 / 5 + 32 : v); }

  static String[] cond(int c, boolean day, boolean ar) {
    String e, a, en, k = "x";
    if (c == 0) { e = day ? "☀️" : "🌙"; a = "صحو"; en = "Clear"; }
    else if (c <= 2) { e = day ? "⛅" : "☁️"; a = "غائم جزئياً"; en = "Partly cloudy"; }
    else if (c == 3) { e = "☁️"; a = "غائم"; en = "Cloudy"; }
    else if (c <= 48) { e = "🌫️"; a = "ضباب"; en = "Fog"; }
    else if (c <= 57) { e = "🌦️"; a = "رذاذ"; en = "Drizzle"; k = "rain"; }
    else if (c <= 67 || (c >= 80 && c <= 82)) { e = "🌧️"; a = "أمطار"; en = "Rain"; k = "rain"; }
    else if (c >= 95) { e = "⛈️"; a = "عواصف رعدية"; en = "Thunderstorms"; k = "rain"; }
    else { e = "☁️"; a = "غائم"; en = "Cloudy"; }
    return new String[] { e, ar ? a : en, k };
  }

  static void render(Context c) {
    AppWidgetManager m = AppWidgetManager.getInstance(c);
    int[] ids = m.getAppWidgetIds(new ComponentName(c, WeatherWidget.class));
    if (ids.length == 0) return;
    SharedPreferences p = c.getSharedPreferences("ow", 0);
    boolean ar = "ar".equals(p.getString("lang", "ar"));
    boolean f = "F".equals(p.getString("unit", "C"));
    RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
    v.setTextViewText(R.id.city, "📍 " + p.getString("name", ar ? "مسقط" : "Muscat"));
    if (p.contains("temp")) {
      boolean day = p.getBoolean("day", true);
      String[] cd = cond(p.getInt("code", 0), day, ar);
      v.setTextViewText(R.id.icon, cd[0]);
      v.setTextViewText(R.id.temp, t(p.getFloat("temp", 0), f) + "°");
      v.setTextViewText(R.id.desc, cd[1]);
      v.setTextViewText(R.id.range, "↑" + t(p.getFloat("hi", 0), f) + "°  ↓" + t(p.getFloat("lo", 0), f) + "°");
      v.setTextViewText(R.id.feels, (ar ? "المحسوسة " : "Feels ") + t(p.getFloat("feels", p.getFloat("temp", 0)), f) + "°");
      String[] hs = p.getString("hours", "").split(";");
      for (int i = 0; i < 5; i++) {
        int idT = c.getResources().getIdentifier("hr" + (i + 1), "id", c.getPackageName());
        int idE = c.getResources().getIdentifier("he" + (i + 1), "id", c.getPackageName());
        int idV = c.getResources().getIdentifier("ht" + (i + 1), "id", c.getPackageName());
        if (i < hs.length && hs[i].contains("|")) {
          String[] q = hs[i].split("\\|");
          int hr = Integer.parseInt(q[0]);
          String[] c2 = cond(Integer.parseInt(q[1]), "1".equals(q[2]), ar);
          v.setTextViewText(idT, (hr % 12 == 0 ? 12 : hr % 12) + (ar ? (hr < 12 ? "ص" : "م") : (hr < 12 ? "AM" : "PM")));
          v.setTextViewText(idE, c2[0]);
          v.setTextViewText(idV, t(Float.parseFloat(q[3]), f) + "°");
        } else {
          v.setTextViewText(idT, "");
          v.setTextViewText(idE, "");
          v.setTextViewText(idV, "");
        }
      }
      v.setTextViewText(R.id.upd, p.getString("upd", ""));
      v.setInt(R.id.root, "setBackgroundResource",
          cd[2].equals("rain") ? R.drawable.widget_rain : (day ? R.drawable.widget_day : R.drawable.widget_night));
    } else {
      v.setTextViewText(R.id.desc, ar ? "جارٍ التحميل…" : "Loading…");
    }
    v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 0,
        c.getPackageManager().getLaunchIntentForPackage(c.getPackageName()),
        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    m.updateAppWidget(ids, v);
  }
}

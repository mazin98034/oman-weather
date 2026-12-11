package com.omanweather.app;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import org.json.JSONObject;

public class WeatherWorker extends Worker {
  public WeatherWorker(@NonNull Context c, @NonNull WorkerParameters p) { super(c, p); }

  @NonNull @Override public Result doWork() {
    Context c = getApplicationContext();
    SharedPreferences p = c.getSharedPreferences("ow", 0);
    String m = p.getString("model", "best_match");
    try {
      try { load(c, p, m); }
      catch (Exception e) { if (m.equals("best_match")) throw e; load(c, p, "best_match"); }
      return Result.success();
    } catch (Exception e) {
      return getRunAttemptCount() < 3 ? Result.retry() : Result.success();
    }
  }

  private void load(Context c, SharedPreferences p, String model) throws Exception {
      URL u = new URL("https://api.open-meteo.com/v1/forecast?latitude=" + p.getString("lat", "23.588")
          + "&longitude=" + p.getString("lon", "58.383")
          + "&current=temperature_2m,apparent_temperature,weather_code,is_day&hourly=temperature_2m,weather_code,is_day&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=2" + (model.equals("best_match") ? "" : "&models=" + model));
      HttpURLConnection h = (HttpURLConnection) u.openConnection();
      h.setConnectTimeout(10000);
      h.setReadTimeout(10000);
      if (h.getResponseCode() != 200) throw new Exception("http");
      BufferedReader r = new BufferedReader(new InputStreamReader(h.getInputStream(), "UTF-8"));
      StringBuilder s = new StringBuilder();
      String l;
      while ((l = r.readLine()) != null) s.append(l);
      r.close();
      JSONObject j = new JSONObject(s.toString());
      JSONObject cu = j.getJSONObject("current"), d = j.getJSONObject("daily"), hh = j.getJSONObject("hourly");
      org.json.JSONArray ht = hh.getJSONArray("time"), hv = hh.getJSONArray("temperature_2m"),
          hc = hh.getJSONArray("weather_code"), hd = hh.getJSONArray("is_day");
      String nowH = cu.getString("time").substring(0, 13);
      int st = 0;
      while (st < ht.length() && ht.getString(st).substring(0, 13).compareTo(nowH) <= 0) st++;
      StringBuilder hs = new StringBuilder();
      for (int i = st; i < st + 5 && i < ht.length(); i++) {
        hs.append(Integer.parseInt(ht.getString(i).substring(11, 13))).append('|').append(hc.getInt(i)).append('|')
            .append(hd.getInt(i)).append('|').append(Math.round(hv.getDouble(i))).append(';');
      }
      p.edit()
          .putFloat("temp", (float) cu.getDouble("temperature_2m"))
          .putFloat("feels", (float) cu.getDouble("apparent_temperature"))
          .putString("hours", hs.toString())
          .putInt("code", cu.getInt("weather_code"))
          .putBoolean("day", cu.getInt("is_day") == 1)
          .putFloat("hi", (float) d.getJSONArray("temperature_2m_max").getDouble(0))
          .putFloat("lo", (float) d.getJSONArray("temperature_2m_min").getDouble(0))
          .putString("upd", new SimpleDateFormat("HH:mm", Locale.US).format(new Date()))
          .apply();
      WeatherWidget.render(c);
  }
}

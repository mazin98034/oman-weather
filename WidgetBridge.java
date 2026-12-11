package com.omanweather.app;

import android.content.Context;
import android.content.SharedPreferences;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

@CapacitorPlugin(name = "WidgetBridge")
public class WidgetBridge extends Plugin {
  @PluginMethod
  public void save(PluginCall call) {
    Context c = getContext();
    SharedPreferences p = c.getSharedPreferences("ow", 0);
    String la = String.valueOf(call.getDouble("lat", 23.588));
    String lo = String.valueOf(call.getDouble("lon", 58.383));
    String mo = call.getString("model", "best_match");
    boolean moved = !la.equals(p.getString("lat", "")) || !lo.equals(p.getString("lon", "")) || !mo.equals(p.getString("model", "best_match"));
    SharedPreferences.Editor e = p.edit()
        .putString("lat", la).putString("lon", lo)
        .putString("name", call.getString("name", ""))
        .putString("lang", call.getString("lang", "ar"))
        .putString("unit", call.getString("unit", "C"))
        .putString("model", mo);
    if (moved) e.remove("temp");
    e.apply();
    WeatherWidget.render(c);
    if (moved) WeatherWidget.now(c);
    call.resolve();
  }
}

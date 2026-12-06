package com.plantcare.app;

import org.json.JSONException;
import org.json.JSONObject;

/** Device er /status theke asha tothyo. */
public class DeviceStatus {

    public String version = "";          // "threshold" ba "delay"
    public int moisture = 0;
    public int raw = 0;
    public int dry = 4095;
    public int wet = 2055;
    public int battery = 0;
    public double batteryVolt = 0;
    public String mode = "auto";         // "auto", "manual", "schedule"
    public boolean motor = false;
    public boolean warning = false;
    public boolean safetyStop = false;
    public String operator = "";
    public int signal = 0;               // 0 - 4
    public int threshold = 50;
    public int stop = 60;                // threshold version
    public int water = 10;               // delay version
    public int soak = 60;                // delay version
    public int maxrun = 120;
    public int interval = 360;           // minute
    public int duration = 20;            // second
    public long nextSeconds = 0;
    public boolean warnSms = true;
    public String phone = "";
    public String homeWifi = "";
    public boolean homeWifiConnected = false;
    public String ip = "";

    public static DeviceStatus parse(String text) throws JSONException {
        JSONObject j = new JSONObject(text);
        DeviceStatus s = new DeviceStatus();
        s.version = j.optString("version");
        s.moisture = j.optInt("moisture");
        s.raw = j.optInt("raw");
        s.dry = j.optInt("dry", 4095);
        s.wet = j.optInt("wet", 2055);
        s.battery = j.optInt("battery");
        s.batteryVolt = j.optDouble("batteryVolt", 0);
        s.mode = j.optString("mode", "auto");
        s.motor = j.optBoolean("motor");
        s.warning = j.optBoolean("warning");
        s.safetyStop = j.optBoolean("safetyStop");
        s.operator = j.optString("operator");
        s.signal = j.optInt("signal");
        s.threshold = j.optInt("threshold", 50);
        s.stop = j.optInt("stop", 60);
        s.water = j.optInt("water", 10);
        s.soak = j.optInt("soak", 60);
        s.maxrun = j.optInt("maxrun", 120);
        s.interval = j.optInt("interval", 360);
        s.duration = j.optInt("duration", 20);
        s.nextSeconds = j.optLong("nextSeconds");
        s.warnSms = j.optBoolean("warnSms", true);
        s.phone = j.optString("phone");
        s.homeWifi = j.optString("homeWifi");
        s.homeWifiConnected = j.optBoolean("homeWifiConnected");
        s.ip = j.optString("ip");
        return s;
    }
}

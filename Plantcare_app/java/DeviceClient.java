package com.plantcare.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.wifi.WifiNetworkSpecifier;
import android.os.Handler;
import android.os.Looper;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Device (ESP32) er shathe jukto howa ar kotha bola.
 * Proti 1.5 second e /status ane; kichu bodlale listener ke janay (main thread e).
 */
public class DeviceClient {

    public interface Listener {
        void onChanged();
    }

    private static final String SEND_FAILED = "ডিভাইসে পাঠানো যায়নি। আবার চেষ্টা করুন।";

    // screen e dekhanor tothyo (shudhu main thread theke bodlay)
    public DeviceStatus status;
    public boolean connected = false;       // shesh onurodh e device uttor diyeche ki na
    public String message = "";
    public Boolean motorWanted = null;      // button chapar por device er uttor ashar age

    private final SharedPreferences prefs;
    private final ConnectivityManager connectivity;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    private volatile String host;
    private volatile boolean useHotspot;
    private volatile Network network;
    private String ssid;
    private String password;
    private ConnectivityManager.NetworkCallback networkCallback;
    private boolean polling = false;
    private boolean statusInFlight = false;

    public DeviceClient(Context context, Listener listener) {
        this.listener = listener;
        prefs = context.getSharedPreferences("plantcare", Context.MODE_PRIVATE);
        connectivity = context.getSystemService(ConnectivityManager.class);
        host = prefs.getString("host", "");
        ssid = prefs.getString("ssid", "");
        password = prefs.getString("password", "");
        useHotspot = prefs.getBoolean("hotspot", false);
        if (hasDevice() && useHotspot) joinHotspot();
    }

    public boolean hasDevice() {
        return !host.isEmpty();
    }

    public String getAddress() {
        return host;
    }

    // ---------------- jukto howa ----------------

    /** QR er lekha: WIFI:T:WPA;S:PlantCare;P:plantcare123;;   Thik hole true. */
    public boolean onQrScanned(String text) {
        Matcher name = Pattern.compile("S:([^;]*)").matcher(text);
        Matcher pass = Pattern.compile("P:([^;]*)").matcher(text);
        if (!text.startsWith("WIFI:") || !name.find() || name.group(1).isEmpty()) {
            message = "এটি PlantCare-এর QR কোড নয়।";
            listener.onChanged();
            return false;
        }
        ssid = name.group(1);
        password = pass.find() ? pass.group(1) : "";
        host = "192.168.4.1";
        useHotspot = true;
        saveConnection();
        message = "";
        joinHotspot();
        return true;
    }

    /** Thikana hate likhe (phone age thekei oi WiFi te ache). */
    public boolean connectManually(String address) {
        String clean = address.trim().replace("http://", "");
        while (clean.endsWith("/")) clean = clean.substring(0, clean.length() - 1);
        if (clean.isEmpty()) return false;
        leaveHotspot();
        host = clean;
        useHotspot = false;
        saveConnection();
        message = "";
        return true;
    }

    public void forgetDevice() {
        leaveHotspot();
        host = "";
        useHotspot = false;
        saveConnection();
        status = null;
        connected = false;
        message = "";
        motorWanted = null;
    }

    public void retry() {
        if (useHotspot) joinHotspot();
    }

    private void saveConnection() {
        prefs.edit()
                .putString("host", host)
                .putString("ssid", ssid)
                .putString("password", password)
                .putBoolean("hotspot", useHotspot)
                .apply();
    }

    /** Device er hotspot e jukto howa (Android nije ekbar onumoti chay). */
    private void joinHotspot() {
        leaveHotspot();
        if (ssid.isEmpty()) return;

        WifiNetworkSpecifier.Builder specifier = new WifiNetworkSpecifier.Builder().setSsid(ssid);
        if (!password.isEmpty()) specifier.setWpa2Passphrase(password);

        NetworkRequest request = new NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .setNetworkSpecifier(specifier.build())
                .build();

        networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(Network available) {
                network = available;
                main.post(() -> {
                    message = "";
                    listener.onChanged();
                });
            }

            @Override
            public void onLost(Network lost) {
                network = null;
            }

            @Override
            public void onUnavailable() {
                main.post(() -> {
                    message = "ডিভাইসের WiFi পাওয়া যায়নি। ডিভাইস চালু আছে কি না দেখুন।";
                    listener.onChanged();
                });
            }
        };
        try {
            connectivity.requestNetwork(request, networkCallback);
        } catch (RuntimeException e) {
            networkCallback = null;
            message = "WiFi-তে যুক্ত হওয়া যায়নি।";
        }
    }

    private void leaveHotspot() {
        if (networkCallback != null) {
            try {
                connectivity.unregisterNetworkCallback(networkCallback);
            } catch (RuntimeException ignored) {
            }
        }
        networkCallback = null;
        network = null;
    }

    // ---------------- bar bar /status ana ----------------

    private final Runnable pollTask = new Runnable() {
        @Override
        public void run() {
            if (!polling) return;
            if (hasDevice() && !statusInFlight) {
                statusInFlight = true;
                request("/status", false);
            }
            main.postDelayed(this, 1500);
        }
    };

    public void start() {
        if (polling) return;
        polling = true;
        main.post(pollTask);
    }

    public void stop() {
        polling = false;
        main.removeCallbacks(pollTask);
    }

    public void destroy() {
        stop();
        leaveHotspot();
        io.shutdownNow();
    }

    // ---------------- device ke kichu bola ----------------

    public void setMode(String mode) {
        if (status != null) {                       // screen e shathe shathe dekhano
            status.mode = mode;
            status.motor = false;
        }
        motorWanted = null;
        request("/mode?set=" + mode, true);
    }

    public void setMotor(final boolean on) {
        motorWanted = on;
        request("/motor?set=" + (on ? "on" : "off"), true);
        main.postDelayed(() -> {
            if (motorWanted != null && motorWanted == on) {
                motorWanted = null;
                listener.onChanged();
            }
        }, 10000);
    }

    public void saveSetting(String key, String value) {
        request("/settings?" + key + "=" + encode(value), true);
    }

    public void setHomeWifi(String name, String wifiPassword) {
        request("/wifi?name=" + encode(name) + "&password=" + encode(wifiPassword), true);
    }

    private static String encode(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8");
        } catch (Exception e) {
            return value;
        }
    }

    // ---------------- http ----------------

    private static class Result {
        boolean reached = false;        // device uttor diyeche
        boolean ok = false;             // uttor 200
        DeviceStatus status = null;
    }

    /** Background thread e onurodh pathay, uttor main thread e boshay. */
    private void request(final String path, final boolean isCommand) {
        io.execute(() -> {
            final Result result = fetch(path);
            main.post(() -> {
                if (!isCommand) statusInFlight = false;
                if (!hasDevice()) return;           // er moddhe device bhule jawa hoyeche
                connected = result.reached;
                if (result.status != null) {
                    status = result.status;
                    if (motorWanted != null && motorWanted == status.motor) motorWanted = null;
                }
                if (isCommand) {
                    message = result.ok ? "" : SEND_FAILED;
                    if (!result.ok) motorWanted = null;
                }
                listener.onChanged();
            });
        });
    }

    private Result fetch(String path) {
        Result result = new Result();
        HttpURLConnection connection = null;
        try {
            Network wifi = network;
            boolean hotspot = useHotspot;
            if (hotspot && wifi == null) return result;

            URL url = new URL("http://" + host + path);
            connection = (HttpURLConnection) (hotspot ? wifi.openConnection(url) : url.openConnection());
            connection.setConnectTimeout(3000);
            connection.setReadTimeout(7000);        // SMS pathanor somoy device kichu khon thame

            int code = connection.getResponseCode();
            result.reached = true;
            boolean success = code >= 200 && code < 300;
            String body = readAll(success ? connection.getInputStream() : connection.getErrorStream());
            if (success) {
                result.status = DeviceStatus.parse(body);
                result.ok = true;
            }
        } catch (Exception ignored) {
            // device pawa jay ni: reached = false thake
        } finally {
            if (connection != null) connection.disconnect();
        }
        return result;
    }

    private static String readAll(InputStream in) throws Exception {
        if (in == null) return "";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[1024];
        int count;
        while ((count = in.read(buffer)) > 0) out.write(buffer, 0, count);
        in.close();
        return out.toString("UTF-8");
    }
}

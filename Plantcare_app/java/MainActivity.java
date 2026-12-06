package com.plantcare.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import com.google.zxing.BarcodeFormat;
import com.journeyapps.barcodescanner.BarcodeView;
import com.journeyapps.barcodescanner.DefaultDecoderFactory;

import java.util.Collections;
import java.util.Locale;

/**
 * Ektai Activity, charta screen: shongjog (QR), home, settings, WiFi.
 * Device theke notun tothyo ele render() shob lekha / rong notun kore boshay.
 */
public class MainActivity extends Activity {

    private static final int SCREEN_CONNECT = 0;
    private static final int SCREEN_HOME = 1;
    private static final int SCREEN_SETTINGS = 2;
    private static final int SCREEN_WIFI = 3;
    private static final int REQUEST_CAMERA = 1;

    private static final int NAVY = 0xFF0F2A4A;
    private static final int BLUE = 0xFF1B62D6;
    private static final int MUTED = 0xFF4B6584;
    private static final int SOFT = 0xFFDCEAFB;
    private static final int LINE = 0xFFE6EEF8;
    private static final int GREEN = 0xFF1E8E5A;
    private static final int GREEN_DARK = 0xFF17693F;
    private static final int GREEN_SOFT = 0xFFE1F5EA;
    private static final int AMBER = 0xFF8A4500;
    private static final int AMBER_SOFT = 0xFFFFF1DC;
    private static final int RED = 0xFFB42318;
    private static final int BLUE_DARK = 0xFF174EA6;
    private static final String BN_DIGITS = "০১২৩৪৫৬৭৮৯";

    private DeviceClient device;
    private View[] screens;
    private int screen = -1;
    private boolean rendering = false;      // render() er somoy Switch er listener jate kaj na kore
    private boolean wifiSent = false;

    // shongjog
    private BarcodeView barcodeView;
    private Button btnCamera;
    private TextView txtConnectMessage;

    // home
    private TextView txtConnection, txtHomeMessage, txtSafety, txtMoisture, txtPill;
    private TextView txtBattery, txtOperator, txtMotor;
    private TextView segAuto, segManual, segSchedule;
    private TextView txtAutoInfo, txtAutoChip, txtWarning, txtHours, txtSeconds, txtNext;
    private View panelAuto, panelManual, panelSchedule;
    private Button btnRetry, btnMotor;
    private PotView potView;
    private SignalView signalView;

    // settings
    private TextView txtSettingsMessage;
    private TextView valThreshold, valStop, valWater, valSoak, valMaxrun, valPhone, valWifi;
    private TextView valBattery, valVersion, valAddress;
    private Switch swWarn;
    private TextView sensorDialogText;      // sensor er dialog khola thakle

    // wifi
    private TextView txtWifiCurrent, txtWifiSent, txtWifiNew;
    private View panelWifiNew;
    private EditText edtWifiName, edtWifiPassword;

    // =====================================================================
    //  Activity
    // =====================================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        device = new DeviceClient(this, this::render);
        screens = new View[]{
                findViewById(R.id.screenConnect), findViewById(R.id.screenHome),
                findViewById(R.id.screenSettings), findViewById(R.id.screenWifi)
        };

        bindConnect();
        bindHome();
        bindSettings();
        bindWifi();
        show(device.hasDevice() ? SCREEN_HOME : SCREEN_CONNECT);
    }

    @Override
    protected void onStart() {
        super.onStart();
        device.start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateCamera();
    }

    @Override
    protected void onPause() {
        barcodeView.pause();
        super.onPause();
    }

    @Override
    protected void onStop() {
        device.stop();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        device.destroy();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (screen == SCREEN_WIFI) show(SCREEN_SETTINGS);
        else if (screen == SCREEN_SETTINGS) show(SCREEN_HOME);
        else super.onBackPressed();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        updateCamera();
    }

    private void show(int newScreen) {
        screen = newScreen;
        for (int i = 0; i < screens.length; i++) screens[i].setVisibility(i == newScreen ? View.VISIBLE : View.GONE);
        updateCamera();
        render();
    }

    // =====================================================================
    //  1. Shongjog
    // =====================================================================

    private void bindConnect() {
        barcodeView = findViewById(R.id.barcodeView);
        btnCamera = findViewById(R.id.btnCamera);
        txtConnectMessage = findViewById(R.id.txtConnectMessage);
        findViewById(R.id.cameraBox).setClipToOutline(true);

        barcodeView.setDecoderFactory(new DefaultDecoderFactory(Collections.singletonList(BarcodeFormat.QR_CODE)));
        barcodeView.decodeContinuous(result -> {
            if (screen != SCREEN_CONNECT || result.getText() == null) return;
            if (device.onQrScanned(result.getText())) show(SCREEN_HOME);
        });

        btnCamera.setOnClickListener(v -> requestPermissions(new String[]{Manifest.permission.CAMERA}, REQUEST_CAMERA));
        findViewById(R.id.btnManual).setOnClickListener(v -> inputDialog(
                "ডিভাইসের ঠিকানা",
                "আগে ফোনের WiFi সেটিংস থেকে ডিভাইসের WiFi-তে (PlantCare) যুক্ত হোন, তারপর এই ঠিকানা দিন।",
                "192.168.4.1", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI,
                text -> {
                    if (device.connectManually(text)) show(SCREEN_HOME);
                }));
    }

    /** Camera shudhu shongjog screen e, onumoti thakle chole. */
    private void updateCamera() {
        boolean granted = checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
        boolean scanning = granted && screen == SCREEN_CONNECT;
        btnCamera.setVisibility(granted ? View.GONE : View.VISIBLE);
        barcodeView.setVisibility(scanning ? View.VISIBLE : View.GONE);
        if (scanning) barcodeView.resume();
        else barcodeView.pause();
    }

    // =====================================================================
    //  2. Home
    // =====================================================================

    private void bindHome() {
        txtConnection = findViewById(R.id.txtConnection);
        txtHomeMessage = findViewById(R.id.txtHomeMessage);
        txtSafety = findViewById(R.id.txtSafety);
        txtMoisture = findViewById(R.id.txtMoisture);
        txtPill = findViewById(R.id.txtPill);
        txtBattery = findViewById(R.id.txtBattery);
        txtOperator = findViewById(R.id.txtOperator);
        txtMotor = findViewById(R.id.txtMotor);
        segAuto = findViewById(R.id.segAuto);
        segManual = findViewById(R.id.segManual);
        segSchedule = findViewById(R.id.segSchedule);
        txtAutoInfo = findViewById(R.id.txtAutoInfo);
        txtAutoChip = findViewById(R.id.txtAutoChip);
        txtWarning = findViewById(R.id.txtWarning);
        txtHours = findViewById(R.id.txtHours);
        txtSeconds = findViewById(R.id.txtSeconds);
        txtNext = findViewById(R.id.txtNext);
        panelAuto = findViewById(R.id.panelAuto);
        panelManual = findViewById(R.id.panelManual);
        panelSchedule = findViewById(R.id.panelSchedule);
        btnRetry = findViewById(R.id.btnRetry);
        btnMotor = findViewById(R.id.btnMotor);
        potView = findViewById(R.id.potView);
        signalView = findViewById(R.id.signalView);

        findViewById(R.id.btnSettings).setOnClickListener(v -> show(SCREEN_SETTINGS));
        findViewById(R.id.btnAutoSettings).setOnClickListener(v -> show(SCREEN_SETTINGS));
        btnRetry.setOnClickListener(v -> device.retry());

        segAuto.setOnClickListener(v -> changeMode("auto"));
        segManual.setOnClickListener(v -> changeMode("manual"));
        segSchedule.setOnClickListener(v -> changeMode("schedule"));

        btnMotor.setOnClickListener(v -> {
            device.setMotor(!motorOn());
            render();
        });

        findViewById(R.id.btnHoursMinus).setOnClickListener(v -> changeHours(-1));
        findViewById(R.id.btnHoursPlus).setOnClickListener(v -> changeHours(1));
        findViewById(R.id.btnSecondsMinus).setOnClickListener(v -> changeSeconds(-5));
        findViewById(R.id.btnSecondsPlus).setOnClickListener(v -> changeSeconds(5));
    }

    private boolean motorOn() {
        if (device.motorWanted != null) return device.motorWanted;
        return device.status != null && device.status.motor;
    }

    private void changeMode(String mode) {
        if (device.status != null && mode.equals(device.status.mode)) return;
        device.setMode(mode);
        render();
    }

    private void changeHours(int delta) {
        DeviceStatus s = device.status;
        if (s == null) return;
        int hours = clamp((s.interval + 30) / 60 + delta, 1, 48);
        s.interval = hours * 60;                    // screen e shathe shathe dekhano
        device.saveSetting("interval", String.valueOf(s.interval));
        render();
    }

    private void changeSeconds(int delta) {
        DeviceStatus s = device.status;
        if (s == null) return;
        s.duration = clamp(s.duration + delta, 5, s.maxrun);
        device.saveSetting("duration", String.valueOf(s.duration));
        render();
    }

    // =====================================================================
    //  3. Settings (row gulo ekhan theke toiri hoy)
    // =====================================================================

    private void bindSettings() {
        txtSettingsMessage = findViewById(R.id.txtSettingsMessage);
        findViewById(R.id.btnSettingsBack).setOnClickListener(v -> show(SCREEN_HOME));
        LinearLayout list = findViewById(R.id.settingsList);

        LinearLayout water = addGroup(list, "পানি দেওয়া");
        valThreshold = addRow(water, "পানি শুরুর সীমা", () -> numberDialog("threshold", "পানি শুরুর সীমা (%)",
                "আর্দ্রতা এর নিচে নামলে পানি দেওয়া শুরু হবে। ৫ থেকে ৯০।", 5, 90));
        valStop = addRow(water, "পানি থামার সীমা", () -> numberDialog("stop", "পানি থামার সীমা (%)",
                "অটো মোডে আর্দ্রতা এতে উঠলে মোটর বন্ধ হবে। শুরুর সীমার চেয়ে বেশি হতে হবে।", 10, 100));
        valWater = addRow(water, "প্রতিবার পানির সময়", () -> numberDialog("water", "প্রতিবার পানির সময় (সেকেন্ড)",
                "অটো মোডে একবারে কত সেকেন্ড পানি দেবে।", 1, 600));
        valSoak = addRow(water, "আবার মাপার আগে অপেক্ষা", () -> numberDialog("soak", "অপেক্ষার সময় (সেকেন্ড)",
                "পানি মাটিতে মিশতে সময় লাগে। ৫ থেকে ৩৬০০।", 5, 3600));
        valMaxrun = addRow(water, "মোটর একটানা সর্বোচ্চ", () -> numberDialog("maxrun", "মোটরের সর্বোচ্চ সময় (সেকেন্ড)",
                "নিরাপত্তার জন্য এর বেশি একটানা চলবে না। ৫ থেকে ৬০০।", 5, 600));

        LinearLayout sms = addGroup(list, "SMS");
        valPhone = addRow(sms, "যে নম্বরে SMS যাবে", () -> inputDialog("SMS-এর নম্বর",
                "এই নম্বরে সতর্কবার্তা যাবে, আর শুধু এই নম্বরের ON / OFF মানা হবে। যেমন +8801XXXXXXXXX",
                device.status != null ? device.status.phone : "", InputType.TYPE_CLASS_PHONE,
                text -> {
                    if (text.length() >= 10) device.saveSetting("phone", text);
                }));
        TextView warnValue = addRow(sms, "আর্দ্রতা কমলে সতর্কবার্তা", null);
        swWarn = new Switch(this);
        ((LinearLayout) warnValue.getParent()).addView(swWarn);
        swWarn.setOnCheckedChangeListener((button, checked) -> {
            if (!rendering) device.saveSetting("warnsms", checked ? "on" : "off");
        });

        LinearLayout connection = addGroup(list, "সংযোগ");
        valWifi = addRow(connection, "WiFi", () -> {
            edtWifiName.setText(device.status != null ? device.status.homeWifi : "");
            edtWifiPassword.setText("");
            wifiSent = false;
            show(SCREEN_WIFI);
        });
        addRow(connection, "অন্য ডিভাইসে যুক্ত হোন", () -> new AlertDialog.Builder(this)
                .setTitle("অন্য ডিভাইসে যুক্ত হবেন?")
                .setMessage("এই ডিভাইসের সংযোগ মুছে যাবে। আবার যুক্ত হতে QR স্ক্যান করতে হবে।")
                .setPositiveButton("হ্যাঁ", (dialog, which) -> {
                    device.forgetDevice();
                    show(SCREEN_CONNECT);
                })
                .setNegativeButton("না", null)
                .show());

        LinearLayout deviceGroup = addGroup(list, "ডিভাইস");
        addRow(deviceGroup, "সেন্সর মিলিয়ে নেওয়া", this::sensorDialog).setText("শুকনো ও ভেজা মান");
        valBattery = addRow(deviceGroup, "ব্যাটারি", null);
        valVersion = addRow(deviceGroup, "কোডের সংস্করণ", null);
        valAddress = addRow(deviceGroup, "ঠিকানা", null);
    }

    private LinearLayout addGroup(LinearLayout list, String title) {
        TextView heading = text(title, 13, MUTED, true);
        LinearLayout.LayoutParams headingParams = wrap();
        headingParams.setMargins(dp(6), dp(16), 0, dp(6));
        list.addView(heading, headingParams);

        GradientDrawable divider = new GradientDrawable();
        divider.setColor(LINE);
        divider.setSize(1, dp(1));

        LinearLayout group = new LinearLayout(this);
        group.setOrientation(LinearLayout.VERTICAL);
        group.setBackgroundResource(R.drawable.bg_r16);
        group.setClipToOutline(true);
        group.setDividerDrawable(divider);
        group.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);
        list.addView(group, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return group;
    }

    /** Ekta row jog kore; dan pasher man er TextView ferot dey. */
    private TextView addRow(LinearLayout group, String label, Runnable onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(54));
        row.setPadding(dp(16), dp(6), dp(16), dp(6));

        row.addView(text(label, 15, NAVY, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView value = text("", 14, MUTED, false);
        value.setGravity(Gravity.END);
        row.addView(value, wrap());

        if (onClick != null) {
            TextView arrow = text("›", 20, MUTED, false);
            LinearLayout.LayoutParams arrowParams = wrap();
            arrowParams.setMarginStart(dp(8));
            row.addView(arrow, arrowParams);
            row.setOnClickListener(v -> onClick.run());
        }
        group.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return value;
    }

    private void numberDialog(String key, String title, String hint, int min, int max) {
        DeviceStatus s = device.status != null ? device.status : new DeviceStatus();
        int current;
        switch (key) {
            case "threshold": current = s.threshold; break;
            case "stop": current = s.stop; break;
            case "water": current = s.water; break;
            case "soak": current = s.soak; break;
            default: current = s.maxrun; break;
        }
        inputDialog(title, hint, String.valueOf(current), InputType.TYPE_CLASS_NUMBER, text -> {
            try {
                device.saveSetting(key, String.valueOf(clamp(Integer.parseInt(text), min, max)));
            } catch (NumberFormatException ignored) {
                // shonkha na hole kichu hobe na
            }
        });
    }

    /** Shukna matite / panite sensor rekhe button chaple shotangsho thik hoy. */
    private void sensorDialog() {
        LinearLayout box = dialogBox();
        box.addView(text("সেন্সর একবার একদম শুকনো মাটিতে, আরেকবার পানিতে রেখে নিচের বোতাম চাপুন। তাহলে শতাংশ ঠিক দেখাবে।", 14, MUTED, false));
        sensorDialogText = text("", 16, NAVY, true);
        LinearLayout.LayoutParams valueParams = wrap();
        valueParams.topMargin = dp(12);
        box.addView(sensorDialogText, valueParams);

        box.addView(dialogButton("এখন মাটি শুকনো", () -> {
            if (device.status != null) device.saveSetting("dry", String.valueOf(device.status.raw));
        }));
        box.addView(dialogButton("এখন সেন্সর পানিতে", () -> {
            if (device.status != null) device.saveSetting("wet", String.valueOf(device.status.raw));
        }));

        new AlertDialog.Builder(this)
                .setTitle("সেন্সর মিলিয়ে নেওয়া")
                .setView(box)
                .setPositiveButton("শেষ", null)
                .setOnDismissListener(dialog -> sensorDialogText = null)
                .show();
        render();
    }

    // =====================================================================
    //  4. WiFi
    // =====================================================================

    private void bindWifi() {
        txtWifiCurrent = findViewById(R.id.txtWifiCurrent);
        txtWifiSent = findViewById(R.id.txtWifiSent);
        txtWifiNew = findViewById(R.id.txtWifiNew);
        panelWifiNew = findViewById(R.id.panelWifiNew);
        edtWifiName = findViewById(R.id.edtWifiName);
        edtWifiPassword = findViewById(R.id.edtWifiPassword);

        findViewById(R.id.btnWifiBack).setOnClickListener(v -> show(SCREEN_SETTINGS));
        findViewById(R.id.btnWifiJoin).setOnClickListener(v -> {
            String name = edtWifiName.getText().toString().trim();
            if (name.isEmpty()) return;
            device.setHomeWifi(name, edtWifiPassword.getText().toString());
            wifiSent = true;
            render();
        });
        findViewById(R.id.btnUseAddress).setOnClickListener(v -> {
            if (device.status != null && device.connectManually(device.status.ip)) show(SCREEN_HOME);
        });
    }

    // =====================================================================
    //  Shob screen er lekha / rong notun kore boshano
    // =====================================================================

    private void render() {
        if (txtConnection == null) return;          // onCreate shesh howar age
        rendering = true;

        DeviceStatus s = device.status != null ? device.status : new DeviceStatus();
        boolean motorOn = motorOn();
        boolean delayVersion = "delay".equals(s.version);

        // shongjog
        setNotice(txtConnectMessage, device.message);

        // home
        txtConnection.setText(device.connected ? "●  ডিভাইস যুক্ত আছে" : "●  যুক্ত হওয়ার চেষ্টা চলছে…");
        txtConnection.setTextColor(device.connected ? GREEN_DARK : AMBER);
        setNotice(txtHomeMessage, device.message);
        btnRetry.setVisibility(!device.connected && device.status == null ? View.VISIBLE : View.GONE);
        txtSafety.setVisibility(s.safetyStop ? View.VISIBLE : View.GONE);

        potView.setState(s.moisture, s.threshold, motorOn);
        txtMoisture.setText(bn(s.moisture) + "%");
        if (motorOn) setPill("পানি দেওয়া হচ্ছে", SOFT, BLUE_DARK);
        else if (s.moisture < s.threshold) setPill("পানি দরকার", AMBER_SOFT, AMBER);
        else setPill("ভালো আছে", GREEN_SOFT, GREEN_DARK);

        txtBattery.setText(bn(s.battery) + "%");
        txtOperator.setText(s.operator.isEmpty() ? "নেই" : s.operator);
        signalView.setBars(s.signal);
        txtMotor.setText(motorOn ? "চালু" : "বন্ধ");

        setSegment(segAuto, "auto".equals(s.mode));
        setSegment(segManual, "manual".equals(s.mode));
        setSegment(segSchedule, "schedule".equals(s.mode));
        panelAuto.setVisibility("auto".equals(s.mode) ? View.VISIBLE : View.GONE);
        panelManual.setVisibility("manual".equals(s.mode) ? View.VISIBLE : View.GONE);
        panelSchedule.setVisibility("schedule".equals(s.mode) ? View.VISIBLE : View.GONE);

        txtAutoInfo.setText("আর্দ্রতা " + bn(s.threshold) + "%-এর নিচে নামলে মোটর চালু হবে। আপনাকে কিছু করতে হবে না।");
        txtAutoChip.setText("শুরুর সীমা " + bn(s.threshold) + "%");

        txtWarning.setVisibility(s.warning && !motorOn ? View.VISIBLE : View.GONE);
        btnMotor.setText(motorOn ? "বন্ধ করুন" : "পানি দিন");
        btnMotor.setBackgroundTintList(ColorStateList.valueOf(motorOn ? RED : BLUE));

        txtHours.setText(bn(clamp((s.interval + 30) / 60, 1, 48)));
        txtSeconds.setText(bn(s.duration));
        txtNext.setText("পরের পানি: " + nextWateringText(s.nextSeconds));

        // settings
        setNotice(txtSettingsMessage, device.message);
        valThreshold.setText(bn(s.threshold) + "%");
        valStop.setText(bn(s.stop) + "%");
        valWater.setText(bn(s.water) + " সেকেন্ড");
        valSoak.setText(bn(s.soak) + " সেকেন্ড");
        valMaxrun.setText(bn(s.maxrun) + " সেকেন্ড");
        rowOf(valStop).setVisibility(delayVersion ? View.GONE : View.VISIBLE);
        rowOf(valWater).setVisibility(delayVersion ? View.VISIBLE : View.GONE);
        rowOf(valSoak).setVisibility(delayVersion ? View.VISIBLE : View.GONE);
        valPhone.setText(s.phone.isEmpty() ? "দেওয়া নেই" : s.phone);
        swWarn.setChecked(s.warnSms);
        valWifi.setText(s.homeWifiConnected ? s.homeWifi : "ডিভাইসের নিজস্ব");
        valBattery.setText(bn(String.format(Locale.US, "%.1f", s.batteryVolt)) + " ভোল্ট, " + bn(s.battery) + "%");
        valVersion.setText(delayVersion ? "সময় ধরে (Delay)" : "সীমা ধরে (Threshold)");
        valAddress.setText(device.getAddress());
        if (sensorDialogText != null) {
            sensorDialogText.setText("সেন্সরের এখনকার মান: " + bn(s.raw) + "\nশুকনো: " + bn(s.dry) + "   ভেজা: " + bn(s.wet));
        }

        // wifi
        boolean onHomeWifi = s.homeWifiConnected && !s.ip.isEmpty();
        txtWifiCurrent.setText(s.homeWifiConnected ? s.homeWifi : "PlantCare (ডিভাইসের নিজস্ব)");
        panelWifiNew.setVisibility(onHomeWifi ? View.VISIBLE : View.GONE);
        txtWifiNew.setText("ডিভাইস এখন " + s.homeWifi + "-এ যুক্ত। ঠিকানা: " + s.ip);
        txtWifiSent.setVisibility(wifiSent && !onHomeWifi ? View.VISIBLE : View.GONE);

        rendering = false;
    }

    private void setNotice(TextView view, String message) {
        view.setText(message);
        view.setVisibility(message.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void setPill(String label, int background, int color) {
        txtPill.setText(label);
        txtPill.setTextColor(color);
        txtPill.setBackgroundTintList(ColorStateList.valueOf(background));
    }

    private void setSegment(TextView view, boolean selected) {
        view.setBackgroundTintList(ColorStateList.valueOf(selected ? BLUE : Color.TRANSPARENT));
        view.setTextColor(selected ? Color.WHITE : NAVY);
    }

    private static View rowOf(TextView value) {
        return (View) value.getParent();
    }

    // =====================================================================
    //  Choto shahajjokari
    // =====================================================================

    private interface TextHandler {
        void onText(String text);
    }

    /** Ekta lekhar ghor shoho dialog. */
    private void inputDialog(String title, String hint, String initial, int inputType, TextHandler handler) {
        LinearLayout box = dialogBox();
        if (!hint.isEmpty()) box.addView(text(hint, 14, MUTED, false));
        EditText edit = new EditText(this);
        edit.setInputType(inputType);
        edit.setSingleLine(true);
        edit.setText(initial);
        edit.setSelection(initial.length());
        box.addView(edit, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(box)
                .setPositiveButton("সংরক্ষণ করুন", (dialog, which) -> handler.onText(asciiDigits(edit.getText().toString().trim())))
                .setNegativeButton("বাতিল", null)
                .show();
    }

    private LinearLayout dialogBox() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24), dp(8), dp(24), 0);
        return box;
    }

    private Button dialogButton(String label, Runnable onClick) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(15);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setTextColor(Color.WHITE);
        button.setBackgroundResource(R.drawable.bg_r16);
        button.setBackgroundTintList(ColorStateList.valueOf(BLUE));
        button.setStateListAnimator(null);
        button.setOnClickListener(v -> onClick.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
        params.topMargin = dp(10);
        button.setLayoutParams(params);
        return button;
    }

    private TextView text(String value, int sizeSp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        view.setLineSpacing(dp(3), 1f);
        if (bold) view.setTypeface(Typeface.DEFAULT_BOLD);
        return view;
    }

    private static LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    /** Shonkha ke bangla onke dekhano. */
    private static String bn(Object value) {
        StringBuilder out = new StringBuilder();
        for (char c : String.valueOf(value).toCharArray()) {
            out.append(c >= '0' && c <= '9' ? BN_DIGITS.charAt(c - '0') : c);
        }
        return out.toString();
    }

    /** Bangla onke lekha holeo shonkha hishebe pora. */
    private static String asciiDigits(String text) {
        StringBuilder out = new StringBuilder();
        for (char c : text.toCharArray()) {
            int index = BN_DIGITS.indexOf(c);
            out.append(index >= 0 ? (char) ('0' + index) : c);
        }
        return out.toString();
    }

    private static String nextWateringText(long seconds) {
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        if (hours > 0) return bn(hours) + " ঘণ্টা " + bn(minutes) + " মিনিট পর";
        if (minutes > 0) return bn(minutes) + " মিনিট পর";
        return "এক মিনিটের মধ্যে";
    }
}

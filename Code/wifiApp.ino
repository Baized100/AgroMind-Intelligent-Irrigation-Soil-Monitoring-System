// ---------------------------------------------------------------------
//  WiFi: ESP32 nijei hotspot chalu kore (OLED er QR diye app jukto hoy).
//  App chaile ESP32 ke onno WiFi teo jukto korte pare; hotspot chalu thake.
//  App er thikana: hotspot e 192.168.4.1
// ---------------------------------------------------------------------
void wifiSetup() {

  WiFi.mode(homeWifiName.length() > 0 ? WIFI_AP_STA : WIFI_AP);
  WiFi.softAP(wifiHotspotName.c_str(), wifiHotspotPassword.c_str());
  homeWifiConnect();

  server.on("/status",   appStatus);
  server.on("/mode",     appMode);
  server.on("/motor",    appMotor);
  server.on("/settings", appSettings);
  server.on("/wifi",     appWifi);
  server.onNotFound(appNotFound);
  server.begin();

  Serial.println("Hotspot: " + wifiHotspotName + "  IP: " + WiFi.softAPIP().toString());

}

// loop() theke bar bar call hoy
void appServer() {

  server.handleClient();
  homeWifiCheck();

  bool recentRequest = lastAppRequestTimeMs != 0 &&
                       millis() - lastAppRequestTimeMs < (unsigned long)appConnectedTimeoutMs;
  appConnected = recentRequest || WiFi.softAPgetStationNum() > 0;

}

// ---- onno (bashar) WiFi ----
void homeWifiConnect() {

  if (homeWifiName.length() == 0) return;
  WiFi.mode(WIFI_AP_STA);
  WiFi.begin(homeWifiName.c_str(), homeWifiPassword.c_str());
  homeWifiTrying = true;
  homeWifiStartTimeMs = millis();

}

// jukto hote na parle cheshta thamay (hotspot thik rakhte), kichu khon por abar cheshta kore
void homeWifiCheck() {

  if (homeWifiName.length() == 0) return;

  if (WiFi.status() == WL_CONNECTED) {
    homeWifiTrying = false;
    homeWifiStartTimeMs = millis();
    return;
  }

  if (homeWifiTrying) {
    if (millis() - homeWifiStartTimeMs >= (unsigned long)homeWifiConnectTimeoutMs) {
      WiFi.disconnect();
      homeWifiTrying = false;
      homeWifiStartTimeMs = millis();
    }
  }
  else if (millis() - homeWifiStartTimeMs >= (unsigned long)homeWifiRetryIntervalMs) {
    homeWifiConnect();
  }

}

// ---- app er onurodh ----
String modeName() {

  if (wateringMode == AUTO_MODE)   return "auto";
  if (wateringMode == MANUAL_MODE) return "manual";
  return "schedule";

}

String jsonBool(bool value) {
  return value ? "true" : "false";
}

void appError(int code, String text) {
  lastAppRequestTimeMs = millis();
  server.send(code, "application/json", "{\"ok\":false,\"error\":\"" + text + "\"}");
}

void appNotFound() {
  appError(404, "not found");
}

// /status  -> shob tothyo JSON e
void appStatus() {

  lastAppRequestTimeMs = millis();
  bool homeConnected = WiFi.status() == WL_CONNECTED;

  String j = "{\"ok\":true";
  j += ",\"version\":\"delay\"";
  j += ",\"moisture\":"    + String(soilMoisturePercentage);
  j += ",\"raw\":"         + String(soilMoistureRawValue);
  j += ",\"dry\":"         + String(sensorValueWhenDry);
  j += ",\"wet\":"         + String(sensorValueWhenWet);
  j += ",\"battery\":"     + String(batteryPercentage);
  j += ",\"batteryVolt\":" + String(batteryMilliVolts / 1000.0, 1);
  j += ",\"mode\":\""      + modeName() + "\"";
  j += ",\"motor\":"       + jsonBool(relayCurrentState);
  j += ",\"warning\":"     + jsonBool(lowMoistureWarning);
  j += ",\"safetyStop\":"  + jsonBool(motorSafetyStopped);
  j += ",\"operator\":\""  + simOperatorName + "\"";
  j += ",\"signal\":"      + String(simSignalBars);
  j += ",\"threshold\":"   + String(soilMoisturePercentageThreshold);
  j += ",\"water\":"       + String(wateringDurationSeconds);
  j += ",\"soak\":"        + String(soakWaitSeconds);
  j += ",\"maxrun\":"      + String(maxMotorRunTimeSeconds);
  j += ",\"interval\":"    + String(scheduleIntervalMinutes);
  j += ",\"duration\":"    + String(scheduleWateringDurationSeconds);
  j += ",\"nextSeconds\":" + String(scheduleSecondsLeft());
  j += ",\"warnSms\":"     + jsonBool(sendLowMoistureSms);
  j += ",\"phone\":\""     + receiverPhoneNumber + "\"";
  j += ",\"homeWifi\":\""  + homeWifiName + "\"";
  j += ",\"homeWifiConnected\":" + jsonBool(homeConnected);
  j += ",\"ip\":\""        + (homeConnected ? WiFi.localIP().toString() : String("")) + "\"";
  j += "}";

  server.send(200, "application/json", j);

}

// /mode?set=auto | manual | schedule
void appMode() {

  String value = server.arg("set");
  if      (value == "auto")     changeMode(AUTO_MODE);
  else if (value == "manual")   changeMode(MANUAL_MODE);
  else if (value == "schedule") changeMode(SCHEDULE_MODE);
  else { appError(400, "set=auto|manual|schedule"); return; }
  appStatus();

}

// /motor?set=on | off   (shudhu manual mode e)
void appMotor() {

  String value = server.arg("set");
  if (wateringMode != MANUAL_MODE) { appError(409, "manual mode only"); return; }

  if      (value == "on")  manualCommand = ON;      // kajta manualMode() e hoy
  else if (value == "off") manualCommand = OFF;
  else { appError(400, "set=on|off"); return; }
  appStatus();

}

// /settings?threshold=50&water=10&soak=60&maxrun=120&interval=360&duration=20&warnsms=on&phone=...
void appSettings() {

  if (server.hasArg("threshold")) soilMoisturePercentageThreshold = constrain(server.arg("threshold").toInt(), 5, 90);
  warningResetPercentage = min(soilMoisturePercentageThreshold + 10, 100);

  if (server.hasArg("maxrun"))   maxMotorRunTimeSeconds          = constrain(server.arg("maxrun").toInt(), 5, 600);
  if (server.hasArg("water"))    wateringDurationSeconds         = constrain(server.arg("water").toInt(), 1, maxMotorRunTimeSeconds);
  if (server.hasArg("soak"))     soakWaitSeconds                 = constrain(server.arg("soak").toInt(), 5, 3600);
  if (server.hasArg("interval")) scheduleIntervalMinutes         = constrain(server.arg("interval").toInt(), 1, 10080);
  if (server.hasArg("duration")) scheduleWateringDurationSeconds = constrain(server.arg("duration").toInt(), 1, maxMotorRunTimeSeconds);
  if (server.hasArg("warnsms"))  sendLowMoistureSms              = server.arg("warnsms") == "on";

  // sensor miliye neya: shukna / veja obosthar raw man
  if (server.hasArg("dry")) sensorValueWhenDry = constrain(server.arg("dry").toInt(), 0, 4095);
  if (server.hasArg("wet")) sensorValueWhenWet = constrain(server.arg("wet").toInt(), 0, 4095);
  if (sensorValueWhenDry == sensorValueWhenWet) sensorValueWhenDry = sensorValueWhenWet + 1;

  if (server.hasArg("phone")) {
    String phone = server.arg("phone");
    phone.trim();                                      // URL e '+' space hoye ashte pare
    if (phone.startsWith("880")) phone = "+" + phone;
    if (phone.length() >= 10) receiverPhoneNumber = phone;
  }

  saveSettings();
  appStatus();

}

// /wifi?name=...&password=...   (name khali dile onno WiFi bhule jabe)
void appWifi() {

  homeWifiName     = server.arg("name");
  homeWifiPassword = server.arg("password");
  saveSettings();
  appStatus();                                         // age uttor, tarpor jukto howar cheshta

  if (homeWifiName.length() > 0) homeWifiConnect();
  else { WiFi.disconnect(); homeWifiTrying = false; }

}

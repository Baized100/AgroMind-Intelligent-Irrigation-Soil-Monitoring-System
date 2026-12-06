// ---------------------------------------------------------------------
//  OLED (1.3 inch, SH1106, 128x64)
//  main theke shudhu oled() call hoy. kon screen dekhabe ta ekhanei thik hoy:
//  QR -> logo (7 second) -> main screen <-> pani deyar screen
// ---------------------------------------------------------------------
void oled() {

  if (!oledStarted) {                              // prothom call e display chalu
    Wire.begin(oledSdaPin, oledSclPin);
    display.setBusClock(400000);
    display.begin();
    display.setFontMode(1);
    oledStarted = true;
  }

  if (lastOledUpdateTimeMs != 0 && millis() - lastOledUpdateTimeMs < (unsigned long)oledRefreshIntervalMs) return;
  lastOledUpdateTimeMs = millis();
  animationFrame++;

  // kon screen
  if (currentScreen == QR_SCREEN) {
    if (appConnected || millis() - screenStartTimeMs >= (unsigned long)qrScreenTimeoutMs) {
      currentScreen = SPLASH_SCREEN;
      screenStartTimeMs = millis();
    }
  }
  else if (currentScreen == SPLASH_SCREEN) {
    if (millis() - screenStartTimeMs >= (unsigned long)splashScreenDurationMs) currentScreen = MAIN_SCREEN;
  }
  else {
    currentScreen = relayCurrentState ? WATERING_SCREEN : MAIN_SCREEN;
  }

  display.clearBuffer();
  if      (currentScreen == QR_SCREEN)     oledQrScreen();
  else if (currentScreen == SPLASH_SCREEN) oledSplashScreen();
  else if (currentScreen == MAIN_SCREEN)   oledMainScreen();
  else                                     oledWateringScreen();
  display.sendBuffer();

}

// ---------------- QR screen ----------------
void oledSaveQr(esp_qrcode_handle_t qrcode) {

  qrSize = esp_qrcode_get_size(qrcode);
  if (qrSize > 29) { qrSize = 0; return; }         // 64 pixel e dhore na
  for (int y = 0; y < qrSize; y++) {
    for (int x = 0; x < qrSize; x++) qrModule[y][x] = esp_qrcode_get_module(qrcode, x, y);
  }

}

void oledMakeQr() {

  qrReady = true;
  qrSize  = 0;
  String wifiText = "WIFI:T:WPA;S:" + wifiHotspotName + ";P:" + wifiHotspotPassword + ";;";

  esp_qrcode_config_t config;
  config.display_func       = oledSaveQr;
  config.max_qrcode_version = 3;                   // 29x29, 2 pixel kore = 58 pixel
  config.qrcode_ecc_level   = ESP_QRCODE_ECC_LOW;
  esp_qrcode_generate(&config, wifiText.c_str());

}

void oledQrScreen() {

  if (!qrReady) oledMakeQr();

  if (qrSize > 0) {                                // shada ghor er upor kalo QR
    int offset = (64 - qrSize * 2) / 2;
    display.drawBox(0, 0, 64, 64);
    display.setDrawColor(0);
    for (int y = 0; y < qrSize; y++) {
      for (int x = 0; x < qrSize; x++) {
        if (qrModule[y][x]) display.drawBox(offset + x * 2, offset + y * 2, 2, 2);
      }
    }
    display.setDrawColor(1);
  }
  else {                                           // naam / password beshi lomba hole
    display.drawFrame(0, 0, 64, 64);
    display.setFont(u8g2_font_4x6_tr);
    display.drawStr(6, 30, "QR too long");
    display.drawStr(6, 40, "use password");
  }

  display.setFont(u8g2_font_helvB08_tr);
  display.drawStr(68, 10, "PlantCare");
  display.drawHLine(68, 14, 58);

  display.setFont(u8g2_font_4x6_tr);
  display.drawStr(68, 25, "Scan QR with");
  display.drawStr(68, 33, "PlantCare app");
  display.drawStr(68, 45, "WiFi:");
  display.setFont(u8g2_font_5x7_tr);
  display.drawStr(68, 54, wifiHotspotName.substring(0, 12).c_str());

  String waiting = "Waiting";
  for (int i = 0; i < (animationFrame / 4) % 4; i++) waiting += ".";
  display.setFont(u8g2_font_4x6_tr);
  display.drawStr(68, 63, waiting.c_str());

}

// ---------------- logo screen ----------------
void oledSplashScreen() {

  // gach
  display.drawBox(23, 22, 2, 14);
  display.drawFilledEllipse(17, 24, 6, 3);
  display.drawFilledEllipse(31, 20, 6, 3);
  // tob
  display.drawRBox(10, 35, 28, 5, 1);
  display.drawTriangle(12, 40, 36, 40, 33, 51);
  display.drawTriangle(12, 40, 33, 51, 15, 51);

  display.setFont(u8g2_font_helvB12_tr);
  display.drawStr(44, 33, "PlantCare");
  display.setFont(u8g2_font_4x6_tr);
  display.drawStr(45, 43, "Smart Plant Watering");

  // somoyer dag
  long passedMs = millis() - screenStartTimeMs;
  int barWidth = constrain(map(passedMs, 0, splashScreenDurationMs, 0, 76), 0, 76);
  display.drawFrame(24, 55, 80, 5);
  display.drawBox(26, 57, barWidth, 1);

}

// ---------------- uporer shari: network, operator, WiFi, battery ----------------
void oledTopBar() {

  for (int i = 0; i < 4; i++) {                    // network er dag
    int barHeight = 2 + i * 2;
    if (i < simSignalBars) display.drawBox(2 + i * 3, 9 - barHeight, 2, barHeight);
    else                   display.drawBox(2 + i * 3, 8, 2, 1);
  }

  display.setFont(u8g2_font_5x7_tr);
  String operatorName = simOperatorName.length() > 0 ? simOperatorName : "No SIM";
  display.drawStr(16, 8, operatorName.substring(0, 11).c_str());

  if (appConnected) {                              // app jukto thakle WiFi chinho
    display.drawHLine(74, 2, 9);
    display.drawHLine(76, 4, 5);
    display.drawBox(78, 6, 1, 2);
  }

  display.drawFrame(88, 1, 14, 8);                 // battery
  display.drawBox(102, 3, 2, 4);
  display.drawBox(90, 3, map(batteryPercentage, 0, 100, 0, 10), 4);
  display.drawStr(106, 8, (String(batteryPercentage) + "%").c_str());

  display.drawHLine(0, 11, 128);

}

// ---------------- nicher shari: tin mode ----------------
void oledModeTabs() {

  const char* names[3] = { "AUTO", "MANUAL", "SCHED" };

  display.drawHLine(0, 52, 128);
  display.setFont(u8g2_font_5x7_tr);
  for (int i = 0; i < 3; i++) {
    int x = i * 43;
    int textWidth = display.getStrWidth(names[i]);
    if (i == wateringMode) {                       // chalu mode shada ghore
      display.drawBox(x, 54, 42, 10);
      display.setDrawColor(0);
    }
    display.drawStr(x + (42 - textWidth) / 2, 62, names[i]);
    display.setDrawColor(1);
  }

}

// ---------------- tob: panir level = adrota ----------------
void oledPot() {

  // choto gach
  display.drawVLine(26, 14, 7);
  display.drawFilledEllipse(22, 16, 4, 2);
  display.drawFilledEllipse(31, 14, 4, 2);

  // tob
  display.drawRFrame(6, 21, 40, 5, 1);
  display.drawLine(9, 26, 13, 50);
  display.drawLine(43, 26, 39, 50);
  display.drawHLine(13, 50, 27);

  // pani: dhire dhire othe-name, upore dheu
  displayedWaterLevel += (soilMoisturePercentage - displayedWaterLevel) * 0.15;
  int waterTop = 49 - (int)(displayedWaterLevel * 23 / 100);
  for (int x = 11; x <= 41; x++) {
    int top = waterTop + (int)round(sin((x + animationFrame) * 0.6) * 1.2);
    if (top < 27) top = 27;
    int bottom = 49;
    if (x < 14) bottom = 26 + (x - 10) * 6;        // baka deyal
    if (x > 38) bottom = 26 + (42 - x) * 6;
    if (bottom > 49) bottom = 49;
    if (displayedWaterLevel >= 1 && top <= bottom) display.drawVLine(x, top, bottom - top + 1);
  }

  // threshold er dag
  int markY = 49 - soilMoisturePercentageThreshold * 23 / 100;
  display.drawHLine(44, markY, 3);
  display.setFont(u8g2_font_4x6_tr);
  display.drawStr(48, markY + 3, String(soilMoisturePercentageThreshold).c_str());

}

// ---------------- main screen ----------------
void oledMainScreen() {

  oledTopBar();
  oledModeTabs();

  if (wateringMode == MANUAL_MODE && lowMoistureWarning) {
    oledWarning();
    return;
  }

  oledPot();

  display.setFont(u8g2_font_helvB18_tr);
  display.drawStr(58, 35, (String(soilMoisturePercentage) + "%").c_str());
  display.setFont(u8g2_font_5x7_tr);
  display.drawStr(60, 43, "MOISTURE");

  String info = "Motor: OFF";
  if (motorSafetyStopped) info = "Safety stop!";
  else if (wateringMode == SCHEDULE_MODE) {
    long left = scheduleSecondsLeft();
    char text[20];
    sprintf(text, "Next %02ld:%02ld:%02ld", left / 3600, (left / 60) % 60, left % 60);
    info = text;
  }
  display.drawStr(60, 51, info.c_str());

}

// manual mode e adrota kome gele
void oledWarning() {

  if ((animationFrame / 5) % 2 == 0) {             // jole-nibhe
    display.drawTriangle(24, 15, 41, 46, 7, 46);
    display.setDrawColor(0);
    display.drawTriangle(24, 20, 37, 44, 11, 44);
    display.drawBox(23, 26, 3, 10);
    display.setDrawColor(1);
    display.drawBox(23, 26, 3, 10);
    display.drawBox(23, 39, 3, 3);
  }

  display.setFont(u8g2_font_6x10_tr);
  display.drawStr(52, 22, "LOW MOISTURE");
  display.setFont(u8g2_font_helvB14_tr);
  display.drawStr(52, 39, (String(soilMoisturePercentage) + "%").c_str());
  display.setFont(u8g2_font_4x6_tr);
  display.drawStr(52, 48, "Send ON or use app");

}

// ---------------- pani deyar screen: jar theke tob e pani porche ----------------
void oledWateringScreen() {

  oledTopBar();
  oledModeTabs();

  // kat kora jar
  display.drawLine(24, 19, 20, 31);
  display.drawLine(20, 31, 6, 26);
  display.drawLine(6, 26, 11, 15);
  display.drawLine(11, 15, 24, 19);
  display.drawLine(23, 22, 26, 23);                // jar er mukh
  display.drawLine(26, 23, 23, 29);
  display.drawLine(23, 29, 20, 28);
  display.drawTriangle(20, 31, 6, 26, 22, 25);     // jar er vitorer pani

  // porte thaka pani
  for (int y = 28; y <= 37; y++) {
    if (((y - animationFrame) % 4 + 4) % 4 < 2) display.drawBox(27, y, 2, 1);
  }

  // choto tob
  display.drawFrame(16, 38, 24, 4);
  display.drawLine(18, 42, 21, 50);
  display.drawLine(38, 42, 35, 50);
  display.drawHLine(21, 50, 15);
  int waterHeight = map(soilMoisturePercentage, 0, 100, 1, 7);
  for (int y = 50 - waterHeight; y <= 49; y++) {
    int inset = (y - 42) * 3 / 8;
    display.drawHLine(19 + inset, y, 19 - 2 * inset);
  }

  // lekha
  String title = "WATERING";
  for (int i = 0; i < (animationFrame / 4) % 4; i++) title += ".";
  display.setFont(u8g2_font_helvB08_tr);
  display.drawStr(50, 23, title.c_str());

  String percent = String(soilMoisturePercentage) + "%";
  display.setFont(u8g2_font_helvB14_tr);
  display.drawStr(50, 40, percent.c_str());
  int percentWidth = display.getStrWidth(percent.c_str());
  if (50 + percentWidth + 3 + 32 <= 128) {
    display.setFont(u8g2_font_4x6_tr);
    display.drawStr(50 + percentWidth + 3, 40, "MOISTURE");
  }

  display.setFont(u8g2_font_5x7_tr);
  display.drawStr(50, 50, wateringInfoText().c_str());   // wateringModes.ino

}

// =====================================================================
//  PlantCare - Delay version
//  Auto mode e nirdishto somoy (jemon 10 second) dhore pani dey,
//  tarpor kichu khon opekkha kore abar adrota mape.
//  Board: ESP32 Dev Module   |   Library: U8g2
// =====================================================================

#include <WiFi.h>
#include <WebServer.h>
#include <Preferences.h>
#include <Wire.h>
#include <U8g2lib.h>
#include "qrcode.h"                  // ESP32 core 3.x er nijer QR code generator

// ---- Pin ----
int soilMoistureSensorPin = 34;      // soil sensor AO (ADC1)
int batteryVoltagePin     = 35;      // battery divider er majher point
int relayControlPin       = 26;      // relay module er IN pin
int oledSdaPin            = 21;
int oledSclPin            = 22;
int rx2Pin                = 16;      // ESP32 RX2 <-- SIM800L TXD
int tx2Pin                = 17;      // ESP32 TX2 --> SIM800L RXD

// ---- Soil moisture ----
int sensorValueWhenDry    = 4095;    // sensor shukna matite thakle je value dey
int sensorValueWhenWet    = 2055;    // sensor panite dubano thakle je value dey
int readIntervalMs        = 1000;    // koto milisecond por por sensor porbe
int soilMoistureRawValue  = 0;
int soilMoisturePercentage = 0;
int soilMoisturePercentageThreshold = 50;   // er niche namle pani shuru
int wateringDurationSeconds = 10;           // auto mode e protibar koto second pani
int soakWaitSeconds         = 60;           // panir por abar mapar age opekkha (pani matite mishte)
int maxAutoWateringRounds   = 10;           // eto bar pani diyeo adrota na barle thambe
int autoWateringRounds      = 0;
bool autoSoakWaiting        = false;
unsigned long lastAutoWateringEndTimeMs = 0;
int warningResetPercentage = 60;            // ete uthle manual warning abar ready hoy
unsigned long lastSoilReadTimeMs = 0;

// ---- Motor / relay ----
bool relayIsActiveLow     = true;    // beshirbhag relay module LOW dile ON hoy
bool relayCurrentState    = false;   // false = OFF, true = ON
int  ON  = 1;
int  OFF = 0;
int  maxMotorRunTimeSeconds = 120;   // motor ektana shorbocho koto khon cholbe
int  safetyRestSeconds      = 600;   // safety stop er por auto mode koto khon bisram nibe
unsigned long motorStartTimeMs  = 0;
unsigned long safetyStopTimeMs  = 0;
bool motorSafetyStopped   = false;

// ---- Battery (12V) ----
float batteryResistorTopKOhm    = 100.0;   // battery (+) theke pin porjonto
float batteryResistorBottomKOhm = 27.0;    // pin theke GND porjonto
int   batteryEmptyMilliVolts    = 11000;   // ei voltage e 0%
int   batteryFullMilliVolts     = 12600;   // ei voltage e 100%
int   batterySampleCount        = 10;
int   batteryMilliVolts         = 0;
int   batteryPercentage         = 0;

// ---- Mode ----
int AUTO_MODE     = 0;
int MANUAL_MODE   = 1;
int SCHEDULE_MODE = 2;
int wateringMode  = AUTO_MODE;       // app theke bodlano jay, mone rakha hoy

int  NO_COMMAND    = -1;
int  manualCommand = NO_COMMAND;     // app ba SMS theke asha ON / OFF
bool lowMoistureWarning = false;     // manual mode e adrota kom
bool lowMoistureSmsSent = false;

int  scheduleIntervalMinutes         = 360;  // koto minute por por pani
int  scheduleWateringDurationSeconds = 20;   // protibar koto second pani
unsigned long lastScheduleWateringTimeMs = 0;
bool scheduleWateringNow = false;

// ---- SIM800L / SMS ----
long   sim800lBaudRate     = 9600;
String receiverPhoneNumber = "+8801633241000";   // jake SMS jabe, jar command mana hobe
int    escCharCode         = 27;
int    ctrlZCharCode       = 26;
int    shortDelayMs        = 500;
int    commandDelayMs      = 1000;
int    simStartupWaitMs    = 8000;    // module chalu hote somoy lage
int    simStatusIntervalMs = 15000;   // koto khon por por operator / network jana hobe
unsigned long lastSimStatusTimeMs = 0;
int    simPollCount        = 0;
String simOperatorName     = "";
int    simSignalBars       = 0;       // 0 - 4
String simLineBuffer       = "";
String simSmsSender        = "";
bool   simNextLineIsSms    = false;
bool   sendLowMoistureSms    = true;
bool   sendSmsOnAutoWatering = true;
int    autoSmsMinGapMinutes  = 30;    // auto mode er SMS er majhe komopokkhe eto minute
unsigned long lastAutoSmsTimeMs = 0;

// ---- WiFi / app ----
String wifiHotspotName     = "PlantCare";
String wifiHotspotPassword = "plantcare123";     // komopokkhe 8 okkhor
String homeWifiName        = "";                 // app theke deya onno WiFi
String homeWifiPassword    = "";
bool   homeWifiTrying      = false;
unsigned long homeWifiStartTimeMs = 0;
int    homeWifiConnectTimeoutMs   = 20000;
long   homeWifiRetryIntervalMs    = 300000;
bool   appConnected        = false;
unsigned long lastAppRequestTimeMs = 0;
int    appConnectedTimeoutMs = 10000;

// ---- OLED ----
int QR_SCREEN       = 0;
int SPLASH_SCREEN   = 1;
int MAIN_SCREEN     = 2;
int WATERING_SCREEN = 3;
int currentScreen   = QR_SCREEN;
long qrScreenTimeoutMs      = 60000;  // QR screen shorbocho koto khon
int  splashScreenDurationMs = 7000;   // logo screen er somoy
int  oledRefreshIntervalMs  = 100;    // animation er goti
unsigned long lastOledUpdateTimeMs = 0;
unsigned long screenStartTimeMs    = 0;
int   animationFrame      = 0;
float displayedWaterLevel = 0;        // tob er pani dhire dhire othe-name
bool  oledStarted = false;
bool  qrReady     = false;
int   qrSize      = 0;
bool  qrModule[29][29];

// ---- Objects ----
U8G2_SH1106_128X64_NONAME_F_HW_I2C display(U8G2_R0, U8X8_PIN_NONE);
WebServer   server(80);
Preferences settings;

// ---- Functions (body alada file e) ----
void soilMoisture();                 // soilMoistureReading.ino
void battery();                      // batteryReading.ino
void motor(int turnOn);              // relayControl.ino
void motorSafety();
void safetyStop();
void autoMode();                     // wateringModes.ino
void manualMode();
void scheduleMode();
void changeMode(int newMode);
long scheduleSecondsLeft();
String wateringInfoText();
void simSetup();                     // sim800L.ino
void simRead();
void simStatus();
void message(String text);
void wifiSetup();                    // wifiApp.ino
void appServer();
void oled();                         // oledDisplay.ino
void loadSettings();                 // settingsStorage.ino
void saveSettings();

void setup() {
  // relay age OFF, tarpor pin OUTPUT - jate chalu howar somoy motor na chole
  digitalWrite(relayControlPin, relayIsActiveLow ? HIGH : LOW);
  pinMode(relayControlPin, OUTPUT);
  pinMode(soilMoistureSensorPin, INPUT);

  Serial.begin(115200);
  motor(OFF);

  loadSettings();
  soilMoisture();                    // prothom reading, jate 0% dhore pani na dey
  battery();

  wifiSetup();
  simSetup();

  lastScheduleWateringTimeMs = millis();
  screenStartTimeMs = millis();
  oled();
}

void loop() {
  if (millis() - lastSoilReadTimeMs >= (unsigned long)readIntervalMs) {   // proti 1 second e
    lastSoilReadTimeMs = millis();
    soilMoisture();
    battery();
  }

  simRead();        // asha SMS, operator, network
  simStatus();      // majhe majhe operator / network jante chawa
  appServer();      // app er onurodh

  if      (wateringMode == AUTO_MODE)   autoMode();
  else if (wateringMode == MANUAL_MODE) manualMode();
  else                                  scheduleMode();

  motorSafety();
  oled();
}

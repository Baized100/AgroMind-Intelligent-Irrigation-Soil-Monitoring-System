// app theke bodlano man gulo ESP32 er memory te thake, biddut chole geleo mone thake

void loadSettings() {

  settings.begin("plantcare", false);
  wateringMode                    = settings.getInt("mode",      wateringMode);
  soilMoisturePercentageThreshold = settings.getInt("threshold", soilMoisturePercentageThreshold);
  wateringDurationSeconds         = settings.getInt("water",     wateringDurationSeconds);
  soakWaitSeconds                 = settings.getInt("soak",      soakWaitSeconds);
  maxMotorRunTimeSeconds          = settings.getInt("maxrun",    maxMotorRunTimeSeconds);
  sensorValueWhenDry              = settings.getInt("dry",       sensorValueWhenDry);
  sensorValueWhenWet              = settings.getInt("wet",       sensorValueWhenWet);
  scheduleIntervalMinutes         = settings.getInt("interval",  scheduleIntervalMinutes);
  scheduleWateringDurationSeconds = settings.getInt("duration",  scheduleWateringDurationSeconds);
  sendLowMoistureSms              = settings.getBool("warnsms",  sendLowMoistureSms);
  receiverPhoneNumber             = settings.getString("phone",    receiverPhoneNumber);
  homeWifiName                    = settings.getString("wifiname", homeWifiName);
  homeWifiPassword                = settings.getString("wifipass", homeWifiPassword);
  settings.end();

}

void saveSettings() {

  settings.begin("plantcare", false);
  settings.putInt("mode",      wateringMode);
  settings.putInt("threshold", soilMoisturePercentageThreshold);
  settings.putInt("water",     wateringDurationSeconds);
  settings.putInt("soak",      soakWaitSeconds);
  settings.putInt("maxrun",    maxMotorRunTimeSeconds);
  settings.putInt("dry",       sensorValueWhenDry);
  settings.putInt("wet",       sensorValueWhenWet);
  settings.putInt("interval",  scheduleIntervalMinutes);
  settings.putInt("duration",  scheduleWateringDurationSeconds);
  settings.putBool("warnsms",  sendLowMoistureSms);
  settings.putString("phone",    receiverPhoneNumber);
  settings.putString("wifiname", homeWifiName);
  settings.putString("wifipass", homeWifiPassword);
  settings.end();

}

// ---------------------------------------------------------------------
//  AUTO (Delay version):
//  adrota threshold er niche namle nirdishto somoy dhore pani dey,
//  tarpor kichu khon opekkha kore abar mape; tokhono kom thakle abar pani.
// ---------------------------------------------------------------------
void autoMode() {

  unsigned long durationMs = (unsigned long)wateringDurationSeconds * 1000UL;
  unsigned long soakMs     = (unsigned long)soakWaitSeconds * 1000UL;

  // pani deya cholche: nirdishto somoy por bondho
  if (relayCurrentState) {
    if (millis() - motorStartTimeMs >= durationMs) {
      motor(OFF);
      autoSoakWaiting = true;
      lastAutoWateringEndTimeMs = millis();
    }
    return;
  }

  // safety stop er por kichu khon bisram
  if (motorSafetyStopped) {
    if (millis() - safetyStopTimeMs < (unsigned long)safetyRestSeconds * 1000UL) return;
    motorSafetyStopped = false;
    autoWateringRounds = 0;
  }

  // pani matite mishte somoy dewa
  if (autoSoakWaiting) {
    if (millis() - lastAutoWateringEndTimeMs < soakMs) return;
    autoSoakWaiting = false;
  }

  if (soilMoisturePercentage >= soilMoisturePercentageThreshold) {
    autoWateringRounds = 0;
    return;
  }

  // onek bar pani diyeo adrota na barle thama (pani shesh ba sensor e shomossha)
  if (autoWateringRounds >= maxAutoWateringRounds) {
    autoWateringRounds = 0;
    safetyStop();
    return;
  }

  unsigned long smsGapMs = (unsigned long)autoSmsMinGapMinutes * 60000UL;
  if (sendSmsOnAutoWatering && (lastAutoSmsTimeMs == 0 || millis() - lastAutoSmsTimeMs >= smsGapMs)) {
    lastAutoSmsTimeMs = millis();
    message("Auto watering started (" + String(soilMoisturePercentage) + "%)");
  }
  autoWateringRounds++;
  motor(ON);

}

// ---------------------------------------------------------------------
//  MANUAL: nije theke pani dey na.
//  adrota komle warning (app + SMS), app ba SMS er ON / OFF e motor chole.
// ---------------------------------------------------------------------
void manualMode() {

  // warning
  if (soilMoisturePercentage < soilMoisturePercentageThreshold) {
    lowMoistureWarning = true;
    if (!lowMoistureSmsSent) {
      lowMoistureSmsSent = true;
      if (sendLowMoistureSms) {
        message("Warning! Moisture low (" + String(soilMoisturePercentage) + "%). Send ON to water.");
      }
    }
  }
  else if (soilMoisturePercentage >= warningResetPercentage) {
    lowMoistureWarning = false;
    lowMoistureSmsSent = false;
  }

  // app ba SMS theke asha command
  if (manualCommand != NO_COMMAND) {
    int command = manualCommand;
    manualCommand = NO_COMMAND;
    motorSafetyStopped = false;

    motor(command);
    if (command == ON) message("Motor ON");
    else               message("Motor OFF. Moisture " + String(soilMoisturePercentage) + "%");
  }

}

// ---------------------------------------------------------------------
//  SCHEDULE: nirdishto somoy por por, nirdishto somoy dhore pani.
// ---------------------------------------------------------------------
void scheduleMode() {

  unsigned long intervalMs = (unsigned long)scheduleIntervalMinutes * 60000UL;
  unsigned long durationMs = (unsigned long)scheduleWateringDurationSeconds * 1000UL;

  if (!scheduleWateringNow && millis() - lastScheduleWateringTimeMs >= intervalMs) {
    lastScheduleWateringTimeMs = millis();
    scheduleWateringNow = true;
    motor(ON);
  }
  else if (scheduleWateringNow && millis() - motorStartTimeMs >= durationMs) {
    motor(OFF);
    scheduleWateringNow = false;
  }

}

// porer schedule pani porjonto koto second baki
long scheduleSecondsLeft() {

  unsigned long intervalMs = (unsigned long)scheduleIntervalMinutes * 60000UL;
  unsigned long passedMs   = millis() - lastScheduleWateringTimeMs;
  if (passedMs >= intervalMs) return 0;
  return (intervalMs - passedMs) / 1000UL;

}

// pani deyar screen e je line dekhabe
String wateringInfoText() {

  if (wateringMode != MANUAL_MODE) {
    int totalSeconds = (wateringMode == AUTO_MODE) ? wateringDurationSeconds : scheduleWateringDurationSeconds;
    long left = totalSeconds - (long)((millis() - motorStartTimeMs) / 1000UL);
    if (left < 0) left = 0;
    return "Left " + String(left) + "s";
  }

  return "Manual: ON";

}

// mode bodlale age motor bondho, tarpor notun mode mone rakha
void changeMode(int newMode) {

  if (newMode == wateringMode) return;

  motor(OFF);
  wateringMode        = newMode;
  manualCommand       = NO_COMMAND;
  motorSafetyStopped  = false;
  lowMoistureWarning  = false;
  lowMoistureSmsSent  = false;
  scheduleWateringNow = false;
  autoSoakWaiting     = false;
  autoWateringRounds  = 0;
  lastScheduleWateringTimeMs = millis();
  saveSettings();

}

void motor(int turnOn) {

  if (turnOn && !relayCurrentState) motorStartTimeMs = millis();   // kokhon chalu holo

  relayCurrentState = turnOn;
  if (relayIsActiveLow) digitalWrite(relayControlPin, turnOn ? LOW : HIGH);
  else                  digitalWrite(relayControlPin, turnOn ? HIGH : LOW);

  Serial.println(turnOn ? "Relay: ON" : "Relay: OFF");

}

// motor beshi khon cholle nije theke bondho
void motorSafety() {

  if (!relayCurrentState) return;

  unsigned long maxRunMs = (unsigned long)maxMotorRunTimeSeconds * 1000UL;
  if (millis() - motorStartTimeMs >= maxRunMs) safetyStop();

}

// motor bondho, auto mode kichu khon bisram nibe, SMS jabe
void safetyStop() {

  motor(OFF);
  motorSafetyStopped = true;
  safetyStopTimeMs   = millis();
  scheduleWateringNow = false;
  message("Safety stop! Moisture " + String(soilMoisturePercentage) + "%. Check water and sensor.");

}

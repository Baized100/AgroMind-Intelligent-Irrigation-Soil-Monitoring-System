void soilMoisture() {

  soilMoistureRawValue = analogRead(soilMoistureSensorPin);

  // raw value ke 0-100% e convert
  soilMoisturePercentage = map(soilMoistureRawValue, sensorValueWhenDry, sensorValueWhenWet, 0, 100);
  soilMoisturePercentage = constrain(soilMoisturePercentage, 0, 100);

}

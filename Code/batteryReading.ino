void battery() {

  // koyekta sample er gor
  long totalMilliVolts = 0;
  for (int i = 0; i < batterySampleCount; i++) {
    totalMilliVolts += analogReadMilliVolts(batteryVoltagePin);
  }
  float pinMilliVolts = totalMilliVolts / (float)batterySampleCount;

  // divider: battery(+) -- 100k -- pin -- 27k -- GND
  float dividerRatio = (batteryResistorTopKOhm + batteryResistorBottomKOhm) / batteryResistorBottomKOhm;
  batteryMilliVolts = (int)(pinMilliVolts * dividerRatio);

  batteryPercentage = map(batteryMilliVolts, batteryEmptyMilliVolts, batteryFullMilliVolts, 0, 100);
  batteryPercentage = constrain(batteryPercentage, 0, 100);

}

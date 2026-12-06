void simSetup() {

  Serial2.begin(sim800lBaudRate, SERIAL_8N1, rx2Pin, tx2Pin);
  // module chalu hote kichu somoy lage, tai command gulo simStatus() theke pore jay

}

// majhe majhe SMS setting thik kora ebong operator / network jante chawa
void simStatus() {

  if (millis() < (unsigned long)simStartupWaitMs) return;

  int waitMs = (simPollCount < 4) ? 2000 : simStatusIntervalMs;      // shurute taratari
  if (lastSimStatusTimeMs != 0 && millis() - lastSimStatusTimeMs < (unsigned long)waitMs) return;
  lastSimStatusTimeMs = millis();

  if (simPollCount % 2 == 0) Serial2.println("AT+CMGF=1;+CNMI=2,2,0,0,0");   // text mode, SMS shorashori serial e
  else                       Serial2.println("AT+COPS?;+CSQ");               // operator, signal
  simPollCount++;

}

// SIM800L theke asha shob line pora
void simRead() {

  while (Serial2.available()) {
    char c = Serial2.read();
    if (c == '\r') continue;
    if (c != '\n') {
      if (simLineBuffer.length() < 200) simLineBuffer += c;
      continue;
    }

    String line = simLineBuffer;
    simLineBuffer = "";
    line.trim();
    if (line.length() > 0) simHandleLine(line);
  }

}

void simHandleLine(String line) {

  // +CMT er porer line tai SMS er lekha
  if (simNextLineIsSms) {
    simNextLineIsSms = false;
    simHandleSms(line);
    return;
  }

  if (line.startsWith("+CMT:")) {                    // +CMT: "+8801...","","date"
    int a = line.indexOf('"');
    int b = line.indexOf('"', a + 1);
    simSmsSender = (a >= 0 && b > a) ? line.substring(a + 1, b) : "";
    simNextLineIsSms = true;
  }
  else if (line.startsWith("+COPS:")) {              // +COPS: 0,0,"Grameenphone"
    int a = line.indexOf('"');
    int b = line.lastIndexOf('"');
    simOperatorName = (a >= 0 && b > a) ? line.substring(a + 1, b) : "";
  }
  else if (line.startsWith("+CSQ:")) {               // +CSQ: 18,0
    int rssi = line.substring(5, line.indexOf(',')).toInt();
    if      (rssi == 99 || rssi < 2) simSignalBars = 0;
    else if (rssi < 10)              simSignalBars = 1;
    else if (rssi < 15)              simSignalBars = 2;
    else if (rssi < 20)              simSignalBars = 3;
    else                             simSignalBars = 4;
  }

}

// asha SMS: shudhu nirdharito number er ON / OFF mana hobe
void simHandleSms(String text) {

  text.trim();
  text.toUpperCase();
  Serial.println("SMS from " + simSmsSender + ": " + text);

  // number er shesh 10 digit milano (+880 / 0 er parthokko eranor jonno)
  if (receiverPhoneNumber.length() < 10) return;
  String ownerTail = receiverPhoneNumber.substring(receiverPhoneNumber.length() - 10);
  if (!simSmsSender.endsWith(ownerTail)) return;

  if (text != "ON" && text != "OFF") return;

  if (wateringMode != MANUAL_MODE) {
    message("ON/OFF works only in MANUAL mode");
    return;
  }
  manualCommand = (text == "ON") ? ON : OFF;

}

// SMS pathano
void message(String text) {

  Serial.println("SMS: " + text);

  Serial2.write(escCharCode);                      // ESC: ager oshompurno SMS batil
  delay(shortDelayMs);
  Serial2.println("AT");
  delay(shortDelayMs);

  Serial2.println("AT+CMGF=1");                    // text mode
  delay(commandDelayMs);
  Serial2.println("AT+CMGS=\"" + receiverPhoneNumber + "\"");  // number
  delay(commandDelayMs);
  Serial2.print(text);                             // message
  delay(shortDelayMs);
  Serial2.write(ctrlZCharCode);

}

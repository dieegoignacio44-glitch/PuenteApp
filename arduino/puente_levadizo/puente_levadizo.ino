/*
  Puente levadizo — Arduino UNO
  Proyecto IoT: Gustavo Díaz y Marcial Soto · App Android: PuenteApp

  Hardware (según la ficha técnica):
    - Sensor ultrasónico HC-SR04: TRIG pin 9, ECHO pin 10
    - Micro servo SG90: pin 6  (0° = cerrado, 60° = abierto)
    - Semáforo: LED rojo pin 4, LED verde pin 5 (con resistencias de 220 Ω)
    - Botón: pin 2 a GND (usa la resistencia interna INPUT_PULLUP)

  Comunicación con la app por USB (Serial, 9600 baudios), un mensaje por línea:
    Arduino -> app:  PUENTE:ABIERTO | PUENTE:CERRADO
                     SEMAFORO:ROJO  | SEMAFORO:VERDE
                     BARCO:1        | BARCO:0
                     DIST:<cm>
                     EMERGENCIA:1   | EMERGENCIA:0
                     BOTON:1
    App -> Arduino:  ABRIR, CERRAR, AUTO, EMERGENCIA, NORMAL
*/

#include <Servo.h>

const int PIN_TRIG = 9;
const int PIN_ECHO = 10;
const int PIN_SERVO = 6;
const int PIN_ROJO = 4;
const int PIN_VERDE = 5;
const int PIN_BOTON = 2;

const int ANGULO_CERRADO = 0;
const int ANGULO_ABIERTO = 60;
const int UMBRAL_BARCO_CM = 20;          // a menos de 20 cm hay un barco en el canal
const unsigned long ESPERA_SIN_BARCO = 2000;  // ms sin barco antes de cerrar

Servo servo;
bool abierto = false;
bool barco = false;
bool emergencia = false;
bool manual = false;                     // true = lo controla la app o el botón, no el sensor
int ultimaDistancia = -1;
unsigned long ultimoBarcoVisto = 0;
unsigned long ultimaMedicion = 0;
bool botonAnterior = HIGH;
unsigned long ultimoCambioBoton = 0;
String comando = "";

void setup() {
  Serial.begin(9600);
  pinMode(PIN_TRIG, OUTPUT);
  pinMode(PIN_ECHO, INPUT);
  pinMode(PIN_ROJO, OUTPUT);
  pinMode(PIN_VERDE, OUTPUT);
  pinMode(PIN_BOTON, INPUT_PULLUP);

  servo.attach(PIN_SERVO);
  servo.write(ANGULO_CERRADO);
  semaforo(false);

  // Estado inicial para la app
  Serial.println("PUENTE:CERRADO");
  Serial.println("BARCO:0");
  Serial.println("EMERGENCIA:0");
}

void loop() {
  leerComandos();
  leerBoton();

  if (millis() - ultimaMedicion >= 250) {
    ultimaMedicion = millis();
    medirYControlar();
  }
}

// ---------- Sensor ultrasónico ----------
int medirDistanciaCm() {
  digitalWrite(PIN_TRIG, LOW);
  delayMicroseconds(2);
  digitalWrite(PIN_TRIG, HIGH);
  delayMicroseconds(10);
  digitalWrite(PIN_TRIG, LOW);
  long duracion = pulseIn(PIN_ECHO, HIGH, 30000);   // máx. 30 ms (~5 m)
  if (duracion == 0) return -1;                      // sin eco
  return (int)(duracion / 58);
}

void medirYControlar() {
  int distancia = medirDistanciaCm();
  if (distancia >= 0 && abs(distancia - ultimaDistancia) >= 1) {
    ultimaDistancia = distancia;
    Serial.print("DIST:");
    Serial.println(distancia);
  }

  if (emergencia) return;   // en emergencia nada se mueve

  bool hayBarco = distancia > 0 && distancia < UMBRAL_BARCO_CM;
  if (hayBarco) ultimoBarcoVisto = millis();

  if (hayBarco && !barco) {
    barco = true;
    Serial.println("BARCO:1");
  } else if (!hayBarco && barco && millis() - ultimoBarcoVisto > ESPERA_SIN_BARCO) {
    barco = false;
    Serial.println("BARCO:0");
  }

  if (!manual) {
    if (barco && !abierto) abrirPuente();
    if (!barco && abierto) cerrarPuente();
  }
}

// ---------- Puente y semáforo ----------
void semaforo(bool rojo) {
  digitalWrite(PIN_ROJO, rojo ? HIGH : LOW);
  digitalWrite(PIN_VERDE, rojo ? LOW : HIGH);
  Serial.println(rojo ? "SEMAFORO:ROJO" : "SEMAFORO:VERDE");
}

void moverServo(int desde, int hasta) {
  int paso = desde < hasta ? 1 : -1;
  for (int a = desde; a != hasta; a += paso) {
    servo.write(a);
    delay(15);   // movimiento suave (~1 s) para no forzar el SG90
  }
  servo.write(hasta);
}

void abrirPuente() {
  semaforo(true);          // primero se detienen los autos
  delay(500);
  moverServo(ANGULO_CERRADO, ANGULO_ABIERTO);
  abierto = true;
  Serial.println("PUENTE:ABIERTO");
}

void cerrarPuente() {
  moverServo(ANGULO_ABIERTO, ANGULO_CERRADO);
  abierto = false;
  Serial.println("PUENTE:CERRADO");
  delay(300);
  semaforo(false);         // los autos pasan cuando el puente ya bajó
}

// ---------- Botón físico (apertura / cierre manual) ----------
void leerBoton() {
  bool estado = digitalRead(PIN_BOTON);
  if (estado != botonAnterior && millis() - ultimoCambioBoton > 50) {   // antirrebote
    ultimoCambioBoton = millis();
    botonAnterior = estado;
    if (estado == LOW && !emergencia) {
      Serial.println("BOTON:1");
      manual = true;
      if (abierto) cerrarPuente(); else abrirPuente();
    }
  }
}

// ---------- Comandos de la app ----------
void leerComandos() {
  while (Serial.available() > 0) {
    char c = Serial.read();
    if (c == '\n' || c == '\r') {
      if (comando.length() > 0) ejecutar(comando);
      comando = "";
    } else if (comando.length() < 20) {
      comando += c;
    }
  }
}

void ejecutar(String cmd) {
  cmd.trim();
  cmd.toUpperCase();

  if (cmd == "EMERGENCIA") {
    emergencia = true;
    semaforo(true);
    Serial.println("EMERGENCIA:1");
  } else if (cmd == "NORMAL") {
    emergencia = false;
    manual = false;
    Serial.println("EMERGENCIA:0");
    semaforo(abierto);
  } else if (emergencia) {
    return;                 // en emergencia se ignoran las demás órdenes
  } else if (cmd == "ABRIR") {
    manual = true;
    if (!abierto) abrirPuente();
  } else if (cmd == "CERRAR") {
    manual = true;
    if (abierto) cerrarPuente();
  } else if (cmd == "AUTO") {
    manual = false;
  }
}

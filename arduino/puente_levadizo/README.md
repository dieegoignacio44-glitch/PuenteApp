# Arduino del puente levadizo

- `puente_levadizo.ino`: código para el Arduino UNO. Controla el sensor HC-SR04, el servo SG90, el semáforo y el botón, y se comunica con PuenteApp por USB (9600 baudios).
- `diagram.json`: circuito para probarlo en [Wokwi](https://wokwi.com) (crear un proyecto Arduino UNO, pegar el código y reemplazar el `diagram.json`).

## Conexiones

| Componente | Pin del Arduino |
|---|---|
| HC-SR04 TRIG | 9 |
| HC-SR04 ECHO | 10 |
| Servo SG90 (señal) | 6 |
| LED rojo (con resistencia 220 Ω) | 4 |
| LED verde (con resistencia 220 Ω) | 5 |
| Botón (el otro lado a GND) | 2 |
| VCC del sensor y del servo | 5V |

Si la maqueta ya tiene otros pines, cambien las constantes `PIN_...` del inicio del código. Lo importante para la app son los mensajes `Serial.println(...)` y la función `ejecutar(...)`.

## Ajuste

`UMBRAL_BARCO_CM` (20 cm por defecto) es la distancia a la que se considera que hay un barco. Ajústenlo según dónde quede el sensor en la maqueta.

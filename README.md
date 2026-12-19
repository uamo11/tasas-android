# Tasas

Conversor de divisas para Venezuela, ultra ligero y rápido: **BCV**, **Binance P2P**, **Euro** y una **tasa manual**.

- 100 % Java + Android SDK estándar. Cero dependencias en runtime (sin Kotlin, AndroidX, Material ni librerías de red).
- APK de release < 300 KB (R8 + `shrinkResources`), arranque en frío casi instantáneo.
- Interfaz AMOLED negra, edge-to-edge, construida por código (sin layouts XML).
- Carga inmediata desde caché (`SharedPreferences`) y actualización en paralelo:
  - `https://ve.dolarapi.com/v1/cotizaciones` → `promedio` de USD (BCV) y EUR.
  - `https://criptoya.com/api/binancep2p/USDT/VES/1` → `ask` (Binance P2P).
- La edad de los datos junto al punto de estado se muestra en formato corto: `Ahora`, `5m`, `2h`, `3d`.

## Uso

| Acción | Resultado |
| --- | --- |
| Tocar el punto de estado | Actualiza las tasas (amarillo = actualizando, verde = ok, rojo = sin conexión / caché) |
| `↑↓` | Invierte el sentido (Divisas → Bs / Bs → Divisas) |
| Tocar una tarjeta | Copia el resultado al portapapeles (el ícono de copiar pasa a ✓ verde) |
| Chips `1 5 10 20 50 100` | Rellenan el monto |
| Píldora con ícono de pestañas / lista | Cambia entre los dos modos |
| Lápiz de la tarjeta Manual | Edita la tasa personalizada |

## Estructura

```
app/src/main/java/com/tasas/ve/
├── core/                 Lógica pura (testeable en JVM)
│   ├── MiniJson.java     Parser JSON mínimo
│   ├── RateParser.java   DolarAPI / CriptoYa
│   ├── RateCalculator.java
│   ├── RateFormatter.java
│   ├── RateRepository.java
│   └── Rates.java
├── MainActivity.java     UI (modo Lista y modo Pestañas)
├── Ui.java               Paleta y fábricas de vistas
├── RateFetcher.java      HttpURLConnection
└── PrefsStore.java       SharedPreferences
```

## Compilación

Toda la compilación ocurre en **GitHub Actions** (Gradle 8.11.1, AGP 8.7.3, Java 17):

- `ci.yml`: `gradle test`, `gradle lint`, `gradle assembleDebug` y sube el APK debug como artifact (14 días).
- `release.yml`: al subir un tag `vX.Y.Z`, corre los tests, compila `assembleRelease` firmado con la llave fija,
  verifica la firma v1/v2/v3 con `apksigner`, genera `SHA256SUMS.txt` y publica la Release.

`versionCode = MAJOR*10000 + MINOR*100 + PATCH`, derivado del tag.

### Firma

La release se firma siempre con el mismo keystore PKCS12, leído en CI desde los secrets
`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` y `KEY_PASSWORD`. El keystore nunca se guarda en el repositorio.
Para compilar en local, opcionalmente crea `keystore.properties` (ignorado por git):

```properties
storeFile=/ruta/a/tasas-release.p12
storePassword=...
keyAlias=tasas
keyPassword=...
```

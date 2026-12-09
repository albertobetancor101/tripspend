# TripSpend · Android

Control de gastos de viaje en Kotlin con Jetpack Compose y MVVM. Cada gasto se registra en la
moneda en que se paga y se convierte a la moneda base con la cotización de la fecha del gasto
(API de Frankfurter). La tasa se guarda con el gasto para que el total no cambie otro día.

## Compilar y probar (Windows)

```
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
```

Datos de demostración: **Ajustes → Cargar viaje de ejemplo (Nueva York)**. El archivo de semillas
está en `app/src/main/assets/seed/demo_trip_nyc.json`.

## Arquitectura

```
Vista Compose → ViewModel (StateFlow + UiState) → Repositorio → Room / API / ubicación
```

| Paquete | Contenido |
|---|---|
| `domain/` | Lógica pura, sin Android: `AmountValidator`, `ExpenseConverter` (importe × tasa), `ExpenseCalculator` (filtro, total, agrupación por día) y modelos. |
| `data/local/` | Room: entidades, DAO y conversores de tipos. |
| `data/remote/` | Retrofit + kotlinx.serialization. `ExchangeRateDataSource` (interfaz) y `FrankfurterRateDataSource` (traduce 400/404/422, tiempo de espera y falta de red a `RemoteError`). |
| `data/settings/` | DataStore: moneda base e idioma. |
| `data/location/` | GPS (`LocationManagerCompat`) y `Geocoder` para el lugar escrito a mano. |
| `data/network/`, `data/sync/` | Detecta cuándo vuelve la conexión y convierte los gastos pendientes. |
| `data/repository/` | `ExpenseRepository`, `CurrencyRepository` y `FilterRepository` (filtro compartido por lista y mapa). |
| `data/seed/` | Carga del viaje de ejemplo. |
| `di/` | Módulos de Hilt. Cada interfaz se enlaza con `@Binds`, así se puede sustituir en las pruebas. |
| `ui/` | Pantallas Compose y ViewModels: `expenses/form` (CU1), `expenses/list` y `expenses/detail` (CU2), `map` (CU3), `settings`. |

- El borrador del formulario se guarda en `SavedStateHandle` (sobrevive a la rotación y a la muerte del proceso).
- Red y base de datos se ejecutan en el dispatcher `@IoDispatcher`, inyectado.
- Mapa: osmdroid (OpenStreetMap) dentro de `AndroidView`. Si no se puede iniciar, o si se elige
  "Vista simple", se usa `FallbackMap`, que dibuja los marcadores sin teselas.
- Idiomas: `values` (inglés) y `values-es` (español). Se cambia en Ajustes con `AppCompatDelegate`.

## API de Frankfurter (comprobada con curl)

- `GET https://api.frankfurter.dev/v2/rate/USD/EUR?date=2026-10-31`
  → `{"date":"2026-10-31","base":"USD","quote":"EUR","rate":0.89456}`
  (también hay cotización para sábados y domingos: devuelve la misma fecha pedida).
- Errores: `{"status":422,"message":"invalid currency: XXX"}`; 404 para fechas sin datos (futuras o anteriores a la serie).
- `GET /v2/currencies` → lista con `iso_code`, `name` y `end_date` (se descartan las monedas retiradas).

## Pruebas unitarias (`app/src/test`)

- `AmountValidatorTest`: 0, vacío y negativo se rechazan; 52,00 se acepta.
- `ExpenseCalculatorTest`: el filtro por categoría devuelve solo esa categoría y recalcula el total.
- `ExpenseConverterTest`: con tasa 0,926, 52,00 USD resultan 48,15 EUR; si el servicio falla, el gasto queda pendiente.
- `ExpenseRepositoryTest`: los pendientes se convierten al volver la conexión; cambio de moneda base.
- `FrankfurterFormatTest` y `SeedFileTest`: formato real de la API y validez del archivo de semillas.

# TripSpend iOS

App de iOS (Swift + SwiftUI) de TripSpend. Tiene la misma funcionalidad y la misma arquitectura que la app de Android de `../android`.

## Cómo ejecutarla

1. Abre `ios/tripspend/tripspend.xcodeproj` con Xcode.
2. Elige un simulador de iPhone y pulsa ▶ (⌘R).
3. Para tener datos de prueba, ve a **Ajustes → Cargar viaje de ejemplo (Nueva York)**.
4. Para ejecutar las pruebas, usa **Product → Test** (⌘U).

No hace falta ninguna cuenta ni clave. La API de Frankfurter es gratuita y MapKit funciona en el simulador.

Para probar la ubicación en el simulador, usa **Features → Location → Custom Location…** o **Apple**.

## Estructura

```
tripspend/
├── App/            Punto de entrada, pestañas y AppContainer (crea las dependencias)
├── Domain/         Modelo (Expense, Category, LocalDay, ExpenseFilter) y reglas puras:
│                   AmountValidator, ExpenseCalculator, ExpenseConverter
├── Data/
│   ├── Local/      ExpenseRecord (@Model de SwiftData, solo local)
│   ├── Remote/     ExchangeRateService (protocolo) y FrankfurterService (URLSession, 10 s)
│   ├── Repository/ ExpenseRepository (SwiftData + conversión) y CurrencyRepository
│   ├── Settings/   SettingsStore (moneda base en UserDefaults)
│   ├── Location/   Core Location y CLGeocoder (lugar escrito a mano)
│   ├── Sync/       Convierte los pendientes cuando vuelve la conexión (NWPathMonitor)
│   └── Seed/       Carga Resources/demo_trip_nyc.json (el mismo archivo que en Android)
├── UI/
│   ├── Expenses/   CU2: lista por días, total, filtro y detalle
│   ├── Form/       CU1: nuevo gasto / edición (borrador con @SceneStorage)
│   ├── Map/        CU3: MapKit con marcadores y tarjeta inferior
│   ├── Settings/   Moneda base, idioma, datos de ejemplo
│   └── Common/     Estilo de categorías, formatos, selector de moneda
└── Resources/      Localizable.xcstrings (inglés y español), InfoPlist.xcstrings, semillas
```

La interfaz solo observa el ViewModel (`@Observable`). El ViewModel llama al repositorio y el repositorio decide si lee de SwiftData o consulta la API. Las dependencias se pasan por el inicializador y se definen con protocolos (`ExchangeRateService`, `ExpenseRepository`, `SettingsStore`, `LocationProviding`, `PlaceGeocoding`).

## Pruebas (`tripspendTests`, Swift Testing)

- `AmountValidatorTests`: 0, vacío y negativo se rechazan; 52,00 se acepta.
- `ExpenseFilterTests`: el filtro por Transporte devuelve solo esos gastos y el total se recalcula.
- `ExpenseConverterTests`: con un servicio falso y la tasa 0,926, 52,00 USD dan 48,15 EUR. Si el servicio falla, el gasto queda pendiente.

## Idioma

La app sigue el idioma del sistema. Para usar otro idioma solo en TripSpend, ve a **Ajustes de iOS → TripSpend → Idioma**. En el simulador también se puede cambiar en **Product → Scheme → Edit Scheme → Run → Options → App Language**.

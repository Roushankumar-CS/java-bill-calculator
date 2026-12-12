# Indian Electricity Toolkit

A production-quality **Java 21 / Spring Boot 3** electricity bill calculator and energy toolkit tailored for Indian billing structures — with zero database, zero login, and all tariff presets configured cleanly in YAML.

> **Disclaimer:** Every state preset bundled in `src/main/resources/tariffs.yml` is labeled *"Illustrative sample - verify with your DISCOM's latest tariff order"* and is intended for educational estimation only, not as an official utility tariff.

## Features

- **8 Interactive Toolkit Pages**:
  1. **Bill Calculator (`/`)**: State preset or in-browser **Custom Tariff**, Consumer Category (`Domestic`, `Commercial`, `Agriculture`, `Small Industry`), Sanctioned Load (kW), Monthly or Bi-Monthly period, Time-of-Day (`peak` / `normal` / `off-peak`) mode, effective Rs/unit, plain-language explanation, **PDF download**, **Copy Summary**, **WhatsApp Share**, and **last-5 history** in `localStorage`.
  2. **Smart Meter Reading (`/meter`)**: Manual previous/current meter reading entry, automatic unit consumption calculation, photo upload & live camera capture, browser OCR reading detection with manual confirmation/editing, bill breakdown & PDF download, and official DISCOM payment portal links.
  3. **Appliance Estimator (`/appliances`)**: YAML-configured appliances with editable wattage, daily hours, and quantity; computes monthly kWh, estimated bill, and highest-to-lowest cost ranking.
  4. **Bill Reverse Calculator (`/reverse`)**: Binary search over any state/category tariff to estimate units consumed from a bill amount.
  5. **Savings Planner (`/savings`)**: Target bill analyzer + interactive what-if sliders showing kWh and Rs/month saved.
  6. **Rooftop Solar Estimator (`/solar`)**: Monthly kWh generation, bill savings, payback years, and annual CO₂ avoided, with net-metering & subsidy notes.
  7. **State Comparison (`/compare`)**: Ranked comparison table + bar chart across all configured state presets.
  8. **Slab Visualizer (`/visualizer`)**: Interactive cost-vs-units (`0–600` kWh) chart highlighting slab & subsidy boundaries.
- **Indian Billing Rules**: Telescopic slabs, flat or per-kW fixed/demand charges, positive/negative FPPCA (paise/unit), electricity duty (%), meter rent, other charges, bi-monthly slab doubling flag, free-unit / flat-discount subsidy rules, ToD multipliers, and nearest-rupee rounding (`BigDecimal`, `HALF_UP`, 2 decimals).
- **Polish & Accessibility**: Mobile-first (`360px+`), Light/Dark mode toggle, optional **Easy Read (Senior Mode)** accessibility toggle, English & Hindi (`?lang=en` / `?lang=hi`) language toggle, term tooltips, and `/about` glossary.
- **JSON API & OpenAPI Docs**: `/swagger-ui.html`, `GET /api/states`, `POST /api/calculate`, `POST /api/meter/calculate`, `POST /api/meter/parse-ocr`, `POST /api/appliances/estimate`, `POST /api/solar/estimate`, and `GET /actuator/health`.

## Screenshots

> Add screenshots after running locally or deploying (e.g. desktop & mobile views of the Calculator, State Comparison chart, and Slab Visualizer).

## Run Locally

Requires **Java 21**. Use `mvn` if Maven is installed globally, or `./mvnw` (included).

```bash
cd java-bill-calculator

# Run the test suite
mvn test
# or:
./mvnw test

# Start the web app at http://localhost:8080
mvn spring-boot:run
# or:
./mvnw spring-boot:run
```

Open **http://localhost:8080** in your browser, or view OpenAPI docs at **http://localhost:8080/swagger-ui.html**.

## How to Add a State in YAML

All state presets live in `src/main/resources/tariffs.yml` under `tariff.states`. To add a new state (no Java changes needed), add a new key using the exact same structure:

```yaml
tariff:
  states:
    gujarat:
      name: "Gujarat"
      label: "Illustrative sample - verify with your DISCOM's latest tariff order"
      last-updated: "2026-01-15"
      source-note: "Illustrative educational sample; verify with your DISCOM tariff order."
      double-slabs-for-bi-monthly: true
      sunlight-hours-per-day: 5.6
      categories:
        DOMESTIC:
          fixed-charge-type: FLAT
          fixed-charge: 25.00
          fppca-paise-per-unit: 10.00
          duty-percent: 15.00
          meter-rent: 10.00
          other-charges: 0.00
          round-to-nearest-rupee: false
          subsidy:
            free-units: 0
            flat-discount: 0.00
          slabs:
            - name: "0–50 units"
              units: 50
              rate: 3.05
            - name: "Above 50 units"
              units: null
              rate: 4.50
        COMMERCIAL: { ... }
        AGRICULTURE: { ... }
        SMALL_INDUSTRY: { ... }
```

## How to Update Tariffs, Appliances, or Solar Defaults

Edit `src/main/resources/tariffs.yml`:
- **Tariffs**: Update `slabs`, `fixed-charge`, `fppca-paise-per-unit`, `duty-percent`, `meter-rent`, `other-charges`, `round-to-nearest-rupee`, `subsidy`, or `tou-multipliers` under any state/category.
- **Appliances**: Edit or add entries under `toolkit.appliances`.
- **Solar Defaults**: Edit `toolkit.solar` (`default-sunlight-hours-per-day`, `system-cost-per-kw`, `performance-ratio`, `co2-kg-per-kwh`).

Restart the application after editing YAML.

## Deploy on Render (Docker)

1. Push the `java-bill-calculator` folder as the root of your GitHub repository.
2. In Render, click **New + → Web Service** and connect your repository.
3. Choose **Docker** as the Runtime (`Dockerfile` is detected automatically).
4. Set **Health Check Path** to `/actuator/health`.
5. Deploy. Render provides `PORT` automatically and the app reads `${PORT:8080}`.

# liB

> [!IMPORTANT]
> **Looking for my main Java 21 + Spring Boot recommendation project?**
>
> Right after sending my CV, I took this exact recommendation engine architecture and deployed it to a real-world product I maintain — **[Hareco](https://github.com/franciszekmaurycy/Hareco)** (607 historical Polish scouting games, 24D calibrated feature vectors, Cosine & Jaccard models, contextual pre-filtering, and explainable match scores).
>
> - **New GitHub Repo (recommended for code review):** [github.com/franciszekmaurycy/Hareco](https://github.com/franciszekmaurycy/Hareco)
> - **Live Demo:** [scouting4men.pl/harce](https://scouting4men.pl/harce/) *(Polish UI for scout leaders; interactive demo starts automatically in 3s)*
>
> *This repository (`liB`) stays online as the original CV prototype (including the twin Scala 3 service and Prometheus/Grafana setup).*

---

Minimalistyczny katalog własnego księgozbioru (117 książek) i lokalny silnik rekomendacji rozdzielony na warstwę przygotowania cech offline (Python) oraz serwowanie online na JVM (Java 21 + Spring Boot oraz bliźniaczy moduł w Scali 3).

## Architektura

- **`offline/build_catalog.py`** — jednorazowy skrypt eksportu z lokalnej bazy książek. Wylicza wektory TF-IDF + TruncatedSVD (16 wymiarów) oraz zbiory cech (autor, szkoła myśli, dekada, słowa kluczowe tytułu) i zapisuje statyczny snapshot w `data/catalog.json`.
- **`java-service/`** — główny serwis REST + interfejs webowy (Java 21, Spring Boot 3, Micrometer + Prometheus). Udostępnia przegląd i filtrowanie księgozbioru, zmianę statusu (`do przeczytania`, `w trakcie`, `przeczytana`), rekomendacje podobnych książek oraz wybór kolejnej lektury na podstawie profilu przeczytanych pozycji.
- **`scala-service/`** — lekki, bliźniaczy mikroserwis w Scali 3 korzystający z tego samego pliku `data/catalog.json` i tych samych dwóch metod oceny podobieństwa (`cosine` oraz `jaccard`).
- **`observability/`** — gotowa konfiguracja `docker-compose.yml` z Prometheusem (scrapującym `/actuator/prometheus`) oraz dashboardem Grafany (RPS per model, opóźnienie inferencji p50/p95/p99, cache hit ratio, zużycie JVM Heap).

## Modele rekomendacji

1. **`cosine`** — podobieństwo kosinusowe na 16-wymiarowych wektorach cech wyliczonych offline. Dla rekomendacji „co przeczytać dalej” wyliczany jest uśredniony wektor profilu przeczytanych i czytanych książek, a następnie oceniane są nieprzeczytane pozycje z półki.
2. **`jaccard`** — statystyczne podobieństwo zbiorów tagów (autor, nurt, dekada wydania, tokeny tytułu).

Wyniki rekomendacji są cache'owane w pamięci (`ConcurrentHashMap` z TTL 5 minut) i automatycznie unieważniane przy zmianie statusu książki.

## Endpointy API

| Metoda | Ścieżka | Opis |
| --- | --- | --- |
| `GET` | `/api/books?status=all&q=` | Lista książek z filtrem statusu (`all`, `READ`, `READING`, `UNREAD`) i szukaniem po tytule/autorze |
| `PATCH` | `/api/books/{id}/status` | Zmiana statusu (`{"status": "READ" \| "READING" \| "UNREAD"}`) i inwalidacja cache'u |
| `GET` | `/api/books/{id}/similar?model=cosine&limit=5` | Top-N podobnych książek z półki (`cosine` lub `jaccard`) |
| `GET` | `/api/recommendations/next?model=cosine&limit=5` | Top-N rekomendacji nieprzeczytanych książek na bazie historii lektur |
| `GET` | `/actuator/prometheus` | Metryki JVM oraz metryki aplikacji w formacie Prometheus |

## Uruchomienie lokalne

Wymagane wyłącznie **JDK 21** (projekt zawiera Gradle Wrapper):

```powershell
# Testy jednostkowe (Java: JUnit 5 + Mockito, Scala 3: JUnit 5)
.\gradlew.bat test

# Serwis Java + interfejs webowy (http://localhost:8080)
.\gradlew.bat :java-service:bootRun

# Bliźniaczy serwis Scala 3 (http://localhost:8081)
.\gradlew.bat :scala-service:run
```

## Observability (Docker)

```bash
cd observability
docker compose up --build
```

- Aplikacja i UI: `http://localhost:8080`
- Metryki Prometheus (surowe): `http://localhost:8080/actuator/prometheus`
- Prometheus UI: `http://localhost:9090`
- Grafana (dashboard `liB`): `http://localhost:3000` (`admin` / `admin`)

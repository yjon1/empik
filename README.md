# Serwis Kuponów Rabatowych — Empik

Aplikacja REST API do zarządzania kuponami rabatowymi, napisana w Javie 21 z użyciem Spring Boot. Implementuje klasyczną architekturę warstwową z obsługą współbieżności, geolokalizacją adresów IP oraz internacjonalizacją komunikatów błędów.

---

## Decyzje architektoniczne

### Architektura warstwowa (Layered) zamiast Heksagonalnej

Zastosowano klasyczny podział trójwarstwowy: **Controller → Service → Repository**.

Architektura heksagonalna (Ports & Adapters) została odrzucona celowo — wprowadza ona znaczny narzut w postaci dziesiątek interfejsów i adapterów, który nie jest uzasadniony przy prostym modelu danych bez planów integracji z wieloma zewnętrznymi systemami. Zgodnie z zasadą **KISS** (_Keep It Simple, Stupid_) — nie komplikujemy rozwiązania ponad miarę potrzeb.

### Brak CQRS

CQRS ma sens, gdy modele odczytu i zapisu wyraźnie się różnią. Tutaj są identyczne — wprowadzanie osobnych modeli komend i zapytań byłoby przerostem formy nad treścią bez żadnych zysków wydajnościowych.

### Brak Event Sourcingu (EDA)

System nie wymaga odtwarzania historii stanu w czasie (_time travel_). Relacyjna tabela `coupon_redemptions` w 100% pokrywa potrzeby audytu. Architektura zdarzeniowa byłaby tu _armata na muchę_.

### Atomowy UPDATE zamiast blokad

Wyścig przy wielokrotnym użyciu kuponu rozwiązano bez blokad:

- **Pessimistic Locking** — blokuje wiersze i obniża przepustowość bazy.
- **Optimistic Locking (`@Version`)** — wymaga ponawiania całej transakcji przy konflikcie.
- **Rozwiązanie:** Atomowy UPDATE z warunkiem w klauzuli WHERE:

```sql
UPDATE coupons SET current_uses = current_uses + 1
WHERE id = :id AND current_uses < max_uses
```

Zasada jednorazowego użycia przez tego samego użytkownika egzekwowana jest przez unikalny indeks w bazie: `UNIQUE INDEX uq_coupon_redemption_coupon_user`.

### SOLID w praktyce

| Zasada | Zastosowanie |
|--------|-------------|
| **S** — Single Responsibility | `CouponCreationService` / `CouponRedemptionService` — każdy serwis ma jedno zadanie. `CouponCodeNormalizer` odpowiada wyłącznie za normalizację kodów. |
| **O** — Open/Closed | `GeoIpService` to interfejs — dodanie nowej implementacji (np. innego dostawcy GeoIP) nie wymaga zmiany istniejącego kodu. |
| **L** — Liskov Substitution | `LocalGeoIpService` i `RemoteGeoIpService` są wymiennymi implementacjami `GeoIpService`. |
| **I** — Interface Segregation | Interfejsy są wąskie i celowe — brak jednego "boga-interfejsu". |
| **D** — Dependency Inversion | Wszystkie zależności wstrzykiwane przez konstruktor (`@RequiredArgsConstructor`), bez `new` w logice biznesowej. |

### Cache dla GeoIP

Geolokalizacja IP (MaxMind/zewnętrzne API) jest kosztowna. Dodano `@Cacheable("geoip")` by uniknąć wielokrotnych zapytań o ten sam adres IP.

### Resilience4j (Circuit Breaker + Retry)

Zapytania do zdalnego dostawcy GeoIP są chronione mechanizmem:
- **Retry** — 3 próby z odczekaniem 1 sekundę między nimi.
- **Circuit Breaker** — po przekroczeniu 50% błędów bramka się otwiera, chroniąc serwer przed kaskadowymi awariami.
- **Fallback** — gdy wszystko zawiedzie, serwis zwraca `"UNKNOWN"` zamiast rzucać wyjątek.

---

## Konwencje kodu

- **Wszystkie teksty w kodzie źródłowym są po angielsku** — nazwy klas, metod, pól, komentarze Javadoc, logi (`log.info`, `log.warn`, `log.error`), opisy Swagger/OpenAPI oraz komunikaty wyjątków.
- Komunikaty zwracane użytkownikowi (pliki `messages_*.properties`) są i18n — tłumaczone dynamicznie na podstawie nagłówka `Accept-Language`.

---

## Internacjonalizacja (i18n)

Serwis aktualnie obsługuje **3 języki**:

| Plik | Język |
|------|-------|
| `messages_pl.properties` | 🇵🇱 Polski (domyślny) |
| `messages_en.properties` | 🇬🇧 Angielski |
| `messages_it.properties` | 🇮🇹 Włoski |

Język odpowiedzi dobierany jest automatycznie na podstawie nagłówka `Accept-Language` w żądaniu HTTP. Gdy język nie jest obsługiwany, fallback to angielski (`messages.properties`).

---

## Profile uruchomieniowe

| Profil | Baza danych | GeoIP | Przeznaczenie |
|--------|-------------|-------|---------------|
| `default` | PostgreSQL | Zdalne API (`ip-api.com`) + Circuit Breaker | Produkcja |
| `local` | H2 in-memory (tryb PostgreSQL) | MaxMind z pliku `.mmdb` na dysku | Lokalny development |
| `test` | H2 in-memory (losowy URL) | Mock / stub | Testy automatyczne |

---

## Uruchomienie lokalne

### 1. Szybki start — H2 in-memory (bez PostgreSQL, bez Dockera)

```bash
export GEOIP_DB_PATH=./GeoLite2-Country.mmdb
mvn clean spring-boot:run -Dspring-boot.run.profiles=local
```

Panel H2: [http://localhost:8080/h2-console](http://localhost:8080/h2-console) (login: `sa`, hasło: puste).

### 2. Pełne środowisko — PostgreSQL + Docker

```bash
# Tylko baza danych
docker compose up -d postgres
mvn clean spring-boot:run

# Całość: aplikacja + baza
docker compose up --build -d
```

### 3. Przykładowe wywołania cURL

```bash
# Tworzenie kuponu
curl -X POST http://localhost:8080/api/v1/coupons \
  -H 'Content-Type: application/json' \
  -H 'Accept-Language: pl' \
  -d '{"code": "LATO24", "maxUses": 100, "countryCode": "PL"}'

# Realizacja kuponu
curl -X POST http://localhost:8080/api/v1/coupons/redeem \
  -H 'Content-Type: application/json' \
  -H 'Accept-Language: en' \
  -d '{"code": "LATO24", "userId": "user-123"}'
```

Dokumentacja Swagger UI: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)
Metryki Actuator: [http://localhost:8080/actuator](http://localhost:8080/actuator)
Metryki Prometheus: [http://localhost:8080/actuator/prometheus](http://localhost:8080/actuator/prometheus)
Metryki Prometheus: [http://localhost:8080/actuator/prometheus](http://localhost:8080/actuator/prometheus)

---

## HTTP API — Kody odpowiedzi

| Kod | Opis |
|-----|------|
| `200 OK` | Kupon zrealizowany pomyślnie |
| `201 Created` | Kupon utworzony |
| `400 Bad Request` | Błąd walidacji danych wejściowych lub niedostępna geolokalizacja |
| `403 Forbidden` | Kraj IP użytkownika nie zgadza się z krajem kuponu |
| `404 Not Found` | Kupon o podanym kodzie nie istnieje |
| `409 Conflict` | Kupon już istnieje / limit użyć wyczerpany / użytkownik już zrealizował ten kupon |
| `500 Internal Server Error` | Nieoczekiwany błąd serwera |
| `503 Service Unavailable` | Zewnętrzny serwis geolokalizacji niedostępny |

Przykładowy format odpowiedzi błędu:

```json
{
  "timestamp": "2026-05-25T10:00:00Z",
  "status": 409,
  "error": "Conflict",
  "message": "Kupon o podanym kodzie już istnieje: LATO24",
  "path": "/api/v1/coupons"
}
```


---
## Metryki Prometheus
Serwis eksponuje dedykowane metryki biznesowe dostępne pod `GET /actuator/prometheus`.
| Metryka | Typ | Etykieta | Opis |
|---------|-----|----------|------|
| `coupon_total` | Gauge | `status="active"` | Liczba kuponów z dostępnymi użyciami (`currentUses < maxUses`) |
| `coupon_total` | Gauge | `status="exhausted"` | Liczba kuponów z wyczerpanym limitem (`currentUses >= maxUses`) |
| `coupon_usage_ratio` | Gauge | `code="<KOD>"` | Stosunek `currentUses / maxUses` dla każdego kuponu (zakres `0.0–1.0`) |
### Jak działają metryki
- `coupon_total` — globalne liczniki odpytujące bazę przy każdym scrapie Prometheusa (wartości zawsze aktualne).
- `coupon_usage_ratio` — miernik rejestrowany automatycznie przy tworzeniu kuponu oraz inicjalizowany dla wszystkich istniejących kuponów przy starcie aplikacji.
### Przykładowe zapytania PromQL (Grafana)
```promql
# Liczba aktywnych vs wyczerpanych kuponów
coupon_total
# Kupony, których zostało mniej niż 20% użyć (kandydaci do alertu)
coupon_usage_ratio > 0.8
# Ranking kuponów od najbardziej zużytych
sort_desc(coupon_usage_ratio)
# Konkretny kupon
coupon_usage_ratio{code="LATO24"}
```
### Przykładowe alerty (Grafana Alerting)
| Alert | Warunek | Znaczenie |
|-------|---------|-----------|
| Kupon na wyczerpaniu | `coupon_usage_ratio > 0.9` | Zostało < 10% użyć |
| Kupon wyczerpany | `coupon_usage_ratio == 1.0` | Limit osiągnięty |
| Wzrost wyczerpanych | `delta(coupon_total{status="exhausted"}[5m]) > 0` | Nowy wyczerpany kupon |
---

## Wymagania

- Java 21+
- Maven 3.9+
- PostgreSQL 16+ (opcjonalnie — profil `local` używa H2)
- Plik `GeoLite2-Country.mmdb` (tylko profil `local`)

---

## Możliwości dalszego rozwoju

### 1. Maskowanie haseł i sekretów w konfiguracji

Aktualnie dane wrażliwe (np. klucze API) są parametryzowane przez zmienne środowiskowe (`${DB_PASSWORD}`), co jest minimalnym standardem. Do dalszej poprawy:

- Integracja z **HashiCorp Vault** lub **AWS Secrets Manager** do centralnego zarządzania sekretami.
- Maskowanie wartości wrażliwych w logach (`spring.security.oauth2`, Logback `MaskingPatternLayout`).
- Skanowanie kodu pod kątem przypadkowo wpisanych haseł (np. narzędzie **Trufflehog** lub **GitGuardian** w CI/CD).

### 2. Rozszerzenie obsługi języków / automatyczne tłumaczenie

Obecna i18n opiera się na statycznych plikach `messages_*.properties`. Możliwe kierunki:

- Dodanie kolejnych języków (DE, FR, ES, UK) przez dopisanie nowych plików właściwości.
- Integracja z zewnętrznym serwisem tłumaczeń (**DeepL API**, **Google Translate API**) do dynamicznego generowania komunikatów dla nieobsługiwanych języków — zamiast fallbacku do angielskiego.
- Zarządzanie tłumaczeniami przez zewnętrzną platformę (np. **Lokalise**, **Crowdin**) bez konieczności przebudowywania aplikacji.

### 3. Ochrona przed atakami DDoS / Rate Limiting

Aktualne endpointy nie mają ograniczeń liczby żądań. Do zaimplementowania:

- **Rate Limiting** na poziomie aplikacji — biblioteka **Bucket4j** z backendem w Redis (limit na IP lub userId).
- **Rate Limiting** na poziomie infrastruktury — konfiguracja **nginx** (`limit_req_zone`) lub **AWS WAF** / **Cloudflare**.
- Blokowanie podejrzanych IP na poziomie warstwy sieciowej.
- **CAPTCHA** lub **challenge-response** dla podejrzanego ruchu.
- Monitoring anomalii w ruchu przez **Grafana Alerts** bazujące na metrykach Prometheus (np. `http_server_requests_seconds_count`).

### 4. Pełny CRUD kuponów z panelem UI

Aktualne API pozwala tylko na tworzenie i realizację kuponów. Rozbudowa:

- Endpointy: `GET /api/v1/coupons` (lista z paginacją), `GET /api/v1/coupons/{id}`, `PUT /api/v1/coupons/{id}` (edycja limitu/kraju), `DELETE /api/v1/coupons/{id}` (soft-delete).
- Kontrola dostępu **RBAC** (Spring Security + JWT): rola `ADMIN` zarządza kuponami, rola `USER` tylko je realizuje.
- **Panel administracyjny UI** (np. React/Next.js) z:
  - Tabelą kuponów z filtrowaniem i sortowaniem.
  - Wykresem wykorzystania kuponów w czasie (integracja z metrykami Prometheus → Grafana).
  - Mapą aktywności per kraj.
  - Podglądem historii realizacji per kupon.

### 5. Powiadomienia i asynchroniczność (Outbox Pattern)

Po osiągnięciu limitu kuponu — powiadomienie twórcy kampanii marketingowej:

- Zapis zdarzenia do tabeli `outbox` w tej samej transakcji co aktualizacja kuponu (gwarancja "at-least-once").
- Asynchroniczny konsumer (Spring `@Scheduled` lub **Debezium CDC**) wysyłający zdarzenie na **Apache Kafka**.
- Downstream serwis mailingowy (np. **SendGrid**, **Mailgun**) wysyłający e-mail do administratora kampanii.

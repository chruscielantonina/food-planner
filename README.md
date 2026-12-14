# FoodPlanner

Aplikacja webowa do planowania posiłków z inteligentnymi rekomendacjami, analizą wartości odżywczych, domową spiżarnią i listami zakupów. Projekt powstał w ramach pracy inżynierskiej.

## Najważniejsze funkcje

- **Konto i role**: rejestracja, logowanie (JWT), edycja i usuwanie konta, panel administratora (konto admina jest chronione przed usunięciem).
- **Profil dietetyczny**: automatyczne wyliczanie zapotrzebowania kalorycznego (CPM) i makroskładników na podstawie celu, wykluczenia dietetyczne oparte na tagach.
- **Baza składników**: wspólna baza z wyszukiwaniem (zweryfikowane składniki na początku), dodawanie i edycja niezweryfikowanych składników, weryfikacja i ukrywanie przez admina. Wartości odżywcze podawane na 100 g, łącznie z witaminami i minerałami.
- **Tagi**: kategoryzacja posiłków (np. wegańskie, śniadanie, bez glutenu).
- **Baza posiłków**: prywatna baza użytkownika, filtrowanie po tagach, udostępnianie do bazy globalnej, warianty dań, ulubione, przepis w krokach, nazwy PL/EN.
- **Kalendarz i rekomendacje**: widok tygodniowy i dzienny, generowanie planu z uwzględnieniem celu kalorycznego, wykluczeń i produktów ze spiżarni (Zero Waste, krótkie daty ważności), rekomendacja pojedynczego posiłku, gotowanie na zapas (porcje rozbite na kilka dni).
- **Dziennik i analityka**: bilans energii i makroskładników dnia, spożycie witamin i minerałów z procentem RWS, podsumowanie okresowe.
- **Spiżarnia**: produkty z ilościami i datami ważności.
- **Listy zakupów**: generowanie z planu posiłków (przeliczanie i sumowanie gramatur), odejmowanie zapasów ze spiżarni, własne pozycje, oznaczanie kupionych i przenoszenie ich do spiżarni.

Interfejs jest dostępny po polsku i po angielsku.

## Technologie

| Warstwa | Technologie |
|---|---|
| Backend | Java 21, Spring Boot 4.1 (Web MVC, Data JPA, Security, Validation), JWT (jjwt 0.12), Lombok, springdoc-openapi (Swagger UI), Maven |
| Baza danych | PostgreSQL 16 |
| Frontend | React 19, TypeScript, Vite, Tailwind CSS 4, TanStack React Query, React Router, i18next (PL/EN), Axios |
| Uruchomienie | Docker, Docker Compose, nginx (serwuje frontend i przekazuje `/api` do backendu) |
| Testy | JUnit 5, Mockito, Spring Boot Test |

## Uruchomienie (Docker Compose)

Wymagania: Docker Desktop (lub Docker Engine z Docker Compose).

1. W katalogu głównym projektu skopiuj plik ze zmiennymi środowiskowymi i uzupełnij wartości:

   ```bash
   cp .env.example .env
   ```

   | Zmienna | Opis |
      |---|---|
   | `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | nazwa bazy i dane logowania do PostgreSQL |
   | `JWT_SECRET` | klucz do podpisywania tokenów JWT (co najmniej 32 znaki) |
   | `ADMIN_EMAIL`, `ADMIN_PASSWORD` | dane konta administratora tworzonego przy pierwszym starcie |

2. Zbuduj i uruchom wszystkie kontenery:

   ```bash
   docker compose up --build
   ```

3. Po uruchomieniu aplikacja jest dostępna pod adresami:

   | Usługa | Adres |
      |---|---|
   | Frontend | http://localhost:5173 |
   | Backend (REST API) | http://localhost:8080/api |
   | Swagger UI | http://localhost:8080/swagger-ui.html |
   | Specyfikacja OpenAPI (JSON) | http://localhost:8080/v3/api-docs |
   | PostgreSQL | `localhost:5432` |

Zatrzymanie: `docker compose down`. Usunięcie także danych bazy (np. po zmianie schematu): `docker compose down -v`.

Schemat bazy jest tworzony i aktualizowany automatycznie przez Hibernate (`spring.jpa.hibernate.ddl-auto=update`). Przy pierwszym starcie backend tworzy konto administratora z `.env` i wczytuje dane startowe ze skryptów `init-ingredients.sql`, `init-tags.sql` i `init-meals.sql`.

## Uruchomienie lokalne (bez kontenerów aplikacji)

Wymagania: JDK 21, Node.js 22, Docker (tylko dla bazy danych).

1. Uruchom samą bazę danych:

   ```bash
   docker compose up -d db
   ```

2. Backend (czyta zmienne z pliku `.env` w katalogu głównym):

   ```bash
   cd backend
   ./mvnw spring-boot:run
   ```

   Na Windowsie: `mvnw.cmd spring-boot:run`. Backend działa na http://localhost:8080.

3. Frontend:

   ```bash
   cd frontend
   npm install
   npm run dev
   ```

   Frontend działa na http://localhost:3000 (ten adres jest dopuszczony w konfiguracji CORS backendu) i domyślnie łączy się z `http://localhost:8080/api`. Inny adres API można ustawić zmienną `VITE_API_URL`.

## Dokumentacja API (Swagger)

Pełna dokumentacja REST API jest generowana automatycznie z kodu przez springdoc-openapi i dostępna w Swagger UI pod adresem http://localhost:8080/swagger-ui.html. Endpointy są pogrupowane według kontrolerów.

Wywoływanie zabezpieczonych endpointów z poziomu Swagger UI:

1. Rozwiń `POST /api/auth/login`, kliknij **Try it out** i podaj e-mail oraz hasło.
2. Skopiuj wartość `token` z odpowiedzi.
3. Kliknij **Authorize** (u góry strony), wklej token i zatwierdź.

Token jest zapamiętywany po odświeżeniu strony. Rejestracja i logowanie (`/api/auth`) nie wymagają tokena.

## Testy

```bash
cd backend
./mvnw test
```

Testy jednostkowe serwisów i kontrolerów korzystają z Mockito. Test `FoodPlannerApplicationTests` uruchamia cały kontekst aplikacji, więc wymaga działającej bazy danych (`docker compose up -d db`).

Kontrola typów i lint frontendu:

```bash
cd frontend
npm run build
npm run lint
```

## Struktura projektu

```
.
├── docker-compose.yml        # baza danych, backend i frontend
├── .env.example              # wzór zmiennych środowiskowych
├── backend/                  # Spring Boot (REST API)
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/chrus/foodplanner/
│       │   ├── config/       # konfiguracja OpenAPI (Swagger)
│       │   ├── controller/   # kontrolery REST (/api/...)
│       │   ├── dto/          # obiekty żądań i odpowiedzi
│       │   ├── exception/    # globalna obsługa błędów (ProblemDetail)
│       │   ├── model/        # encje JPA i typy wyliczeniowe
│       │   ├── repository/   # repozytoria Spring Data JPA
│       │   ├── security/     # JWT, Spring Security, konto admina i dane startowe
│       │   └── service/      # logika biznesowa (rekomendacje, analityka, listy zakupów...)
│       ├── main/resources/   # application.properties, skrypty init-*.sql
│       └── test/             # testy jednostkowe
└── frontend/                 # React + TypeScript (Vite)
    ├── Dockerfile
    ├── nginx.conf            # serwowanie aplikacji i proxy /api do backendu
    └── src/
        ├── api/              # klient HTTP (Axios) i obsługa błędów
        ├── components/       # strony i okna modalne
        ├── context/          # kontekst uwierzytelnienia
        ├── i18n/             # tłumaczenia PL/EN
        ├── types/            # typy TypeScript odpowiadające DTO backendu
        └── utils/            # funkcje pomocnicze
```

## Główne moduły API

| Ścieżka | Moduł |
|---|---|
| `/api/auth` | rejestracja, logowanie, wylogowanie |
| `/api/users` | konto użytkownika, zarządzanie użytkownikami (admin) |
| `/api/profile` | profil dietetyczny i wyliczone cele |
| `/api/exclusions` | wykluczenia dietetyczne |
| `/api/ingredients` | baza składników |
| `/api/tags` | tagi |
| `/api/meals` | baza posiłków, warianty, ulubione |
| `/api/schedule` | kalendarz posiłków i dziennik |
| `/api/recommendations` | generowanie planu i rekomendacje |
| `/api/meal-prep` | gotowanie na zapas |
| `/api/analytics` | bilans dnia, witaminy, podsumowanie okresowe |
| `/api/pantry` | spiżarnia |
| `/api/shopping-lists` | listy zakupów |
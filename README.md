# Zaliczka na delegację — Camunda 8

Projekt demonstracyjny: obsługa wniosku o zaliczkę na delegację na **Camundzie 8** (Zeebe) i **Spring Boot**. Dwa procesy BPMN, reguła DMN, formularze Camundy, element template, job workery w Javie i kursy walut pobierane z API NBP.

To nie jest gotowy produkt. Projekt pokazuje modelowanie procesów i połączenie ich z kodem, jest w trakcie rozwoju i ma uproszczenia opisane niżej.

> **English summary.** A demo of a business-trip cash advance on Camunda 8: two BPMN processes (the advance request with a DMN approval rule, and a daily NBP exchange-rate import with an operator fallback), Camunda Forms, an element template, Spring Boot job workers and H2. Process labels are in Polish on purpose (business users), Java code is in English. The test UI and the tests were generated with AI.

## Spis treści

- [Procesy](#procesy)
- [Reguła DMN i formularze](#reguła-dmn-i-formularze)
- [Co jest w repozytorium](#co-jest-w-repozytorium)
- [Decyzje projektowe](#decyzje-projektowe)
- [Uproszczenia i mocki](#uproszczenia-i-mocki)
- [Uwagi](#uwagi)
- [Jak uruchomić](#jak-uruchomić)

## Procesy

### 1. Wniosek o zaliczkę (`wniosek-zaliczka`)

![Proces: wniosek o zaliczkę](docs/img/wniosek-zaliczka.png)

1. Pracownik wypełnia formularz: typ delegacji, cel, kwota, waluta, rachunek, opcjonalnie planowane koszty.
2. Kwota w walucie obcej jest przeliczana na PLN po kursie NBP z bazy. Przy PLN script task w FEEL przepisuje kwotę.
3. Reguła DMN decyduje, czy potrzebna jest akceptacja przełożonego.
4. Jeśli tak, worker wyznacza przełożonego, a ten akceptuje albo odrzuca wniosek. Po 5 minutach bez decyzji wysyłane jest przypomnienie (timer nieprzerywający).
5. Zaakceptowany wniosek, albo taki, który nie wymaga akceptacji, trafia do działu płatności (zadanie grupowe).
6. Status (WYPLACONY / ODRZUCONY) jest zapisywany w bazie aplikacji, a wnioskujący dostaje powiadomienie.

### 2. Synchronizacja kursów NBP (`synchronizacja-kursow-nbp`)

![Proces: synchronizacja kursów NBP](docs/img/synchronizacja-kursow-nbp.png)

- Start z harmonogramu (pn–pt 12:30, cron w Zeebe liczony w UTC) albo ręcznie. Przy starcie ręcznym operatorem zostaje osoba uruchamiająca.
- Worker pobiera dwie ostatnie tabele A (kursy średnie) z API NBP i zapisuje kursy EUR i USD.
- **Awaria NBP:** worker ponawia próbę co 10 s. Po wyczerpaniu prób rzuca **błąd BPMN** `NBP_ERROR`, a proces przekazuje sprawę operatorowi. Operator dostaje powiadomienie i zadanie: wpisuje kursy ręcznie albo uruchamia import ponownie.
- Zadanie operatora ma **formularz zewnętrzny** (`externalReference`): obsługa przez API zadań, a nie przez Tasklist.

## Reguła DMN i formularze

**Czy wniosek wymaga akceptacji** (`wymaga-akceptacji`, hit policy UNIQUE):

![Tabela DMN](docs/img/wymaga-akceptacji.png)

**Formularze Camundy** (dane przykładowe):

| Wniosek | Akceptacja przełożonego | Wypłata |
|---|---|---|
| ![Formularz wniosku](docs/img/form-wniosek-zaliczka.png) | ![Formularz akceptacji](docs/img/form-akceptacja-zaliczki.png) | ![Formularz wypłaty](docs/img/form-platnosc-zaliczki.png) |

## Co jest w repozytorium

```
src/test/java/.../JobTypesTest  zgodność typów jobów: BPMN ↔ @JobWorker (patrz „Uwagi”)

src/main/resources/
├── bpmn/                     procesy (Camunda Modeler)
├── dmn/                      reguła akceptacji
├── forms/                    formularze Camundy
├── schema.sql                tabele aplikacji: currency_rate, travel_advance
└── static/portal.html        frontend testowy (patrz „Uwagi”)
.camunda/element-templates/   szablon „Powiadomienie aktora” dla Modelera

src/main/java/pl/romaniec/traveladvance/
├── TravelAdvanceApplication  start Spring Boot + wdrożenie modeli (@Deployment)
├── request/                  wniosek o zaliczkę
│   ├── AdvanceRequestWorkers   job workery: przeliczenie, przełożony, zapis statusu, powiadomienia
│   ├── AdvanceRequestVariables nazwy zmiennych procesu (stałe)
│   ├── AdvanceRequestJobTypes  id procesu i typy jobów (stałe)
│   ├── NotificationVariables   zmienne powiadomienia (@VariablesAsType)
│   ├── NotificationKind        rodzaje powiadomień z element template
│   ├── TravelAdvanceRepository zapis stanu wniosku (JdbcTemplate, H2)
│   ├── ManagerHrService        interfejs: przełożony pracownika
│   ├── MockManagerHrService    mock (profil demo): mapa przełożonych
│   └── HrSystemManagerHrService miejsce na integrację z systemem kadrowym (profil inny niż demo, niezaimplementowane)
├── nbp/                      kursy walut
│   ├── NbpClient               klient REST API NBP
│   ├── ExchangeRateWorkers     import kursów, wyznaczenie operatora, ręczny zapis kursów
│   ├── ExchangeRateVariables   nazwy zmiennych procesu (stałe)
│   ├── ExchangeRateJobTypes    id procesu, typy jobów i kod błędu BPMN (stałe)
│   └── ExchangeRateRepository  kursy w bazie, kurs obowiązujący na dziś
└── web/                      frontend testowy, tylko w profilu demo (patrz „Uwagi”)
    ├── PortalController        zadania z formularzami Camundy
    └── OperatorController      zadanie z formularzem zewnętrznym, ręczny start importu
```

## Decyzje projektowe

- **Kurs z bazy, nie z NBP w trakcie wniosku.** Kursy pobiera osobny proces, a wniosek czyta je z bazy. Awaria NBP nie blokuje wniosków. Obowiązuje kurs z najnowszej tabeli **sprzed dzisiaj**, bo kurs ogłoszony dziś obowiązuje od jutra.
- **Dwa rodzaje błędów.** Awaria NBP jest przewidziana, więc po ponowieniach proces kieruje ją do operatora (błąd BPMN). Brak kursu przy przeliczeniu to błąd nieprzewidziany: powstaje incydent w Operate; należy usunąć przyczynę i ponowić zadanie (Retry).
- **Bezpieczna ścieżka domyślna.** Bramka „Wymaga akceptacji?” ma warunek tylko na „nie”, a ścieżką domyślną jest akceptacja. Gdy reguła DMN nic nie zwróci, wniosek trafia do przełożonego, a nie od razu do wypłaty.
- **Idempotentność.** Job może zostać dostarczony więcej niż raz (*at least once*), więc zapisy robią `MERGE`: status po kluczu instancji procesu, kursy po walucie i dacie tabeli.
- **Jeden worker powiadomień + element template.** Rodzaj powiadomienia, adresata i treść ustawia się w Modelerze z gotowego komponentu. Nowe powiadomienie to zmiana w modelu, bez nowego typu joba.
- **Ręczne kończenie joba (przykład).** Worker powiadomień ma `autoComplete = false` i sam kończy job (`newCompleteCommand`) albo zgłasza niepowodzenie (`newFailCommand` z ponowieniem). Przy mocku nie jest to potrzebne, bo wynik jest znany od razu. Pokazuje mechanizm, który ma sens przy asynchronicznym API, np. zewnętrznym serwisie mailowym.
- **Nazwy zmiennych i typy jobów w stałych.** Osobne klasy dla każdego procesu, używane w workerach, kontrolerach i adnotacjach `@JobWorker` / `@Variable` (zalecenie z best practices Camundy).
- **Mock za interfejsem, wybór przez profil.** Worker zależy od `ManagerHrService`. W profilu `demo` działa mock, a w innym profilu implementacja dla systemu kadrowego (na razie zgłasza wyjątek).
- **Przyjęcie zadania do realizacji.** Zadanie grupowe (dział płatności) trzeba przyjąć, zanim się je zakończy. Zakończyć może tylko osoba, która je przyjęła.

## Uproszczenia i mocki

| Element | Stan |
|---|---|
| Przełożeni (`MockManagerHrService`, profil `demo`) | mapa w kodzie zamiast systemu kadrowego |
| Rachunek bankowy | podawany we wniosku; w praktyce pochodziłby z systemu kadrowo-płacowego |
| Powiadomienia | log w konsoli (`[MAIL mock]`) zamiast maila |
| Podwójna wysyłka | Job może przyjść ponownie (*at least once*), np. gdy mail poszedł, a potwierdzenie do Camundy nie dotarło. Mock pamięta klucze wysłanych jobów (w pamięci aplikacji) i duplikat kończy bez ponownej wysyłki. Produkcyjnie: klucz joba jako klucz idempotencji w API mailowym. |
| Wypłata | formularz z danymi przelewu, bez wysyłki przelewu |
| Logowanie i uprawnienia | Frontend testowy nie ma logowania, użytkownika wybiera się z listy, a każdy może przejąć i zakończyć dowolne zadanie. Aplikacja łączy się z Camundą bez uwierzytelniania (`auth: none`, lokalny C8 Run). |
| Baza | H2 |
| Waluty | EUR i USD |

## Uwagi

**Frontend i testy powstały z pomocą AI.** Frontend (`portal.html` i kontrolery w pakiecie `web`) służy wyłącznie do testowania procesów. `JobTypesTest` sprawdza bez uruchamiania Camundy, czy każdy typ joba z plików BPMN ma worker z `@JobWorker` i czy każdy worker jest używany w modelu.

**Nazewnictwo.** Zakładam, że procesy mogą być zarządzane przez użytkowników biznesowych w podejściu low-code, dlatego identyfikatory procesów, typy jobów, zmienne i etykiety są po polsku.

## Jak uruchomić

Wymagania: JDK 21, Maven, **Camunda 8 Run** (lokalna dystrybucja Camundy 8).

1. Pobierz Camunda 8 Run (wersja 8.8 lub nowsza), rozpakuj i uruchom: `c8run start` (na Windows `c8run.exe start`). Instrukcja: [docs.camunda.io – Camunda 8 Run](https://docs.camunda.io/docs/self-managed/quickstart/developer-quickstart/c8run/).
2. W katalogu projektu: `mvn spring-boot:run`. Aplikacja wstaje na porcie 8090 z profilem `demo` (ustawionym w `application.yaml`), wdraża procesy, DMN i formularze i tworzy tabele w `./data`.
3. Otwórz:
   - frontend testowy: http://localhost:8090/portal.html
   - Operate (podgląd instancji, incydenty): http://localhost:8080/operate (login `demo` / `demo`)
   - konsola bazy: http://localhost:8090/h2-console (JDBC URL `jdbc:h2:file:./data/zaliczka;AUTO_SERVER=TRUE`, użytkownik `sa`, bez hasła)

## Technologie

Camunda 8 (Zeebe, Operate, Tasklist, FEEL, DMN, Camunda Forms) · Spring Boot 3.5 · `camunda-spring-boot-starter` 8.8 · Java 21 · H2 · JdbcTemplate · JUnit 5

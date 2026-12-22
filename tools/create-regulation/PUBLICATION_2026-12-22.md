# Regulaminy turniejowe v2026-12-22 — przygotowanie publikacji

Stan: opublikowane i aktywowane na **DEV, TEST i PROD**.

## Wykonane na DEV

- Projekt: `soccer-dev-1744877837`.
- Global: `8xCUl6KlZtKuPkJXTCWG`, 20 języków.
- BD: `1t9OobwdRvPRUIiqYIg1`, en/bn.
- Publikacja istniejącym `create-regulation.js dev ...` utworzyła dwa nowe dokumenty.
- `published-regulations.json` zawiera ID według wersji, środowiska i wariantu.
  TEST i PROD uzupełniono po osobnych publikacjach opisanych poniżej.
  Sync gałęzi nie kopiuje Firestore.
- Przyszłe ręczne turnieje ze wspólnych szablonów mają `regulationVersion=2026-12-22`.
  CLI dobiera właściwe ID dla środowiska i rynku. Brak publikacji zatrzymuje tworzenie
  zamiast używać ID DEV. Jawne ID w historycznych JSON-ach zachowują dawną obsługę.
- Nowy przejściowy turniej Global: `global_rules_20261222_b207ab7d99408ad302f9`,
  `❄️ Solstice Tactics Trophy`; koniec zapisów 2027-01-09T22:59:00Z,
  koniec meczów 2027-01-16T22:59:00Z, limit 10, bez nagród pieniężnych.
- Nazwę wygenerował `gemini-3.5-flash` w Vertex AI DEV, z kontekstem poprzednika
  i dat. Pierwsza próba autoryzacji kluczem Admin nie powiodła się bez zapisów;
  właściwa próba użyła zalogowanego konta Cloud CLI. Nie użyto nazwy zastępczej.
- Nowy turniej i zmiana `settings/globalTournamentAutomation.anchorTournamentId`
  zostały zapisane w jednej transakcji, po sprawdzeniu braku następcy/aktywnej
  generacji i ponownym odczycie źródeł. Automat pozostaje włączony.
- Porównano wszystkie 40 istniejących turniejów przed/po: zero zmian i usunięć.
  Stare dokumenty regulaminów i ich akceptacje nie zostały nadpisane.
- Ponowny odczyt DEV potwierdził zgodność obu dokumentów głównych i wszystkich
  22 tłumaczeń z payloadami, wybór nowych ID przez oba szablony i poprawny anchor.
  Kontrola automatu zwróciła `not_due`, bez utworzenia kolejnego turnieju.
- Testy importerów i wyboru regulaminu: 20 passed, 0 failed. Zmiany nie wymagają
  kompilacji Androida ani wdrożenia backendu.

## Wykonane na TEST — 22 grudnia 2026

- Zweryfikowany sync: `test@0ec4318b9e884ed8f6b64836007d031677630cf3`, zawierający
  commit `71cbaaa1`; pliki regulaminów i narzędzi zgodne z przygotowaną wersją.
- Projekt: `soccer-test-1753740291`. Nie znaleziono wcześniejszej publikacji tych
  wersji przed utworzeniem dokumentów.
- Global: `uX5wK1Kc67rb1oDAyGwd`; BD: `9opnhzHKzsK6kpdr6K3V`.
  Oba opublikowano przez `create-regulation.js test ...`, bez nadpisywania starych.
- `published-regulations.json` zawiera właściwe ID TEST dla przyszłych szablonów;
  brak fallbacku na DEV. Te ID są wynikiem publikacji po syncu, więc należy zachować
  aktualizację mapy również w kolejnych syncach repozytorium.
- Nowy przejściowy turniej: `global_rules_20261222_b207ab7d99408ad302f9`,
  `❄️ Frostbite Gridiron Cup`, regulamin Global TEST. Koniec zapisów
  2027-01-09T22:59:00Z, koniec meczów 2027-01-16T22:59:00Z; 10 uczestników,
  bez nagród pieniężnych. Nazwę wygenerował Vertex AI TEST, `gemini-3.5-flash`.
- Utworzenie nowego turnieju i przełączenie anchoru odbyło się w jednej transakcji,
  z kontrolą kontekstu, dat, aktywnej generacji i potencjalnego następcy.
- Ponowne odczyty potwierdziły zgodność obu dokumentów głównych i 22 tłumaczeń.
- Próbny turniej BD utworzony zwykłym CLI z `regulationVersion` otrzymał właściwe
  ID TEST, pulę 1000 BDT i pierwszą nagrodę 1000 BDT. Zweryfikowane metadane:
  BD, minimum 18 lat, bKash/Rocket. Usunięto tylko ten pusty rekord próbny po teście.
- 20 testów narzędzi przeszło, zero błędów. Rzeczywiste wywołanie istniejącego
  schedulera `firebase-schedule-createNextGlobalTournament-us-central1` na TEST
  zakończyło się `not_due`, nowy anchor w logu, brak przedwczesnego następcy.
  Log: 2026-12-22T14:40:20.481187Z. Scheduler nadal włączony, 09:00 Europe/Warsaw.
- Po porównaniu ze stanem sprzed publikacji: wszystkie 34 istniejące turnieje
  i 5 wcześniejszych dokumentów regulaminów bez zmian i usunięć.
- Bez nowej publikacji Androida, bez deployu backendu i bez zmian w PROD.

## Wykonane na PROD — 22 grudnia 2026

- Zweryfikowany `prod@b11de22c1b4610693e70008ed7399fdb92bcaa57` zawiera regulaminy
  i kod wyboru wersji z `71cbaaa1`. Nie zawierał jeszcze commita `6912bd6d`
  (wyłącznie zapis ID TEST i jego dokumentacja); treść regulaminów i kod narzędzi
  były identyczne z przetestowanymi. ID środowisk są teraz zachowane w jednej mapie.
- Projekt: `soccer-prod-1754048346`. Sprawdzono brak wcześniejszej publikacji tych
  wersji przed utworzeniem dwóch nowych dokumentów istniejącym CLI.
- Global: `Gaz94Ghgnm0qzuxWFSWa`, 20 języków.
- BD: `WVuw9bnw7fQ3pd7XM7Cw`, en/bn. Pula 1000 BDT, pierwsze miejsce 1000 BDT,
  minimum 18 lat, bKash/Rocket — metadane potwierdzone odczytem i walidatorem CLI.
- Mapa `published-regulations.json` zawiera ID PROD; wspólne szablony przyszłych
  turniejów poprawnie rozwiązują `regulationVersion` dla właściwego rynku i PROD.
  Nie tworzono próbnego turnieju BD na produkcji.
- Nowy przejściowy turniej: `global_rules_20261222_b207ab7d99408ad302f9`,
  `❄️ January Tactical Snowbowl`, regulamin Global PROD. Koniec zapisów
  2027-01-07T22:59:00Z, koniec meczów 2027-01-14T22:59:00Z, limit 10, bez nagród
  pieniężnych. Nazwę wygenerował Vertex AI PROD, `gemini-3.5-flash`, z kontekstem
  poprzednika i dat. Nie przenoszono nazwy ani dat z TEST.
- Nowy dokument turnieju i przełączenie anchoru zapisano atomowo z kontrolą
  aktualnego kontekstu, dat, aktywnej generacji i potencjalnego następcy.
  Nie zmieniono limitu ani 9 zapisów w dotychczasowym turnieju Global.
- Ponowne odczyty potwierdziły zgodność obu dokumentów głównych i 22 tłumaczeń.
- Rzeczywiste wywołanie istniejącego schedulera PROD zakończyło się `not_due`,
  z nowym anchorem i `successorId=null`; nie utworzono kolejnego turnieju.
  Log: 2026-12-22T15:01:33.122983Z. Scheduler włączony, 09:00 Europe/Warsaw.
- Porównanie całego zbioru sprzed operacji: 34 istniejące turnieje i 5 wcześniejszych
  regulaminów bez zmian i usunięć. Dodano tylko dwa regulaminy i jeden nowy turniej,
  a w ustawieniach przełączono anchor.
- Bez nowej publikacji Androida i bez deployu backendu. Wynik nie stanowi testu
  fizycznego ekranu akceptacji ani rzeczywistego przyszłego automatycznego utworzenia
  następcy; sprawdzono dane, wybór wersji w CLI i aktualny przebieg schedulera.
- ID publikacji powstają po syncach. Końcowy sync dev→test→prod powinien przenieść
  mapę ID i ten zapis do wszystkich gałęzi, **bez ponownej publikacji dokumentów**.

## Podstawa i zakres

| Wariant | Nowy plik | Aktualny dokument PROD stanowiący podstawę |
| --- | --- | --- |
| Global | `GLOBAL-regulation-2026-12-22.json` | `kMkYf7Y7WEPNEXcJbj6E` |
| BD | `BD-regulation-2026-12-22.json` | `CRiNESlvbx8of5g1L495` |

Podstawę odczytano z PROD 22 grudnia 2026. Global zachowuje wszystkie 20 języków:
am, ar, bn, de, en, es, fa, fr, hi, km, lo, mg, mn, my, ne, pl, si, so, sw, ur.
BD zachowuje en i bn. Dotychczasowe punkty pobrane z PROD pozostają identyczne;
dodano po dwa punkty w każdym języku. Global ma 13 punktów, BD 21.

Nie zmieniono zasad gry, punktacji, zegarów ani podatków. BD zachowuje minimum
18 lat, bezpłatny udział, pulę 1000 BDT dla pierwszego miejsca oraz bKash/Rocket.
Metadane nagród i warunków uczestnictwa są identyczne z aktualnym dokumentem BD.
Nazwa nowego dokumentu zawiera wersję datowaną. Angielski `body` zostanie utworzony
przez importer z pełnej listy nowych punktów, również do fallbacku.

## Nowe postanowienia — sens polski

1. Uczestnik korzystający z konta anonimowego (gościa) może zostać automatycznie
   wycofany, jeśli od co najmniej 24 godzin nie odnotowano aktywności w aplikacji
   ani na koncie, a usługa push potwierdzi brak jego rejestracji (`NotRegistered`).
   Sam brak adresu push, odmowa powiadomień lub przejściowy błąd wysyłki nie
   wystarcza. Kontrola odbywa się raz dziennie, więc wycofanie nie musi nastąpić
   dokładnie po 24 godzinach.
2. Wycofanie dotyczy tylko otwartych zapisów, przed utworzeniem par meczowych.
   Nie usuwa uczestników z turniejów trwających lub zakończonych i samo w sobie
   nie usuwa konta ani historii meczów. Uczestnik, który nadal ma dostęp do konta,
   może zapisać się ponownie przed terminem, na zwykłych zasadach i jeśli są wolne
   miejsca. Konta powiązane z metodą logowania nie podlegają temu wycofaniu.

Treść nie obiecuje wykrycia każdej deinstalacji, dostarczenia powiadomienia,
odzyskania konta gościa ani dokładnej chwili wycofania. Zachowanie kont anonimowych
i ich powiązanie z metodą logowania opisuje
[oficjalna dokumentacja Firebase](https://firebase.google.com/docs/auth/android/anonymous-auth).

## Walidacja bez zapisów

Katalog roboczy: `C:\Users\Dom\StudioProjects\Soccer`.

```powershell
node tools/create-regulation/create-regulation.js prod tools/create-regulation/GLOBAL-regulation-2026-12-22.json --dry-run
node tools/create-regulation/create-regulation.js prod tools/create-regulation/BD-regulation-2026-12-22.json --dry-run
```

Obie komendy wykonano poprawnie. Importer waliduje wszystkie tłumaczenia, długości
punktów i strukturę metadanych. Sprawdzono zgodność starych punktów z PROD.

## Komendy publikacji — wykonane, nie powtarzać dla tej wersji

```powershell
node tools/create-regulation/create-regulation.js prod tools/create-regulation/GLOBAL-regulation-2026-12-22.json
node tools/create-regulation/create-regulation.js prod tools/create-regulation/BD-regulation-2026-12-22.json
```

Każda komenda tworzy **nowy dokument** `regulations/{ID}` ze statusem `active`
oraz podkolekcje tłumaczeń w jednym batchu. Wypisze:
`Created regulation with Firestore ID: ...`. Zachować oba rzeczywiste nowe ID;
DEV/TEST mają odrębne ID. Ponowne wykonanie tworzy następny dokument.
Na TEST użyć argumentu `test` zamiast `prod`. Po każdej publikacji wpisać otrzymane
ID w `published-regulations.json`, do właściwego środowiska i wariantu. Dopiero
wtedy wspólne szablony pozwolą tworzyć przyszłe turnieje w tym środowisku.
Nie używać triggera 420: ten seeder odczytuje inne pliki `firebase/seed`.
Nie nadpisywać treści starych dokumentów ani nie dezaktywować ich podczas migracji.

## Przyszłe turnieje BD

Szablon `tools/create-tournament/tournament-config-bd.json` wybiera nową wersję
przez `regulationVersion`, a CLI zapisuje w utworzonym turnieju rzeczywiste ID
regulaminu z mapy środowiska. Własne nowe JSON-y mogą użyć tej samej wersji lub
jawnego `regulation`, ale nie obu pól jednocześnie. Przed tworzeniem nadal ustawić
właściwą nazwę i terminy; ta migracja nie przesuwa dat w szablonach.
Nie zmieniać JSON-ów opisujących już utworzone turnieje ani samych turniejów.
W pierwszym nowym turnieju sprawdzić ID, metadane nagród, treść EN/BN i akceptację.

## Przejście automatu Global na nową wersję

Odczytany początkowy anchor PROD (bez zmian):
`global_next_fe870e528dd1af21cb06833ffa9dc531d861cfd3`
(`🌌 New Year Gridiron Cup`, `registering`), regulamin `kMkYf7Y7WEPNEXcJbj6E`.
Przed migracją odczytać go ponownie — automat może już utworzyć następcę.

Automat **kopiuje `regulation` z poprzednika**. Publikacja dokumentu, zmiana
lokalnego `tournament-config.json` lub ponowny deploy 620 nie przełączy automatu.
Bootstrap zachowuje istniejące ustawienia. Pole `nextRegulationId` nie jest
obsługiwane. Wykrywanie ręcznego następcy wymaga zgodności regulaminu, więc turniej
z nowym ID nie zostanie sam adoptowany przez stary anchor.

Przy późniejszej, osobno zatwierdzonej migracji można użyć obecnego mechanizmu:

1. W kontrolowanym oknie zatrzymać automatyczne tworzenie i sprawdzić brak aktywnej
   generacji/następcy. Nie kasować dzienników ani historii automatu.
2. Utworzyć jeden nowy przejściowy turniej Global istniejącym CLI, z nowym ID
   regulaminu. Koniec zapisów: koniec rozgrywek aktualnego poprzednika; koniec
   rozgrywek: siedem dni później. Nazwa według dotychczasowej procedury AI;
   limit uczestników i warunki z aktualnych ustawień. Najpierw sprawdzić brak
   gotowego następcy, aby nie utworzyć duplikatu.
3. Przełączyć wyłącznie `settings/globalTournamentAutomation.anchorTournamentId`
   na nowy, zweryfikowany turniej, kontrolując w transakcji niezmieniony stan
   ustawień. Zachować pozostałe ustawienia i włączyć automat ponownie.
4. Sprawdzić nowy anchor i pierwszy wygenerowany z niego turniej: oba muszą
   wskazywać nowe ID regulaminu. Kolejne odziedziczą je automatycznie.
5. Zaktualizować lokalny szablon Global dla przyszłych ręcznych turniejów.

Na DEV zamiast oddzielnej pauzy wykonano atomową transakcję tworzącą nowy turniej
i przełączającą anchor. Ponowne odczyty oraz wykrycie aktywnej generacji chronią
przed wyścigiem z automatem; dotychczasowe turnieje nie są modyfikowane.
Ten sposób nie wymaga nowej wersji aplikacji ani backendu. Migracje na DEV, TEST
i PROD wykonano i zweryfikowano jak opisano powyżej.

## Granice przygotowania

Nie zmieniono istniejących regulaminów/turniejów. Nie wykonano deployu backendu
ani publikacji aplikacji. Wcześniej wdrożony verifier nie ma bramki po wersji regulaminu i nadal
sprawdza wszystkie kwalifikujące się turnieje `registering`; nowe dokumenty nie
zmieniają tego zakresu. Sama publikacja nie jest retroaktywną zgodą uczestników.

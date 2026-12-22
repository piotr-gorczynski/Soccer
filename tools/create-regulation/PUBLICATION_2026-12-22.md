# Regulaminy turniejowe v2026-12-22 — przygotowanie publikacji

Stan: opublikowane i aktywowane na **DEV**; **bez publikacji i zmian w TEST/PROD**.

## Wykonane na DEV

- Projekt: `soccer-dev-1744877837`.
- Global: `8xCUl6KlZtKuPkJXTCWG`, 20 języków.
- BD: `1t9OobwdRvPRUIiqYIg1`, en/bn.
- Publikacja istniejącym `create-regulation.js dev ...` utworzyła dwa nowe dokumenty.
- `published-regulations.json` zawiera ID według wersji, środowiska i wariantu.
  TEST/PROD pozostają puste do osobnej publikacji. Sync gałęzi nie kopiuje Firestore.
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

## Późniejsza publikacja na PROD — komendy jeszcze niewykonane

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
Ten sposób nie wymaga nowej wersji aplikacji ani backendu. Na TEST/PROD migracja
pozostaje osobnym krokiem po publikacji właściwych dokumentów w danym środowisku.

## Granice przygotowania

Nie zmieniono danych TEST/PROD ani istniejących regulaminów/turniejów. Nie wykonano
deployu backendu ani publikacji aplikacji. Wcześniej wdrożony verifier nie ma bramki po wersji regulaminu i nadal
sprawdza wszystkie kwalifikujące się turnieje `registering`; nowe dokumenty nie
zmieniają tego zakresu. Sama publikacja nie jest retroaktywną zgodą uczestników.

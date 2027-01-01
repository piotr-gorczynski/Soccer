# Cloud Scheduler na DEV i TEST

| Funkcja | DEV | TEST |
| --- | --- | --- |
| cleanupModerationAndLegalData | Automatycznie | Automatycznie |
| cleanupPushObservations | Automatycznie | Automatycznie |
| cleanupBangladeshPayouts | Automatycznie | Automatycznie |
| forceStartStuckMatches | Automatycznie | Ręcznie |
| startTournament | Automatycznie | Ręcznie |
| endTournament | Automatycznie | Ręcznie |
| expirePresence | Automatycznie | Ręcznie |
| expireStaleMatches | Automatycznie | Ręcznie |
| expireStaleInvites | Automatycznie | Ręcznie |
| createNextGlobalTournament | Ręcznie | Ręcznie |
| verifyInactiveFcmRegistrations | Ręcznie | Ręcznie |
| cleanupInactiveUsers | Ręcznie | Ręcznie |
| deleteUnverifiedUsers | Ręcznie | Ręcznie |

Testując na TEST rozpoczęcie lub zakończenie turnieju, awaryjny start zegara, wygaśnięcie zaproszenia albo zmianę obecności, wywołaj odpowiednią funkcję ręcznie po przygotowaniu danych. Na DEV te funkcje działają zgodnie z harmonogramem. Ręczne uruchomienie funkcji sprzątającej może zmienić lub usunąć dane w całym wybranym środowisku.

## Ręczne uruchomienie

Ustaw w PowerShell właściwy projekt i nazwę funkcji z tabeli. Dla każdej funkcji Gen1 z tabeli można opublikować zdarzenie na istniejący temat Pub/Sub. Konto wywołujące potrzebuje uprawnienia `pubsub.topics.publish`.

```powershell
$project = 'soccer-test-1753740291' # DEV: soccer-dev-1744877837
$functionName = 'forceStartStuckMatches'
gcloud pubsub topics publish "firebase-schedule-$functionName-us-central1" --project=$project --message='{}'
gcloud functions logs read $functionName --region=us-central1 --project=$project --limit=20
```

Dla prywatnej funkcji Gen2 `createNextGlobalTournament` użyj tożsamości konta wykonawczego w danym projekcie. Operator potrzebuje uprawnienia do generowania tokenu OIDC tego konta.

```powershell
$functionName = 'createNextGlobalTournament'
$uri = gcloud functions describe $functionName --gen2 --region=us-central1 --project=$project '--format=value(serviceConfig.uri)'
if ($LASTEXITCODE -ne 0 -or -not $uri) { throw 'Nie udało się odczytać adresu funkcji.' }
$identity = "global-tournament-automation@$project.iam.gserviceaccount.com"
$token = gcloud auth print-identity-token --impersonate-service-account=$identity --audiences=$uri
if ($LASTEXITCODE -ne 0 -or -not $token) { throw 'Nie udało się pobrać tokenu OIDC.' }
Invoke-WebRequest -Method Post -Uri $uri -Headers @{ Authorization = "Bearer $token" }
```

## Wdrożenie i weryfikacja

Triggery wdrażające funkcje usuwają zbędne zadania Scheduler po udanym deployu. Funkcje i tematy Pub/Sub pozostają dostępne. Trigger `190-deploy-firestore-rules` przyjmuje `_SCHEDULER_POLICY_ONLY=true` wraz z `_EXPECTED_COMMIT` i stosuje całą politykę bez wdrażania reguł. Uruchom go z gałęzi zgodnej z `_ENVIRONMENT` (`dev` lub `test`). Tryb jest ograniczony do tych dwóch projektów.

```powershell
gcloud scheduler jobs list --project=$project --location=us-central1
```

Oczekiwany stan to 9 aktywnych harmonogramów na DEV i 3 na TEST.

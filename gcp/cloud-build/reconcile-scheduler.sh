#!/usr/bin/env bash
set -euo pipefail

environment=$1
project=$2
target=$3
location=us-central1

case "$environment:$project" in
  dev:soccer-dev-1744877837|test:soccer-test-1753740291) ;;
  prod:soccer-prod-1754048346)
    if [[ "$target" == all ]]; then
      echo "Scheduler policy is restricted to DEV and TEST." >&2
      exit 1
    fi
    exit 0 ;;
  *) echo "Unexpected environment/project pair: $environment/$project" >&2; exit 1 ;;
esac

manual=(createNextGlobalTournament verifyInactiveFcmRegistrations cleanupInactiveUsers deleteUnverifiedUsers)
if [[ "$environment" == test ]]; then
  manual+=(forceStartStuckMatches startTournament endTournament expirePresence expireStaleMatches expireStaleInvites)
fi

list_jobs() {
  gcloud scheduler jobs list --project="$project" --location="$location" --format='value(name.basename())'
}

jobs=$(list_jobs)
for function_name in "${manual[@]}"; do
  [[ "$target" == all || "$target" == "$function_name" ]] || continue
  job="firebase-schedule-$function_name-$location"
  if grep -Fxq "$job" <<< "$jobs"; then
    gcloud scheduler jobs delete "$job" --project="$project" --location="$location" --quiet
  fi
done

jobs=$(list_jobs)
for function_name in "${manual[@]}"; do
  [[ "$target" == all || "$target" == "$function_name" ]] || continue
  job="firebase-schedule-$function_name-$location"
  if grep -Fxq "$job" <<< "$jobs"; then
    echo "Unexpected Scheduler job: $project/$job" >&2
    exit 1
  fi
done
echo "Scheduler policy verified for $project ($target)"

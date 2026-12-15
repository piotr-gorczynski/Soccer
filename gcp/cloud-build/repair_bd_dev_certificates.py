"""Explicit, DEV-only BD signing registration repair. Defaults to read-only."""

import argparse
import json
import shutil
import subprocess
import urllib.error
import urllib.request

PROJECT = "soccer-dev-1744877837"
APP_ID = "1:491861032786:android:32ac2a4516b01b275f048b"
PACKAGE = "piotr_gorczynski.soccer2.bd"
# Public fingerprints verified with apksigner against local BD APKs.
CERTIFICATES = {
    ("SHA_1", "68d65ddbca91c1ac1359fd8da656caf63ea32f3d"),
    ("SHA_256", "88a8ec9f05a763a73ac089836a8b1a4afc3a7966444e607ce87210ed7d027a2f"),
    ("SHA_1", "8da652889d39bf993165895ae478ec9f716ae491"),
    ("SHA_256", "eeeb2afd72b3c68849baab1ad93d21dbcaaa72303dbcda4c361de828badf93d1"),
}


def reconcile(request, apply=False):
    path = f"projects/{PROJECT}/androidApps/{APP_ID}"
    app = request("GET", path)
    if app.get("packageName") != PACKAGE or app.get("appId") != APP_ID:
        raise ValueError("Unexpected DEV Firebase app; refusing writes")

    def existing():
        return {(c["certType"], c["shaHash"].replace(":", "").lower())
                for c in request("GET", f"{path}/sha").get("certificates", [])}

    missing = sorted(CERTIFICATES - existing())
    warnings = []
    if apply:
        for kind, fingerprint in missing:
            try:
                request("POST", f"{path}/sha", {"certType": kind, "shaHash": fingerprint})
            except urllib.error.HTTPError as error:
                # Firebase can persist a fingerprint before a subsequent operation
                # returns an error. Accept only independently verified persistence;
                # never treat the status alone as success or claim OAuth creation.
                if (kind, fingerprint) not in existing():
                    raise
                warnings.append(f"{kind} persisted despite HTTP {error.code}; certificate read-back verified, OAuth side effects not verified")
        if not CERTIFICATES.issubset(existing()):
            raise RuntimeError("DEV certificate registration verification failed")
    return {"project": PROJECT, "package": PACKAGE, "writes": apply,
            "warnings": warnings,
            "missingBefore": [{"certType": k, "shaHash": h} for k, h in missing]}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apply", action="store_true", help="Register missing DEV certificates")
    args = parser.parse_args()
    gcloud = shutil.which("gcloud")
    if not gcloud:
        raise RuntimeError("gcloud CLI not found")
    token = subprocess.check_output([gcloud, "auth", "print-access-token"], text=True).strip()

    def request(method, path, payload=None):
        req = urllib.request.Request(
            f"https://firebase.googleapis.com/v1beta1/{path}", method=method,
            data=None if payload is None else json.dumps(payload).encode(),
            headers={"Authorization": f"Bearer {token}", "Content-Type": "application/json",
                     "x-goog-user-project": PROJECT})
        with urllib.request.urlopen(req, timeout=30) as response:
            return json.load(response)

    print(json.dumps(reconcile(request, args.apply), indent=2))


if __name__ == "__main__":
    main()

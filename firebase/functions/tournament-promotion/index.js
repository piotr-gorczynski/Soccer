const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { findPromotion, findGlobalPromotion } = require("./promotion");
initializeApp();

// Legacy endpoint name retained for installed BD clients. Only a controlled market
// selector is accepted; both responses are public and have no write path.
// Cache only this small public projection, never an Auth/Firestore user record.
const caches = new Map();
exports.getBangladeshTournamentPromotion = onCall({
  region: "us-central1", invoker: "public", maxInstances: 2, timeoutSeconds: 15
}, async request => {
  const market = request.data?.market === "global" ? "global" : "bangladesh";
  if (!caches.has(market)) caches.set(market, { cached: undefined, refreshedAt: 0, refresh: null });
  const cache = caches.get(market);
  const now = Date.now();
  try {
    if (cache.cached === undefined || now - cache.refreshedAt >= 60_000) {
      if (!cache.refresh) cache.refresh = (market === "global" ? findGlobalPromotion : findPromotion)(getFirestore(), now).then(value => {
        cache.cached = value; cache.refreshedAt = Date.now();
      }).finally(() => { cache.refresh = null; });
      await cache.refresh;
    }
    const serverTimeMillis = Date.now();
    const tournaments=cache.cached.filter(offer => offer.registrationDeadlineMillis > serverTimeMillis);
    return {
      // Keep the single-offer field for already installed clients.
      tournament: tournaments[0] || null,
      tournaments,
      serverTimeMillis
    };
  } catch (_) {
    // No exception messages, account identifiers or caller payloads in diagnostics.
    throw new HttpsError("unavailable", "Tournament promotion is temporarily unavailable.");
  }
});

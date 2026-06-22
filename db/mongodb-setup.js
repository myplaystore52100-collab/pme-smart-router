// PME Smart Router - MongoDB setup
// Run this once per environment BEFORE deploying the application.
// The application does NOT create collections or indexes itself; the DB team
// provisions them up front using this script.
//
//   mongosh "<connection-string>/pme-smart-router" db/mongodb-setup.js
//
// Safe to re-run: createCollection/createIndex are no-ops if the object exists.

const dbName = "pme-smart-router";
db = db.getSiblingDB(dbName);

// ---------------------------------------------------------------------------
// customer_profiles : one document per customer per version
// ---------------------------------------------------------------------------
db.createCollection("customer_profiles");
// Primary lookup: by customerId within the active version (unique)
db.customer_profiles.createIndex(
  { customerId: 1, version: 1 },
  { unique: true, name: "ux_customer_version" }
);
// Supports bulk cleanup of a superseded version after a refresh
db.customer_profiles.createIndex(
  { version: 1 },
  { name: "ix_customer_version" }
);

// ---------------------------------------------------------------------------
// aba_data : one document per (routingNumber, paymentType) per version
// ---------------------------------------------------------------------------
db.createCollection("aba_data");
// Primary lookup: all rails for a routing number within the active version.
// Unique on the full business key so we never store two of the same rail/version.
db.aba_data.createIndex(
  { routingNumber: 1, paymentType: 1, version: 1 },
  { unique: true, name: "ux_aba_key" }
);
// Supports bulk cleanup of a superseded version after a refresh
db.aba_data.createIndex(
  { version: 1 },
  { name: "ix_aba_version" }
);

// ---------------------------------------------------------------------------
// config : single document holding the active versions + refresh flags
// ---------------------------------------------------------------------------
db.createCollection("config");
// _id is fixed ("config"); no extra index needed.

// ---------------------------------------------------------------------------
// holiday_calendar : one document per holiday date
// ---------------------------------------------------------------------------
db.createCollection("holiday_calendar");
// Business key: one holiday per country + date within a version.
db.holiday_calendar.createIndex(
  { country: 1, date: 1, version: 1 },
  { unique: true, name: "ux_holiday_key" }
);
// Supports the per-request "is today a holiday" lookup and version cleanup.
db.holiday_calendar.createIndex(
  { version: 1 },
  { name: "ix_holiday_version" }
);

// ---------------------------------------------------------------------------
// refresh_lock : distributed lock; a TTL index auto-expires a stuck lock.
// Adjust expireAfterSeconds to match refresh.lock-ttl-seconds in application.yml (900).
// ---------------------------------------------------------------------------
db.createCollection("refresh_lock");
db.refresh_lock.createIndex(
  { createdAt: 1 },
  { expireAfterSeconds: 900, name: "ttl_refresh_lock" }
);

print("pme-smart-router collections and indexes are ready.");

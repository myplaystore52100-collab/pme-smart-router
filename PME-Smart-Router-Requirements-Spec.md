# PME Smart Router — Complete Requirements & Behaviour Specification

> **What this is.** A complete, no-code specification of the PME Smart Router service. It states, for every capability, **what must happen**, **the expected output**, and **how the API must behave**. The implementing assistant (Copilot / Claude Opus 4.8) generates the code from this. **Nothing in the agreed design is omitted.** JSON blocks are *contract examples* (input/output shapes), not code to copy.
>
> **How to use it.** Sections 1–3 = context. Sections 4–30 = the requirements to implement. Section 31 = the acceptance checklist (confirm every box). Section 32 = open items.

---

## 1. Purpose and scope
- A **read-only payment routing decision service**. Given a payment, decide **which rail** to use (RTP, FedNow, Wire, CHIPS, Same Day ACH) and return that decision. **It does not move money.**
- **PRS is the system of record.** The service keeps a fast local copy of PRS data in MongoDB and reads from that copy on every request.
- The decision is produced by a **generic, configuration-driven rules engine**.
- **MVP:** only **instant payments** (RTP then FedNow). Other rails and intelligent routing are built but dormant or for later.

## 2. Technical constraints (must hold)
- Java 17; Spring Boot 3.3.5; Gradle **Groovy DSL**.
- Root package `com.pnc.pme`; main class `SmartRouterApplication`.
- MongoDB database `pme-smart-router` as the read store; Kafka for live updates.
- Lombok; Java Records for DTOs/immutable models; SLF4J logging.
- Hand-written `openapi.yaml` (no Swagger annotations).
- **Money = exact decimal (BigDecimal), never floating point.**
- **All date/time logic in America/New_York (US/Eastern).**
- The app must **not** create MongoDB indexes; that is a separate DB-setup step.
- Dependencies expected: spring-boot-starter-web, -data-mongodb, spring-kafka, -validation, -actuator, -security, spring-jdbc, ojdbc8, jackson-databind, lombok, test starters, embedded-mongo (test), spring-kafka-test (test), and the PRS shared DTO library when published.
- Target routing response under ~20 ms; a full refresh completes in under ~5 minutes worst case.

## 3. End-to-end behaviour
- **On startup:** only the rule files load and validate (fail-fast). **No business data loads at startup** — all data collections are empty until a refresh runs.
- **Per request:** validate → load active-version customer profile + ABA records → choose the ordered rail list → run the engine → respond.
- **Data sync:** three data sets (customer profiles, ABA, holidays) are refreshed from PRS on demand; customer + ABA also receive live Kafka updates between refreshes. All data is versioned.

---

## 4. Routing API — `POST /smart-router/v1/route`

### 4.1 What must happen
- Single endpoint **`POST /smart-router/v1/route`**. POST (not GET) because: sensitive data must not be in the URL, the body is structured and may grow, it is system-to-system, and responses must not be cached.
- **HTTP Basic auth.**

### 4.2 Headers
- **`X-Trace-Id`** — mandatory (Section 5).
- `Authorization` (Basic), `Content-Type: application/json`.

### 4.3 Body fields (with pain.001 origin, for reference)
| Field | Mandatory | pain.001 source (for the caller) |
|---|---|---|
| `msgId` | Yes | `GroupHeaderInfo.msgId` |
| `customerId` | Yes | `PartyInfo.initgPty.id.orgId.othr.id` |
| `paymentType` | Yes | service level / local instrument (exact element TO CONFIRM). MVP value `instant`. |
| `cd` | No | `AgentInfo.cdtrAgt.finInstnId.clrSysMmbId.clrSysId.cd` |
| `aba` | Effectively required for instant | `AgentInfo.cdtrAgt.finInstnId.clrSysMmbId.mmbId` |
| `txnDate` | No (not used by current rules) | `SettlementInfo.reqdExctnDt.dt` |
| `txnAmt` | Effectively required for instant | `SettlementInfo.instdAmt.value` |
| `txnCcy` | No (MVP) | `SettlementInfo.instdAmt.ccy` |

- Field validation: length + character-set checks against junk/oversized/injection. A failed check is a validation error (Section 17).

**Example request:**
```json
{ "msgId": "M-1001", "customerId": "CUST-123", "aba": "043000096",
  "txnAmt": 100.00, "txnCcy": "USD", "paymentType": "instant" }
```

### 4.4 Response envelope (expected output)
- **One envelope for every outcome.** Read `statusCode` first: **`SUCCESS`**, **`NO_ROUTE`**, or **`FAIL`**. No other status (do **not** add `NOT_ENABLED`).
- Always present: `traceId`, `timestamp`, echoed `msgId` and `customerId`.
- `SUCCESS`: `selectedRoute` + `reason` + `evaluationTrail`.
- `NO_ROUTE`: `evaluationTrail` of why each rail failed.
- `FAIL`: `reasonCode` (SRP code) + `statusDesc`.

**Exact response fields (`RoutingResponse`):** `traceId` (String), `timestamp` (OffsetDateTime), `msgId` (String), `customerId` (String), `statusCode` (String: SUCCESS/NO_ROUTE/FAIL), `selectedRoute` (String, null unless SUCCESS), `reason` (String), `evaluationTrail` (List of `RouteTrailEntry`), `reasonCode` (String, present on FAIL), `statusDesc` (String, present on FAIL).
**`RouteTrailEntry` fields:** `route` (String), `sequence` (int — its position in the rail list), `eligible` (boolean), `status` (RouteStatus: PASSED/FAILED), `failReasonType` (one of ABA_NOT_ELIGIBLE / ABA_MAX_LIMIT / CONDITION_FAILED / SKIPPED), `failedCondition` (String — which condition failed; null if it passed).

**Example SUCCESS / FAIL:**
```json
{ "traceId":"t-1","timestamp":"2026-06-22T10:15:30-04:00","msgId":"M-1001","customerId":"CUST-123",
  "statusCode":"SUCCESS","selectedRoute":"RTP","reason":"Payment routed via RTP",
  "evaluationTrail":[{"route":"RTP","result":"PASS"}],"reasonCode":null,"statusDesc":null }
```
```json
{ "traceId":null,"timestamp":"2026-06-22T10:15:30-04:00","msgId":null,"customerId":null,
  "statusCode":"FAIL","selectedRoute":null,"reason":null,"evaluationTrail":null,
  "reasonCode":"SRP-0008","statusDesc":"Missing Trace Id" }
```

### 4.5 HTTP behaviour
- `SUCCESS` and `NO_ROUTE` → **HTTP 200**. `FAIL` → the HTTP status mapped to its SRP code (Section 17). Same envelope shape on success and error.

---

## 5. Trace ID
- Router V2 **generates** the trace id and sends it in **`X-Trace-Id`**. **The service never generates one.** (Any older "X-Correlation-Id" naming is superseded by `X-Trace-Id`.)
- When present: put it in the logging MDC (every log line carries it) and **echo** it on the response (`traceId`).
- **Missing on `/route` → FAIL, `SRP-0008` (Missing Trace Id), HTTP 400**, before any other work.
- Refresh endpoints do not require it.

---

## 6. Routing logic — two modes, one engine
### 6.1 What must happen
- Every request carries a mandatory `paymentType`.
- Read the per-customer flag **`intelligentRoutingEnabled` (Y/N)** from the profile (synced from PRS; set client-side).
- Build an **ordered rail list** one of two ways:
  - **Intelligent routing (Y):** list = the customer's **`routingSequence`**. **`paymentType` ignored.**
  - **Payment-type routing (N):** list = the rails mapped to the incoming **`paymentType`** in the **`payment-type-routes`** config. `instant` → `RTP, FEDNOW`.
- Hand the list to the same engine (Section 7). The only difference is the source of the list.

### 6.2 Behaviour by case
- ON → walk `routingSequence`; first eligible wins; else `NO_ROUTE`.
- OFF → look up `paymentType` in `payment-type-routes`; walk those rails; first eligible wins; else `NO_ROUTE`.
- **Unknown/unmapped `paymentType` on the OFF path → FAIL `SRP-0010`** (must not silently `NO_ROUTE`).
- Missing `paymentType` → FAIL `SRP-0009`.

### 6.3 `payment-type-routes` config
- We maintain it in configuration; nobody sends it. Most types map to one rail; **`instant` maps to two in order: RTP then FedNow.**
- Adding a payment type later is a **config change, not code**.
- Lookup is trim + case-insensitive against the configured key. **Exact `paymentType` string from Router V2 TO CONFIRM** (config key `instant`).

### 6.4 MVP behaviour
- Flag **OFF for all customers** → every request uses payment-type routing. Only `instant` is sent → RTP then FedNow.
- Intelligent-routing path is built but **dormant**.

---

## 7. Rules engine
### 7.1 What must happen
- **Generic. No rail-specific Java.** Each rail is a **JSON rule file** (one per rail) in the rules resource folder.
- Rules are **loaded + validated at startup**; the app **fails fast** if a file is malformed or references an unknown operator/field.
- For a decision: walk the ordered rail list; for each rail, select that rail's ABA record (by the rule's `abaPaymentType`) and evaluate the rule.
- **First rail whose rule passes wins.** If none pass → `NO_ROUTE`. Record **why each failing rail failed** (the trail).

### 7.2 Rule structure (JSON contract the engine must support)
- Top level: `routeId`, `abaPaymentType` (which ABA record this rail reads), `active`, `conditionGroups`.
- A **condition** = `{ field, source, operator, value }`.
- Within a group, **`matchAll: true` = AND**; **across groups = OR**. First group/route to pass wins.

```json
{ "routeId":"RTP","abaPaymentType":"RTP","active":true,
  "conditionGroups":[
    {"groupId":"RTP_ON_US","matchAll":true,"conditions":[
      {"field":"pncAba","source":"ABA","operator":"EQUALS","value":"Y"},
      {"field":"onUs","source":"ABA","operator":"EQUALS","value":"Y"}]},
    {"groupId":"RTP_EXTERNAL","matchAll":true,"conditions":[
      {"field":"pncAba","source":"ABA","operator":"EQUALS","value":"Y"},
      {"field":"txnAmt","source":"REQUEST","operator":"LESS_THAN_FIELD","value":"maxLimit"}]}
  ]}
```

### 7.3 Sources
- **REQUEST** — the payment: `msgId, customerId, aba, cd, txnAmt, txnCcy, txnDate, paymentType`.
- **ABA** — the ABA record matching the rule's `abaPaymentType`: `pncAba, onUs, services, maxLimit`, etc.
- **CUSTOMER** — the profile: `routingSequence, preferredRoute, customerTier, region`, the flag.
- **SYSTEM** — derived in US/Eastern: `currentTime, currentDay, currentDateTime, isWeekday, isHoliday, isWeekendOrHoliday`.

### 7.4 Operators (exact behaviour)
| Operator | Behaviour | Value |
|---|---|---|
| `EQUALS` | equals, case-insensitive | yes |
| `NOT_EQUALS` | not equal | yes |
| `GREATER_THAN` | numeric greater-than | yes |
| `LESS_THAN` | numeric less-than, **strict** (equal fails) | yes |
| `LESS_THAN_FIELD` | less-than another field's value, **strict** (e.g. amount vs maxLimit) | yes (field name) |
| `BEFORE_TIME` | current time before HH:mm | yes (HH:mm) |
| `AFTER_TIME` | current time after HH:mm | yes (HH:mm) |
| `IS_WEEKDAY` | today is a business weekday (not weekend, not holiday) | no |
| `IS_WEEKEND_OR_HOLIDAY` | today is weekend or holiday | no |
| `IN_TIME_WINDOW` | current day+time inside one of a list of windows | no (windows) |

- Adding an operator is the **only** rule change that needs code. (Per-operator strategy keyed by operator name; not a switch.)
- **A missing value fails cleanly** — never errors, never a false pass.
- Amount-vs-limit uses **STRICT** less-than (at the limit = FAIL).
- Formatting in rule files: amounts as strings (compared as BigDecimal); times `HH:mm` 24-hour; Y/N for boolean-style fields; window days 3-letter uppercase `MON..SUN`.

### 7.5 Engine outputs and fail-reason types
- Output: a selected rail + trail, or `NO_ROUTE` + trail.
- The trail records per-rail outcomes with a reason type: **`ABA_NOT_ELIGIBLE`** (no ABA record for the rail's payment type — rail not supported by that routing number), **`ABA_MAX_LIMIT`** (ABA record exists but txnAmt exceeds its maxLimit), **`CONDITION_FAILED`** (a non-amount condition failed: time, weekday, services, etc.), **`SKIPPED`** (rail had no rule or an inactive rule — never evaluated).
- A rule with `active = false` is **SKIPPED**, never evaluated.

### 7.6 Startup validation (RuleValidator — fail-fast)
At startup the validator fails the boot (naming the exact file + condition) if any rule:
- has a duplicate or empty `routeId`;
- references an unknown `field` or unknown `operator`;
- is missing a required `value`;
- is missing `windows` for an `IN_TIME_WINDOW` condition;
- has an invalid time / window / number format;
- references an unknown target field in `LESS_THAN_FIELD`.
A broken rule is caught in the pipeline at startup, never silently at request time. The validator cannot catch a syntactically valid but business-wrong rule (mitigated by rule tests + PR review), nor auto-handle a genuinely new operator/field (that is a small isolated code addition).

### 7.7 Engine correctness points (MUST be exact)
1. **OR-across-groups fail reason:** when all groups fail, report an informative reason (e.g. the group that passed the most conditions, or all the reasons) — not just the last group's.
2. **`IN_TIME_WINDOW` boundaries:** minutes-since-start-of-week; **SUN 24:00 = 10080** (not 0); **inclusive start, exclusive end**, applied consistently; deterministic at exactly 17:45 and 19:00; multi-day and midnight-crossing windows handled (e.g. Saturday falls inside FRI 19:00–SUN 24:00).
3. **Null/missing handling in EVERY operator:** when the ABA record is absent or a field is null, fail cleanly with a clear reason — **never NPE, never an accidental pass**.

---

## 8. The rule definitions (current set)

One JSON file per rail. **MVP exercises only RTP and FedNow.** RTP and FedNow have **no day/time conditions — they route 24/7/365** (eligibility depends only on the ABA record + amount).

**wire-rule.json** (`abaPaymentType: FedWire`) — one group, all must pass:
| field | source | operator | value |
|---|---|---|---|
| txnAmt | REQUEST | GREATER_THAN | 0 |
| services | ABA | EQUALS | CRDT |
| paymentType | ABA | NOT_EQUALS | FEDWIRE_INELIGIBLE |
| currentTime | SYSTEM | BEFORE_TIME | 18:30 |
| currentDay | SYSTEM | IS_WEEKDAY | (none) |

**chips-rule.json** (`abaPaymentType: CHIPS`) — one group:
| field | source | operator | value |
|---|---|---|---|
| txnAmt | REQUEST | LESS_THAN | 500000 |
| currentDateTime | SYSTEM | IN_TIME_WINDOW | windows below |

- CHIPS windows: `MON 00:00–MON 17:45`, `MON 19:00–TUE 17:45`, `TUE 19:00–WED 17:45`, `WED 19:00–THU 17:45`, `THU 19:00–FRI 17:45`, `FRI 19:00–SUN 24:00`.
- Implement `IN_TIME_WINDOW` by converting day+time to minutes-since-start-of-week (MON 00:00 = 0, SUN 24:00 = 10080); each window is a numeric range; pass if current week-minutes is in any range. Handles multi-day and midnight-crossing windows.

**rtp-rule.json** (`abaPaymentType: RTP`) — two groups, OR:
- `RTP_ON_US` (no amount limit): `pncAba EQUALS Y` AND `onUs EQUALS Y`.
- `RTP_EXTERNAL` (capped, strict): `pncAba EQUALS Y` AND `txnAmt LESS_THAN_FIELD maxLimit`.
- Note: `abaPaymentType` already selects the RTP record, so no explicit "paymentType EQUALS RTP" condition is needed. On-Us bypasses the amount limit.

**fednow-rule.json** (`abaPaymentType: FedNow`) — two groups, OR, mirrors RTP:
- `FEDNOW_ON_US`: `pncAba EQUALS Y` AND `onUs EQUALS Y`.
- `FEDNOW_EXTERNAL`: `pncAba EQUALS Y` AND `txnAmt LESS_THAN_FIELD maxLimit`.
- **Exact FedNow conditions TO CONFIRM with the business** (mirrored on RTP as a starter).

**samedayach-rule.json** (`abaPaymentType: ACH`) — two groups, OR:
- `SAMEDAYACH_NORMAL`: `txnAmt LESS_THAN 1000000` AND `currentTime BEFORE_TIME 15:45`.
- `SAMEDAYACH_OVERRIDE` (weekend/holiday bypass): `txnAmt LESS_THAN 1000000` AND `preferredRoute (CUSTOMER) EQUALS IR-SAMEDAYACH` AND `currentDay IS_WEEKEND_OR_HOLIDAY`.

**Adding a rail:** new JSON file + add the rail id to relevant routing sequences and/or a `payment-type-routes` entry + ensure ABA refresh pulls that payment type. No code unless a new operator or unmapped field is needed.

---

## 9. MongoDB collections and documents (exact fields)

### `config` (singleton, `_id` = "config")
| Field | Type | Meaning |
|---|---|---|
| `id` | String | Always "config". |
| `customerProfileActiveVersion` | Integer | Live customer version. |
| `customerProfileRefreshInProgress` | boolean | Customer refresh running. |
| `abaActiveVersion` | Integer | Live ABA version. |
| `abaRefreshInProgress` | boolean | ABA refresh running. |
| `holidayActiveVersion` | Integer | Live holiday version. |
| `holidayRefreshInProgress` | boolean | Holiday refresh running. |

### `customer_profiles` (one doc per customer per version; key `customerId` + `version`; index `{customerId, version}`)
| Field | Type | Notes |
|---|---|---|
| `id` | String | Mongo id. |
| `customerId` | String | Business key. |
| `version` | Integer | Store version. |
| `activeFlag` | String | Y/N (inactive customer → SRP-0005). |
| `intelligentRoutingEnabled` | String | Y/N. Drives intelligent vs payment-type routing. |
| `routingSequence` | List<String> | Ordered rail ids (used when intelligent routing is ON). |
| `preferredRoute` | String | e.g. IR-SAMEDAYACH (used by the Same Day ACH override). |
| `customerName` | String | |
| `customerTier` | String | |
| `region` | String | |
| `country` | String | |
| `segment` | String | |
| `status` | String | |
| `relationshipManager` | String | |
| `onboardingDate` | String | |
| `refreshedAt` | LocalDateTime | When this version was loaded. |

### `aba_data` (one doc per `{routingNumber, paymentType, version}`; unique index `{routingNumber, paymentType, version}` + `{version}` for cleanup)
| Field | Type | Notes |
|---|---|---|
| `id` | String | Mongo id. |
| `routingNumber` | String | |
| `paymentType` | String | ACH / FedWire / CHIPS / FedNow / RTP. |
| `version` | Integer | Store version. |
| `maxLimit` | BigDecimal | Per payment-type limit (converted from the API's String). |
| `pncAba` | String | Y/N. |
| `onUs` | String | Y/N. |
| `services` | String | e.g. CRDT (may be null). |
| `name` | String | |
| `addressLine1` | String | |
| `city` | String | |
| `state` | String | |
| `zipCode` | String | |
| `phoneNumber` | String | |
| `customerCode` | String | |
| `alias` | String | |
**One document per (routingNumber, paymentType)** because maxLimit differs per payment type — collapsing would use the wrong limit.

### `holiday_calendar` (one doc per holiday date per version; business key/`_id` = `country:date:version`; unique index `{country, date, version}` + `{version}`)
| Field | Type | Notes |
|---|---|---|
| `id` | String | `country:date:version`. |
| `date` | String | `yyyy-MM-dd` (first 10 chars of the source `holidayDate`). |
| `country` | String | From source `isoCountryCode`, e.g. US. |
| `version` | Integer | Store version (NOT the PRS `version` field). |
| `prsId` | String | Source `id`, reference only. |
| `dayOfWeek` | String | From source. |

### `refresh_lock` (TTL lock document — Section 11)
| Field | Type | Notes |
|---|---|---|
| `id` | String | Lock id. |
| `owner` | String | Which refresh holds it. |
| `createdAt` | Instant | TTL anchor; expires after 15 minutes. |

---

## 10. Versioning and the clean-slate refresh algorithm
All three data sets follow the same algorithm:
1. Acquire the distributed lock (Section 11). If already locked, do not run.
2. Set `<dataset>RefreshInProgress = true` in `config`.
3. Load all data from the source into a **new version N+1** (bulk upsert in pages of ~500).
4. **Atomically flip** the active version pointer to N+1 in `config`.
5. **Delete all version N documents** (asynchronously, via the cleanup service).
6. Set `<dataset>RefreshInProgress = false`, release the lock.
7. **On failure:** do not flip; set `RefreshInProgress = false`; release the lock; clean up the partial N+1 data; the old version stays active.
- Live reads always see one complete version, never half-loaded data, even mid-refresh.
- Refresh runs off-hours, rarely (mostly the initial load).

### 10.1 Two deletion behaviours (do not confuse them)
- **Individual customer deactivation (via Kafka):** a **soft delete** — set `activeFlag = N`; the document stays. (An inactive customer then yields `SRP-0005` on `/route`.)
- **Full refresh:** a **hard delete** of the **entire old version** after the new version goes live.

### 10.2 Version read — straight from the DB, no cache
- Each request reads the active version from the `config` document (a cheap MongoDB read). **No in-memory cache, no scheduled refresh, no multi-instance staleness.**

### 10.3 Concurrent refresh
- If a refresh is requested while one is already running, the lock is not granted and the endpoint returns **HTTP 409** (refresh already in progress).

---

## 11. Distributed lock
- A MongoDB **TTL lock document** ensures only one refresh runs at a time across all instances.
- **15-minute TTL** on its timestamp, so a crashed/stalled refresh cannot block the next one.
- Acquire-while-locked fails fast (refresh does not run).

---

## 12. Customer-profile data
### 12.1 Source
- PRS **Oracle view**. Read all rows: `SELECT * FROM <view>`. The **view name is configuration** (`prs.datasource.customer-profile-view`).
- PRS publishes one **shared DTO** (package `pnc.pme.paymentrouter.paymentrouterflow.models`) used for BOTH Kafka deserialization and Oracle-view mapping, consumed as an internal Gradle dependency. **Not yet published** — use a stand-in DTO with placeholder fields until then.
### 12.2 Source DTO fields (from the Oracle view and from Kafka — the shared PRS DTO)
`customerId`, `activeFlag`, `intelligentRoutingEnabled`, `routingSequence` (List<String>), `preferredRoute`, `customerName`, `customerTier`, `region`, `country`, `segment`, `status`, `relationshipManager`, `onboardingDate`. (The same shared DTO is used for both the view mapping and Kafka deserialization.)
### 12.3 What must happen
- A **full refresh** (`POST /smart-router/v1/customer-profile/refresh`) loads all rows from the view as a new version (algorithm in Section 10), mapping each DTO to the `customer_profiles` document (Section 9), and stamping `version` + `refreshedAt`.
- Must populate `activeFlag`, `intelligentRoutingEnabled`, `routingSequence`, `preferredRoute` and the rest of the fields above.
### 12.4 Live updates (Kafka) — see Section 15.
### 12.4 Expected output
- Refresh returns the count loaded and the new version.

## 13. ABA data
### 13.1 Source — ABA API contract (exact)
- **GET `https://api-gw-qa.pncint.net/prs-combined-aba/aba`**
- Query params: **`paymentTypes`** (comma-separated, e.g. `FedWire,CHIPS,RTP,ACH,FedNow`), `routingNumber` (optional), `page` (optional).
- **OAuth2 client-credentials.** Token URL **`https://wfsso-qa.pnc.com/as/token.oauth2`**; client auth via **Basic Auth header**; client id (QA) **`dc-ryng1azic3zhtd8vm99q9nhs9`** (secret in config).
- Response: `{ "content": [ ...ABA records... ], "totalElements": N }`.
- **Full refresh:** call with `paymentTypes` and **no `routingNumber`** → returns **all records (~10k)** for those payment types in a single response. No client-side paging is required for the full refresh (the `page` param exists if PRS ever changes that).
### 13.2 ABA record fields
- **Source DTO (from the API)** — all Strings: `routingNumber`, `paymentType`, `name`, `addressLine1`, `city`, `state`, `zipCode`, `phoneNumber`, `pncAba`, `onUs`, `services`, `maxLimit`, `customerCode`, `alias`.
- **Stored document** = the same fields plus `id`, `version`, with `maxLimit` converted **String → BigDecimal** in the mapper (see Section 9 for the stored shape).
- **maxLimit differs per payment type** (example: ACH 99999999.99, FedWire 9999999999.99), which is why we store one document per (routingNumber, paymentType).
### 13.3 ABA payment-type strings and the route → abaPaymentType mapping
- API `paymentType` strings: `ACH`, `FedWire`, `CHIPS`, `FedNow`, `RTP`.
- Rail → ABA payment type: **WIRE→FedWire, CHIPS→CHIPS, RTP→RTP, SAMEDAYACH→ACH, FEDNOW→FedNow.**
- Configured payment types to pull (default): `FedWire,CHIPS,RTP,ACH,FedNow`.
### 13.4 What must happen
- A **full refresh** (`POST /smart-router/v1/aba/refresh`): get the OAuth2 token, call the ABA API once for the configured payment types, map each record (String maxLimit → BigDecimal), bulk-write as a new version (Section 10).
### 13.5 Routing-time ABA resolution
- The context builder loads **all ABA records for the requested routing number** (active version) into the context, keyed by **uppercased paymentType**. The engine picks the record matching each rail's `abaPaymentType`.
### 13.6 Live updates (Kafka) — see Section 15.
### 13.7 Expected output
- Refresh returns the count loaded and the new version.

## 14. Holiday data
### 14.1 Source — holiday API contract (exact)
- **GET `https://api-gw-qa.pncint.net/v1/prs/commonservices/holiday?country=US`**
- **Same OAuth2 authentication as the ABA API** (reuse the ABA token endpoint/client). The **only** differences from ABA are the **path** and the **response body shape**.
- Response shape:
```json
{ "status":"true",
  "paginator": { "startIndex":"0", "maxCount":"51", "pageSize":"1000" },
  "listBeans": [
    { "createDate":"2025-10-23T10:10:17.398-04:00", "lastUpdatedBy":"PRS_BATCH",
      "fileId":"3335", "version":"1", "id":"169572",
      "holidayDate":"2026-12-25-05:00", "dayOfWeek":"FRI",
      "currencyCode":"PNC", "isoCountryCode":"US", "countryName":"UNITED STATES OF AMERICA" } ] }
```
- The records are under **`listBeans`**. The whole set comes back in **one page** (no paging).
- The feed is a **rolling 4-year window**: one past year + the current year + the next two. (Run in 2025 → 2024, 2025, 2026, 2027; run in 2026 → 2025, 2026, 2027, 2028.)
### 14.2 Field handling
- **Source bean fields (each `listBeans` element):** `createDate`, `lastUpdatedBy`, `fileId`, `version`, `id`, `holidayDate`, `dayOfWeek`, `currencyCode`, `isoCountryCode`, `countryName`. We use `id`, `holidayDate`, `dayOfWeek`, `isoCountryCode`; the rest are ignored.
- **Stored document fields:** `id` (`country:date:version`), `date` (`yyyy-MM-dd`), `country`, `version`, `prsId`, `dayOfWeek` (see Section 9).
- `holidayDate` arrives like `"2026-12-25-05:00"` (date + offset, no time). **The usable date is the first 10 characters** (`2026-12-25`).
- The response's own `version` field (e.g. `"1"`) is **PRS's**, NOT our store version — ignore it for versioning. Keep source `id` as `prsId` (reference only). Map `isoCountryCode` → `country`, keep `dayOfWeek`.
### 14.3 What must happen
- A **full refresh** (`POST /smart-router/v1/holiday/refresh`): get the OAuth2 token (same as ABA), call the holiday API once, parse `listBeans`, map each to a `holiday_calendar` document keyed `country:date:version`, bulk-write as a new version (Section 10). **Load everything the feed returns — no year filtering.**
- **No startup load.** Empty until a refresh runs.
- **No Kafka consumer for holidays** (the only difference from ABA/customer) — holidays change ~yearly; refresh after deploy + once a year is enough.
### 14.4 Read path
- To answer "is today a holiday", check `existsByCountryAndDateAndVersion(country, today, activeHolidayVersion)` **per request** — a boolean, not an in-memory set — so all instances see a new calendar the moment the version flips.
- For the MVP this check is effectively never hit (RTP/FedNow have no day/holiday conditions).
### 14.5 Expected output
- Refresh returns the count loaded and the new version.

---

## 15. Live updates (Kafka) — customer + ABA only
### 15.1 CustomerProfile consumer
1. Deserialize JSON into the PRS shared DTO (Jackson).
2. Map to the internal `CustomerProfile`.
3. Read active version + `refreshInProgress` from `config`.
4. Upsert by `{customerId, activeVersion}`.
5. If `refreshInProgress`: **also** upsert into `activeVersion + 1` (**dual-write**), so nothing is lost at the flip.
6. **Soft delete is a field update** (`activeFlag = N`) — always upsert, never delete a document.
7. **Manual acknowledgement**; a malformed message goes to a **dead-letter topic**, then ack.
### 15.2 ABA consumer
- Same pattern, keyed by `{routingNumber, paymentType, activeVersion}`, into `aba_data`.
### 15.3 Holidays
- **No Kafka consumer.**

---

## 16. Refresh endpoints and first-load-after-deploy
- `POST /smart-router/v1/customer-profile/refresh`
- `POST /smart-router/v1/aba/refresh`
- `POST /smart-router/v1/holiday/refresh` (run after deploy and at least once a year)
- Each returns a small result (status + count loaded + new version). A refresh requested while one is already running returns **HTTP 409**.
- **Because nothing loads at startup, all three must be called once after every deploy/restart to populate data.** Until customer + ABA data exist for an active version, `/route` returns **`SRP-0007`** (service not ready).
- This is a **manual / deploy-pipeline step. There is no scheduler.**

---

## 17. SRP error codes and check order
| Code | Meaning | HTTP |
|---|---|---|
| SRP-0001 | Missing Message Id | 400 |
| SRP-0002 | Missing Customer Id | 400 |
| SRP-0003 | Invalid request field | 400 |
| SRP-0004 | Customer not found | 404 |
| SRP-0005 | Customer is inactive | 422 |
| SRP-0006 | No routing configuration for customer | 400 |
| SRP-0007 | Service not ready | 503 |
| SRP-0008 | Missing Trace Id | 400 |
| SRP-0009 | Missing Payment Type | 400 |
| SRP-0010 | Unsupported payment type | 400 |
| SRP-0099 | Internal error | 500 |
- Every error returns the **same envelope** with `statusCode = FAIL`, `reasonCode`, `statusDesc`.
- **Check order on `/route`:** missing trace id (0008) → body validation incl. missing/invalid fields (0001/0002/0009/0003) → customer not found (0004) → customer inactive (0005) → resolve rail list (unsupported payment type 0010 on the OFF path; no routing configuration 0006) → run engine → SUCCESS / NO_ROUTE.
- SRP-0001/0002 are from the BSA story; the rest are proposed and **to be ratified**.

---

## 18. RoutingContext (exact fields assembled per request)
| Field | Type | Source | Notes |
|---|---|---|---|
| `msgId` | String | REQUEST | |
| `customerId` | String | REQUEST | |
| `aba` | String | REQUEST | receiving routing number |
| `cd` | String | REQUEST | |
| `txnAmt` | BigDecimal | REQUEST | |
| `txnCcy` | String | REQUEST | |
| `txnDate` | String | REQUEST | |
| `routingSequence` | List<String> | CUSTOMER | the **resolved** ordered rail list (from the profile sequence on intelligent routing, or from `payment-type-routes` on payment-type routing) |
| `preferredRoute` | String | CUSTOMER | |
| `customerTier` | String | CUSTOMER | |
| `region` | String | CUSTOMER | |
| `intelligentRoutingEnabled` | boolean | CUSTOMER | which mode produced the rail list |
| `abaByPaymentType` | Map<String, AbaDocument> | ABA | all ABA records for the routing number, keyed by **uppercased** paymentType |
| `activeAbaRecord` | AbaDocument | ABA | the record selected for the rail currently being evaluated |
| `currentTime` | LocalTime | SYSTEM | US/Eastern |
| `currentDay` | String | SYSTEM | 3-letter day, e.g. MON |
| `currentDateTime` | LocalDateTime | SYSTEM | US/Eastern |
| `weekday` | boolean | SYSTEM | business weekday (not weekend/holiday) |
| `holiday` | boolean | SYSTEM | per-request existence check vs the active holiday version |
| `weekendOrHoliday` | boolean | SYSTEM | |
Note: `paymentType` from the request is used to resolve `routingSequence` (payment-type routing); it is not re-stored separately because the resolved list is what the engine consumes.

---

## 19. Security
- **Spring Security**, **HTTP Basic**, modern `SecurityFilterChain` bean.
- **Single credential** for all endpoints (Option A); the password is **bcrypt-hashed** and **externalised** to config/secrets (no plaintext, no hardcoding).
- **CSRF disabled**; **stateless** sessions.
- **Actuator health/readiness endpoints are open** for probes; **everything else requires authentication**.
- **HTTPS assumed** (Basic auth is only safe over TLS; TLS is typically terminated at the gateway).
- The **trace-id filter is ordered first** so the trace id is present in logs even for authentication failures.
- Expected behaviour: an unauthenticated call to a secured endpoint → **HTTP 401**; injection / path-traversal payloads in the body → **400** (validation).

## 20. Startup behaviour
- On startup, **only the rule files load** (and validate, fail-fast). No customer/ABA/holiday data loads. `/route` before data is populated → `SRP-0007`.

## 21. Performance
- Target routing response under ~20 ms. A full refresh completes under ~5 minutes worst case; old version deleted immediately after the flip.

## 22. Configuration to externalise
- MongoDB URI + database name (`pme-smart-router`).
- PRS Oracle datasource: URL, username, password, **customer-profile view name** (`prs.datasource.customer-profile-view`).
- PRS ABA API: host/endpoint, OAuth2 token URL, client id/secret, and the **payment-types** list to pull (default `FedWire,CHIPS,RTP,ACH,FedNow`).
- PRS holiday API: host/endpoint, country (auth reuses the ABA OAuth2 client).
- Kafka brokers + topic names (customer, ABA).
- `payment-type-routes` map (MVP: `instant` → `RTP, FEDNOW`).
- Routing timezone (`America/New_York`) and holiday country (`US`).

---

## 23. Component / package map (how to organise the code)
The implementer should organise the code into these logical components (under `com.pnc.pme`):
- **controllers** — the routing controller and the three refresh controllers; no logic in controllers.
- **services** — routing service, routing-context builder, the three refresh services, refresh-lock service, cleanup service, rule loader, rule validator, holiday-calendar service.
- **engine** — the eligibility engine, condition evaluator, field resolver; plus an **operator** sub-package with one strategy class per operator.
- **mappers** — customer, ABA, holiday (PRS DTO → internal), shared by the Kafka and refresh paths.
- **repositories** — Mongo repositories for config, customer_profiles, aba_data, holiday_calendar, refresh_lock.
- **prs** — PRS clients + their DTOs: customer (Oracle view, JdbcClient), ABA API (OAuth2), holiday API (OAuth2). Each as an interface with Mock and Real implementations (Section 28).
- **kafka** — customer + ABA consumers.
- **config** — typed `@ConfigurationProperties`, datasource config, Kafka config, security config.
- **model** — `request`, `response`, `context`, `domain` (Mongo docs), `rule` (JSON-bound), `enums`. Keep request/response/domain/persistence types separate; never expose a Mongo document over the API.
- **exception** — the exception types + the global handler.
- **filter** — the trace-id filter.

---

## 24. Data mapping behaviour (PRS → internal)
- **Single shared DTO from PRS:** PRS publishes one shared class (`pnc.pme.paymentrouter.paymentrouterflow.models`) used for **both** Kafka deserialization **and** Oracle-view mapping, consumed as an internal Gradle dependency. Until it is published, use stand-in DTOs (Section 28).
- **Oracle mapping via Spring `JdbcClient`:** call the **view** (`SELECT * FROM <viewName>`), not raw SQL, so PRS can change joins without affecting us. `JdbcClient` maps columns to DTO fields by camelCase automatically (e.g. `MASTER_ID` → `masterId`); PRS aligns the view's column aliases to the DTO field names. The view name is configuration.
- **Mappers are shared by the Kafka and refresh paths**, so a record maps identically however it arrives. **Only routing-relevant fields are mapped** into the internal models.
- **When PRS adds a column:** add it to the DTO and the view alias; add one field to the internal model and one mapper line if it is needed. Nothing else changes. Unknown/extra fields must not break mapping.

---

## 25. Exception → HTTP taxonomy
The global handler (`@RestControllerAdvice`) maps each exception to an HTTP status and the standard FAIL envelope (Section 17). Required mappings:
| Exception | HTTP | When |
|---|---|---|
| ServiceNotReadyException | 503 | No active version yet (first load not done) → SRP-0007 |
| CustomerNotFoundException | 404 | customerId not found → SRP-0004 |
| CustomerInactiveException | 422 | customer activeFlag = N → SRP-0005 |
| NoRoutingSequenceException | 400 | customer has no routing configuration → SRP-0006 |
| UnsupportedPaymentTypeException | 400 | payment type has no payment-type-routes mapping → SRP-0010 |
| RefreshLockException | 409 | a refresh is already in progress |
| UnsupportedOperatorException | 500 | rule file has an unknown operator |
| UnknownFieldException | 500 | rule file references an unmapped field |
| ConditionEvaluationException | 500 | null / unconvertible numeric value at evaluation |
| Exception (fallback) | 500 | anything unhandled → SRP-0099 |
- Never swallow a raw `Exception`. Always return the consistent envelope.

---

## 26. Logging
- `@Slf4j` on classes; Logback via `logback-spring.xml`.
- The **trace id from `X-Trace-Id`** is put in the MDC and the log pattern includes it on **every line** (e.g. `[traceId=%X{traceId}]`). It is cleared in a `finally`. **No fallback generation** (consistent with Section 5; any older "X-Correlation-Id / generate a UUID if absent" wording is superseded).
- **No `System.out.println` anywhere.** Meaningful levels: INFO for normal flow, DEBUG for rule detail, WARN/ERROR for problems.

---

## 27. Engineering standards (mandatory)
- Strict layering (Controller → Service → Repository); no logic in controllers.
- **Constructor injection only**; final fields; no field `@Autowired`.
- **Strategy pattern** for operators (no giant switch).
- Separate request / response / domain / persistence types; **never expose a domain or Mongo document over the API**.
- Records for DTOs; Lombok used judiciously.
- Typed `@ConfigurationProperties`; **no magic values** (use constants + enums).
- **BigDecimal** for money; `LocalTime` / `LocalDateTime` for time (US/Eastern).
- Proper exception hierarchy + `@RestControllerAdvice`; never swallow raw `Exception`.
- Latest non-vulnerable dependencies; Javadoc on public service methods; descriptive names, no abbreviations.
- **No Swagger annotations**; the `openapi.yaml` is hand-written.

---

## 28. Mock strategy (until PRS delivers)
The PRS shared DTO and Oracle view are not published yet. Build against mocks so work is not blocked:
- Each PRS client (customer, ABA, holiday) is an **interface with a Mock and a Real implementation**, switched by a `prs.client` profile/property.
- Mock implementations return representative dummy data (mock ABA response from a sample JSON file; mock Kafka events via a test producer). Real implementations call the Oracle view / ABA API / holiday API.
- When PRS delivers: swap in the published DTO, align the field names in the mappers, switch `prs.client` to real. Hours, not days.

---

## 29. Behavioural test expectations
The implementation should be covered by tests that lock in these behaviours (JUnit 5 + Mockito + AssertJ; embedded MongoDB + embedded Kafka for integration):
- **Operators:** one test class each — pass, fail, null, coercion. `IN_TIME_WINDOW` boundaries: exactly 17:45, exactly 19:00, SUN 24:00 / MON 00:00 wraparound, Saturday inside FRI 19:00–SUN 24:00, the closed gap. **Strict LESS_THAN: amount exactly equal to maxLimit must FAIL.**
- **Condition evaluator:** field resolution per source, unknown field, unknown operator, null ABA.
- **Engine:** first match wins, NO_ROUTE, SKIPPED (inactive rule), AND within / OR across groups, the OR-fail-reason, the ACH weekend override, all rules end to end.
- **Context builder:** ServiceNotReady, CustomerNotFound, CustomerInactive, ABA-absent, system-field derivation, multi-record ABA into `abaByPaymentType`, and the two-mode rail-list resolution (intelligent vs payment-type, unsupported type → SRP-0010).
- **Rule loader/validator:** invalid JSON fails startup; inactive rules excluded; unknown field/operator rejected.
- **Refresh services:** version 1, N+1, failure → no flip, dual-write, hard delete of old version; concurrent refresh → 409.
- **Mappers:** maxLimit String → BigDecimal.
- **Kafka:** both consumers — upsert, dual-write during refresh, soft delete, malformed → dead letter.
- **Security/validation:** 401 unauthenticated; injection / path-traversal payloads → 400; actuator health open; **missing X-Trace-Id → SRP-0008**; missing paymentType → SRP-0009.
- **Routing API end to end:** SUCCESS and NO_ROUTE, trace id echoed.

---

## 30. Key design decisions (rationale)
| Decision | Why |
|---|---|
| Two routing modes, one engine (intelligent vs payment-type) | A customer on intelligent routing uses their own ordered sequence; everyone else routes by payment type. Same engine, only the rail-list source differs. |
| `paymentType` mandatory; disabled customers route by it; unknown type → FAIL (SRP-0010) | No silent dead-ends; the caller always learns the outcome. (The earlier NOT_ENABLED status was removed.) |
| Rules in JSON config, generic engine, zero rail-specific code | Change/add a rail via a JSON file + PR + deploy; Git audit trail; no DB edits on a payment system. Even the ACH weekend override is just an OR group. |
| Strategy pattern for operators | Add an operator by adding a class, not editing a switch; per-operator tests. |
| Versioning + clean-slate refresh | A refresh must remove records no longer in PRS, so the old version is hard-deleted after the flip. |
| Dual-write during refresh | Kafka updates arriving mid-refresh are written to both versions, so none are lost at the flip. |
| Version read from DB, not cached | Cheapest correct read; no multi-instance staleness; no scheduler. |
| Soft delete for individual customers (activeFlag=N) | Deactivations keep the record; only a full refresh hard-deletes. |
| One ABA doc per (routingNumber, paymentType) | The API returns multiple records per routing number with different maxLimits; collapsing would route wrong. |
| maxLimit as BigDecimal (API sends String) | Exact numeric comparison. |
| Strict LESS_THAN for amount vs maxLimit | Matches legacy (`compareTo < 0`); at exactly the limit the payment is NOT eligible. |
| pncAba=Y On-Us short-circuit on RTP/FedNow | On-Us bypasses the amount limit (matches legacy). |
| Richer fail-reason taxonomy | Distinguish "rail not supported" vs "amount over limit" vs "condition failed" for ops/debugging. |
| Oracle via a view + JdbcClient + shared DTO | PRS can change joins without affecting us; automatic column mapping, no manual RowMapper. |
| POST for routing, X-Trace-Id caller-supplied | Sensitive structured body; the caller owns the trace id (service never generates one). |
| Holidays from the PRS API, versioned, no Kafka, no startup load | Consistent with ABA; holidays change ~yearly so a refresh is enough; per-request existence check stays correct across instances. |
| US/Eastern for all time logic | Matches legacy and the payment networks' operating hours. |
| MongoDB read store | Read-heavy, key-lookup, flexible schema. |

---

## 31. Acceptance / coverage checklist

**Routing API**
- [ ] `POST /smart-router/v1/route`, Basic auth, JSON body.
- [ ] `X-Trace-Id` required; missing → FAIL/SRP-0008/400; never generated; echoed; logged in MDC.
- [ ] `paymentType` mandatory; missing → SRP-0009.
- [ ] One envelope; statusCode ∈ {SUCCESS, NO_ROUTE, FAIL}; traceId + timestamp always; no NOT_ENABLED.
- [ ] SUCCESS/NO_ROUTE → 200; FAIL → mapped HTTP status.

**Two-mode routing**
- [ ] Reads `intelligentRoutingEnabled`; ON → routingSequence (ignore paymentType); OFF → payment-type-routes.
- [ ] `instant` → RTP then FedNow; first eligible wins; else NO_ROUTE.
- [ ] Unknown paymentType (OFF) → SRP-0010; MVP flag OFF for all; intelligent path dormant.

**Rules engine**
- [ ] Generic; one JSON file per rail; loaded + validated at startup; fail-fast.
- [ ] AND within group (matchAll), OR across groups; first pass wins.
- [ ] All 10 operators with stated semantics (strict less-than; exact decimal; US/Eastern).
- [ ] 4 sources; missing value fails cleanly; fail-reason types recorded in the trail.
- [ ] All 5 rule files present with the exact conditions in Section 8 (incl. CHIPS windows, SAMEDAYACH override, WIRE conditions). RTP/FedNow 24/7.

**Data model + versioning**
- [ ] Collections: config, customer_profiles, aba_data, holiday_calendar, refresh_lock with the fields/keys in Section 9.
- [ ] Clean-slate versioned refresh (8 steps), bulk pages of ~500, flip then async delete old, failure leaves old active.
- [ ] Distributed Mongo TTL lock (15 min), one refresh at a time.
- [ ] App does not create indexes (separate DB setup).

**Customer data**
- [ ] Source = Oracle view (`SELECT * FROM <view>`, view name configurable); shared PRS DTO (stand-in until published).
- [ ] customer-profile refresh endpoint; populates activeFlag, intelligentRoutingEnabled, routingSequence, preferredRoute.

**ABA data**
- [ ] Source = ABA API (exact URL, params, OAuth2 token URL + client id, Basic auth).
- [ ] One call returns all records for the configured payment types; no client-side paging.
- [ ] ABA record fields incl. pncAba, onUs, services, maxLimit (String→BigDecimal); one doc per (routingNumber, paymentType, version).
- [ ] route→abaPaymentType mapping (WIRE→FedWire, CHIPS→CHIPS, RTP→RTP, SAMEDAYACH→ACH, FEDNOW→FedNow).
- [ ] Routing-time: all ABA records for the routing number loaded, keyed by uppercased paymentType.
- [ ] aba refresh endpoint.

**Holiday data**
- [ ] Source = holiday API (exact URL), same OAuth2 as ABA, different path + body.
- [ ] Parse `listBeans`; holidayDate = first 10 chars; ignore PRS `version`; keep prsId; key country:date:version.
- [ ] Full reload, no year filter; rolling 4-year window; one page.
- [ ] Versioned like ABA; no startup load; no Kafka consumer; per-request existence check read path.
- [ ] holiday refresh endpoint.

**Live updates (Kafka)**
- [ ] Customer + ABA consumers: deserialize → map → read active version + refreshInProgress → upsert by key+activeVersion → dual-write into activeVersion+1 during refresh.
- [ ] Soft delete = field update (activeFlag=N), never document delete; manual ack; malformed → dead-letter then ack.
- [ ] No Kafka consumer for holidays.

**Engine correctness & startup validation**
- [ ] Inactive rule (active=false) → SKIPPED, never evaluated.
- [ ] RuleValidator fails boot (naming file+condition) on duplicate/empty routeId, unknown field/operator, missing value, missing IN_TIME_WINDOW windows, bad time/window/number format, unknown LESS_THAN_FIELD target.
- [ ] OR-across-groups informative fail reason; IN_TIME_WINDOW boundaries (SUN 24:00=10080, inclusive start/exclusive end, exact at 17:45/19:00, multi-day); every operator null-safe (no NPE, no false pass).

**Exceptions, logging, security details**
- [ ] Exception→HTTP map per Section 25 (incl. RefreshLockException→409, ServiceNotReady→503, engine errors→500); never swallow raw Exception; consistent FAIL envelope.
- [ ] @Slf4j + logback-spring.xml; traceId in MDC on every log line; no fallback generation; no System.out; meaningful levels.
- [ ] Spring Security Basic; single bcrypt credential externalised; CSRF off; stateless; actuator health/readiness open, else authenticated; trace filter ordered first; 401 unauthenticated.

**Data mapping, components, standards, mocks**
- [ ] Oracle via JdbcClient on the VIEW (camelCase auto-map, view name configurable); mappers shared by Kafka+refresh; only routing-relevant fields; unknown PRS column doesn't break mapping.
- [ ] Two deletion behaviours (Kafka soft delete activeFlag=N vs refresh hard delete of old version); version read from DB (no cache, no scheduler).
- [ ] Component/package layout per Section 23; engineering standards per Section 27 (constructor injection, strategy pattern, typed config, separate API/domain types, no swagger).
- [ ] PRS clients as interface + Mock/Real impls switched by `prs.client`; behavioural tests per Section 29.

**Refresh / startup / cross-cutting**
- [ ] 3 refresh endpoints; first-load-after-deploy required; SRP-0007 until populated; no scheduler.
- [ ] Startup loads only rules.
- [ ] All money exact decimal; all time US/Eastern.
- [ ] SRP code table + check order; consistent FAIL envelope.
- [ ] Basic auth on the endpoint(s).

---

## 32. Open items to confirm (not blockers)
- Exact **FedNow eligibility conditions** (business).
- Exact **`paymentType` string** Router V2 sends, and the pain.001 element carrying the instant indicator (service level vs local instrument). Config key `instant`; lookup trim + lowercase.
- PRS **shared DTO** publication + the Oracle **view name**.
- Ratification of SRP-0003 through SRP-0010.
- Whether refreshes should later be **scheduled** rather than manual.
- ABA API paging: confirmed as a single full response today; revisit only if PRS changes it.

---

*End of specification. Implementing every section above, and ticking every box in Section 23, reproduces the full PME Smart Router behaviour exactly, without prescribing the code.*

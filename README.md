# PME Smart Router Service

A Spring Boot service that decides which payment route a payment should take, based on a
customer's routing preferences (`routingSequence`) and configurable eligibility rules held
in JSON. It's read-only - it returns a decision plus a full evaluation trail; it does not
move money.

## Requirements
- JDK 17
- MongoDB (read store - collections and indexes created up front by the DB team, see `db/`)
- Apache Kafka (real-time updates from PRS)
- Oracle access to the PRS customer-profile view
- Access to the PRS ABA HTTP API

## Before you deploy
The application does **not** create Mongo collections or indexes. Have the DB team run the
setup script once per environment first:
```
mongosh "<connection-string>/pme-smart-router" db/mongodb-setup.js
```

## Build
```
gradle wrapper --gradle-version 8.10.2   # one-time, generates the wrapper
./gradlew clean build                    # compile + test + jar
```
> On the corporate network the plugin/dependency repositories in `settings.gradle` may need
> to point at the internal Artifactory rather than the public ones.

## Run
Provide the connection details as environment variables (PRS Oracle, PRS ABA API, MongoDB,
Kafka) and start the app:
```
./gradlew bootRun
```
All of PRS, Mongo and Kafka need to be reachable - there's no mock/offline mode.

## Endpoints
- `POST /smart-router/v1/route` - routing decision (basic auth; payment fields in the JSON body, trace id in the X-Trace-Id header)
- `POST /smart-router/v1/customer-profile/refresh` - full customer reload from PRS
- `POST /smart-router/v1/aba/refresh` - full ABA reload from the PRS API
- `POST /smart-router/v1/holiday/refresh` - reload the holiday calendar from PRS (run at least yearly)
- `GET  /actuator/health` - liveness/readiness (open)

See `openapi.yaml` for the full contract.

## How routing works
Every request carries a mandatory `paymentType`. The service picks an ordered list of rails one
of two ways, then runs the same engine over it.
1. Read the active data version from the `config` document; load the customer profile and the
   ABA records for the receiving routing number.
2. Check the customer's intelligent-routing flag:
   - ON  -> use the customer's `routingSequence` (payment type ignored) — "intelligent routing".
   - OFF -> use the rails mapped to the incoming `paymentType` in `routing.payment-type-routes`
     (e.g. `instant` -> `RTP, FEDNOW`) — "payment-type routing". Unknown type -> FAIL (SRP-0010).
3. Walk the chosen list; for each rail, pick its ABA record (by `abaPaymentType`) and check the
   rail's JSON rule. First rail that passes wins; otherwise `NO_ROUTE`.

For the MVP the flag is OFF for everyone, so every request takes payment-type routing and the
only payment type sent is `instant` (RTP then FedNow). The intelligent-routing path is built but
dormant.

## Adding a payment rail
1. Drop `yourrail-rule.json` into `src/main/resources/rules/`.
2. Set `routeId`, `abaPaymentType` and the `conditionGroups`.
3. Add the rail id to the relevant customers' `routingSequence` (intelligent routing) and/or to
   a `routing.payment-type-routes` entry (payment-type routing).
4. PR and deploy. `RuleValidator` checks the rule at startup.

No Java change unless the rule needs a brand-new operator or a field we don't map yet.

## Configuration
Everything's in `src/main/resources/application.yml`, with secrets as environment variables.
The PRS Oracle view name is `prs.datasource.customer-profile-view` - point it at the real
view when PRS finalises it. **Always override `SMART_ROUTER_PASSWORD_BCRYPT`** in real
environments; the default is only a placeholder.

## A note on the PRS types
`com.pnc.pme.prs.PrsCustomerProfileDto` and `Aba` are stand-ins shaped like the data PRS
sends. When PRS publishes the shared DTO library
(`pnc.pme.paymentrouter.paymentrouterflow.models`), swap these for the real types and adjust
the mappers - the field names already line up.

# Pickaroo App: Complete Plan

> Android frontend (Kotlin, Jetpack Compose, MVVM). Backend: **PickarooAPI**, developed separately.
> **Current phase: connected to PickarooAPI.** Production uses the deployed GraphQL gateway; local mock services remain available for deterministic development and UI tests.

---

## 1. Product summary

Pickaroo lets small shops offer **pickup** and **delivery** without building their own infrastructure.

| Role | What they do in the app |
|---|---|
| **Customer** | Chooses a shop, browses the catalog, fills a cart, and checks out with **pickup** (picks a time slot) or **delivery** (gives an address). Tracks the order and gets a notification when it's ready. |
| **Shop staff** | Sees incoming orders, prepares them, and marks them *ready*. Updates stock. |
| **Shop owner** | Everything staff can do, plus managing products, pickup slots and staff, and seeing sales. |
| **Delivery driver** | Sees available delivery orders, accepts one, picks it up, delivers it, and shares their location. |

One account can hold several roles (for example, an owner who also shops as a customer). Each role is assigned per shop where that applies.

---

## 2. Backend as the app sees it

The app sends production requests to PickarooAPI's GraphQL gateway over HTTPS. The gateway composes `mongoAPI` and `auditAPI`; the Android client does not create a separate REST backend or connect directly to data stores.

| Store | Holds | What it means for the app |
|---|---|---|
| **MongoDB** (business source of truth) | Users, stores, catalog, carts' persisted business data, and orders | GraphQL resolvers read and update business records here. |
| **Neo4j** | Role and permission graph, staff-to-store assignments, and navigation catalog | PickarooAPI enforces RBAC from this graph; clients use the authenticated API contract and do not assign roles themselves. |
| **Redis Stack** | JWT sessions, carts and quotes, recent-order indexes, caches, and the latest driver location | The API validates sessions and serves ephemeral or cached data. The app sends the access token and follows the API's refresh/retry behavior. |
| **RabbitMQ → `auditAPI` → ScyllaDB** | Durable security, administration, catalog, and order audit events | The backend publishes events; `auditAPI` stores them in ScyllaDB. ScyllaDB is not the source of truth for orders or the driver's current location. |

---

## 3. Frontend architecture

### 3.1 Layers (per feature, extending the current `ui/<feature>/{model,data,network,viewmodel,view}` pattern)

```
view (Compose) ─▶ viewmodel (StateFlow<UiState>) ─▶ repository (interface)
                                                   ├─ Mock<Feature>Repository   ← local development/tests
                                                   └─ GraphQl<Feature>Repository ← deployed PickarooAPI
```

- **GraphQL operations** (`app/src/main/graphql/`) are checked against the schema shipped from PickarooAPI. Apollo generates typed operations; feature mappers convert responses into screen models.
- **Domain models** (`model/`) are what screens use. They are not a second wire contract and should not add fields or identity rules that the GraphQL API does not expose.
- **Repositories** (`data/`) are interfaces. ViewModels receive them through their constructor, the same way `CartViewModel(storage)` already does, so they can be tested with fakes.
- **`AppContainer`** (`common/di/AppContainer.kt`) creates feature repositories. Local mocks support deterministic flows; production repositories use Apollo Kotlin and `BuildConfig.API_URL`. `BuildConfig.USE_MOCK_API` is a local source-selection switch, not a second production backend. There's no Hilt, which keeps the project simple for the class.
- **UI state rule:** every screen state carries `isLoading`, `error` and `data`. A shared `ErrorState` / `LoadingState` composable lives in `common/ui/`.

### 3.2 Mock data strategy (same approach as today's product gist)

| Kind | Source | Notes |
|---|---|---|
| **Read-only seed data** | JSON files in the repo under `docs/mock/`, each also published as a **GitHub gist** and read through Retrofit (like `GistService`) | The repo copy is the editable source. The gist is what the app downloads. A raw URL pinned to a commit never changes; a `raw/<file>` URL without the commit always returns the latest version but is cached for about 5 minutes. **Use pinned URLs** so builds are reproducible. Debug builds also package the repo files as assets (`assets.srcDir("../docs/mock")`), so the app can read them offline. |
| **Writes** (register, orders, status changes, stock edits, slot bookings, driver actions) | `MockPickarooApi`, an in-app class that implements the same Retrofit interfaces | It starts from the seed data and saves changes as JSON in `AppPreferences`, like `CartStorage` does. It simulates latency (300–600 ms), and can optionally inject errors to test error states. It returns `HttpException` 401/403/404/409 exactly as the real API would. |

The mock enforces permissions (it returns 403), so permission bugs show up before the real backend exists.

#### Driver mock

`MockDriverService` is a deterministic local adapter, not another delivery backend. It shares the persisted `ORDERS` and `DRIVER_LOCATIONS` collections with the customer mock through `MockStore`; Android stores written collections in preferences, so customer and driver sessions see the same state after an app restart. Driver access is checked against the local session's role permissions, with no username allowlist. Wrong-role and invalid-state responses use the mock error contract, and `DriverHomeViewModel` renders them as UI messages. Production delivery, order status and location operations go through `GraphQlDriverRepository` to the deployed PickarooAPI. There is no bot-driver simulation in production; server-side delivery behavior belongs to the connected backend.

### 3.3 Mock auth (mirrors Redis + JWT)

- `docs/mock/users.json` holds mock users with **mock-only** passwords, display data and roles. One user per role, plus one owner who is also a customer.
- `POST auth/login` returns `{access, refresh, user, roles, permissions}`.
  - `access` is a JWT-shaped token: `base64url(header).base64url(payload).mock`. The payload holds `sub`, `roles`, `exp` (now + 15 min) and `iat`.
  - The app **only decodes** the payload and never verifies it, which is exactly how it will treat the real signed JWT.
- `POST auth/refresh` rotates the refresh token. `POST auth/logout` adds it to a revoked set, imitating the Redis revocation list.
- An **OkHttp `Authenticator`** catches 401, refreshes once, retries the request, and sends the user to login if that fails. It's tested against the mock by forcing an expired `exp`.
- **Registration now works** through the mock: it creates a new user with the `customer` role. This replaces the register tab that does nothing today.
- The class API (`androidbasics-auth-api`) is removed from the auth flow.

#### Optional biometric sign-in (PIC-102)

- Password login remains the source of account authentication. On a device with enrolled strong biometrics, the user may opt in after a successful password login; the password is never saved.
- A non-exportable Android Keystore AES-GCM key protects the rotating refresh token. The biometric-mode session stores only the access token and API-derived user, roles, and permissions; it does not store a regular refresh-token copy.
- On a later sign-in, `BiometricPrompt.CryptoObject` authorizes decryption, then the app calls the existing PickarooAPI `refreshToken` mutation. Because refresh tokens rotate, a second `CryptoObject` prompt authorizes encrypting the replacement token before the app queries `me` and restores the session; if that confirmation is canceled, the stale local credential is removed and password login remains available.
- If the access token expires while the app is active, Android returns to login rather than refreshing in the background. The saved credential remains available for the next biometric prompt. Explicit sign-out clears it locally and attempts server-side revocation with the in-memory refresh token.
- Cancellation, unsupported biometrics, invalidated keys, and API failures leave password login available. An invalid/revoked refresh credential is removed; a transient network failure retains the encrypted credential for retry.
- This feature does not add an API operation or change account identity, role assignment, or backend authorization. Debug builds continue to use the local mock; release builds use the shared PickarooAPI GraphQL gateway.

### 3.4 Navigation by role

```
AppNavigation
├─ onboarding ─▶ login/register
├─ customer  (tabs: Inicio · Ofertas · Pedidos · Productos · Usuario) + Cart, Checkout, OrderDetail, Tracking
├─ shop      (tabs: Pedidos · Catálogo · Horarios* · Equipo* · Ventas*)   *owner-only, hidden without permission
└─ driver    (Disponibles · Entrega activa · Historial)
```

- The start screen after login depends on the user's roles. Users with more than one role get a **"Cambiar a modo tienda / repartidor / cliente"** switch in Usuario.
- Every guarded screen checks `session.can(Permission.X)` before navigating, and the mock also returns 403. Both are tested.

### 3.5 OpenStreetMap delivery map (PIC-10)

- `OsmMapView` embeds osmdroid's `MapView` in Compose and accepts shop, destination, and driver `MapPoint`s. It displays markers for each available point and updates the driver marker when the input changes.
- The map uses the MAPNIK tile source and multi-touch. Its lifecycle follows the owning screen; the application sets the package name as the tile user agent and stores tiles under the app cache directory. `INTERNET` and `ACCESS_NETWORK_STATE` are declared in the Android manifest; no device-location permission is needed to display API-provided coordinates.
- The current polyline connects shop and destination coordinates as a visual segment. It is not turn-by-turn routing. Android consumes coordinates from order/delivery state supplied by PickarooAPI and does not introduce a routing microservice or direct database access.

---

## 4. Roles and permissions

### 4.1 Permissions (strings returned by the API, from Neo4J)

`catalog:read` · `cart:use` · `order:create` · `order:read:own` · `order:cancel:own` · `shop:orders:read` · `order:status:update` · `product:stock:update` · `product:manage` · `slots:manage` · `staff:manage` · `shop:stats:read` · `orders:deliver`

### 4.2 Matrix

| Permission | Customer | Staff | Owner | Driver |
|---|:-:|:-:|:-:|:-:|
| catalog:read | ✅ | ✅ | ✅ | ✅ |
| cart:use, order:create, order:read:own, order:cancel:own | ✅ | | | |
| shop:orders:read, order:status:update, product:stock:update | | ✅ (own shop) | ✅ (own shop) | |
| product:manage, slots:manage, staff:manage, shop:stats:read | | | ✅ (own shop) | |
| orders:deliver | | | | ✅ |

### 4.3 Order status machine (PickarooAPI contract)

| From → To | Who | Fulfilment |
|---|---|---|
| — → `PENDING` | Customer | both |
| `PENDING` → `CONFIRMED` → `PREPARING` → `READY` | Store staff / owner | both |
| `PENDING`, `CONFIRMED`, `PREPARING`, or `READY` → `CANCELLED` | Authorized customer or store staff / owner | both |
| `READY` → `DELIVERED` | Store staff / owner | pickup |
| `READY` → `IN_DELIVERY` → `DELIVERED` | Assigned delivery driver | delivery |

PickarooAPI owns transition validation and authorization. It stores order status history with the order in MongoDB and publishes audit events through RabbitMQ; Android maps API statuses to localized UI labels.

---

## 5. Production delivery contract (PickarooAPI GraphQL)

The deployed gateway and `PickarooAPI` schema are the production contract. Android driver operations are defined in `app/src/main/graphql/com/example/pikaroo/driver/Driver.graphql`; customer order operations are defined alongside the order feature. Do not add the legacy REST paths below to the production client or pass a username to identify a customer or driver.

| Flow | GraphQL operation | Android mapping |
|---|---|---|
| Available delivery orders | `availableDeliveries(limit, offset)` | `GraphQlDriverRepository.available()` → `AvailableOrderDto` |
| Driver's active order | `currentDelivery` | `GraphQlDriverRepository.current()` → `OrderDto` |
| Accept a delivery | `acceptDelivery(orderId)` | `GraphQlDriverRepository.accept()` → `OrderDto` |
| Start / finish delivery | `updateOrderStatus(id, status)` with `IN_DELIVERY` / `DELIVERED` | `pickup()` / `deliver()` → `OrderDto` |
| Report or read the latest location | `reportDriverLocation(orderId, lat, lng)` / `driverLocation(orderId)` | `reportLocation()` / `location()` → `DriverLocationDto` |
| Customer orders and details | `orders`, `order`, and `cancelOrder` | `GraphQlOrdersRepository` and `OrderMapper` → `OrderDto` |

Requests go through the Apollo client with the bearer token from the shared session. The backend validates the session and permissions: MongoDB is authoritative for orders, Neo4j supplies RBAC, Redis stores sessions and the latest location, and RabbitMQ routes audit events to `auditAPI`/ScyllaDB. JWT role claims are decoded only for client navigation; authorization remains server-side. GraphQL errors use `extensions.code` and are mapped by the Android error handling layer.

`OrderStatus` values follow the API schema: `PENDING`, `CONFIRMED`, `PREPARING`, `READY`, `IN_DELIVERY`, `DELIVERED`, and `CANCELLED`. A delivery must follow `READY → IN_DELIVERY → DELIVERED`; pickup orders cannot enter `IN_DELIVERY`. These rules are enforced by PickarooAPI, not by a duplicate mobile service.

### 5.1 Local mock REST contract (development and tests only)

The following `/api/v1` routes describe the local mock implementation. They are not production endpoints and must not be used as a substitute for the GraphQL gateway.

| Area | Endpoints |
|---|---|
| Auth | `POST auth/register` · `POST auth/login` · `POST auth/refresh` · `POST auth/logout` · `GET me` |
| Shops | `GET shops?lat=&lng=` · `GET shops/{shopId}` · `GET shops/{shopId}/catalog` · `GET shops/{shopId}/slots?date=` |
| Customer orders | `POST orders` · `GET orders` (mine) · `GET orders/{id}` · `GET orders/{id}/events` · `POST orders/{id}/cancel` |
| Shop operations | `GET shops/{shopId}/orders?status=` · `POST orders/{id}/status` · `PATCH shops/{shopId}/products/{id}` · `POST shops/{shopId}/products` · `PUT shops/{shopId}/slot-config` · `GET/POST/DELETE shops/{shopId}/staff` · `GET shops/{shopId}/stats?range=` |
| Delivery | `GET driver/orders/available` · `POST driver/orders/{id}/accept\|pickup\|deliver` · `POST driver/location` · `GET orders/{id}/driver-location` |
| Notifications | `GET notifications?since=` |

**Errors** follow one shape, `{ "error": { "code": "SLOT_FULL", "message": "..." } }`, with HTTP 400/401/403/404/409. The app maps `code` to Spanish messages in one place.

Mocks should approximate the production behavior, but GraphQL schema changes must be made in PickarooAPI first and then reflected in the Android schema and operations.

---

## 6. Mock data files (`docs/mock/`)

| File | Contents | Built from |
|---|---|---|
| `catalog.json` | v3 = `catalogo-v2.json` + `shop_id` on every product and group. `shop_1` keeps the v2 catalog; `shop_2` (bakery) and `shop_3` (greengrocer, pickup-only, with an unavailable product) get small catalogs | `docs/catalogo-v2.json` |
| `shops.json` | 3 shops: `id, name, address, lat, lng, timezone, logo_url, hours[], pickup: {slot_minutes, capacity_per_slot, lead_minutes}, delivery: {enabled, radius_km, fee}` | new |
| `users.json` | 5 users: customer, staff (shop_1), owner (shop_1, also a customer), owner (shop_2), driver. Fields: `id, password_mock, name, email, roles: [{role, shop_id?}]` | new |
| `roles.json` | role → permissions (section 4.2), mirroring Neo4J | new |
| `orders.seed.json` | About 10 past orders in different statuses, so dashboards, sales stats and history aren't empty | new |

Rules: no real personal data and no real passwords. Prices stay as they are in the JSON, but the app converts them to **integer cents** right after reading, so totals never drift by a cent.

---

## 7. Roadmap (epics → tasks)

Each task becomes **one staged change set and one commit** (see CLAUDE.md). Every task ships with its tests.

### E0. Foundation: data layer and mock API *(blocks everything)*
1. `AppContainer`, `BuildConfig.USE_MOCK_API`, and the repository interface pattern.
2. `docs/mock/` files (section 6), loaded from the repo in debug builds (publishing them as gists is optional).
3. `MockPickarooApi` core: seed loading, persisted write store, latency, error injection, 403/404/409 helpers.
4. Money as cents (`Money` value class) across catalog and cart. This also fixes the review finding left open on the cart.
5. Shared `LoadingState` / `ErrorState` / empty-state composables and the error-code → message mapper.

*Tests:* unit tests for the seed parser (including the old v2 file), the write store, money math and the error mapper.

### E1. Mock auth and roles *(replaces the class auth API)*
1. Auth DTOs and `MockAuthService` (login, register, refresh, logout, `me`), with JWT-shaped tokens.
2. `SessionRepository`: tokens, roles, permissions, `can(permission)`, and the active role mode.
3. OkHttp auth interceptor plus `Authenticator` (refresh on 401, otherwise logout).
4. Working register tab (customer role), with validation messages.
5. Role-based navigation graphs and the role-mode switch in Usuario.

*Tests:* token decode, expiry and refresh paths, a permission matrix test for every role, navigation tests that check each role lands on its own home, and 403 on guarded mock endpoints.

### E2. Shops and catalog
1. Shop selection (`GET shops`), wired to the onboarding "Elige tu tienda" message, with the selected shop saved.
2. Catalog v3 repository: categories, groups (filtered by `starts_at`/`ends_at`, ordered by `priority`/`position`), products and items.
3. Home built from real groups and categories, replacing the hardcoded `HomePortfolio` list in `HomeView.kt`.
4. Product detail screen, including portfolio bundles that list their items.
5. **Ofertas** screen from discounted products and active groups (it's an empty stub today).
6. Search across products and items; show stock and availability (out of stock disables "+").

*Tests:* group schedule filtering, discount price math, availability gating, and UI tests for product detail and offers.

### E3. Cart follow-ups *(PIC-1 already done)*
1. Cart is tied to one shop. Adding from another shop asks "¿Vaciar carrito?".
2. Apply discounts and show savings; check stock when quantities change.
3. Cart key comes from the session user id (no more empty account-identity key).

### E4. Checkout and customer orders
1. Checkout screen (replaces the static Order tab): cart summary, Pickup / Delivery choice, and payment shown as "Pago en tienda / contra entrega" (online payment is out of scope). Android sends checkout through PickarooAPI's GraphQL `checkoutCart` mutation with the server-issued quote and a stable idempotency key; the API validates prices and stock.
2. **Pickup slot picker:** next 3 days, slots generated from `shops.json`, capacity shown, full slots disabled (`409 SLOT_FULL`).
3. Delivery address entry with a radius and fee check.
4. On successful checkout, reconcile the cart against the server (or remove only the confirmed item snapshot for the local mock) and open the order receipt with its **pickup code**. The receipt exposes the tracking action; the order is not created through a separate REST service.
5. Pedidos: order history and order detail, including cancel while `PLACED`.

*Tests:* slot generation and capacity, the 409 path, cancel rules, and UI tests for checkout in both modes.

### E5. Tracking and notifications
1. Status and event timeline from PickarooAPI GraphQL, polled every 5 s while visible (2 s while out for delivery); polling stops at a terminal order status.
2. Live driver map (osmdroid, see PIC-10) for delivery orders, with the driver's API-provided name and latest permitted coordinates. The current schema does not expose an ETA or vehicle, so Android does not fabricate either value.
3. Local notifications ("¡Tu pedido está listo!", "Tu repartidor va en camino"). Android runs a foreground check when the customer opens their order experience and best-effort `WorkManager` polling with a 15-minute minimum; Android may delay background work. Real push (FCM) comes later. A contextual prompt requests `POST_NOTIFICATIONS` on Android 13+; denial leaves order tracking available.
4. Notifications list in Usuario.

### E6. Shop dashboard (staff and owner)
1. Incoming orders queue grouped by status, with accept / preparing / ready / picked up actions (staff and owner).
2. Pickup verification: enter or scan the customer's pickup code.
3. Stock and availability quick edit (staff); full product create and edit (owner).
4. Pickup slot configuration: hours, slot length, capacity (owner).
5. Staff management: invite or remove by email (owner).
6. Sales summary: today, this week, top products, using seed plus new orders (owner).

*Tests:* every action checked against the permission matrix (staff gets 403 on owner actions), and status-machine transition tests.

### E7. Delivery driver *(reuses PIC-2's design)*
1. `DriverHomeView` loads available orders and the current delivery through PickarooAPI GraphQL; `acceptDelivery` is the server-authoritative, atomic assignment and the UI maps conflicts to a retryable message.
2. Active delivery: map, "Recogí el pedido", "Entregado"; status mutations are authorized and validated by PickarooAPI.
3. During an active delivery, a foreground Android location service reports real GPS to `reportDriverLocation` and stops when the order ends or the API rejects the session/assignment. Simulated coordinates are an explicit local demo mode only.
4. The online/offline switch controls whether this client polls and displays available orders. PickarooAPI's current contract has no persisted driver-presence field, so the switch does not advertise global availability to other clients or the backend.

### E8. Profile
1. Profile from `GET me`: name, email, roles. Replaces the hardcoded "María González".
2. Saved addresses, used by checkout.
3. Shopping lists stored in the mock, replacing the hardcoded "Compra Semanal", with "Agregar todo al carrito".

### E9. Backend switch-over *(when PickarooAPI is reachable)*
1. A `Remote*Repository` for each feature, plus the real base URL in `BuildConfig`.
2. Contract tests: parse recorded real API responses with the same DTOs the mock uses.
3. Turn `USE_MOCK_API` off for release builds and keep the mock for debug and demos.

**Dependency order:** E0 → E1 → E2 → E3 → E4 → (E5, E6, E7 in parallel) → E8. E9 starts once the API is up.

---

## 8. Testing strategy

| Layer | Tool | What it covers |
|---|---|---|
| Models, mappers, money, status machine, permission checks | JUnit (JVM) | Pure logic; fast; runs on every task |
| Repositories and `MockPickarooApi` | JUnit with an in-memory store | Contract behavior, including 401/403/404/409 |
| ViewModels | JUnit with fake repositories (and `kotlinx-coroutines-test` once ViewModels launch coroutines) | State changes, loading and error states |
| Screens | Compose UI tests (`createComposeRule`) on the emulator | Rendering and interaction through `testTag`s |
| Navigation and roles | Compose UI tests on the real navigation graphs | Each role lands on its own home, and guarded screens are unreachable without permission |

Workflow for every task:
1. Implement the task.
2. The `test-runner` agent runs unit tests, and emulator tests when they're affected.
3. Stage that task's files only, and you commit.
4. `code-reviewer` reviews each epic before you merge.
5. `jira-updater` moves the Jira issues.

Test libraries are pinned to versions that support Android 17 (Espresso 3.7.0, ext-junit 1.3.0).

---

## 9. Relationship to existing Jira work

- **PIC-1 Cart:** done. Its follow-ups are E3, and E0.4 (money in cents).
- **PIC-2 Delivery & driver accounts:** its design carries over into E5 and E7.
  - PIC-7 and PIC-8 are absorbed into E0.3 (one `MockPickarooApi` instead of a separate delivery mock).
  - **PIC-9 role-based navigation**: the production Android session stores the role assignments and permissions returned by PickarooAPI authentication; it does not call a separate username-based delivery role endpoint. `SessionRepository` persists the session and active mode, `AppNavigation` restores the matching customer, shop, or driver home after relaunch, and route guards enforce the corresponding role/permissions. The local mock keeps the same session contract for offline development.
  - PIC-10's reusable OSM map is implemented in `ui/orders/view/OsmMapView.kt`; its coordinates come from the existing order and driver GraphQL data.
  - PIC-11's checkout uses the existing GraphQL `checkoutCart` mutation and quote/idempotency contract; successful orders go to the QR receipt and can open tracking from there.
  - PIC-12 tracking reads order status, history, assigned driver name, and permitted location from GraphQL; ETA and vehicle are not present in the current API schema.
  - PIC-13 uses `availableDeliveries`, `currentDelivery`, `acceptDelivery`, status updates, and `reportDriverLocation` from the existing GraphQL API; the online/offline switch is a client-side polling control because the API has no driver-presence field.
- Create the new epics E0–E9 in Jira when you're ready, and re-link or close the PIC-2 tasks they replace.

## 10. Assumptions and open questions

1. **ScyllaDB usage** (events, locations, notifications) is assumed. Confirm with the API team.
2. **Online payment** is out of scope; orders are paid at pickup or on delivery.
3. **One shop per cart.**
4. **Push notifications** use local notifications plus polling until the API has a push channel (FCM).
5. **The API contract in section 5 is the frontend's proposal.** Align routes and field names with PickarooAPI before E9.
6. **Gist hosting:** if editing gists becomes painful, the same JSON can be bundled in `app/src/main/assets/mock/` and read offline. The repository interface hides the difference.

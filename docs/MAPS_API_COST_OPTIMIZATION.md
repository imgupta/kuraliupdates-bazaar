# Google Maps API cost controls

## Runtime behavior

- Buyer and seller address coordinates are persisted when the address is selected. Live tracking reads seller coordinates from the authorized order response; it does not geocode the seller address.
- Live delivery maps draw a straight-line indicator between the rider and the next known stop. They do not call the browser Directions service on every rider-location refresh. The displayed distance is explicitly labelled a straight-line estimate, not a road ETA.
- The location picker and live map share one browser-wide Maps JavaScript loader. The loader injects one script with the Places library rather than allowing each component to add its own script.
- Multi-seller checkout calculates a verified Routes API road distance once and stores it in the first seller order's existing `DISTANCE_KM` field. Combined-delivery claim reuses that snapshot; legacy groups without a positive snapshot calculate once as a fallback.
- Live tracking refreshes at 10 seconds, matching the backend's 10-second location write suppression window.

## Usage measurement

Google Cloud Console is the billing source of truth for client-side SKUs. In the same Google Cloud project as the browser key, review **APIs & Services → Enabled APIs & services → Cloud Maps Platform APIs → Metrics** and filter by:
- Maps JavaScript API / Dynamic Maps (map initializations)
- Places API (Autocomplete) (address search)
- Geocoding API (only if separately enabled/used)
- Routes API (backend road-route calculations)

The backend emits privacy-safe structured Render log events for Routes API attempts:
`maps_api_usage api=routes outcome=success|error|empty_response duration_ms=...`
No API key, address, coordinates, buyer, seller, order ID, or request body is logged. The process-local counters in `GoogleRoutesService.usageSnapshot()` are diagnostic only and reset on restart; use Google Cloud metrics for billable totals.

## Key restrictions and deployment

- Keep the browser key separate from the backend Routes key.
- Restrict the browser key by HTTP referrer and only enable the browser APIs actually used by the frontend (Maps JavaScript API and Places API).
- Restrict the server key to Routes API. Do not use HTTP referrer restrictions for a server key.
- Never put the server Routes key in a `VITE_*` variable or browser bundle.
- OpenStreetMap remains the fallback when the browser key is absent or Google Maps fails to load.

## Expected impact

- Removes repeated Directions requests and repeated seller-address Geocoding requests from the 10-second live tracking refresh loop.
- Removes the second combined Routes API calculation at multi-seller delivery claim for newly created groups with a stored snapshot.
- Prevents duplicate Maps JavaScript script injection when the location picker and live tracking map coexist.
- Does not eliminate billable Dynamic Maps map loads or Places Autocomplete requests initiated by a user; those are measured in Google Cloud Console.

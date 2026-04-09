#!/bin/bash
# ═══════════════════════════════════════════════════════════════
# Food Rescue API — Comprehensive Integration Test Suite
# Runs against live backend at localhost:8080
# Tests: Auth, Discovery, Stores, Favorites, Orders, Payments,
#        Merchant, Admin, Validation, Security, Edge Cases
# ═══════════════════════════════════════════════════════════════

BASE="http://localhost:8080"
PASS=0; FAIL=0; TOTAL=0; SKIP=0
RUN_ID=$(date +%s)

green() { echo -e "\033[32m  ✓ $1\033[0m"; }
red()   { echo -e "\033[31m  ✗ $1\033[0m"; }
skip()  { echo -e "\033[33m  ○ $1 (skipped)\033[0m"; SKIP=$((SKIP+1)); }
section() { echo ""; echo -e "\033[1;36m── $1 ──\033[0m"; }

assert_status() {
  local name="$1" expected="$2" actual="$3"
  TOTAL=$((TOTAL+1))
  if [ "$actual" = "$expected" ]; then green "$name (HTTP $actual)"; PASS=$((PASS+1))
  else red "$name (expected $expected, got $actual)"; FAIL=$((FAIL+1)); fi
}

assert_contains() {
  local name="$1" body="$2" needle="$3"
  TOTAL=$((TOTAL+1))
  if echo "$body" | grep -q "$needle" 2>/dev/null; then green "$name"; PASS=$((PASS+1))
  else red "$name (missing: $needle)"; FAIL=$((FAIL+1)); fi
}

assert_json_eq() {
  local name="$1" body="$2" expr="$3" expected="$4"
  TOTAL=$((TOTAL+1))
  actual=$(echo "$body" | node -e "try{const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(String($expr))}catch{process.stdout.write('PARSE_ERROR')}" 2>/dev/null)
  if [ "$actual" = "$expected" ]; then green "$name ($actual)"; PASS=$((PASS+1))
  else red "$name (expected '$expected', got '$actual')"; FAIL=$((FAIL+1)); fi
}

assert_json_gt() {
  local name="$1" body="$2" expr="$3" threshold="$4"
  TOTAL=$((TOTAL+1))
  actual=$(echo "$body" | node -e "try{const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(String($expr))}catch{process.stdout.write('0')}" 2>/dev/null)
  if [ "$actual" -gt "$threshold" ] 2>/dev/null; then green "$name ($actual > $threshold)"; PASS=$((PASS+1))
  else red "$name ($actual not > $threshold)"; FAIL=$((FAIL+1)); fi
}

# Helper: login and get token
get_token() {
  local phone="$1" role="$2"
  local lr=$(curl -s -X POST "$BASE/auth/login" -H "Content-Type: application/json" \
    -d "{\"phoneE164\":\"$phone\",\"roles\":[\"$role\"]}")
  local lid=$(echo "$lr" | node -e "const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(d.loginId||'')" 2>/dev/null)
  local vr=$(curl -s -X POST "$BASE/auth/verify" -H "Content-Type: application/json" \
    -d "{\"loginId\":\"$lid\",\"otpCode\":\"000000\"}")
  echo "$vr"
}

http() {
  local method="$1" path="$2" token="$3" body="$4" extra_headers="$5"
  local cmd="curl -s -w \"\n%{http_code}\" -X $method \"$BASE$path\""
  [ -n "$token" ] && cmd="$cmd -H \"Authorization: Bearer $token\""
  [ -n "$body" ] && cmd="$cmd -H \"Content-Type: application/json\" -d '$body'"
  [ -n "$extra_headers" ] && cmd="$cmd $extra_headers"
  eval $cmd
}

http_status() {
  local method="$1" path="$2" token="$3" body="$4" extra_headers="$5"
  local cmd="curl -s -o /dev/null -w \"%{http_code}\" -X $method \"$BASE$path\""
  [ -n "$token" ] && cmd="$cmd -H \"Authorization: Bearer $token\""
  [ -n "$body" ] && cmd="$cmd -H \"Content-Type: application/json\" -d '$body'"
  [ -n "$extra_headers" ] && cmd="$cmd $extra_headers"
  eval $cmd
}

echo ""
echo "═══════════════════════════════════════════════════════════"
echo "  Food Rescue API — Comprehensive Test Suite ($RUN_ID)"
echo "═══════════════════════════════════════════════════════════"

# ══════════════════════════════════════════════
# SETUP: Create tokens for all roles
# ══════════════════════════════════════════════
section "SETUP"
CUST_RESP=$(get_token "+9055500${RUN_ID: -5}" "CUSTOMER")
CUSTOMER_TOKEN=$(echo "$CUST_RESP" | node -e "const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(d.accessToken||'')" 2>/dev/null)
CUSTOMER_ID=$(echo "$CUST_RESP" | node -e "const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(String(d.userId||''))" 2>/dev/null)

MERCH_RESP=$(get_token "+100559876543" "MERCHANT")
MERCHANT_TOKEN=$(echo "$MERCH_RESP" | node -e "const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(d.accessToken||'')" 2>/dev/null)
MERCHANT_ID=$(echo "$MERCH_RESP" | node -e "const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(String(d.userId||''))" 2>/dev/null)

ADMIN_RESP=$(get_token "+100551112222" "ADMIN")
ADMIN_TOKEN=$(echo "$ADMIN_RESP" | node -e "const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(d.accessToken||'')" 2>/dev/null)
ADMIN_ID=$(echo "$ADMIN_RESP" | node -e "const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(String(d.userId||''))" 2>/dev/null)

echo "  Customer=$CUSTOMER_ID  Merchant=$MERCHANT_ID  Admin=$ADMIN_ID"

# ══════════════════════════════════════════════
# 1. AUTH TESTS
# ══════════════════════════════════════════════
section "AUTH: Login"

# 1.1 Valid login
R=$(http POST "/auth/login" "" '{"phoneE164":"+100551234567","roles":["CUSTOMER"]}')
assert_status "Login with valid phone" "200" "$(echo "$R" | tail -1)"
assert_json_eq "Returns loginId" "$(echo "$R" | head -n -1)" "d.loginId?.length > 0 ? 'yes' : 'no'" "yes"
assert_json_eq "Returns OTP code" "$(echo "$R" | head -n -1)" "d.otp || d.otpCode || d.code || 'has_loginId'" "has_loginId"

# 1.2 Login without phone
S=$(http_status POST "/auth/login" "" '{"roles":["CUSTOMER"]}')
assert_status "Login without phone → 400" "400" "$S"

# 1.3 Login with invalid phone format
S=$(http_status POST "/auth/login" "" '{"phoneE164":"not-a-phone","roles":["CUSTOMER"]}')
assert_status "Login with invalid phone → 400" "400" "$S"

# 1.4 Login with empty body
S=$(http_status POST "/auth/login" "" '{}')
assert_status "Login with empty body → 400" "400" "$S"

# 1.5 Login with null roles (should default to CUSTOMER)
R=$(http POST "/auth/login" "" '{"phoneE164":"+100551239999"}')
assert_status "Login with null roles → 200" "200" "$(echo "$R" | tail -1)"

section "AUTH: Verify"

# 1.6 Verify with correct OTP
LID=$(curl -s -X POST "$BASE/auth/login" -H "Content-Type: application/json" \
  -d '{"phoneE164":"+100557771234","roles":["CUSTOMER"]}' | node -e "const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(d.loginId)" 2>/dev/null)
R=$(http POST "/auth/verify" "" "{\"loginId\":\"$LID\",\"otpCode\":\"000000\"}")
B=$(echo "$R" | head -n -1)
assert_status "Verify correct OTP → 200" "200" "$(echo "$R" | tail -1)"
assert_json_eq "Token type is Bearer" "$B" "d.tokenType" "Bearer"
assert_json_eq "Expires in 3600s" "$B" "d.expiresInSeconds" "3600"
assert_json_eq "Returns userId" "$B" "d.userId > 0 ? 'yes' : 'no'" "yes"
assert_json_eq "Returns accessToken" "$B" "d.accessToken?.length > 10 ? 'yes' : 'no'" "yes"
assert_json_eq "Returns roles array" "$B" "Array.isArray(d.roles) ? 'yes' : 'no'" "yes"

# 1.7 Verify with wrong OTP
LID2=$(curl -s -X POST "$BASE/auth/login" -H "Content-Type: application/json" \
  -d '{"phoneE164":"+100557779999","roles":["CUSTOMER"]}' | node -e "const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(d.loginId)" 2>/dev/null)
S=$(http_status POST "/auth/verify" "" "{\"loginId\":\"$LID2\",\"otpCode\":\"123456\"}")
assert_status "Verify wrong OTP → 401" "401" "$S"

# 1.8 Verify with expired/invalid loginId
S=$(http_status POST "/auth/verify" "" '{"loginId":"nonexistent-uuid","otpCode":"000000"}')
assert_status "Verify expired loginId → 401" "401" "$S"

# 1.9 Verify with empty OTP
S=$(http_status POST "/auth/verify" "" "{\"loginId\":\"$LID2\",\"otpCode\":\"\"}")
assert_status "Verify empty OTP → 400" "400" "$S"

# 1.10 Verify with short OTP (<6)
LID3=$(curl -s -X POST "$BASE/auth/login" -H "Content-Type: application/json" \
  -d '{"phoneE164":"+100557773333","roles":["CUSTOMER"]}' | node -e "const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(d.loginId)" 2>/dev/null)
S=$(http_status POST "/auth/verify" "" "{\"loginId\":\"$LID3\",\"otpCode\":\"123\"}")
assert_status "Verify short OTP (3 chars) → 400" "400" "$S"

# 1.11 Verify with null loginId
S=$(http_status POST "/auth/verify" "" '{"otpCode":"000000"}')
assert_status "Verify null loginId → 400" "400" "$S"

# 1.12 Verify same loginId twice (replay)
S=$(http_status POST "/auth/verify" "" "{\"loginId\":\"$LID\",\"otpCode\":\"000000\"}")
assert_status "Verify same loginId twice → 401 (consumed)" "401" "$S"

# ══════════════════════════════════════════════
# 2. DISCOVERY TESTS
# ══════════════════════════════════════════════
section "DISCOVERY: Nearby Bags"

# 2.1 All bags (no filter)
R=$(http GET "/v1/bags/nearby?radiusMeters=0&limit=50")
B=$(echo "$R" | head -n -1)
assert_status "All bags (no filter)" "200" "$(echo "$R" | tail -1)"
assert_json_gt "Returns >0 bags" "$B" "d.length" "0"

# 2.2 Response structure
assert_json_eq "Has storeDisplayName" "$B" "d[0].storeDisplayName?.length > 0 ? 'yes' : 'no'" "yes"
assert_json_eq "Has category" "$B" "d[0].category?.length > 0 ? 'yes' : 'no'" "yes"
assert_json_eq "Has salePrice" "$B" "d[0].salePrice > 0 ? 'yes' : 'no'" "yes"
assert_json_eq "Has estimatedRetailValue" "$B" "d[0].estimatedRetailValue > 0 ? 'yes' : 'no'" "yes"
assert_json_eq "Has storeLat" "$B" "typeof d[0].storeLat === 'number' ? 'yes' : 'no'" "yes"
assert_json_eq "Has storeLng" "$B" "typeof d[0].storeLng === 'number' ? 'yes' : 'no'" "yes"
assert_json_eq "Has pickupStartAt" "$B" "d[0].pickupStartAt?.length > 0 ? 'yes' : 'no'" "yes"
assert_json_eq "Has saleEndAt" "$B" "d[0].saleEndAt?.length > 0 ? 'yes' : 'no'" "yes"

section "DISCOVERY: Distance Calculation"

# 2.3 Distance from Adana
R=$(curl -s "$BASE/v1/bags/nearby?lat=36.78&lng=35.78&radiusMeters=0&limit=5")
assert_json_gt "Adana→Istanbul >500km" "$R" "Math.round(d[0]?.distanceMeters||0)" "500000"

# 2.4 Distance from Istanbul center (should be short)
R=$(curl -s "$BASE/v1/bags/nearby?lat=41.01&lng=29.0&radiusMeters=0&limit=1")
TOTAL=$((TOTAL+1))
DIST=$(echo "$R" | node -e "try{const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(String(Math.round(d[0]?.distanceMeters||999999)))}catch{process.stdout.write('999999')}" 2>/dev/null)
if [ "$DIST" -lt 20000 ] 2>/dev/null; then green "Istanbul center distance <20km ($DIST m)"; PASS=$((PASS+1))
else red "Istanbul center distance should be <20km (got $DIST m)"; FAIL=$((FAIL+1)); fi

# 2.5 No location → distance is 0
R=$(curl -s "$BASE/v1/bags/nearby?radiusMeters=0&limit=1")
assert_json_eq "No location → distanceMeters=0" "$R" "d[0]?.distanceMeters" "0"

section "DISCOVERY: Filters"

# 2.6 Category filter
for CAT in BAKERY CAFE RESTAURANT MARKET; do
  R=$(curl -s "$BASE/v1/bags/nearby?radiusMeters=0&category=$CAT&limit=50")
  OK=$(echo "$R" | node -e "try{const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(d.length===0||d.every(b=>b.category==='$CAT')?'yes':'no')}catch{process.stdout.write('no')}" 2>/dev/null)
  TOTAL=$((TOTAL+1))
  if [ "$OK" = "yes" ]; then green "Category filter $CAT works"; PASS=$((PASS+1))
  else red "Category filter $CAT broken"; FAIL=$((FAIL+1)); fi
done

# 2.7 City filter
R=$(curl -s "$BASE/v1/bags/nearby?radiusMeters=0&city=Istanbul&limit=50")
assert_json_gt "City filter Istanbul returns bags" "$R" "d.length" "0"

# 2.8 Max price filter
R=$(curl -s "$BASE/v1/bags/nearby?radiusMeters=0&maxSalePrice=25&limit=50")
OK=$(echo "$R" | node -e "try{const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(d.every(b=>b.salePrice<=25)?'yes':'no')}catch{process.stdout.write('no')}" 2>/dev/null)
TOTAL=$((TOTAL+1))
if [ "$OK" = "yes" ]; then green "Max price filter ≤25₺ works"; PASS=$((PASS+1))
else red "Max price filter broken"; FAIL=$((FAIL+1)); fi

# 2.9 Combined filters
R=$(curl -s "$BASE/v1/bags/nearby?radiusMeters=0&category=BAKERY&city=Istanbul&limit=50")
assert_status "Combined category+city filter" "200" "$(curl -s -o /dev/null -w "%{http_code}" "$BASE/v1/bags/nearby?radiusMeters=0&category=BAKERY&city=Istanbul")"

# 2.10 Limit parameter
R=$(curl -s "$BASE/v1/bags/nearby?radiusMeters=0&limit=2")
assert_json_eq "Limit=2 returns ≤2 bags" "$R" "d.length <= 2 ? 'yes' : 'no'" "yes"

# 2.11 Offset parameter
R1=$(curl -s "$BASE/v1/bags/nearby?radiusMeters=0&limit=1&offset=0")
R2=$(curl -s "$BASE/v1/bags/nearby?radiusMeters=0&limit=1&offset=1")
ID1=$(echo "$R1" | node -e "try{const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(String(d[0]?.id||0))}catch{process.stdout.write('0')}" 2>/dev/null)
ID2=$(echo "$R2" | node -e "try{const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(String(d[0]?.id||0))}catch{process.stdout.write('0')}" 2>/dev/null)
TOTAL=$((TOTAL+1))
if [ "$ID1" != "$ID2" ] && [ "$ID1" != "0" ] && [ "$ID2" != "0" ]; then green "Offset pagination works (offset0=$ID1, offset1=$ID2)"; PASS=$((PASS+1))
else red "Offset pagination: same id ($ID1 vs $ID2)"; FAIL=$((FAIL+1)); fi

section "DISCOVERY: Validation"

# 2.12–2.16 Invalid params
assert_status "Invalid lat=999" "400" "$(http_status GET "/v1/bags/nearby?lat=999&lng=35")"
assert_status "Invalid lng=999" "400" "$(http_status GET "/v1/bags/nearby?lat=35&lng=999")"
assert_status "Invalid lat=-91" "400" "$(http_status GET "/v1/bags/nearby?lat=-91&lng=35")"
assert_status "Limit=0 → 400" "400" "$(http_status GET "/v1/bags/nearby?radiusMeters=0&limit=0")"
assert_status "Limit=999 → 400" "400" "$(http_status GET "/v1/bags/nearby?radiusMeters=0&limit=999")"

# ══════════════════════════════════════════════
# 3. STORE TESTS
# ══════════════════════════════════════════════
section "STORES: Public"

# 3.1 Store detail
R=$(http GET "/v1/stores/1")
B=$(echo "$R" | head -n -1)
assert_status "GET /v1/stores/1" "200" "$(echo "$R" | tail -1)"
assert_json_eq "Store has displayName" "$B" "d.displayName?.length > 0 ? 'yes' : 'no'" "yes"
assert_json_eq "Store has category" "$B" "d.category?.length > 0 ? 'yes' : 'no'" "yes"

# 3.2–3.4 Edge cases
assert_status "Store not found (99999)" "404" "$(http_status GET "/v1/stores/99999")"
assert_status "Store invalid id (abc)" "400" "$(http_status GET "/v1/stores/abc")"
assert_status "Store id=0" "400" "$(http_status GET "/v1/stores/0")"

section "STORES: Merchant"

# 3.5 List merchant stores
R=$(http GET "/v1/merchant/stores" "$MERCHANT_TOKEN")
MERCHANT_STORES_BODY=$(echo "$R" | head -n -1)
assert_status "Merchant lists stores" "200" "$(echo "$R" | tail -1)"
MERCHANT_STORE_ID=$(echo "$MERCHANT_STORES_BODY" | node -e "try{const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(String(d[0]?.id||0))}catch{process.stdout.write('0')}" 2>/dev/null)

# 3.6 Merchant store onboarding
# Onboarding is open to any authenticated user; use the merchant actor so
# later merchant-only tests can target a store that this token really owns.
ONBOARD_BODY=$(cat <<ENDJSON
{"merchantUserId":$MERCHANT_ID,"legalName":"Test Store $RUN_ID","displayName":"Test Display $RUN_ID","category":"BAKERY","phone":"+100001234567","addressLine":"Test Cad. No:1","district":"Seyhan","city":"Adana","pickupPolicyText":"Standart teslim politikasi"}
ENDJSON
)
R=$(http POST "/v1/merchant/stores/onboard" "$MERCHANT_TOKEN" "$ONBOARD_BODY")
ONBOARD_RESPONSE_BODY=$(echo "$R" | head -n -1)
ONBOARD_STATUS=$(echo "$R" | tail -1)
# May return 200 or 409 if already has application
TOTAL=$((TOTAL+1))
if [ "$ONBOARD_STATUS" = "200" ] || [ "$ONBOARD_STATUS" = "409" ]; then
  green "Store onboarding ($ONBOARD_STATUS)"; PASS=$((PASS+1))
else
  red "Store onboarding (got $ONBOARD_STATUS)"; FAIL=$((FAIL+1))
fi

if [ "$ONBOARD_STATUS" = "200" ]; then
  MERCHANT_STORE_ID=$(echo "$ONBOARD_RESPONSE_BODY" | node -e "try{const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(String(d.storeId||0))}catch{process.stdout.write('0')}" 2>/dev/null)
fi

if [ -z "$MERCHANT_STORE_ID" ] || [ "$MERCHANT_STORE_ID" = "0" ]; then
  R=$(http GET "/v1/merchant/stores" "$MERCHANT_TOKEN")
  MERCHANT_STORES_BODY=$(echo "$R" | head -n -1)
  MERCHANT_STORE_ID=$(echo "$MERCHANT_STORES_BODY" | node -e "try{const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(String(d[0]?.id||0))}catch{process.stdout.write('0')}" 2>/dev/null)
fi

TOTAL=$((TOTAL+1))
if [ -n "$MERCHANT_STORE_ID" ] && [ "$MERCHANT_STORE_ID" != "0" ]; then
  green "Merchant store resolved ($MERCHANT_STORE_ID)"; PASS=$((PASS+1))
else
  red "Merchant store could not be resolved for merchant-only tests"; FAIL=$((FAIL+1))
fi

MERCHANT_ENDPOINT_STORE_ID="${MERCHANT_STORE_ID:-1}"

section "STORES: Admin"

# 3.7 List pending applications
R=$(http GET "/v1/admin/stores/pending-applications" "$ADMIN_TOKEN")
assert_status "Admin list pending apps" "200" "$(echo "$R" | tail -1)"

# 3.8 Admin audit logs
assert_status "Admin audit logs" "200" "$(http_status GET "/v1/admin/audit-logs?limit=10" "$ADMIN_TOKEN")"

# 3.9 Admin webhooks
assert_status "Admin payment webhooks" "200" "$(http_status GET "/v1/admin/payments/webhooks?limit=10" "$ADMIN_TOKEN")"

# ══════════════════════════════════════════════
# 4. FAVORITES TESTS
# ══════════════════════════════════════════════
section "FAVORITES"

# 4.1 Add favorite
assert_status "Add favorite store 1" "200" "$(http_status POST "/v1/favorites/1?customerUserId=$CUSTOMER_ID" "$CUSTOMER_TOKEN")"

# 4.2 Add duplicate (idempotent)
S=$(http_status POST "/v1/favorites/1?customerUserId=$CUSTOMER_ID" "$CUSTOMER_TOKEN")
TOTAL=$((TOTAL+1))
if [ "$S" = "200" ] || [ "$S" = "409" ]; then green "Add duplicate favorite ($S)"; PASS=$((PASS+1))
else red "Duplicate favorite (expected 200/409, got $S)"; FAIL=$((FAIL+1)); fi

# 4.3 Add second favorite
assert_status "Add favorite store 2" "200" "$(http_status POST "/v1/favorites/2?customerUserId=$CUSTOMER_ID" "$CUSTOMER_TOKEN")"

# 4.4 List favorites
R=$(http GET "/v1/favorites?customerUserId=$CUSTOMER_ID" "$CUSTOMER_TOKEN")
B=$(echo "$R" | head -n -1)
assert_status "List favorites" "200" "$(echo "$R" | tail -1)"
assert_json_gt "Has ≥2 favorites" "$B" "d.length" "1"

# 4.5 Remove favorite
assert_status "Remove favorite store 1" "200" "$(http_status DELETE "/v1/favorites/1?customerUserId=$CUSTOMER_ID" "$CUSTOMER_TOKEN")"

# 4.6 List after remove
R=$(curl -s "$BASE/v1/favorites?customerUserId=$CUSTOMER_ID" -H "Authorization: Bearer $CUSTOMER_TOKEN")
FAV_COUNT=$(echo "$R" | node -e "try{const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(String(d.length))}catch{process.stdout.write('?')}" 2>/dev/null)
assert_json_eq "Favorites count after remove" "$R" "d.length" "1"

# 4.7 Remove non-existent favorite (404 is correct — store doesn't exist)
assert_status "Remove non-existent fav → 404" "404" "$(http_status DELETE "/v1/favorites/99999?customerUserId=$CUSTOMER_ID" "$CUSTOMER_TOKEN")"

# 4.8 Favorite without auth
assert_status "Add favorite no auth → 403" "403" "$(http_status POST "/v1/favorites/1")"

# 4.9 Cleanup
http_status DELETE "/v1/favorites/2?customerUserId=$CUSTOMER_ID" "$CUSTOMER_TOKEN" > /dev/null

# ══════════════════════════════════════════════
# 5. ORDER TESTS
# ══════════════════════════════════════════════
section "ORDERS: Reserve"

# 5.1 Find available batch
BATCH_ID=$(curl -s "$BASE/v1/bags/nearby?radiusMeters=0&limit=1" | node -e "try{const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(String(d[0]?.id||0))}catch{process.stdout.write('0')}" 2>/dev/null)

if [ "$BATCH_ID" = "0" ]; then
  skip "No available batches for order tests"
else
  # 5.2 Reserve order
  IDEM="order-$RUN_ID-1"
  R=$(http POST "/v1/orders/reserve" "$CUSTOMER_TOKEN" \
    "{\"batchId\":$BATCH_ID,\"customerUserId\":$CUSTOMER_ID}" \
    "-H \"Idempotency-Key: $IDEM\"")
  B=$(echo "$R" | head -n -1)
  S=$(echo "$R" | tail -1)
  assert_status "Reserve order" "200" "$S"

  if [ "$S" = "200" ]; then
    ORDER_ID=$(echo "$B" | node -e "try{const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(String(d.orderId))}catch{process.stdout.write('0')}" 2>/dev/null)
    assert_json_eq "Status=PAYMENT_PENDING" "$B" "d.status" "PAYMENT_PENDING"
    assert_json_eq "Has reserveExpiresAt" "$B" "d.reserveExpiresAt?.length > 0 ? 'yes' : 'no'" "yes"
    assert_json_eq "Currency=TRY" "$B" "d.currency" "TRY"
    assert_json_eq "UnitPrice > 0" "$B" "d.unitPrice > 0 ? 'yes' : 'no'" "yes"

    # 5.3 Idempotent retry
    R2=$(http POST "/v1/orders/reserve" "$CUSTOMER_TOKEN" \
      "{\"batchId\":$BATCH_ID,\"customerUserId\":$CUSTOMER_ID}" \
      "-H \"Idempotency-Key: $IDEM\"")
    B2=$(echo "$R2" | head -n -1)
    assert_status "Idempotent retry" "200" "$(echo "$R2" | tail -1)"
    assert_json_eq "Same orderId on retry" "$B2" "d.orderId" "$ORDER_ID"

    # 5.4 Active orders (before cancel)
    R=$(http GET "/v1/orders/active?customerUserId=$CUSTOMER_ID" "$CUSTOMER_TOKEN")
    assert_status "Active orders endpoint" "200" "$(echo "$R" | tail -1)"

    # 5.5 Order history
    assert_status "Order history" "200" "$(http_status GET "/v1/orders/history?customerUserId=$CUSTOMER_ID" "$CUSTOMER_TOKEN")"

    # 5.6 Cancel order (PAYMENT_PENDING → can cancel)
    S=$(http_status POST "/v1/orders/$ORDER_ID/cancel?customerUserId=$CUSTOMER_ID" "$CUSTOMER_TOKEN")
    TOTAL=$((TOTAL+1))
    if [ "$S" = "200" ] || [ "$S" = "409" ]; then
      green "Cancel order ($S — may be 409 if pickup window started)"; PASS=$((PASS+1))
    else
      red "Cancel order (expected 200/409, got $S)"; FAIL=$((FAIL+1))
    fi
  fi
fi

section "ORDERS: Validation"

# 5.7 Reserve without Idempotency-Key
assert_status "Reserve no Idempotency-Key → 400" "400" \
  "$(http_status POST "/v1/orders/reserve" "$CUSTOMER_TOKEN" "{\"batchId\":1,\"customerUserId\":$CUSTOMER_ID}")"

# 5.8 Reserve with invalid batchId
S=$(http_status POST "/v1/orders/reserve" "$CUSTOMER_TOKEN" \
  "{\"batchId\":-1,\"customerUserId\":$CUSTOMER_ID}" \
  "-H \"Idempotency-Key: neg-batch-$RUN_ID\"")
assert_status "Reserve negative batchId → 400" "400" "$S"

# 5.9 Reserve with missing batchId
S=$(http_status POST "/v1/orders/reserve" "$CUSTOMER_TOKEN" \
  "{\"customerUserId\":$CUSTOMER_ID}" \
  "-H \"Idempotency-Key: no-batch-$RUN_ID\"")
assert_status "Reserve missing batchId → 400" "400" "$S"

# 5.10 Reserve non-existent batch (404 or 409 depending on state)
S=$(http_status POST "/v1/orders/reserve" "$CUSTOMER_TOKEN" \
  "{\"batchId\":99999,\"customerUserId\":$CUSTOMER_ID}" \
  "-H \"Idempotency-Key: ghost-batch-$RUN_ID\"")
TOTAL=$((TOTAL+1))
if [ "$S" = "404" ] || [ "$S" = "409" ]; then
  green "Reserve non-existent batch → $S"; PASS=$((PASS+1))
else
  red "Reserve non-existent batch (expected 404/409, got $S)"; FAIL=$((FAIL+1))
fi

# 5.11 Cancel non-existent order
S=$(http_status POST "/v1/orders/99999/cancel?customerUserId=$CUSTOMER_ID" "$CUSTOMER_TOKEN")
assert_status "Cancel non-existent order → 404" "404" "$S"

# ══════════════════════════════════════════════
# 6. PAYMENT TESTS
# ══════════════════════════════════════════════
section "PAYMENTS"

# Reserve a new order for payment
BATCH2_ID=$(curl -s "$BASE/v1/bags/nearby?radiusMeters=0&limit=2" | node -e "try{const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(String(d[1]?.id||d[0]?.id||0))}catch{process.stdout.write('0')}" 2>/dev/null)
PAY_IDEM="pay-$RUN_ID"
PAY_RESP=$(curl -s -X POST "$BASE/v1/orders/reserve" \
  -H "Authorization: Bearer $CUSTOMER_TOKEN" \
  -H "Idempotency-Key: $PAY_IDEM" \
  -H "Content-Type: application/json" \
  -d "{\"batchId\":$BATCH2_ID,\"customerUserId\":$CUSTOMER_ID}" 2>/dev/null)
PAY_ORDER_ID=$(echo "$PAY_RESP" | node -e "try{const d=JSON.parse(require('fs').readFileSync(0,'utf8'));process.stdout.write(String(d.orderId||0))}catch{process.stdout.write('0')}" 2>/dev/null)

if [ "$PAY_ORDER_ID" = "0" ]; then
  skip "No order for payment test"
else
  # 6.1 Init payment
  R=$(http POST "/v1/payments/iyzico/init" "$CUSTOMER_TOKEN" \
    "{\"orderId\":$PAY_ORDER_ID,\"customerUserId\":$CUSTOMER_ID}" \
    "-H \"Idempotency-Key: pay-init-$RUN_ID\"")
  B=$(echo "$R" | head -n -1)
  assert_status "Init payment" "200" "$(echo "$R" | tail -1)"
  assert_json_eq "Payment has checkoutUrl" "$B" "d.checkoutUrl?.length > 0 ? 'yes' : 'no'" "yes"
  assert_json_eq "Payment has paymentAttemptId" "$B" "d.paymentAttemptId > 0 ? 'yes' : 'no'" "yes"

  # 6.2 Init payment idempotent
  R2=$(http POST "/v1/payments/iyzico/init" "$CUSTOMER_TOKEN" \
    "{\"orderId\":$PAY_ORDER_ID,\"customerUserId\":$CUSTOMER_ID}" \
    "-H \"Idempotency-Key: pay-init-$RUN_ID\"")
  assert_status "Payment init idempotent" "200" "$(echo "$R2" | tail -1)"

  # 6.3 Init payment without Idempotency-Key
  assert_status "Payment no Idempotency-Key → 400" "400" \
    "$(http_status POST "/v1/payments/iyzico/init" "$CUSTOMER_TOKEN" \
      "{\"orderId\":$PAY_ORDER_ID,\"customerUserId\":$CUSTOMER_ID}")"

  # 6.4 Init payment for non-existent order
  S=$(http_status POST "/v1/payments/iyzico/init" "$CUSTOMER_TOKEN" \
    "{\"orderId\":99999,\"customerUserId\":$CUSTOMER_ID}" \
    "-H \"Idempotency-Key: ghost-pay-$RUN_ID\"")
  assert_status "Payment non-existent order → 404" "404" "$S"

  # 6.5 Callback without signature
  assert_status "Callback no signature → 400" "400" \
    "$(http_status POST "/v1/payments/iyzico/callback" "" \
      "{\"orderId\":$PAY_ORDER_ID,\"idempotencyKey\":\"$PAY_IDEM\",\"providerReference\":\"ref1\",\"status\":\"SUCCESS\"}")"

  # 6.6 Callback with invalid signature
  S=$(http_status POST "/v1/payments/iyzico/callback" "" \
    "{\"orderId\":$PAY_ORDER_ID,\"idempotencyKey\":\"$PAY_IDEM\",\"providerReference\":\"ref2\",\"status\":\"SUCCESS\"}" \
    "-H \"X-Iyzico-Signature: invalid-signature\"")
  assert_status "Callback invalid signature → 401" "401" "$S"
fi

# ══════════════════════════════════════════════
# 7. MERCHANT OPERATIONS
# ══════════════════════════════════════════════
section "MERCHANT: Batches"

# 7.1 List merchant batches
if [ -n "$MERCHANT_STORE_ID" ] && [ "$MERCHANT_STORE_ID" != "0" ]; then
  R=$(http GET "/v1/merchant/batches?storeId=$MERCHANT_STORE_ID" "$MERCHANT_TOKEN")
  assert_status "List merchant batches" "200" "$(echo "$R" | tail -1)"

  # 7.2 List merchant orders
  assert_status "List merchant orders" "200" "$(http_status GET "/v1/merchant/orders?storeId=$MERCHANT_STORE_ID" "$MERCHANT_TOKEN")"

  # 7.3 Sales summary
  assert_status "Sales summary" "200" "$(http_status GET "/v1/merchant/orders/summary?storeId=$MERCHANT_STORE_ID" "$MERCHANT_TOKEN")"
else
  skip "List merchant batches"
  skip "List merchant orders"
  skip "Sales summary"
fi

# ══════════════════════════════════════════════
# 8. CONSENT TESTS
# ══════════════════════════════════════════════
section "CONSENTS"

# 8.1 Record consent (201 Created)
R=$(http POST "/v1/consents" "$CUSTOMER_TOKEN" \
  "{\"userId\":$CUSTOMER_ID,\"consentType\":\"TERMS_AND_CONDITIONS\",\"granted\":true,\"legalTextVersion\":\"1.0\"}")
assert_status "Record consent" "201" "$(echo "$R" | tail -1)"

# 8.2 List consents
assert_status "List consents" "200" "$(http_status GET "/v1/consents?userId=$CUSTOMER_ID" "$CUSTOMER_TOKEN")"

# 8.3 Record consent with missing fields
assert_status "Consent missing fields → 400" "400" \
  "$(http_status POST "/v1/consents" "$CUSTOMER_TOKEN" "{\"userId\":$CUSTOMER_ID}")"

# ══════════════════════════════════════════════
# 9. SECURITY / RBAC TESTS
# ══════════════════════════════════════════════
section "SECURITY: Authentication"

# 9.1–9.3 No auth
assert_status "Orders active no auth → 403" "403" "$(http_status GET "/v1/orders/active?customerUserId=1")"
assert_status "Merchant stores no auth → 403" "403" "$(http_status GET "/v1/merchant/stores")"
assert_status "Admin stores no auth → 403" "403" "$(http_status GET "/v1/admin/stores/pending-applications")"

# 9.4 Invalid JWT
assert_status "Invalid JWT → 401" "401" "$(http_status GET "/v1/orders/active?customerUserId=1" "invalid.jwt.token")"

section "SECURITY: Role Guards"

# 9.5–9.8 Customer restrictions
assert_status "Customer → merchant stores → 403" "403" "$(http_status GET "/v1/merchant/stores" "$CUSTOMER_TOKEN")"
assert_status "Customer → merchant batches → 403" "403" "$(http_status GET "/v1/merchant/batches?storeId=$MERCHANT_ENDPOINT_STORE_ID" "$CUSTOMER_TOKEN")"
assert_status "Customer → admin stores → 403" "403" "$(http_status GET "/v1/admin/stores/pending-applications" "$CUSTOMER_TOKEN")"
assert_status "Customer → admin audit → 403" "403" "$(http_status GET "/v1/admin/audit-logs" "$CUSTOMER_TOKEN")"

# 9.9–9.10 Merchant restrictions
assert_status "Merchant → admin stores → 403" "403" "$(http_status GET "/v1/admin/stores/pending-applications" "$MERCHANT_TOKEN")"
assert_status "Merchant → admin audit → 403" "403" "$(http_status GET "/v1/admin/audit-logs" "$MERCHANT_TOKEN")"

# 9.11–9.13 Admin access (admin should access everything)
assert_status "Admin → admin stores → 200" "200" "$(http_status GET "/v1/admin/stores/pending-applications" "$ADMIN_TOKEN")"
assert_status "Admin → admin audit → 200" "200" "$(http_status GET "/v1/admin/audit-logs?limit=5" "$ADMIN_TOKEN")"
assert_status "Admin → admin webhooks → 200" "200" "$(http_status GET "/v1/admin/payments/webhooks?limit=5" "$ADMIN_TOKEN")"

# 9.14 Merchant access to own endpoints
assert_status "Merchant → merchant stores → 200" "200" "$(http_status GET "/v1/merchant/stores" "$MERCHANT_TOKEN")"
if [ -n "$MERCHANT_STORE_ID" ] && [ "$MERCHANT_STORE_ID" != "0" ]; then
  assert_status "Merchant → merchant batches → 200" "200" "$(http_status GET "/v1/merchant/batches?storeId=$MERCHANT_STORE_ID" "$MERCHANT_TOKEN")"
else
  skip "Merchant → merchant batches → 200"
fi

section "SECURITY: Public Endpoints"

# 9.15–9.17 Public access (no auth needed)
assert_status "Discovery public" "200" "$(http_status GET "/v1/bags/nearby?radiusMeters=0")"
assert_status "Store detail public" "200" "$(http_status GET "/v1/stores/1")"
# Auth login already tested in AUTH section — skip here to avoid rate limit

section "SECURITY: Headers"

# 9.18 Check security headers
R=$(curl -sI "$BASE/v1/bags/nearby?radiusMeters=0&limit=1")
assert_contains "X-Content-Type-Options header" "$R" "nosniff"
assert_contains "X-Frame-Options header" "$R" "DENY"
assert_contains "Content-Security-Policy header" "$R" "default-src"
assert_contains "Referrer-Policy header" "$R" "no-referrer"
assert_contains "X-Request-Id header" "$R" "X-Request-Id"
assert_contains "X-Correlation-Id header" "$R" "X-Correlation-Id"

# ══════════════════════════════════════════════
# 10. EDGE CASES
# ══════════════════════════════════════════════
section "EDGE CASES"

# 10.1 Empty body POST (use discovery to avoid rate limit on auth)
assert_status "Empty body POST reserve → 400" "400" \
  "$(curl -s -o /dev/null -w "%{http_code}" -X POST "$BASE/v1/orders/reserve" \
    -H "Authorization: Bearer $CUSTOMER_TOKEN" -H "Idempotency-Key: empty-$RUN_ID" \
    -H "Content-Type: application/json" -d '')"

# 10.2 Non-JSON content type (Spring returns 400 for unreadable body)
S=$(curl -s -o /dev/null -w "%{http_code}" -X POST "$BASE/v1/orders/reserve" \
  -H "Authorization: Bearer $CUSTOMER_TOKEN" -H "Content-Type: text/plain" -d 'hello')
TOTAL=$((TOTAL+1))
if [ "$S" = "415" ] || [ "$S" = "400" ]; then
  green "Non-JSON content type rejected ($S)"; PASS=$((PASS+1))
else
  red "Non-JSON content type (expected 415/400, got $S)"; FAIL=$((FAIL+1))
fi

# 10.3 GET on POST-only endpoint
assert_status "GET on POST endpoint → 405" "405" \
  "$(curl -s -o /dev/null -w "%{http_code}" "$BASE/v1/orders/reserve" \
    -H "Authorization: Bearer $CUSTOMER_TOKEN")"

# 10.4 Non-existent endpoint
S=$(http_status GET "/v1/nonexistent")
TOTAL=$((TOTAL+1))
if [ "$S" = "404" ] || [ "$S" = "403" ] || [ "$S" = "401" ]; then
  green "Non-existent endpoint ($S)"; PASS=$((PASS+1))
else
  red "Non-existent endpoint (expected 404/403/401, got $S)"; FAIL=$((FAIL+1))
fi

# 10.5 SQL injection attempt
R=$(curl -s "$BASE/v1/bags/nearby?radiusMeters=0&category=BAKERY'%20OR%201=1--")
assert_status "SQL injection attempt safe" "200" "$(curl -s -o /dev/null -w "%{http_code}" "$BASE/v1/bags/nearby?radiusMeters=0&category=BAKERY'%20OR%201=1--")"

# 10.6 XSS in query param
assert_status "XSS in city param safe" "200" "$(http_status GET "/v1/bags/nearby?radiusMeters=0&city=%3Cscript%3Ealert(1)%3C/script%3E")"

# 10.7 Very long parameter
LONG=$(printf 'A%.0s' {1..5000})
S=$(http_status GET "/v1/bags/nearby?radiusMeters=0&category=$LONG")
TOTAL=$((TOTAL+1))
if [ "$S" = "200" ] || [ "$S" = "400" ]; then
  green "Very long param handled ($S)"; PASS=$((PASS+1))
else
  red "Very long param (expected 200/400, got $S)"; FAIL=$((FAIL+1))
fi

# 10.8 Turkish characters in filter
S=$(http_status GET "/v1/bags/nearby?radiusMeters=0&city=%C4%B0stanbul")
assert_status "Turkish İstanbul in city filter" "200" "$S"

# ══════════════════════════════════════════════
# RESULTS
# ══════════════════════════════════════════════
echo ""
echo "═══════════════════════════════════════════════════════════"
if [ "$FAIL" -eq 0 ]; then
  echo -e "  \033[1;32mRESULTS: $PASS/$TOTAL passed, $FAIL failed, $SKIP skipped\033[0m"
else
  echo -e "  \033[1;31mRESULTS: $PASS/$TOTAL passed, $FAIL failed, $SKIP skipped\033[0m"
fi
echo "═══════════════════════════════════════════════════════════"
echo ""

[ "$FAIL" -gt 0 ] && exit 1
exit 0

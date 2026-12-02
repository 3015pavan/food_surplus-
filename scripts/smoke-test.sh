#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${BASE_URL:-http://localhost:8080}"
ANALYTICS_URL="${ANALYTICS_URL:-http://localhost:8085}"
SUFFIX="$(date +%s)"
RESTAURANT_EMAIL="restaurant-$SUFFIX@example.test"
CUSTOMER_EMAIL="customer-$SUFFIX@example.test"
RESTAURANT_PASSWORD='RestaurantPass123!'
CUSTOMER_PASSWORD='CustomerPass123!'

json_field() {
  local field="$1"
  sed -n \
    -e "s/.*\"$field\":\"\\([^\"]*\\)\".*/\\1/p" \
    -e "s/.*\"$field\":\\([^,}]*\\).*/\\1/p" |
    head -n 1
}

restaurant="$(curl --silent --show-error --fail -H 'Content-Type: application/json' \
  -d "{\"name\":\"Smoke Restaurant\",\"email\":\"$RESTAURANT_EMAIL\",\"password\":\"$RESTAURANT_PASSWORD\",\"role\":\"RESTAURANT\",\"city\":\"Pune\",\"restaurantName\":\"Smoke Kitchen\",\"address\":\"1 Test Street\"}" \
  "$BASE_URL/api/auth/register")"
restaurant_id="$(printf '%s' "$restaurant" | json_field id)"

customer="$(curl --silent --show-error --fail -H 'Content-Type: application/json' \
  -d "{\"name\":\"Smoke Customer\",\"email\":\"$CUSTOMER_EMAIL\",\"password\":\"$CUSTOMER_PASSWORD\",\"role\":\"CUSTOMER\",\"city\":\"Pune\"}" \
  "$BASE_URL/api/auth/register")"
customer_id="$(printf '%s' "$customer" | json_field id)"

restaurant_login="$(curl --silent --show-error --fail -H 'Content-Type: application/json' \
  -d "{\"email\":\"$RESTAURANT_EMAIL\",\"password\":\"$RESTAURANT_PASSWORD\"}" "$BASE_URL/api/auth/login")"
restaurant_token="$(printf '%s' "$restaurant_login" | json_field token)"
customer_login="$(curl --silent --show-error --fail -H 'Content-Type: application/json' \
  -d "{\"email\":\"$CUSTOMER_EMAIL\",\"password\":\"$CUSTOMER_PASSWORD\"}" "$BASE_URL/api/auth/login")"
customer_token="$(printf '%s' "$customer_login" | json_field token)"

offer="$(curl --silent --show-error --fail -H "Authorization: Bearer $restaurant_token" \
  -H 'Content-Type: application/json' \
  -d '{"title":"Smoke Test Meal","description":"Surplus meal for the local integration smoke test","originalPrice":12.50,"discountedPrice":5.00,"quantityAvailable":5,"pickupStart":"2099-12-30T12:00:00","pickupEnd":"2099-12-30T18:00:00","city":"Pune","latitude":18.5204,"longitude":73.8567}' \
  "$BASE_URL/api/offers")"
offer_id="$(printf '%s' "$offer" | json_field id)"
offers="$(curl --silent --show-error --fail "$BASE_URL/api/offers?city=Pune")"
grep -q "$offer_id" <<<"$offers" || { echo "Offer listing did not include the new offer." >&2; exit 1; }

reservation="$(curl --silent --show-error --fail -H "Authorization: Bearer $customer_token" \
  -H 'Content-Type: application/json' \
  -d "{\"offerId\":\"$offer_id\",\"quantity\":1}" "$BASE_URL/api/reservations")"
reservation_id="$(printf '%s' "$reservation" | json_field id)"
pickup_code="$(printf '%s' "$reservation" | json_field pickupCode)"
[[ "$pickup_code" =~ ^[0-9]{6}$ ]] || { echo "Reservation pickup code was invalid." >&2; exit 1; }

collected="$(curl --silent --show-error --fail -H "Authorization: Bearer $restaurant_token" \
  -H 'Content-Type: application/json' \
  -d "{\"pickupCode\":\"$pickup_code\"}" "$BASE_URL/api/reservations/$reservation_id/collect")"
remaining_offer="$(curl --silent --show-error --fail "$BASE_URL/api/offers/$offer_id")"
stock="$(printf '%s' "$remaining_offer" | json_field quantityAvailable)"
status="$(printf '%s' "$collected" | json_field status)"
[[ "$stock" == "4" && "$status" == "COLLECTED" ]] || {
  echo "Smoke test assertions failed: stock=$stock status=$status" >&2
  exit 1
}

ADMIN_EMAIL="${ADMIN_EMAIL:-admin@foodrescue.local}"
ADMIN_PASSWORD="${ADMIN_PASSWORD:-admin12345}"
admin_login="$(curl --silent --show-error --fail -H 'Content-Type: application/json' \
  -d "{\"email\":\"$ADMIN_EMAIL\",\"password\":\"$ADMIN_PASSWORD\"}" "$BASE_URL/api/auth/login")"
admin_token="$(printf '%s' "$admin_login" | json_field token)"
if curl --silent --fail --max-time 2 "$ANALYTICS_URL/actuator/health" >/dev/null; then
  uuid() {
    if command -v uuidgen >/dev/null; then
      uuidgen | tr '[:upper:]' '[:lower:]'
    else
      printf '%08x-%04x-4%03x-%04x-%012x' \
        "$RANDOM" "$RANDOM" "$((RANDOM & 4095))" "$((0x8000 | (RANDOM & 0x3fff)))" "$((RANDOM << 16 | RANDOM))"
    fi
  }
  reservation_event_id="$(uuid)"
  sample_reservation_id="$(uuid)"
  sample_offer_id="$(uuid)"
  occurred_at="$(date -u +'%Y-%m-%dT%H:%M:%SZ')"
  curl --silent --show-error --fail -H 'Content-Type: application/json' \
    -d "{\"eventId\":\"$reservation_event_id\",\"type\":\"ReservationCollected\",\"occurredAt\":\"$occurred_at\",\"payload\":{\"reservationId\":\"$sample_reservation_id\",\"offerId\":\"$sample_offer_id\",\"customerId\":\"$customer_id\",\"restaurantId\":\"$restaurant_id\",\"restaurantName\":\"Smoke Kitchen\",\"quantity\":2}}" \
    "$ANALYTICS_URL/api/analytics/internal/dev/events" >/dev/null
  minimum_collected=2
else
  minimum_collected=1
fi

analytics=''
for _ in {1..60}; do
  analytics="$(curl --silent --show-error --fail -H "Authorization: Bearer $admin_token" \
    "$BASE_URL/api/analytics/summary")"
  meals_collected="$(printf '%s' "$analytics" | json_field mealsCollected)"
  if [[ "$meals_collected" =~ ^[0-9]+$ && "$meals_collected" -ge "$minimum_collected" ]]; then
    break
  fi
  sleep 1
done
meals_collected="$(printf '%s' "$analytics" | json_field mealsCollected)"
co2_saved="$(printf '%s' "$analytics" | sed -n 's/.*"co2SavedKg":\([0-9.]*\).*/\1/p')"
[[ "$meals_collected" =~ ^[0-9]+$ && "$meals_collected" -ge "$minimum_collected" ]] || {
  echo "Analytics event did not reach the summary before the timeout." >&2
  exit 1
}

echo "Smoke test passed."
echo "Offer stock remaining: $stock"
echo "Reservation status: $status"
echo "Analytics collected meals: $meals_collected; CO2 saved kg: $co2_saved"

#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${1:-http://localhost:8080/api/v1}"
RUN_ID="$(date +%s)"
EMAIL_A="e2e_a_${RUN_ID}@kpi.ua"
EMAIL_B="e2e_b_${RUN_ID}@kpi.ua"
PASS="TestPass123"
PASSED=0

assert_status() {
  local name="$1"
  local expected="$2"
  local actual="$3"
  if [[ "$actual" != "$expected" ]]; then
    echo "[FAIL] ${name}: очікувано HTTP ${expected}, отримано ${actual}"
    exit 1
  fi
  PASSED=$((PASSED + 1))
  echo "[PASS] ${name} (HTTP ${actual})"
}

json_field() {
  python3 -c 'import sys, json; data = json.load(sys.stdin); print(data.get(sys.argv[1], ""))' "$1"
}

echo "=== Наскрізне тестування MapApp API: ${BASE_URL} ==="

# 1. Healthcheck
STATUS=$(curl -s -o /tmp/e2e_body -w "%{http_code}" "${BASE_URL}/health")
assert_status "GET /health" "200" "$STATUS"

# 2. Реєстрація користувача A
STATUS=$(curl -s -o /tmp/e2e_body -w "%{http_code}" -X POST "${BASE_URL}/auth/register" \
  -H "Content-Type: application/json" \
  -d "{\"name\":\"Тест А\",\"email\":\"${EMAIL_A}\",\"password\":\"${PASS}\"}")
assert_status "POST /auth/register (новий користувач)" "201" "$STATUS"
TOKEN_A=$(json_field token < /tmp/e2e_body)

# 3. Дублікат email -> 409 Conflict
STATUS=$(curl -s -o /tmp/e2e_body -w "%{http_code}" -X POST "${BASE_URL}/auth/register" \
  -H "Content-Type: application/json" \
  -d "{\"name\":\"Дублікат\",\"email\":\"${EMAIL_A}\",\"password\":\"${PASS}\"}")
assert_status "POST /auth/register (дублікат email)" "409" "$STATUS"

# 4. Вхід із неправильним паролем -> 401
STATUS=$(curl -s -o /tmp/e2e_body -w "%{http_code}" -X POST "${BASE_URL}/auth/login" \
  -H "Content-Type: application/json" \
  -d "{\"email\":\"${EMAIL_A}\",\"password\":\"Wrong999\"}")
assert_status "POST /auth/login (неправильний пароль)" "401" "$STATUS"

# 5. Профіль користувача A
STATUS=$(curl -s -o /tmp/e2e_body -w "%{http_code}" "${BASE_URL}/profile" \
  -H "Authorization: Bearer ${TOKEN_A}")
assert_status "GET /profile" "200" "$STATUS"

# 6. Збережені місця (створення та видалення)
STATUS=$(curl -s -o /tmp/e2e_body -w "%{http_code}" -X POST "${BASE_URL}/saved-places" \
  -H "Authorization: Bearer ${TOKEN_A}" \
  -H "Content-Type: application/json" \
  -d '{"name":"Корпус 18 КПІ","address":"вул. Політехнічна","latitude":50.4488,"longitude":30.4565,"category":"OTHER"}')
assert_status "POST /saved-places" "201" "$STATUS"
PLACE_ID=$(json_field id < /tmp/e2e_body)

STATUS=$(curl -s -o /tmp/e2e_body -w "%{http_code}" -X DELETE "${BASE_URL}/saved-places/${PLACE_ID}" \
  -H "Authorization: Bearer ${TOKEN_A}")
assert_status "DELETE /saved-places/{id}" "200" "$STATUS"

# 7. Реєстрація користувача B (для перевірки прав доступу 403)
STATUS=$(curl -s -o /tmp/e2e_body -w "%{http_code}" -X POST "${BASE_URL}/auth/register" \
  -H "Content-Type: application/json" \
  -d "{\"name\":\"Тест Б\",\"email\":\"${EMAIL_B}\",\"password\":\"${PASS}\"}")
assert_status "POST /auth/register (користувач B)" "201" "$STATUS"
TOKEN_B=$(json_field token < /tmp/e2e_body)

# 8. POI: створення, оновлення, спроба чужого видалення (403) і власне видалення
STATUS=$(curl -s -o /tmp/e2e_body -w "%{http_code}" -X POST "${BASE_URL}/pois" \
  -H "Authorization: Bearer ${TOKEN_A}" \
  -H "Content-Type: application/json" \
  -d '{"name":"Тестова кав'\''ярня","type":"CAFE","latitude":50.4495,"longitude":30.4575,"address":"Київ","description":"08:00-20:00"}')
assert_status "POST /pois" "201" "$STATUS"
POI_ID=$(json_field id < /tmp/e2e_body)

STATUS=$(curl -s -o /tmp/e2e_body -w "%{http_code}" -X DELETE "${BASE_URL}/pois/${POI_ID}" \
  -H "Authorization: Bearer ${TOKEN_B}")
assert_status "DELETE /pois/{id} іншим користувачем" "403" "$STATUS"

STATUS=$(curl -s -o /tmp/e2e_body -w "%{http_code}" -X DELETE "${BASE_URL}/pois/${POI_ID}" \
  -H "Authorization: Bearer ${TOKEN_A}")
assert_status "DELETE /pois/{id} автором" "200" "$STATUS"

# 9. Дорожні попередження: створення, чужий 403, власне видалення
STATUS=$(curl -s -o /tmp/e2e_body -w "%{http_code}" -X POST "${BASE_URL}/alerts" \
  -H "Authorization: Bearer ${TOKEN_A}" \
  -H "Content-Type: application/json" \
  -d '{"type":"TRAFFIC_JAM","latitude":50.4508,"longitude":30.4664,"description":"Тягнучка біля метро КПІ"}')
assert_status "POST /alerts" "201" "$STATUS"
ALERT_ID=$(json_field id < /tmp/e2e_body)

STATUS=$(curl -s -o /tmp/e2e_body -w "%{http_code}" -X DELETE "${BASE_URL}/alerts/${ALERT_ID}" \
  -H "Authorization: Bearer ${TOKEN_B}")
assert_status "DELETE /alerts/{id} іншим користувачем" "403" "$STATUS"

STATUS=$(curl -s -o /tmp/e2e_body -w "%{http_code}" -X DELETE "${BASE_URL}/alerts/${ALERT_ID}" \
  -H "Authorization: Bearer ${TOKEN_A}")
assert_status "DELETE /alerts/{id} автором" "200" "$STATUS"

# 10. Громадський транспорт (PostGIS) + збереження маршруту
STATUS=$(curl -s -o /tmp/e2e_body -w "%{http_code}" -X POST "${BASE_URL}/transit/routes" \
  -H "Content-Type: application/json" \
  -d '{"startLat":50.4490,"startLon":30.4570,"endLat":50.4653,"endLon":30.5166,"startName":"КПІ","endName":"Контрактова площа"}')
assert_status "POST /transit/routes (КПІ -> Контрактова)" "200" "$STATUS"

STATUS=$(curl -s -o /tmp/e2e_body -w "%{http_code}" -X POST "${BASE_URL}/routes" \
  -H "Authorization: Bearer ${TOKEN_A}" \
  -H "Content-Type: application/json" \
  -d '{"startName":"КПІ","endName":"Майдан","startCoordinates":{"latitude":50.449,"longitude":30.457},"endCoordinates":{"latitude":50.4501,"longitude":30.5241},"transportMode":"AUTO","distanceMetres":5400,"durationSeconds":720,"polyline":[{"latitude":50.449,"longitude":30.457},{"latitude":50.4501,"longitude":30.5241}],"maneuvers":[],"isFavorite":true}')
assert_status "POST /routes (PostGIS LINESTRING)" "201" "$STATUS"
ROUTE_ID=$(json_field id < /tmp/e2e_body)

STATUS=$(curl -s -o /tmp/e2e_body -w "%{http_code}" -X DELETE "${BASE_URL}/routes/${ROUTE_ID}" \
  -H "Authorization: Bearer ${TOKEN_A}")
assert_status "DELETE /routes/{id}" "200" "$STATUS"

rm -f /tmp/e2e_body
echo "=== Усі ${PASSED} перевірок успішно пройдено ==="
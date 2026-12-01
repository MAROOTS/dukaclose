#!/usr/bin/env bash
# Usage: ./smoke.sh [domain]   Set SMOKE_INSECURE=1 to accept the local rehearsal's self-made certificate.
set -uo pipefail
cd "$(dirname "$0")"
DOMAIN="${1:-$(grep -E '^DUKA_DOMAIN=' "${DUKA_ENV_FILE:-.env}" | cut -d= -f2-)}"
[ -n "$DOMAIN" ] || { echo "No domain given." >&2; exit 2; }
CURL=(curl -sS --max-time 15)
[ "${SMOKE_INSECURE:-0}" = "1" ] && CURL+=(-k)

failed=0
check() {  # description, then a command that must succeed
  local description="$1"; shift
  if "$@" >/dev/null 2>&1; then echo "  ok   $description"; else echo "  FAIL $description"; failed=1; fi
}

echo "Smoke test for https://$DOMAIN"
check "the API answers over HTTPS"                "bash" -c "${CURL[*]} https://$DOMAIN/api/v1/ping | grep -q '\"status\":\"ok\"'"
check "the web app is served"                     "bash" -c "${CURL[*]} https://$DOMAIN/ | grep -q 'id=\"root\"'"
check "an unknown page falls back to the app"     "bash" -c "${CURL[*]} https://$DOMAIN/owner/anything | grep -q 'id=\"root\"'"
check "HTTP redirects to HTTPS"                   "bash" -c "${CURL[*]} -o /dev/null -w '%{http_code} %{redirect_url}' http://$DOMAIN/ | grep -Eq '^30[18] https://'"
check "HSTS is on"                                "bash" -c "${CURL[*]} -sI https://$DOMAIN/ | grep -iq '^strict-transport-security:'"
check "no sniffing"                               "bash" -c "${CURL[*]} -sI https://$DOMAIN/ | grep -iq '^x-content-type-options: nosniff'"
check "every response has a request id"           "bash" -c "${CURL[*]} -sI https://$DOMAIN/api/v1/ping | grep -iq '^x-request-id:'"
check "signed-out requests are refused"           "bash" -c "[ \"\$(${CURL[*]} -o /dev/null -w '%{http_code}' https://$DOMAIN/api/v1/me)\" = 401 ]"
check "operational endpoints are hidden"          "bash" -c "[ \"\$(${CURL[*]} -o /dev/null -w '%{http_code}' https://$DOMAIN/actuator/health)\" = 404 ]"
check "the server is not named in headers"        "bash" -c "! ${CURL[*]} -sI https://$DOMAIN/ | grep -iq '^server:'"

[ "$failed" = 0 ] && echo "All checks passed." || echo "Some checks FAILED."
exit "$failed"
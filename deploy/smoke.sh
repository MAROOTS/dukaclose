#!/usr/bin/env bash
# ./smoke.sh          checks the app directly on the server's loopback (what a deploy waits for)
# ./smoke.sh public   checks https://<DUKA_DOMAIN> through the front proxy, including HTTPS and HSTS
# SMOKE_INSECURE=1 accepts a self-made certificate (local rehearsal only)
set -uo pipefail
cd "$(dirname "$0")"
mode="${1:-local}"
env_file="${DUKA_ENV_FILE:-.env}"

if [ "$mode" = public ]; then
  domain="$(grep -E '^DUKA_DOMAIN=' "$env_file" | cut -d= -f2-)"
  [ -n "$domain" ] || { echo "No DUKA_DOMAIN in $env_file." >&2; exit 2; }
  base="https://$domain"
else
  port="$(grep -E '^DUKA_LOCAL_PORT=' "$env_file" 2>/dev/null | cut -d= -f2-)"
  base="http://127.0.0.1:${port:-8081}"
fi

opts="-sS --max-time 15"
[ "${SMOKE_INSECURE:-0}" = "1" ] && opts="$opts -k"

failed=0
check() {  # description, then a shell command that must succeed
  if bash -c "$2" >/dev/null 2>&1; then echo "  ok   $1"; else echo "  FAIL $1"; failed=1; fi
}

echo "Smoke test ($mode) for $base"
check "the API answers"                       "curl $opts $base/api/v1/ping | grep -q '\"status\":\"ok\"'"
check "the web app is served"                 "curl $opts $base/ | grep -q 'id=\"root\"'"
check "an unknown page falls back to the app" "curl $opts $base/owner/anything | grep -q 'id=\"root\"'"
check "no sniffing"                           "curl $opts -I $base/ | grep -iq '^x-content-type-options: nosniff'"
check "every response has a request id"       "curl $opts -I $base/api/v1/ping | grep -iq '^x-request-id:'"
check "signed-out requests are refused"       "[ \"\$(curl $opts -o /dev/null -w '%{http_code}' $base/api/v1/me)\" = 401 ]"
check "operational endpoints are hidden"      "[ \"\$(curl $opts -o /dev/null -w '%{http_code}' $base/actuator/health)\" = 404 ]"
check "the server is not named in headers"    "! curl $opts -I $base/ | grep -iq '^server:'"
if [ "$mode" = public ]; then
  check "HTTP redirects to HTTPS"             "curl $opts -o /dev/null -w '%{http_code} %{redirect_url}' http://$domain/ | grep -Eq '^30[18] https://'"
  check "HSTS is on"                          "curl $opts -I $base/ | grep -iq '^strict-transport-security:'"
fi

[ "$failed" = 0 ] && echo "All checks passed." || echo "Some checks FAILED."
exit "$failed"
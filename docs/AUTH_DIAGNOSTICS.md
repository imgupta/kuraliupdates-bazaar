# Authentication request diagnostics

Authentication tracing is intentionally limited to `/api/v1/auth/**` requests.

## What is recorded

- A generated request correlation ID, returned as the `X-Request-Id` response header and included in log lines through MDC.
- HTTP method, servlet path, response status, and elapsed time.
- OTP send and verification lifecycle events, including the normalized flow type/mode and outcome.

## What is never recorded

Request bodies, email addresses, phone numbers, OTP values, passwords, authorization headers, cookies, session tokens, query strings, client IP addresses, or user IDs are not written by this tracing code.

## Troubleshooting a login

1. Attempt login once.
2. In browser developer tools, inspect the `POST /api/v1/auth/verify-otp` response and copy the `X-Request-Id` response header.
3. Search Render application logs for that request ID. The request-started, auth lifecycle, and request-completed entries can then be correlated.
4. Check the completion status and duration. If the request failed before reaching the auth controller, the request filter still records the HTTP lifecycle.

The filter generates its own ID rather than trusting a caller-supplied value. Tracing does not log request or response payloads.

## Log volume

HikariCP pool housekeeping and Flyway migration diagnostics are set to INFO to avoid recurring DEBUG noise during normal application operation. Enable broader diagnostics only temporarily and never enable SQL bind, request-body, or security credential logging in a hosted environment.

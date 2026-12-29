# VEYRA identity API

This service provides genuine app-account registration and authentication. It does not create a regulated MFS wallet, verify NID/KYC, hold balances, or transfer money.

Included: email OTP registration, Argon2 password hashing, JWT sessions, login, profile read/update, email-OTP password reset, explicit pending KYC/wallet status, and health endpoint.

Required environment: DATABASE_URL (persistent PostgreSQL when hosted), JWT_SECRET (32+ random characters), OTP_SECRET (separate 32+ random characters), RESEND_API_KEY, EMAIL_FROM (sender on a Resend-verified domain), and optional CORS_ORIGINS. Never commit secrets or put them in the Android app.

Local run: install requirements, set JWT_SECRET and OTP_SECRET, then run `uvicorn main:app --app-dir backend --reload`. Auth endpoints return 503 until email delivery and secrets are configured.

Deploy with root directory `backend`, build command `pip install -r requirements.txt`, start command `uvicorn main:app --host 0.0.0.0 --port $PORT`, and health check `/health`.

A free Render Postgres database expires after 30 days. It is not suitable for customer account records. Do not collect customer data until durable storage, email delivery, security review, privacy terms, and required regulatory approvals are in place.

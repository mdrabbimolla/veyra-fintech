import hashlib
import hmac
import os
import secrets
from datetime import datetime, timedelta, timezone
from typing import Optional

import httpx
from fastapi import FastAPI, HTTPException, Depends
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from jose import JWTError, jwt
from passlib.context import CryptContext
from pydantic import BaseModel, EmailStr, Field
from sqlalchemy import Boolean, DateTime, Integer, String, Text, select, create_engine
from sqlalchemy.orm import DeclarativeBase, Mapped, mapped_column, sessionmaker, Session

DATABASE_URL = os.getenv("DATABASE_URL", "sqlite:///./veyra_dev.db")
if DATABASE_URL.startswith("postgres://"):
    DATABASE_URL = "postgresql+psycopg://" + DATABASE_URL[len("postgres://"):]
elif DATABASE_URL.startswith("postgresql://"):
    DATABASE_URL = "postgresql+psycopg://" + DATABASE_URL[len("postgresql://"): ]
JWT_SECRET = os.getenv("JWT_SECRET", "")
OTP_SECRET = os.getenv("OTP_SECRET", "")
RESEND_API_KEY = os.getenv("RESEND_API_KEY", "")
EMAIL_FROM = os.getenv("EMAIL_FROM", "")
TOKEN_MINUTES = int(os.getenv("ACCESS_TOKEN_MINUTES", "60"))
OTP_MINUTES = 10
pwd = CryptContext(schemes=["argon2"], deprecated="auto")
bearer = HTTPBearer(auto_error=False)
engine = create_engine(DATABASE_URL, pool_pre_ping=True, connect_args={"check_same_thread": False} if DATABASE_URL.startswith("sqlite") else {})
SessionLocal = sessionmaker(bind=engine, autoflush=False, autocommit=False)

class Base(DeclarativeBase):
    pass

class User(Base):
    __tablename__ = "users"
    id: Mapped[int] = mapped_column(Integer, primary_key=True)
    full_name: Mapped[str] = mapped_column(String(100))
    email: Mapped[str] = mapped_column(String(254), unique=True, index=True)
    password_hash: Mapped[str] = mapped_column(String(255))
    email_verified: Mapped[bool] = mapped_column(Boolean, default=False)
    phone: Mapped[Optional[str]] = mapped_column(String(20), nullable=True)
    phone_verified: Mapped[bool] = mapped_column(Boolean, default=False)
    kyc_status: Mapped[str] = mapped_column(String(24), default="NOT_STARTED")
    wallet_status: Mapped[str] = mapped_column(String(24), default="NOT_ACTIVATED")
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=lambda: datetime.now(timezone.utc))

class OtpChallenge(Base):
    __tablename__ = "otp_challenges"
    id: Mapped[int] = mapped_column(Integer, primary_key=True)
    email: Mapped[str] = mapped_column(String(254), index=True)
    purpose: Mapped[str] = mapped_column(String(24))
    code_hash: Mapped[str] = mapped_column(String(64))
    payload: Mapped[str] = mapped_column(Text, default="")
    expires_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    attempts: Mapped[int] = mapped_column(Integer, default=0)
    consumed: Mapped[bool] = mapped_column(Boolean, default=False)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=lambda: datetime.now(timezone.utc))

Base.metadata.create_all(bind=engine)
app = FastAPI(title="VEYRA Identity API", version="1.0.0", description="Account authentication only. No payment rails.")
def now():
    return datetime.now(timezone.utc)
def db_session():
    db = SessionLocal()
    try:
        yield db
    finally:
        db.close()
def normalized(email):
    return email.strip().lower()
def require_config():
    if len(JWT_SECRET) < 32 or len(OTP_SECRET) < 32 or not RESEND_API_KEY or not EMAIL_FROM:
        raise HTTPException(503, "Authentication and email delivery are not configured.")
def otp_hash(email, purpose, code):
    raw = f"{email}|{purpose}|{code}".encode()
    return hmac.new(OTP_SECRET.encode(), raw, hashlib.sha256).hexdigest()
async def send_code(email, code, purpose):
    require_config()
    subject = "Your VEYRA verification code" if purpose == "REGISTER" else "Reset your VEYRA password"
    html = f"<div style='font-family:Arial;color:#10231f'><h2>VEYRA</h2><p>Your one-time code:</p><h1 style='letter-spacing:8px'>{code}</h1><p>It expires in 10 minutes. Never share this code.</p></div>"
    async with httpx.AsyncClient(timeout=15) as client:
        response = await client.post("https://api.resend.com/emails", headers={"Authorization": f"Bearer {RESEND_API_KEY}"}, json={"from": EMAIL_FROM, "to": [email], "subject": subject, "html": html})
    if response.status_code >= 300:
        raise HTTPException(502, "Email delivery failed. Please try again later.")
def create_otp(db, email, purpose, payload=""):
    recent = db.scalars(select(OtpChallenge).where(OtpChallenge.email == email, OtpChallenge.purpose == purpose, OtpChallenge.created_at > now() - timedelta(minutes=15))).all()
    if len(recent) >= 3:
        raise HTTPException(429, "Too many code requests. Please wait 15 minutes.")
    code = f"{secrets.randbelow(1000000):06d}"
    db.add(OtpChallenge(email=email, purpose=purpose, code_hash=otp_hash(email, purpose, code), payload=payload, expires_at=now() + timedelta(minutes=OTP_MINUTES)))
    db.commit()
    return code
def consume_otp(db, email, purpose, code):
    challenge = db.scalar(select(OtpChallenge).where(OtpChallenge.email == email, OtpChallenge.purpose == purpose, OtpChallenge.consumed == False).order_by(OtpChallenge.created_at.desc()))
    expiry = challenge.expires_at.replace(tzinfo=timezone.utc) if challenge and challenge.expires_at.tzinfo is None else (challenge.expires_at if challenge else now())
    if not challenge or expiry < now() or challenge.attempts >= 5:
        raise HTTPException(400, "Code expired or invalid. Request a new code.")
    challenge.attempts += 1
    if not hmac.compare_digest(challenge.code_hash, otp_hash(email, purpose, code)):
        db.commit()
        raise HTTPException(400, "Incorrect verification code.")
    challenge.consumed = True
    db.commit()
    return challenge
def view_user(user):
    return {"id": user.id, "full_name": user.full_name, "email": user.email, "email_verified": user.email_verified, "phone": user.phone, "phone_verified": user.phone_verified, "kyc_status": user.kyc_status, "wallet_status": user.wallet_status, "created_at": user.created_at.isoformat()}
def token_for(user):
    t = now()
    return jwt.encode({"sub": str(user.id), "iat": t, "exp": t + timedelta(minutes=TOKEN_MINUTES)}, JWT_SECRET, algorithm="HS256")
def signed_in(credentials: HTTPAuthorizationCredentials = Depends(bearer), db: Session = Depends(db_session)):
    require_config()
    if not credentials:
        raise HTTPException(401, "Sign in required.")
    try:
        data = jwt.decode(credentials.credentials, JWT_SECRET, algorithms=["HS256"])
        user = db.get(User, int(data["sub"]))
    except (JWTError, KeyError, ValueError):
        raise HTTPException(401, "Session is invalid or expired.")
    if not user or not user.email_verified:
        raise HTTPException(401, "Verified account not found.")
    return user

class RegisterBody(BaseModel):
    full_name: str = Field(min_length=2, max_length=100)
    email: EmailStr
    password: str = Field(min_length=10, max_length=128)
class VerifyBody(BaseModel):
    email: EmailStr
    code: str = Field(pattern=r"^\d{6}$")
class LoginBody(BaseModel):
    email: EmailStr
    password: str
class EmailBody(BaseModel):
    email: EmailStr
class ResetBody(VerifyBody):
    new_password: str = Field(min_length=10, max_length=128)
class ProfileBody(BaseModel):
    full_name: str = Field(min_length=2, max_length=100)

@app.get("/health")
def health():
    return {"status": "ok", "payments_enabled": False}

@app.post("/v1/auth/register/request-otp")
async def register_request(body: RegisterBody, db: Session = Depends(db_session)):
    require_config()
    email = normalized(str(body.email))
    if db.scalar(select(User).where(User.email == email)):
        raise HTTPException(409, "An account with this email already exists.")
    from json import dumps
    payload = dumps({"full_name": body.full_name.strip(), "password_hash": pwd.hash(body.password)})
    code = create_otp(db, email, "REGISTER", payload)
    await send_code(email, code, "REGISTER")
    return {"message": "Verification code sent.", "expires_in_seconds": OTP_MINUTES * 60}

@app.post("/v1/auth/register/verify-otp")
def register_verify(body: VerifyBody, db: Session = Depends(db_session)):
    require_config()
    email = normalized(str(body.email))
    challenge = consume_otp(db, email, "REGISTER", body.code)
    from json import loads
    data = loads(challenge.payload)
    if db.scalar(select(User).where(User.email == email)):
        raise HTTPException(409, "An account with this email already exists.")
    user = User(full_name=data["full_name"], email=email, password_hash=data["password_hash"], email_verified=True)
    db.add(user)
    db.commit()
    db.refresh(user)
    return {"access_token": token_for(user), "token_type": "bearer", "user": view_user(user)}

@app.post("/v1/auth/login")
def login(body: LoginBody, db: Session = Depends(db_session)):
    require_config()
    user = db.scalar(select(User).where(User.email == normalized(str(body.email))))
    if not user or not pwd.verify(body.password, user.password_hash):
        raise HTTPException(401, "Email or password is incorrect.")
    if not user.email_verified:
        raise HTTPException(403, "Please verify your email first.")
    return {"access_token": token_for(user), "token_type": "bearer", "user": view_user(user)}

@app.post("/v1/auth/password/request-otp")
async def password_request(body: EmailBody, db: Session = Depends(db_session)):
    require_config()
    email = normalized(str(body.email))
    user = db.scalar(select(User).where(User.email == email, User.email_verified == True))
    if user:
        code = create_otp(db, email, "RESET")
        await send_code(email, code, "RESET")
    return {"message": "If the account exists, a reset code has been sent.", "expires_in_seconds": OTP_MINUTES * 60}

@app.post("/v1/auth/password/reset")
def password_reset(body: ResetBody, db: Session = Depends(db_session)):
    require_config()
    email = normalized(str(body.email))
    user = db.scalar(select(User).where(User.email == email, User.email_verified == True))
    if not user:
        raise HTTPException(400, "Invalid reset request.")
    consume_otp(db, email, "RESET", body.code)
    user.password_hash = pwd.hash(body.new_password)
    db.commit()
    return {"message": "Password updated. Please sign in again."}

@app.get("/v1/me")
def get_me(user: User = Depends(signed_in)):
    return view_user(user)

@app.patch("/v1/me")
def update_me(body: ProfileBody, user: User = Depends(signed_in), db: Session = Depends(db_session)):
    user.full_name = body.full_name.strip()
    db.commit()
    db.refresh(user)
    return view_user(user)

const express = require('express');
const crypto = require('crypto');
const nodemailer = require('nodemailer');
const net = require('net');

const app = express();
app.disable('x-powered-by');
app.set('trust proxy', 1);
app.use(express.json({ limit: '64kb' }));

// Security headers on every response
app.use((_req, res, next) => {
  res.setHeader('X-Content-Type-Options', 'nosniff');
  res.setHeader('X-Frame-Options', 'DENY');
  res.setHeader('Cache-Control', 'no-store');
  res.setHeader('Referrer-Policy', 'no-referrer');
  next();
});

// Environment Secrets (NEVER stored inside Android APKs)
const PORT = process.env.PORT || 8080;
const OTP_HMAC_SECRET = process.env.OTP_HMAC_SECRET || crypto.randomBytes(32).toString('hex');
const PROXY_API_SECRET = (process.env.PROXY_API_SECRET || '').trim();
const WHATSAPP_CLOUD_PHONE_NUMBER_ID = (process.env.WHATSAPP_CLOUD_PHONE_NUMBER_ID || '').trim();
const WHATSAPP_CLOUD_ACCESS_TOKEN = (process.env.WHATSAPP_CLOUD_ACCESS_TOKEN || '').trim();
const WHATSAPP_CLOUD_TEMPLATE_NAME = (process.env.WHATSAPP_CLOUD_TEMPLATE_NAME || '').trim();
const WHATSAPP_GATEWAY_WEBHOOK_URL = (process.env.WHATSAPP_GATEWAY_WEBHOOK_URL || '').trim();
const GMAIL_SENDER_EMAIL = (process.env.GMAIL_SENDER_EMAIL || '').trim();
const GMAIL_SENDER_APP_PASSWORD = (process.env.GMAIL_SENDER_APP_PASSWORD || '').replace(/\s+/g, '');

const EMAIL_REGEX = /^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;
const OTP_CODE_REGEX = /^\d{4,6}$/;

// In-memory TTL stores (swap with Redis/Firestore in multi-instance production)
const otpStore = new Map();
const ipRateStore = new Map();
const OTP_TTL_MS = 5 * 60 * 1000;
const RESEND_COOLDOWN_MS = 25 * 1000;
const MAX_VERIFY_ATTEMPTS = 5;
const RATE_WINDOW_MS = 60 * 1000;
const MAX_REQUESTS_PER_WINDOW = 30;

function safeTimingEqual(a, b) {
  const bufA = Buffer.from(String(a || ''), 'utf8');
  const bufB = Buffer.from(String(b || ''), 'utf8');
  if (bufA.length !== bufB.length || bufA.length === 0) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

function isSafeHttpsUrl(rawUrl) {
  try {
    const parsed = new URL(String(rawUrl || '').trim());
    if (parsed.protocol !== 'https:') return false;
    if (parsed.username || parsed.password) return false;
    const host = parsed.hostname.toLowerCase();
    if (
      !host ||
      host === 'localhost' ||
      host.endsWith('.localhost') ||
      host.endsWith('.local') ||
      host.endsWith('.internal') ||
      host === 'metadata.google.internal'
    ) {
      return false;
    }
    if (net.isIP(host)) {
      if (
        host === '0.0.0.0' ||
        host === '::1' ||
        host.startsWith('127.') ||
        host.startsWith('10.') ||
        host.startsWith('192.168.') ||
        host.startsWith('169.254.') ||
        /^172\.(1[6-9]|2\d|3[0-1])\./.test(host) ||
        /^f[cd]/i.test(host)
      ) {
        return false;
      }
    }
    return true;
  } catch {
    return false;
  }
}

function sanitizeSingleLine(value, maxLen = 160) {
  return String(value || '')
    .replace(/[\r\n\0]+/g, ' ')
    .trim()
    .slice(0, maxLen);
}

function maskRecipient(value) {
  const clean = String(value || '').trim();
  if (clean.length <= 4) return '***';
  return `${clean.slice(0, 2)}***${clean.slice(-2)}`;
}

function rateLimitMiddleware(req, res, next) {
  const now = Date.now();
  const ip = req.ip || 'unknown';
  let bucket = ipRateStore.get(ip);
  if (!bucket || now > bucket.resetAt) {
    bucket = { count: 0, resetAt: now + RATE_WINDOW_MS };
    ipRateStore.set(ip, bucket);
  }
  bucket.count += 1;
  if (ipRateStore.size > 5000) {
    for (const [k, v] of ipRateStore.entries()) {
      if (now > v.resetAt) ipRateStore.delete(k);
    }
  }
  if (bucket.count > MAX_REQUESTS_PER_WINDOW) {
    return res.status(429).json({ success: false, message: 'Too many requests. Please slow down.' });
  }
  return next();
}

function requireProxySecretIfConfigured(req, res, next) {
  if (!PROXY_API_SECRET) return next();
  const headerSecret = req.get('x-proxy-secret') || '';
  const authHeader = req.get('authorization') || '';
  const bearerSecret = authHeader.toLowerCase().startsWith('bearer ') ? authHeader.slice(7).trim() : '';
  const provided = headerSecret || bearerSecret;
  if (!safeTimingEqual(provided, PROXY_API_SECRET)) {
    return res.status(401).json({ success: false, message: 'Unauthorized request' });
  }
  return next();
}

function hashOtp(key, otp) {
  return crypto.createHmac('sha256', OTP_HMAC_SECRET).update(`${key}:${otp}`).digest('hex');
}

function normalizeIndianPhone(raw) {
  const digits = String(raw || '').replace(/\D/g, '');
  if (digits.length === 10) return { mobile10: digits, intl: `91${digits}` };
  if (digits.length === 11 && digits.startsWith('0')) {
    const d = digits.slice(1);
    return { mobile10: d, intl: `91${d}` };
  }
  const last10 = digits.slice(-10);
  return { mobile10: last10, intl: digits.length >= 12 ? digits : `91${last10}` };
}

function getMailTransporter() {
  if (!GMAIL_SENDER_EMAIL || !GMAIL_SENDER_APP_PASSWORD) return null;
  return nodemailer.createTransport({
    service: 'gmail',
    auth: {
      user: GMAIL_SENDER_EMAIL,
      pass: GMAIL_SENDER_APP_PASSWORD,
    },
  });
}

async function sendWhatsAppOtp(mobileRaw, otp, purpose, playerName) {
  const { mobile10, intl } = normalizeIndianPhone(mobileRaw);
  if (mobile10.length !== 10) {
    throw new Error('Valid 10-digit WhatsApp mobile number required');
  }
  const safeName = sanitizeSingleLine(playerName, 60);
  const purposeTitle = purpose === 'SIGNUP' ? 'New Account Sign Up' : 'Account Login';
  const msg = [
    '🔐 *51CLUB - WhatsApp OTP*',
    '',
    safeName ? `Namaste *${safeName}*,` : null,
    `Aapka *${purposeTitle}* Real OTP code hai:`,
    '',
    `👉 OTP: *${otp}*`,
    `📱 Mobile: +91 ${mobile10}`,
    '⏱️ Valid for: 5 minutes',
    '',
    'Security Notice: Yeh OTP kisi ke saath share na karein.',
  ].filter((l) => l !== null).join('\n');

  if (WHATSAPP_CLOUD_PHONE_NUMBER_ID && WHATSAPP_CLOUD_ACCESS_TOKEN) {
    const bodyPayload = WHATSAPP_CLOUD_TEMPLATE_NAME
      ? {
          messaging_product: 'whatsapp',
          to: intl,
          type: 'template',
          template: {
            name: WHATSAPP_CLOUD_TEMPLATE_NAME,
            language: { code: 'en_US' },
            components: [{ type: 'body', parameters: [{ type: 'text', text: otp }] }],
          },
        }
      : {
          messaging_product: 'whatsapp',
          recipient_type: 'individual',
          to: intl,
          type: 'text',
          text: { preview_url: false, body: msg },
        };

    const resp = await fetch(`https://graph.facebook.com/v19.0/${encodeURIComponent(WHATSAPP_CLOUD_PHONE_NUMBER_ID)}/messages`, {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${WHATSAPP_CLOUD_ACCESS_TOKEN}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify(bodyPayload),
    });
    if (!resp.ok) {
      throw new Error(`Meta Cloud API ${resp.status}`);
    }
    return `✅ Real OTP aapke WhatsApp (+91 ${mobile10}) par bhej diya gaya hai!`;
  }

  if (WHATSAPP_GATEWAY_WEBHOOK_URL) {
    if (!isSafeHttpsUrl(WHATSAPP_GATEWAY_WEBHOOK_URL)) {
      throw new Error('Invalid gateway webhook configuration');
    }
    const hasTemplates =
      WHATSAPP_GATEWAY_WEBHOOK_URL.includes('{phone}') ||
      WHATSAPP_GATEWAY_WEBHOOK_URL.includes('{otp}') ||
      WHATSAPP_GATEWAY_WEBHOOK_URL.includes('{message}');
    if (hasTemplates) {
      const url = WHATSAPP_GATEWAY_WEBHOOK_URL
        .replace('{phone}', encodeURIComponent(intl))
        .replace('{mobile}', encodeURIComponent(mobile10))
        .replace('{otp}', encodeURIComponent(otp))
        .replace('{message}', encodeURIComponent(msg));
      const resp = await fetch(url);
      if (!resp.ok) throw new Error(`Gateway HTTP ${resp.status}`);
    } else {
      const resp = await fetch(WHATSAPP_GATEWAY_WEBHOOK_URL, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          phone: intl,
          to: WHATSAPP_GATEWAY_WEBHOOK_URL.includes('ultramsg.com') ? `+${intl}` : intl,
          mobile: mobile10,
          otp,
          purpose,
          playerName: safeName,
          message: msg,
          body: msg,
        }),
      });
      if (!resp.ok) throw new Error(`Gateway HTTP ${resp.status}`);
    }
    return `✅ Real OTP aapke WhatsApp (+91 ${mobile10}) par bhej diya gaya hai!`;
  }

  throw new Error('WhatsApp provider not configured');
}

async function sendGmailOtp(emailRaw, otp, purpose, playerName) {
  const email = sanitizeSingleLine(emailRaw, 120).toLowerCase();
  if (!EMAIL_REGEX.test(email)) {
    throw new Error('Valid Gmail address required');
  }
  const safeName = sanitizeSingleLine(playerName, 60);
  const transporter = getMailTransporter();
  if (!transporter) {
    throw new Error('Gmail SMTP credentials not configured');
  }
  const purposeTitle = purpose === 'SIGNUP' ? 'New Account Sign Up' : 'Account Login';
  await transporter.sendMail({
    from: `"51CLUB Security" <${GMAIL_SENDER_EMAIL}>`,
    to: email,
    subject: `🔐 Real OTP Code for ${purposeTitle} - 51CLUB`,
    text: [
      '51CLUB - GMAIL OTP',
      '',
      safeName ? `Namaste ${safeName},` : '',
      `Aapke ${purposeTitle} ke liye Real OTP code hai:`,
      '',
      `>>> OTP CODE : ${otp} <<<`,
      '',
      'Valid For: 5 Minutes',
      'Yeh OTP kisi ke saath share na karein.',
    ].join('\n'),
  });
  return `✅ Real OTP aapki Gmail (${maskRecipient(email)}) par bhej diya gaya hai! Inbox / Spam check karein.`;
}

app.post('/otp/send', rateLimitMiddleware, requireProxySecretIfConfigured, async (req, res) => {
  try {
    const channel = sanitizeSingleLine(req.body?.channel || 'GMAIL', 16).toUpperCase();
    const recipient = sanitizeSingleLine(req.body?.recipient || '', 120).toLowerCase();
    const purpose = sanitizeSingleLine(req.body?.purpose || 'LOGIN', 24).toUpperCase();
    const playerName = sanitizeSingleLine(req.body?.playerName || '', 60);
    const otpDigits = Number(req.body?.otpDigits) === 6 ? 6 : 4;

    if (channel !== 'WHATSAPP' && channel !== 'GMAIL') {
      return res.status(400).json({ success: false, message: 'Unsupported OTP channel' });
    }
    if (!['LOGIN', 'SIGNUP', 'TEST', 'FORGOT_PASSWORD'].includes(purpose)) {
      return res.status(400).json({ success: false, message: 'Unsupported OTP purpose' });
    }
    if (!recipient) {
      return res.status(400).json({ success: false, message: 'Recipient required' });
    }
    if (channel === 'GMAIL' && !EMAIL_REGEX.test(recipient)) {
      return res.status(400).json({ success: false, message: 'Valid email address required' });
    }
    if (channel === 'WHATSAPP' && normalizeIndianPhone(recipient).mobile10.length !== 10) {
      return res.status(400).json({ success: false, message: 'Valid 10-digit mobile number required' });
    }

    const storeKey = `${channel}:${recipient}:${purpose}`;
    const existing = otpStore.get(storeKey);
    if (existing && Date.now() - existing.createdAt < RESEND_COOLDOWN_MS) {
      const waitSec = Math.ceil((RESEND_COOLDOWN_MS - (Date.now() - existing.createdAt)) / 1000);
      return res.status(429).json({ success: false, message: `Kripya ${waitSec}s baad resend karein.` });
    }

    const otp = otpDigits === 6
      ? String(crypto.randomInt(100000, 1000000))
      : String(crypto.randomInt(1000, 10000));
    const deliveryMsg =
      channel === 'WHATSAPP'
        ? await sendWhatsAppOtp(recipient, otp, purpose, playerName)
        : await sendGmailOtp(recipient, otp, purpose, playerName);

    otpStore.set(storeKey, {
      hash: hashOtp(storeKey, otp),
      expiresAt: Date.now() + OTP_TTL_MS,
      createdAt: Date.now(),
      attempts: 0,
    });

    return res.json({ success: true, message: deliveryMsg });
  } catch (err) {
    console.error('[OTP Send Error]', err?.message || 'unknown');
    return res.status(500).json({ success: false, message: 'OTP dispatch failed' });
  }
});

app.post('/otp/verify', rateLimitMiddleware, requireProxySecretIfConfigured, (req, res) => {
  const channel = sanitizeSingleLine(req.body?.channel || 'GMAIL', 16).toUpperCase();
  const recipient = sanitizeSingleLine(req.body?.recipient || '', 120).toLowerCase();
  const purpose = sanitizeSingleLine(req.body?.purpose || 'LOGIN', 24).toUpperCase();
  const otp = sanitizeSingleLine(req.body?.otp || '', 12);

  if (!OTP_CODE_REGEX.test(otp)) {
    return res.status(400).json({ verified: false, success: false, message: 'Galat OTP! Kripya sahi 4 ya 6-digit OTP dalein.' });
  }

  const storeKey = `${channel}:${recipient}:${purpose}`;
  const entry = otpStore.get(storeKey);
  if (!entry) {
    return res.status(400).json({ verified: false, success: false, message: 'Pehle Real OTP mangwayein.' });
  }
  if (Date.now() > entry.expiresAt) {
    otpStore.delete(storeKey);
    return res.status(400).json({ verified: false, success: false, message: 'OTP expire ho gaya hai. Naya OTP mangwayein.' });
  }
  entry.attempts += 1;
  if (entry.attempts > MAX_VERIFY_ATTEMPTS) {
    otpStore.delete(storeKey);
    return res.status(429).json({ verified: false, success: false, message: 'Too many wrong attempts. Naya OTP mangwayein.' });
  }

  const expectedHash = hashOtp(storeKey, otp);
  const valid = safeTimingEqual(expectedHash, entry.hash);
  if (!valid) {
    return res.status(400).json({ verified: false, success: false, message: 'Galat OTP! Kripya sahi 4-digit OTP dalein.' });
  }

  otpStore.delete(storeKey);
  return res.json({ verified: true, success: true, message: 'OTP verified!' });
});

app.post('/alert/gmail', rateLimitMiddleware, requireProxySecretIfConfigured, async (req, res) => {
  try {
    const transporter = getMailTransporter();
    if (!transporter) {
      return res.status(500).json({ success: false, message: 'Gmail SMTP service not configured.' });
    }
    const rawTo = String(req.body?.to || '');
    const recipients = rawTo
      .split(',')
      .map((item) => sanitizeSingleLine(item, 120).toLowerCase())
      .filter((item) => EMAIL_REGEX.test(item))
      .slice(0, 5);
    if (recipients.length === 0) {
      return res.status(400).json({ success: false, message: 'Valid recipient email required' });
    }

    const subject = sanitizeSingleLine(req.body?.subject || '51CLUB Alert', 140);
    const body = String(req.body?.body || '').slice(0, 8000);
    await transporter.sendMail({
      from: `"51CLUB Alerts" <${GMAIL_SENDER_EMAIL}>`,
      to: recipients.join(', '),
      subject,
      text: body,
    });
    return res.json({ success: true, message: 'Gmail alert delivered' });
  } catch (err) {
    console.error('[Alert Email Error]', err?.message || 'unknown');
    return res.status(500).json({ success: false, message: 'Failed to deliver email alert' });
  }
});

app.get('/health', (_req, res) => res.json({ status: 'ok' }));

app.listen(PORT, () => {
  console.log(`51CLUB Secure OTP Proxy listening on port ${PORT}`);
});

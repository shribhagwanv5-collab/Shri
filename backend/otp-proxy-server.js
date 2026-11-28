const express = require('express');
const crypto = require('crypto');
const nodemailer = require('nodemailer');

const app = express();
app.use(express.json({ limit: '256kb' }));

// Environment Secrets (NEVER stored inside Android APKs)
const PORT = process.env.PORT || 8080;
const OTP_HMAC_SECRET = process.env.OTP_HMAC_SECRET || crypto.randomBytes(32).toString('hex');
const WHATSAPP_CLOUD_PHONE_NUMBER_ID = (process.env.WHATSAPP_CLOUD_PHONE_NUMBER_ID || '').trim();
const WHATSAPP_CLOUD_ACCESS_TOKEN = (process.env.WHATSAPP_CLOUD_ACCESS_TOKEN || '').trim();
const WHATSAPP_CLOUD_TEMPLATE_NAME = (process.env.WHATSAPP_CLOUD_TEMPLATE_NAME || '').trim();
const WHATSAPP_GATEWAY_WEBHOOK_URL = (process.env.WHATSAPP_GATEWAY_WEBHOOK_URL || '').trim();
const GMAIL_SENDER_EMAIL = (process.env.GMAIL_SENDER_EMAIL || '').trim();
const GMAIL_SENDER_APP_PASSWORD = (process.env.GMAIL_SENDER_APP_PASSWORD || '').replace(/\s+/g, '');

// In-memory TTL OTP Store (swap with Redis/Firestore in multi-instance production)
const otpStore = new Map();
const OTP_TTL_MS = 5 * 60 * 1000;
const RESEND_COOLDOWN_MS = 25 * 1000;
const MAX_VERIFY_ATTEMPTS = 5;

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
  const purposeTitle = purpose === 'SIGNUP' ? 'New Account Sign Up' : 'Account Login';
  const msg = [
    '🔐 *SHRI GANESH GAMES - WhatsApp OTP*',
    '',
    playerName ? `Namaste *${playerName}*,` : null,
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

    const resp = await fetch(`https://graph.facebook.com/v19.0/${WHATSAPP_CLOUD_PHONE_NUMBER_ID}/messages`, {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${WHATSAPP_CLOUD_ACCESS_TOKEN}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify(bodyPayload),
    });
    if (!resp.ok) {
      const txt = await resp.text();
      throw new Error(`Meta Cloud API ${resp.status}: ${txt.slice(0, 160)}`);
    }
    return `✅ Real OTP aapke WhatsApp (+91 ${mobile10}) par bhej diya gaya hai!`;
  }

  if (WHATSAPP_GATEWAY_WEBHOOK_URL) {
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
          playerName,
          message: msg,
          body: msg,
        }),
      });
      if (!resp.ok) throw new Error(`Gateway HTTP ${resp.status}`);
    }
    return `✅ Real OTP aapke WhatsApp (+91 ${mobile10}) par bhej diya gaya hai!`;
  }

  throw new Error('Server par WHATSAPP_CLOUD_ACCESS_TOKEN ya WHATSAPP_GATEWAY_WEBHOOK_URL env variable set nahi hai.');
}

async function sendGmailOtp(emailRaw, otp, purpose, playerName) {
  const email = String(emailRaw || '').trim();
  const transporter = getMailTransporter();
  if (!transporter) {
    throw new Error('Server par GMAIL_SENDER_EMAIL aur GMAIL_SENDER_APP_PASSWORD env variable set nahi hai.');
  }
  const purposeTitle = purpose === 'SIGNUP' ? 'New Account Sign Up' : 'Account Login';
  await transporter.sendMail({
    from: `"Shri Ganesh Games" <${GMAIL_SENDER_EMAIL}>`,
    to: email,
    subject: `🔐 Real OTP Code for ${purposeTitle} - Shri Ganesh Games`,
    text: [
      'SHRI GANESH GAMES - GMAIL OTP',
      '',
      playerName ? `Namaste ${playerName},` : '',
      `Aapke ${purposeTitle} ke liye Real OTP code hai:`,
      '',
      `>>> OTP CODE : ${otp} <<<`,
      '',
      'Valid For: 5 Minutes',
      'Yeh OTP kisi ke saath share na karein.',
    ].join('\n'),
  });
  return `✅ Real OTP aapki Gmail (${email}) par bhej diya gaya hai! Inbox / Spam check karein.`;
}

app.post('/otp/send', async (req, res) => {
  try {
    const channel = String(req.body.channel || 'GMAIL').toUpperCase();
    const recipient = String(req.body.recipient || '').trim().toLowerCase();
    const purpose = String(req.body.purpose || 'LOGIN').toUpperCase();
    const playerName = String(req.body.playerName || '').trim();

    if (!recipient) {
      return res.status(400).json({ success: false, message: 'Recipient required' });
    }

    const storeKey = `${channel}:${recipient}:${purpose}`;
    const existing = otpStore.get(storeKey);
    if (existing && Date.now() - existing.createdAt < RESEND_COOLDOWN_MS) {
      const waitSec = Math.ceil((RESEND_COOLDOWN_MS - (Date.now() - existing.createdAt)) / 1000);
      return res.status(429).json({ success: false, message: `Kripya ${waitSec}s baad resend karein.` });
    }

    const otp = String(crypto.randomInt(1000, 10000));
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
    return res.status(500).json({ success: false, message: err.message || 'OTP dispatch failed' });
  }
});

app.post('/otp/verify', (req, res) => {
  const channel = String(req.body.channel || 'GMAIL').toUpperCase();
  const recipient = String(req.body.recipient || '').trim().toLowerCase();
  const purpose = String(req.body.purpose || 'LOGIN').toUpperCase();
  const otp = String(req.body.otp || '').trim();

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
  const valid = crypto.timingSafeEqual(Buffer.from(expectedHash), Buffer.from(entry.hash));
  if (!valid) {
    return res.status(400).json({ verified: false, success: false, message: 'Galat OTP! Kripya sahi 4-digit OTP dalein.' });
  }

  otpStore.delete(storeKey);
  return res.json({ verified: true, success: true, message: 'OTP verified!' });
});

app.post('/alert/gmail', async (req, res) => {
  try {
    const transporter = getMailTransporter();
    if (!transporter) {
      return res.status(500).json({ success: false, message: 'Server Gmail SMTP credentials not configured.' });
    }
    const { to, subject, body } = req.body;
    await transporter.sendMail({
      from: `"Shri Ganesh Games" <${GMAIL_SENDER_EMAIL}>`,
      to,
      subject,
      text: body,
    });
    return res.json({ success: true, message: 'Gmail alert delivered' });
  } catch (err) {
    return res.status(500).json({ success: false, message: err.message });
  }
});

app.get('/health', (_req, res) => res.json({ status: 'ok' }));

app.listen(PORT, () => {
  console.log(`Shri Ganesh Games Secure OTP Proxy listening on port ${PORT}`);
});

# Secure OTP & Gmail Backend Proxy (Zero Secrets in Android APK)

This backend keeps **all WhatsApp API tokens, Webhook URLs, and Gmail SMTP App Passwords strictly on the server**. Neither the Player APK nor Firestore stores any API keys.

## Option A: Deploy Node.js Proxy (Cloud Run / Render / Railway / VPS)
1. Set environment variables on your server host:
   - `WHATSAPP_CLOUD_PHONE_NUMBER_ID` & `WHATSAPP_CLOUD_ACCESS_TOKEN` (Meta WhatsApp Cloud API) **or** `WHATSAPP_GATEWAY_WEBHOOK_URL`
   - `GMAIL_SENDER_EMAIL` & `GMAIL_SENDER_APP_PASSWORD` (Google 16-char App Password)
   - `OTP_HMAC_SECRET` (any long random string)
2. Run:
   ```bash
   npm install
   npm start
   ```
3. Paste the deployed HTTPS URL (e.g. `https://your-otp-proxy.run.app`) into **Ganesh Admin Panel -> Settings -> Secure OTP Backend Proxy URL** and tap **SAVE BACKEND PROXY**.

## Option B: Free 2-Minute Google Apps Script Proxy (No Server Hosting Needed)
1. Open https://script.google.com and create a **New Project**.
2. In **Ganesh Admin Panel -> Settings**, tap **📋 COPY APPS SCRIPT BACKEND CODE** and paste it into `Code.gs`.
3. (Optional for WhatsApp) Go to **Project Settings -> Script Properties** and add `WHATSAPP_CLOUD_ACCESS_TOKEN` + `WHATSAPP_CLOUD_PHONE_NUMBER_ID` (or `WHATSAPP_GATEWAY_WEBHOOK_URL`). Gmail uses Google's built-in `MailApp` automatically!
4. Click **Deploy -> New deployment -> Web app** (`Execute as: Me`, `Who has access: Anyone`) and copy the `/exec` URL.
5. Paste the `/exec` URL into **Ganesh Admin Panel -> Settings -> Secure OTP Backend Proxy URL** and tap **SAVE BACKEND PROXY**.

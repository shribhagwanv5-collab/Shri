import { test, before, after, beforeEach } from 'node:test';
import fs from 'node:fs';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require('/usr/local/lib/node_modules/@firebase/rules-unit-testing');

const PROJECT_ID = 'demo-no-project';
const DATABASE_ID = 'ai-studio-android-shrigane-c5f4ff86-edcc-4a9f-bcde-07ef32bc5382';

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      databaseId: DATABASE_ID,
      rules: fs.readFileSync('firestore.rules', 'utf8'),
      host: '127.0.0.1',
      port: 8085,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

test('GameRepository collection queries and doc reads succeed', async () => {
  const ctx = testEnv.unauthenticatedContext();
  const db = ctx.firestore();

  await testEnv.withSecurityRulesDisabled(async (adminCtx) => {
    const adminDb = adminCtx.firestore();
    await adminDb.collection('users').doc('9876543210').set({
      id: 'SG-3210',
      mobileNumber: '9876543210',
      name: 'Test Player',
      depositBalance: 100,
      winningsBalance: 0,
      bonusBalance: 0,
      lastUpdatedAt: Date.now(),
    });
    await adminDb.collection('transactions').doc('TXN-1001').set({
      id: 'TXN-1001',
      userMobile: '9876543210',
      amount: 200,
      status: 'PENDING',
      timestamp: Date.now(),
    });
    await adminDb.collection('aviatorBets').doc('BET-1001').set({
      betId: 'BET-1001',
      amount: 100,
      timestamp: Date.now(),
    });
    await adminDb.collection('aviator_history').doc('ROUND-1').set({
      multiplier: 2.5,
      timestamp: Date.now(),
    });
    await adminDb.collection('support_chats').doc('MSG-1').set({
      text: 'Hello',
      timestamp: Date.now(),
    });
    await adminDb.collection('crypto_investments').doc('POS-1').set({
      id: 'POS-1',
      userMobile: '9876543210',
      investedInr: 1000,
    });
    await adminDb.collection('e_nach_mandates').doc('ENACH-1').set({
      id: 'ENACH-1',
      userMobile: '9876543210',
      maxDebitAmount: 5000,
    });
  });

  // Exact queries from GameRepository.initCloudSync(), attachMiningCloudListeners(), and forceSyncAllUsersFromCloud():
  await assertSucceeds(db.collection('users').get());
  await assertSucceeds(db.collection('users').where('mobileNumber', '==', '9876543210').limit(1).get());
  await assertSucceeds(db.collection('users').doc('9876543210').get());
  await assertSucceeds(db.collection('transactions').orderBy('timestamp', 'desc').limit(150).get());
  await assertSucceeds(db.collection('transactions').get());
  await assertSucceeds(db.collection('transactions').where('type', '==', 'DEPOSIT').where('status', '==', 'PENDING').get());
  await assertSucceeds(db.collection('support_chats').orderBy('timestamp', 'desc').limit(100).get());
  await assertSucceeds(db.collection('aviatorBets').orderBy('timestamp', 'desc').limit(80).get());
  await assertSucceeds(db.collection('aviator_history').orderBy('timestamp', 'desc').limit(75).get());
  await assertSucceeds(db.collection('crypto_investments').get());
  await assertSucceeds(db.collection('e_nach_mandates').get());
  await assertSucceeds(db.collection('system').doc('adminConfig').get());
  await assertSucceeds(db.collection('games').doc('aviator_state').get());
});

test('GameRepository writes (users, transactions, refund, system/adminConfig merge, games/aviator_state)', async () => {
  const ctx = testEnv.unauthenticatedContext();
  const db = ctx.firestore();

  await assertSucceeds(
    db.collection('users').doc('9988776655').set({
      id: 'SG-6655',
      mobileNumber: '9988776655',
      name: 'Abhay',
      depositBalance: 500,
      winningsBalance: 0,
      bonusBalance: 100,
      totalWonAmount: 0,
      totalLostAmount: 0,
      safeVaultBalance: 0,
      dailyDepositLimit: 0,
      lastUpdatedAt: Date.now(),
    }, { merge: true })
  );

  await assertSucceeds(
    db.collection('transactions').doc('DEP-12345').set({
      id: 'DEP-12345',
      userName: 'Abhay',
      userMobile: '9988776655',
      type: 'DEPOSIT',
      amount: 500,
      status: 'PENDING',
      timestamp: Date.now(),
    }, { merge: true })
  );

  // Refund update & new REF record
  await assertSucceeds(
    db.collection('transactions').doc('DEP-12345').set({
      status: 'REJECTED',
      remarks: '[REFUNDED] Deposit',
      agentRemark: 'REFUNDED (Deposit) | Verified',
    }, { merge: true })
  );
  await assertSucceeds(
    db.collection('transactions').doc('REF-99112').set({
      id: 'REF-99112',
      userName: 'Abhay',
      userMobile: '9988776655',
      type: 'ADMIN_CREDIT',
      amount: 500,
      status: 'APPROVED',
      paymentMethod: 'Refund (Deposit Wallet)',
      timestamp: Date.now(),
    }, { merge: true })
  );

  await assertSucceeds(
    db.collection('system').doc('adminConfig').set({
      merchantUpiId: 'abhi12015@fam',
      otpBackendProxyUrl: '',
      gmailWebhookUrl: '',
      btcLiveStreamUrl: '',
      gmailOtpLength: 6,
      gmailSmtpPort: 587,
      configUpdatedAt: Date.now(),
    }, { merge: true })
  );

  // Subsequent merge update on adminConfig (e.g. changing crashMode) also succeeds
  await assertSucceeds(
    db.collection('system').doc('adminConfig').set({
      crashMode: 'RIGGED_FIXED',
      fixedNextCrashValue: 2.5,
      configUpdatedAt: Date.now(),
    }, { merge: true })
  );

  await assertSucceeds(
    db.collection('games').doc('aviator_state').set({
      providerId: 'spribe',
      state: 'WAITING_BETS',
      multiplier: 1.0,
    }, { merge: true })
  );
});

test('Security denials: invalid balances, plaintext secrets, undeclared collections, deletes', async () => {
  const ctx = testEnv.unauthenticatedContext();
  const db = ctx.firestore();

  await assertFails(db.collection('unknown_collection').get());
  await assertFails(db.collection('system').get());
  await assertFails(db.collection('otp_challenges').get());
  await assertFails(db.collection('users').doc('invalid').set({ depositBalance: 100 }));
  await assertFails(db.collection('users').doc('9988776655').set({ depositBalance: -50 }));
  await assertFails(db.collection('transactions').doc('TXN-BAD').set({ amount: -10, status: 'APPROVED' }));
  await assertFails(db.collection('transactions').doc('TXN-BAD2').set({ amount: 100, status: 'HACKED' }));
  await assertFails(db.collection('system').doc('adminConfig').set({ emailApiKey: 'secret123' }));
  await assertFails(db.collection('users').doc('9988776655').delete());
  await assertFails(db.collection('transactions').doc('TXN-1001').delete());
});

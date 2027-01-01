package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.GameRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    val adminAppName = context.getString(R.string.admin_app_name)
    assertEquals("51CLUB", appName)
    assertEquals("51CLUB Admin", adminAppName)
  }

  @Test
  fun `verify 51CLUB is the sole launcher app without extra icons`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val launcherIntent = android.content.Intent(android.content.Intent.ACTION_MAIN).apply {
      addCategory(android.content.Intent.CATEGORY_LAUNCHER)
      `package` = context.packageName
    }
    val activities = context.packageManager.queryIntentActivities(launcherIntent, 0)
      .map { it.activityInfo.name }
    assertEquals(1, activities.size)
    assert(activities.single().endsWith("MainActivity"))
  }

  @Test
  fun `verify 51CLUB mode removes all mining banners and routes`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repository = GameRepository.getInstance(context)
    repository.setMiningOnlyMode(false)
    assertEquals(false, repository.isMiningOnlyMode.value)

    val banners = com.example.model.defaultHomeBanners()
    assert(banners.none { it.targetRoute == "CRYPTO_MINING_INVEST" || it.targetRoute == "CCTV_CAMERA" })
    assert(banners.none { it.title.contains("MINING", ignoreCase = true) || it.title.contains("ANGPT", ignoreCase = true) })
  }

  @Test
  fun `verify wallet balance starts at zero on login`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repository = GameRepository.getInstance(context)
    val loginResult = repository.loginWithMobile("9988776655", "Test Investor")

    assert(loginResult.isSuccess)
    val user = loginResult.getOrNull()
    assertNotNull(user)
    assertEquals(0.0, user!!.wallet.totalBalance, 0.001)
    assertEquals(0.0, user.wallet.depositBalance, 0.001)
    assertEquals(0.0, user.wallet.winningsBalance, 0.001)
  }

  @Test
  fun `verify daily plan withdrawal accrues daily profit without waiting for plan maturity`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repository = GameRepository.getInstance(context)
    val mobile = "9876500112"
    val loginRes = repository.loginWithMobile(mobile, "Daily Investor")
    assert(loginRes.isSuccess)
    repository.adminAdjustBalance(mobile, 10000.0, true, "DEPOSIT", "Test seed")

    val plan = com.example.model.DashboardPlanCatalog.buildPlans(16.0).first { it.durationDays == 60 }
    val investRes = repository.startCryptoInvestment(
      coin = com.example.model.CryptoCoin.BTC,
      amount = 6000.0,
      durationMonths = plan.durationMonthsRounded,
      isCompounded = plan.isCompounded,
      planName = plan.title,
      durationDays = plan.durationDays,
      overrideMonthlyReturnPct = 16.0
    )
    assert(investRes.isSuccess)

    val beforeWithdrawable = repository.currentUser.value?.wallet?.winningsBalance ?: 0.0
    val withdrawDailyRes = repository.withdrawAllEligibleDailyAccruals()
    assert(withdrawDailyRes.isSuccess)

    val batch = withdrawDailyRes.getOrNull()!!
    val expectedDaily = com.example.model.CryptoRoiCalculator.calculateDailyAccrual(
      principalInr = 6000.0,
      monthlyReturnPct = 16.0
    )
    assertEquals(1, batch.plansWithdrawnCount)
    assertEquals(expectedDaily, batch.totalAmountInr, 0.01)

    val afterWithdrawable = repository.currentUser.value?.wallet?.winningsBalance ?: 0.0
    assertEquals(beforeWithdrawable + expectedDaily, afterWithdrawable, 0.01)

    // Second claim on same calendar day is blocked
    val duplicateRes = repository.withdrawAllEligibleDailyAccruals()
    assert(duplicateRes.isFailure)
  }

  @Test
  fun `verify hourly daily profit auto credits every hour into withdrawable wallet`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repository = GameRepository.getInstance(context)
    val mobile = "9876500999"
    val loginRes = repository.loginWithMobile(mobile, "Hourly Investor")
    assert(loginRes.isSuccess)
    repository.adminAdjustBalance(mobile, 10000.0, true, "DEPOSIT", "Hourly seed")

    val investRes = repository.startCryptoInvestment(
      coin = com.example.model.CryptoCoin.BTC,
      amount = 7200.0,
      durationMonths = 2,
      isCompounded = false,
      planName = "60-Day Hourly Test",
      durationDays = 60,
      overrideMonthlyReturnPct = 16.0
    )
    assert(investRes.isSuccess)
    val pos = investRes.getOrNull()!!
    val startedAt = pos.startedAtMs
    val expectedHourly = com.example.model.CryptoRoiCalculator.calculateHourlyAccrual(7200.0, 16.0)
    val startWithdrawable = repository.currentUser.value?.wallet?.winningsBalance ?: 0.0

    // After 3 full hours, 3x hourly yield auto-credits to withdrawable balance
    val t3 = startedAt + (3L * com.example.model.CryptoRoiCalculator.MILLIS_PER_HOUR) + 120_000L
    val credit3Res = repository.processHourlyProfitAutoCredits(nowMs = t3)
    assert(credit3Res.isSuccess)
    val receipt3 = credit3Res.getOrNull()!!
    assertEquals(1, receipt3.plansCreditedCount)
    assertEquals(3, receipt3.hoursCreditedTotal)
    assertEquals(expectedHourly * 3.0, receipt3.totalAmountInr, 0.02)

    val midWithdrawable = repository.currentUser.value?.wallet?.winningsBalance ?: 0.0
    assertEquals(startWithdrawable + (expectedHourly * 3.0), midWithdrawable, 0.02)

    val hourlyHistoryAfter3 = repository.transactions.value.filter {
      it.userMobile == mobile && it.paymentMethod == "Hourly Auto-Profit"
    }
    assertEquals(3, hourlyHistoryAfter3.size)
    assert(hourlyHistoryAfter3.any { it.remarks.contains("Hour #1 Profit") })
    assert(hourlyHistoryAfter3.any { it.remarks.contains("Hour #2 Profit") })
    assert(hourlyHistoryAfter3.any { it.remarks.contains("Hour #3 Profit") })

    // Re-running immediately at same timestamp does NOT double-credit
    val noDupRes = repository.processHourlyProfitAutoCredits(nowMs = t3)
    assertEquals(0, noDupRes.getOrNull()!!.hoursCreditedTotal)

    // Advancing 1 more hour past anchor credits exactly 1 more hour and appends Hour #4 history
    val t4 = startedAt + (4L * com.example.model.CryptoRoiCalculator.MILLIS_PER_HOUR) + 5_000L
    val credit4Res = repository.processHourlyProfitAutoCredits(nowMs = t4)
    assertEquals(1, credit4Res.getOrNull()!!.hoursCreditedTotal)
    val endWithdrawable = repository.currentUser.value?.wallet?.winningsBalance ?: 0.0
    assertEquals(startWithdrawable + (expectedHourly * 4.0), endWithdrawable, 0.02)

    val hourlyHistoryAfter4 = repository.transactions.value.filter {
      it.userMobile == mobile && it.paymentMethod == "Hourly Auto-Profit"
    }
    assertEquals(4, hourlyHistoryAfter4.size)
    assert(hourlyHistoryAfter4.any { it.remarks.contains("Hour #4 Profit") })
  }

  @Test
  fun `verify admin can add update toggle delete and reset mining plan program`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repository = GameRepository.getInstance(context)

    repository.adminResetDefaultMiningPlans()
    val initialPlans = com.example.model.DashboardPlanCatalog.resolvePlans(
      monthlyReturnPct = repository.adminConfig.value.cryptoMonthlyReturnPct,
      customPlans = repository.adminConfig.value.customMiningPlans
    )
    assert(initialPlans.isNotEmpty())

    // Add a new custom plan
    val newPlan = com.example.model.DashboardInvestPlan(
      id = "custom_test_plan_75d",
      title = "VIP Custom 75D Rig",
      sectionLabel = "VIP • 75 Days",
      ribbonBadge = "★ 20% Custom",
      tier = com.example.model.InvestPlanTier.VIP,
      defaultCoin = com.example.model.CryptoCoin.BTC,
      priceInr = 12500.0,
      durationDays = 75,
      monthlyReturnPct = 20.0,
      isCompounded = true,
      rigPowerLabel = "650 GH/s Rig",
      hasFixedRate = true,
      isEnabled = true
    )
    val addRes = repository.adminSaveMiningPlan(newPlan)
    assert(addRes.isSuccess)
    assertEquals(initialPlans.size + 1, repository.adminConfig.value.customMiningPlans.size)

    // Update its price and monthly rate
    val updateRes = repository.adminSaveMiningPlan(newPlan.copy(priceInr = 15000.0, monthlyReturnPct = 22.0))
    assert(updateRes.isSuccess)
    val updated = repository.adminConfig.value.customMiningPlans.first { it.id == "custom_test_plan_75d" }
    assertEquals(15000.0, updated.priceInr, 0.01)
    assertEquals(22.0, updated.monthlyReturnPct, 0.01)

    // Toggle OFF
    val toggleRes = repository.adminToggleMiningPlanEnabled("custom_test_plan_75d", false)
    assert(toggleRes.isSuccess)
    assert(!repository.adminConfig.value.customMiningPlans.first { it.id == "custom_test_plan_75d" }.isEnabled)

    // Delete custom plan
    val deleteRes = repository.adminDeleteMiningPlan("custom_test_plan_75d")
    assert(deleteRes.isSuccess)
    assert(repository.adminConfig.value.customMiningPlans.none { it.id == "custom_test_plan_75d" })
  }

  @Test
  fun `verify e-NACH mandate validation e-Sign auto-debit pause cancel and 51CLUB isolation`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repository = GameRepository.getInstance(context)
    val mobile = "9876543210"
    assert(repository.loginWithMobile(mobile, "Mandate Investor").isSuccess)

    repository.updateENachAdminConfig(
      isENachMandateEnabled = true,
      requireManualENachApproval = false
    )

    // 1. Invalid IFSC and mismatched accounts are rejected
    val invalidIfscRes = repository.registerENachMandate(
      bankName = "HDFC Bank",
      accountNumber = "123456789012",
      confirmAccountNumber = "123456789012",
      ifscCode = "INVALID",
      accountHolderName = "Mandate Investor",
      maxAmountInr = 25000.0,
      frequency = com.example.model.ENachFrequency.MONTHLY,
      authMode = com.example.model.ENachAuthMode.NETBANKING
    )
    assert(invalidIfscRes.isFailure)

    val mismatchRes = repository.registerENachMandate(
      bankName = "HDFC Bank",
      accountNumber = "123456789012",
      confirmAccountNumber = "123456789099",
      ifscCode = "HDFC0001234",
      accountHolderName = "Mandate Investor",
      maxAmountInr = 25000.0,
      frequency = com.example.model.ENachFrequency.MONTHLY,
      authMode = com.example.model.ENachAuthMode.NETBANKING
    )
    assert(mismatchRes.isFailure)

    // 2. Valid registration starts as PENDING_ESIGN and activates via 6-digit OTP
    val regRes = repository.registerENachMandate(
      bankName = "State Bank of India",
      accountNumber = "301234567890",
      confirmAccountNumber = "301234567890",
      ifscCode = "sbin0001234",
      accountHolderName = "Mandate Investor",
      maxAmountInr = 10000.0,
      frequency = com.example.model.ENachFrequency.MONTHLY,
      authMode = com.example.model.ENachAuthMode.NETBANKING
    )
    assert(regRes.isSuccess)
    val pending = regRes.getOrNull()!!
    assertEquals(com.example.model.ENachMandateStatus.PENDING_ESIGN, pending.status)
    assertEquals("SBIN0001234", pending.ifscCode)
    assertEquals("•••• •••• 7890", pending.maskedAccountNumber)

    // Verify Admin manual approval works as expected
    val adminApproveRes = repository.adminUpdateENachMandateStatus(
      mandateId = pending.id,
      newStatus = com.example.model.ENachMandateStatus.ACTIVE,
      remarks = "Admin verified"
    )
    assert(adminApproveRes.isSuccess)

    val verifyRes = repository.verifyENachMandateESign(pending.id, "123456")
    assert(verifyRes.isSuccess)
    assertEquals(com.example.model.ENachMandateStatus.ACTIVE, verifyRes.getOrNull()!!.status)

    // 3. Auto-debit within max limit credits deposit balance and updates counters
    val startDeposit = repository.currentUser.value?.wallet?.depositBalance ?: 0.0
    val debitRes = repository.executeENachAutoDebitDeposit(pending.id, 1500.0, "Monthly SIP")
    assert(debitRes.isSuccess)
    val endDeposit = repository.currentUser.value?.wallet?.depositBalance ?: 0.0
    assertEquals(startDeposit + 1500.0, endDeposit, 0.01)

    val refreshed = repository.getUserENachMandates(mobile).first { it.id == pending.id }
    assertEquals(1, refreshed.totalDebitsCount)
    assertEquals(1500.0, refreshed.totalDebitedInr, 0.01)

    // Over-limit debit is rejected
    val overLimitRes = repository.executeENachAutoDebitDeposit(pending.id, 15000.0, "Over limit")
    assert(overLimitRes.isFailure)

    // 4. Pause / Resume / Cancel transitions
    val pauseRes = repository.toggleENachMandatePause(pending.id, pause = true)
    assert(pauseRes.isSuccess)
    assertEquals(com.example.model.ENachMandateStatus.PAUSED, pauseRes.getOrNull()!!.status)
    assert(repository.executeENachAutoDebitDeposit(pending.id, 500.0, "While paused").isFailure)

    val resumeRes = repository.toggleENachMandatePause(pending.id, pause = false)
    assert(resumeRes.isSuccess)
    assertEquals(com.example.model.ENachMandateStatus.ACTIVE, resumeRes.getOrNull()!!.status)

    val cancelRes = repository.cancelENachMandate(pending.id)
    assert(cancelRes.isSuccess)
    assertEquals(com.example.model.ENachMandateStatus.CANCELLED, cancelRes.getOrNull()!!.status)

    // 5. 51CLUB isolation remains intact
    repository.setMiningOnlyMode(false)
    assertEquals(false, repository.isMiningOnlyMode.value)
  }

  @Test
  fun `verify Aadhaar card e-Mandate Verhoeff validation masking and UIDAI OTP activation`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repository = GameRepository.getInstance(context)
    val mobile = "9876501122"
    assert(repository.loginWithMobile(mobile, "Aadhaar Investor").isSuccess)

    repository.updateENachAdminConfig(
      isENachMandateEnabled = true,
      requireManualENachApproval = false
    )

    // Construct a mathematically valid 12-digit Aadhaar (starts with 2-9 + Verhoeff check digit)
    val prefix11 = "45678912345"
    val checkDigit = com.example.model.ENachMandateCodec.computeVerhoeffCheckDigit(prefix11)
    val validAadhaar = "$prefix11$checkDigit"
    assert(com.example.model.ENachMandateCodec.isValidAadhaar(validAadhaar))
    assert(!com.example.model.ENachMandateCodec.isValidAadhaar("05678912345$checkDigit"))
    assert(!com.example.model.ENachMandateCodec.isValidAadhaar("${prefix11}${(checkDigit + 1) % 10}"))

    // 1. Reject registration with invalid Aadhaar checksum
    val badRes = repository.registerENachMandate(
      bankName = "HDFC Bank",
      accountNumber = "50100234567890",
      confirmAccountNumber = "50100234567890",
      ifscCode = "HDFC0001234",
      accountHolderName = "Aadhaar Investor",
      maxAmountInr = 25000.0,
      frequency = com.example.model.ENachFrequency.MONTHLY,
      authMode = com.example.model.ENachAuthMode.AADHAAR_ESIGN,
      aadhaarNumberOrVid = "${prefix11}${(checkDigit + 1) % 10}"
    )
    assert(badRes.isFailure)

    // 2. Register with valid Aadhaar -> stores ONLY masked Aadhaar (never raw 12 digits)
    val goodRes = repository.registerENachMandate(
      bankName = "HDFC Bank",
      accountNumber = "50100234567890",
      confirmAccountNumber = "50100234567890",
      ifscCode = "HDFC0001234",
      accountHolderName = "Aadhaar Investor",
      maxAmountInr = 25000.0,
      frequency = com.example.model.ENachFrequency.MONTHLY,
      authMode = com.example.model.ENachAuthMode.AADHAAR_ESIGN,
      aadhaarNumberOrVid = validAadhaar
    )
    assert(goodRes.isSuccess)
    val mandate = goodRes.getOrNull()!!
    assertEquals("XXXX XXXX ${validAadhaar.takeLast(4)}", mandate.aadhaarMasked)
    assert(mandate.eSignTxnRef.startsWith("UIDAI-"))

    // Verify serialized JSON never contains raw 12-digit Aadhaar
    val serialized = com.example.model.ENachMandateCodec.serialize(listOf(mandate))
    assert(!serialized.contains(validAadhaar))

    // 3. Complete UIDAI 6-digit e-Sign OTP and test Auto-Debit
    val otpRes = repository.verifyENachMandateESign(mandate.id, "654321")
    assert(otpRes.isSuccess)
    assertEquals(com.example.model.ENachMandateStatus.ACTIVE, otpRes.getOrNull()!!.status)

    val beforeDeposit = repository.currentUser.value?.wallet?.depositBalance ?: 0.0
    val debitRes = repository.executeENachAutoDebitDeposit(mandate.id, 2000.0, "Aadhaar SIP")
    assert(debitRes.isSuccess)
    val afterDeposit = repository.currentUser.value?.wallet?.depositBalance ?: 0.0
    assertEquals(beforeDeposit + 2000.0, afterDeposit, 0.01)
  }

  @Test
  fun `verify 51CLUB global maintenance and individual new game toggles`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repository = GameRepository.getInstance(context)

    repository.setAllGamesMaintenance(turnAllOff = true, message = "System Upgrade")
    val offCfg = repository.adminConfig.value
    assertEquals(true, offCfg.maintenanceMode)
    assertEquals("System Upgrade", offCfg.maintenanceMessage)
    assertEquals(false, offCfg.isAviatorEnabled)
    assertEquals(false, offCfg.isColorParityEnabled)
    assertEquals(false, offCfg.isLudoEnabled)
    assertEquals(false, offCfg.isDragonGemsEnabled)
    assertEquals(false, offCfg.isVortexEnabled)
    assertEquals(false, offCfg.isK3Enabled)
    assertEquals(false, offCfg.is5DEnabled)
    assertEquals(false, offCfg.isTrxWinEnabled)
    assertEquals(false, offCfg.isMotoRacingEnabled)

    repository.setAllGamesMaintenance(turnAllOff = false, message = "All Live")
    val onCfg = repository.adminConfig.value
    assertEquals(false, onCfg.maintenanceMode)
    assertEquals(true, onCfg.isAviatorEnabled)
    assertEquals(true, onCfg.isDragonGemsEnabled)
    assertEquals(true, onCfg.isVortexEnabled)
    assertEquals(true, onCfg.isK3Enabled)
    assertEquals(true, onCfg.is5DEnabled)
    assertEquals(true, onCfg.isTrxWinEnabled)
    assertEquals(true, onCfg.isMotoRacingEnabled)

    repository.toggleNewGame("dragonGems", false)
    repository.toggleNewGame("motoRacing", false)
    assertEquals(false, repository.adminConfig.value.isDragonGemsEnabled)
    assertEquals(false, repository.adminConfig.value.isMotoRacingEnabled)
    repository.toggleNewGame("dragonGems", true)
    repository.toggleNewGame("motoRacing", true)
    assertEquals(true, repository.adminConfig.value.isDragonGemsEnabled)
    assertEquals(true, repository.adminConfig.value.isMotoRacingEnabled)
  }

  @Test
  fun `verify 51CLUB admin outcome controls broadcast and PIN update`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repository = GameRepository.getInstance(context)

    repository.setDragonGemsControl("PLAYER_WIN")
    repository.setVortexControl("FAIR")
    repository.setK3Control("PLAYER_WIN")
    repository.set5DControl("HOUSE_WIN")
    repository.setTrxWinControl("PLAYER_WIN")
    repository.setMotoRacingControl("FAIR")

    val cfg = repository.adminConfig.value
    assertEquals("PLAYER_WIN", cfg.dragonGemsOutcomeMode)
    assertEquals(true, cfg.dragonGemsPlayerWins)
    assertEquals("FAIR", cfg.vortexOutcomeMode)
    assertEquals(false, cfg.vortexPlayerWins)
    assertEquals("PLAYER_WIN", cfg.k3OutcomeMode)
    assertEquals(true, cfg.k3PlayerWins)
    assertEquals("HOUSE_WIN", cfg.fiveDOutcomeMode)
    assertEquals(false, cfg.fiveDPlayerWins)
    assertEquals("PLAYER_WIN", cfg.trxWinOutcomeMode)
    assertEquals(true, cfg.trxWinPlayerWins)
    assertEquals("FAIR", cfg.motoRacingOutcomeMode)

    repository.setAllNewGamesOutcomeMode("HOUSE_WIN")
    val bulkCfg = repository.adminConfig.value
    assertEquals("HOUSE_WIN", bulkCfg.dragonGemsOutcomeMode)
    assertEquals("HOUSE_WIN", bulkCfg.vortexOutcomeMode)
    assertEquals("HOUSE_WIN", bulkCfg.k3OutcomeMode)
    assertEquals("HOUSE_WIN", bulkCfg.fiveDOutcomeMode)
    assertEquals("HOUSE_WIN", bulkCfg.trxWinOutcomeMode)
    assertEquals("HOUSE_WIN", bulkCfg.motoRacingOutcomeMode)

    repository.setAviatorPlayerWins(true)
    assertEquals(true, repository.adminConfig.value.aviatorPlayerWins)
    assertEquals("PLAYER_WIN", repository.adminConfig.value.aviatorOutcomeMode)
    repository.setAviatorPlayerWins(false)
    assertEquals(false, repository.adminConfig.value.aviatorPlayerWins)
    assertEquals("HOUSE_WIN", repository.adminConfig.value.aviatorOutcomeMode)

    repository.forceCrashAviatorNow()

    repository.setColorParityPlayerWins(true)
    assertEquals(true, repository.adminConfig.value.colorParityPlayerWins)
    repository.setColorParityPlayerWins(false)
    assertEquals(false, repository.adminConfig.value.colorParityPlayerWins)

    repository.setLudoPlayerWins(true)
    assertEquals(true, repository.adminConfig.value.ludoPlayerWins)
    repository.setLudoPlayerWins(false)
    assertEquals(false, repository.adminConfig.value.ludoPlayerWins)

    repository.updateSystemBroadcast("51CLUB VIP", "Mega Tournament Live", true)
    assertEquals("51CLUB VIP", repository.adminConfig.value.broadcast.title)
    assertEquals("Mega Tournament Live", repository.adminConfig.value.broadcast.message)
    assertEquals(true, repository.adminConfig.value.broadcast.isEnabled)

    assertEquals(false, repository.resetAdminPin("12a4"))
    assertEquals(true, repository.resetAdminPin("9999"))
    assertEquals(true, repository.verifyAdminPin("9999"))
    assertEquals(false, repository.verifyAdminPin("8888"))
    assertEquals(true, repository.resetAdminPin("8888"))
    assertEquals(true, repository.verifyAdminPin("8888"))
  }

  @Test
  fun `verify explicit color and bigSmall overrides beat playerWins and reset only on settled bet`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repository = GameRepository.getInstance(context)
    val mobile = "9876502233"
    assert(repository.loginWithMobile(mobile, "Parity Tester").isSuccess)
    repository.adminAdjustBalance(mobile, 5000.0, true, "DEPOSIT", "Seed")
    repository.setAdminMonitorMode(false)

    // 1. Even with colorParityPlayerWins = true, explicit number override wins
    repository.setColorParityPlayerWins(true)
    repository.setColorPredictionOverride(com.example.model.ParityColor.VIOLET, 5)
    assert(repository.playColorBet(com.example.model.ParityColor.RED, null, 100.0))
    repository.resolveParityRound()
    assertEquals(5, repository.parityHistory.value.first().winningNumber)
    // One-time override cleared after settling player's active bet
    assertEquals(null, repository.adminConfig.value.colorPredictionOverride)
    assertEquals(null, repository.adminConfig.value.colorPredictionNumberOverride)

    // 2. Explicit BigSmall SMALL override beats bigSmallPlayerWins = true when player bet BIG
    repository.setBigSmallPlayerWins(true)
    repository.setBigSmallOverride(com.example.model.BigSmallChoice.SMALL, 2)
    assert(repository.placeBigSmallBet("BIG", 100.0))
    repository.resolveBigSmallRound()
    assertEquals(2, repository.bigSmallHistory.value.first().winningNumber)
    assertEquals(com.example.model.BigSmallChoice.SMALL, repository.bigSmallHistory.value.first().choice)
    assertEquals(null, repository.adminConfig.value.bigSmallOverride)
    assertEquals(null, repository.adminConfig.value.bigSmallNumberOverride)
  }

  @Test
  fun `verify setAllGamesOutcomeMode updates all 46 games and autoKillPlayer`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repository = GameRepository.getInstance(context)

    repository.setAllGamesOutcomeMode("FAIR")
    val fairCfg = repository.adminConfig.value
    assertEquals(false, fairCfg.autoKillPlayer)
    assertEquals("AUTO", fairCfg.aviatorOutcomeMode)
    assertEquals(false, fairCfg.aviatorPlayerWins)
    assertEquals("FAIR", fairCfg.colorParityOutcomeMode)
    assertEquals("FAIR", fairCfg.spinOutcomeMode)
    assertEquals("FAIR", fairCfg.teenPattiMode.name)
    assertEquals("FAIR", fairCfg.dragonTigerOutcomeMode)
    assertEquals("FAIR", fairCfg.carRacingOutcomeMode)
    assertEquals("FAIR", fairCfg.cricketOutcomeMode)
    assertEquals("FAIR", fairCfg.bigSmallOutcomeMode)
    assertEquals("FAIR", fairCfg.ludoRigMode.name)
    assertEquals("FAIR", fairCfg.fruitsOutcomeMode)
    assertEquals("FAIR", fairCfg.eagleRigMode)
    assertEquals("FAIR", fairCfg.chickenRoadOutcomeMode)
    assertEquals("FAIR", fairCfg.minesRigMode)
    assertEquals("FAIR", fairCfg.balloonOutcomeMode)
    assertEquals("FAIR", fairCfg.fortuneCatchOutcomeMode)
    assertEquals("FAIR", fairCfg.rollxSpinOutcomeMode)
    assertEquals("FAIR", fairCfg.multiHot5Mode)
    assertEquals("FAIR", fairCfg.mineIslandOutcomeMode)
    assertEquals("FAIR", fairCfg.liveCasinoOutcomeMode)
    assertEquals("FAIR", fairCfg.dragonGemsOutcomeMode)
    assertEquals("FAIR", fairCfg.vortexOutcomeMode)
    assertEquals("FAIR", fairCfg.k3OutcomeMode)
    assertEquals("FAIR", fairCfg.fiveDOutcomeMode)
    assertEquals("FAIR", fairCfg.trxWinOutcomeMode)
    assertEquals("FAIR", fairCfg.motoRacingOutcomeMode)
    assertEquals("FAIR", fairCfg.hotCricketOutcomeMode)
    assertEquals("FAIR", fairCfg.surferSharkOutcomeMode)

    repository.setAllGamesOutcomeMode("PLAYER_WIN")
    val winCfg = repository.adminConfig.value
    assertEquals(false, winCfg.autoKillPlayer)
    assertEquals("PLAYER_WIN", winCfg.aviatorOutcomeMode)
    assertEquals(true, winCfg.aviatorPlayerWins)
    assertEquals("PLAYER_WIN", winCfg.colorParityOutcomeMode)
    assertEquals(true, winCfg.colorParityPlayerWins)
    assertEquals("PLAYER_WIN", winCfg.spinOutcomeMode)
    assertEquals(true, winCfg.spinPlayerWins)
    assertEquals("PLAYER_WIN", winCfg.chickenRoadOutcomeMode)
    assertEquals(true, winCfg.chickenRoadPlayerWins)
    assertEquals("PLAYER_WIN", winCfg.mineIslandOutcomeMode)
    assertEquals(true, winCfg.mineIslandPlayerWins)
    assertEquals("PLAYER_WIN", winCfg.k3OutcomeMode)
    assertEquals("PLAYER_WIN", winCfg.motoRacingOutcomeMode)

    repository.setAllGamesOutcomeMode("HOUSE_WIN")
    val houseCfg = repository.adminConfig.value
    assertEquals(true, houseCfg.autoKillPlayer)
    assertEquals("HOUSE_WIN", houseCfg.aviatorOutcomeMode)
    assertEquals(false, houseCfg.aviatorPlayerWins)
    assertEquals("HOUSE_WIN", houseCfg.colorParityOutcomeMode)
    assertEquals(false, houseCfg.colorParityPlayerWins)
    assertEquals("HOUSE_WIN", houseCfg.dragonTigerOutcomeMode)
    assertEquals("HOUSE_WIN", houseCfg.carRacingOutcomeMode)
    assertEquals("HOUSE_WIN", houseCfg.cricketOutcomeMode)
    assertEquals("HOUSE_WIN", houseCfg.fortuneCatchOutcomeMode)
    assertEquals("HOUSE_WIN", houseCfg.rollxSpinOutcomeMode)
    assertEquals("HOUSE_WIN", houseCfg.dragonGemsOutcomeMode)
  }

  @Test
  fun `verify admin game controls persist in SharedPreferences and toggle aliases work`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val instanceField = GameRepository::class.java.getDeclaredField("instance")
    instanceField.isAccessible = true
    instanceField.set(null, null)

    val repository = GameRepository.getInstance(context)

    repository.setAllGamesOutcomeMode("FAIR")
    repository.toggleNewGame("k3", false)
    repository.toggleNewGame("cricketBetting", false)
    repository.toggleNewGame("5d", false)
    repository.toggleNewGame("trx", false)
    repository.setColorParityOutcomeMode("PLAYER_WIN")
    repository.setMineIslandOutcomeMode("PLAYER_WIN")

    val prefs = context.getSharedPreferences("ganesh_games_pref", Context.MODE_PRIVATE)
    val savedJson = prefs.getString("admin_game_controls_json", null)
    assertNotNull(savedJson)

    val json = org.json.JSONObject(savedJson!!)
    assertEquals(false, json.getBoolean("autoKillPlayer"))
    assertEquals("AUTO", json.getString("aviatorOutcomeMode"))
    assertEquals("PLAYER_WIN", json.getString("colorParityOutcomeMode"))
    assertEquals("PLAYER_WIN", json.getString("mineIslandOutcomeMode"))
    assertEquals(false, json.getBoolean("isK3Enabled"))
    assertEquals(false, json.getBoolean("isCricketBettingEnabled"))
    assertEquals(false, json.getBoolean("is5DEnabled"))
    assertEquals(false, json.getBoolean("isTrxWinEnabled"))

    // Reset in-memory singleton field via reflection and re-instantiate to test cold start restore
    instanceField.set(null, null)

    val reloadedRepo = GameRepository.getInstance(context)
    val restored = reloadedRepo.adminConfig.value
    assertEquals(false, restored.autoKillPlayer)
    assertEquals("AUTO", restored.aviatorOutcomeMode)
    assertEquals("PLAYER_WIN", restored.colorParityOutcomeMode)
    assertEquals("PLAYER_WIN", restored.mineIslandOutcomeMode)
    assertEquals(false, restored.isK3Enabled)
    assertEquals(false, restored.isCricketBettingEnabled)
    assertEquals(false, restored.is5DEnabled)
    assertEquals(false, restored.isTrxWinEnabled)

    // Restore defaults cleanly
    reloadedRepo.setAllGamesMaintenance(turnAllOff = false, message = "Live")
  }

  @Test
  fun `verify 3-way outcome controls govern spin fortune rollx parity and bigSmall`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repository = GameRepository.getInstance(context)
    val mobile = "9876503344"
    assert(repository.loginWithMobile(mobile, "Outcome Tester").isSuccess)
    repository.adminAdjustBalance(mobile, 20000.0, true, "DEPOSIT", "Seed")
    repository.setAdminMonitorMode(false)

    // Spin Wheel PLAYER_WIN vs HOUSE_WIN
    repository.setSpinOutcomeMode("PLAYER_WIN")
    var spinWinPayout = -1.0
    assert(repository.playSpinWheel(100.0) { _, payout -> spinWinPayout = payout })
    assert(spinWinPayout > 0.0)

    repository.setSpinOutcomeMode("HOUSE_WIN")
    var spinLossPayout = -1.0
    assert(repository.playSpinWheel(100.0) { _, payout -> spinLossPayout = payout })
    assertEquals(0.0, spinLossPayout, 0.001)

    // Fortune Catch PLAYER_WIN vs HOUSE_WIN
    repository.setFortuneCatchOutcomeMode("PLAYER_WIN")
    var fortuneWinPayout = -1.0
    assert(repository.playFortuneCatch(100.0) { _, payout -> fortuneWinPayout = payout })
    assert(fortuneWinPayout > 0.0)

    repository.setFortuneCatchOutcomeMode("HOUSE_WIN")
    var fortuneLossPayout = -1.0
    assert(repository.playFortuneCatch(100.0) { _, payout -> fortuneLossPayout = payout })
    assertEquals(0.0, fortuneLossPayout, 0.001)

    // RollX Spin PLAYER_WIN vs HOUSE_WIN
    repository.setRollxSpinOutcomeMode("PLAYER_WIN")
    var rollxWinPayout = -1.0
    assert(repository.playRollxSpin(100.0) { _, payout -> rollxWinPayout = payout })
    assert(rollxWinPayout > 0.0)

    repository.setRollxSpinOutcomeMode("HOUSE_WIN")
    var rollxLossPayout = -1.0
    assert(repository.playRollxSpin(100.0) { _, payout -> rollxLossPayout = payout })
    assertEquals(0.0, rollxLossPayout, 0.001)

    // Color Parity PLAYER_WIN honors bet, HOUSE_WIN defeats bet
    repository.setColorParityOutcomeMode("PLAYER_WIN")
    assert(repository.playColorBet(com.example.model.ParityColor.GREEN, null, 100.0))
    repository.resolveParityRound()
    val greenWinNum = repository.parityHistory.value.first().winningNumber
    assert(greenWinNum in listOf(1, 3, 5, 7, 9))

    repository.setColorParityOutcomeMode("HOUSE_WIN")
    assert(repository.playColorBet(com.example.model.ParityColor.GREEN, null, 100.0))
    repository.resolveParityRound()
    val greenLossNum = repository.parityHistory.value.first().winningNumber
    assert(greenLossNum !in listOf(1, 3, 5, 7, 9))

    // BigSmall PLAYER_WIN vs HOUSE_WIN
    repository.setBigSmallOutcomeMode("PLAYER_WIN")
    assert(repository.placeBigSmallBet("BIG", 100.0))
    repository.resolveBigSmallRound()
    assertEquals(com.example.model.BigSmallChoice.BIG, repository.bigSmallHistory.value.first().choice)

    repository.setBigSmallOutcomeMode("HOUSE_WIN")
    assert(repository.placeBigSmallBet("BIG", 100.0))
    repository.resolveBigSmallRound()
    assertEquals(com.example.model.BigSmallChoice.SMALL, repository.bigSmallHistory.value.first().choice)
  }

  @Test
  fun `verify all 7 languages localize and persist across repository reload`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val instanceField = GameRepository::class.java.getDeclaredField("instance")
    instanceField.isAccessible = true

    val languages = com.example.util.AppLanguage.entries
    assertEquals(7, languages.size)
    assertEquals(listOf("en", "hi", "mr", "gu", "ta", "kn", "te"), languages.map { it.code })

    val labels = mutableSetOf<String>()
    languages.forEach { lang ->
      val localized = com.example.util.AppLocalizer.forCode(lang.code)
      assert(localized.tabDeposit.isNotBlank())
      assert(localized.depositStatement.isNotBlank())
      assert(localized.screenshotLabel.isNotBlank())
      labels.add(localized.tabDeposit)
    }
    assertEquals(7, labels.size)

    instanceField.set(null, null)
    val repo = GameRepository.getInstance(context)
    languages.forEach { lang ->
      repo.setAppLanguage(lang.code)
      assertEquals(lang.code, repo.appLanguage.value)
    }

    // Verify Marathi persists across cold reload
    repo.setAppLanguage("mr")
    instanceField.set(null, null)
    val reloaded = GameRepository.getInstance(context)
    assertEquals("mr", reloaded.appLanguage.value)
    reloaded.setAppLanguage("en")
  }

  @Test
  fun `verify deposit screenshot remark and agent remark persist across reload`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val instanceField = GameRepository::class.java.getDeclaredField("instance")
    instanceField.isAccessible = true
    instanceField.set(null, null)

    val repo = GameRepository.getInstance(context)
    val mobile = "9876504455"
    assert(repo.loginWithMobile(mobile, "Screenshot Tester").isSuccess)

    // 1. Create deposit without screenshot first, with custom user remark
    val ok = repo.depositViaGateway(
      amount = 2000.0,
      utrNumber = "512345678901",
      paymentMethod = "UPI (BharatPe Gateway)",
      receiptImageBase64 = "",
      userRemark = "Paid from PhonePe"
    )
    assert(ok)

    val pendingTxn = repo.transactions.value.first { it.utrNumber == "512345678901" }
    assert(pendingTxn.remarks.contains("Paid from PhonePe"))
    assertEquals("Awaiting Admin Verification", pendingTxn.agentRemark)
    assertEquals("", pendingTxn.receiptImageBase64)

    // 2. Attach screenshot later from Deposit Statement
    val sampleBase64 = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="
    assert(repo.attachDepositScreenshot(pendingTxn.id, sampleBase64, "Updated Receipt"))

    // 3. Admin approves with custom Agent Remark
    repo.approveTransaction(pendingTxn.id, agentRemark = "Verified via Bank Statement")

    val updatedTxn = repo.transactions.value.first { it.id == pendingTxn.id }
    assertEquals(sampleBase64, updatedTxn.receiptImageBase64)
    assertEquals("Verified via Bank Statement", updatedTxn.agentRemark)
    assertEquals(com.example.model.TransactionStatus.APPROVED, updatedTxn.status)

    // 4. Cold reload preserves receipt screenshot and agent remark
    instanceField.set(null, null)
    val reloaded = GameRepository.getInstance(context)
    val restoredTxn = reloaded.transactions.value.first { it.id == pendingTxn.id }
    assertEquals(sampleBase64, restoredTxn.receiptImageBase64)
    assertEquals("Verified via Bank Statement", restoredTxn.agentRemark)
  }

  @Test
  fun `verify firebase ai receipt evaluator classifies authentic, fake, mismatch, and pending receipts`() {
    val req = com.example.util.PaymentVerificationRequest(
      expectedAmount = 1000.0,
      expectedUtr = "431289123456",
      expectedUpiId = "merchant@upi",
      hasScreenshotBitmap = true
    )

    val authenticJson = """
      {
        "isAuthenticPaymentScreenshot": true,
        "paymentStatus": "SUCCESS",
        "detectedAmountInr": 1000.0,
        "detectedUtr": "431289123456",
        "receiverUpiOrName": "merchant@upi",
        "paymentApp": "PhonePe",
        "confidenceScore": 96,
        "reason": "Genuine PhonePe completed receipt matching ₹1000 and UTR."
      }
    """.trimIndent()
    val validRes = com.example.util.FirebaseAiPaymentVerificationService.evaluateAiReceiptJson(authenticJson, req)
    assertEquals(com.example.util.VerificationStatus.AI_VERIFIED_AUTHENTIC, validRes.status)
    assertEquals("431289123456", validRes.detectedUtr)
    assertEquals("PhonePe", validRes.detectedAppName)
    assertEquals(true, validRes.isAuthentic)
    assertEquals(true, validRes.hasPaidKeywords)

    val wrongAmountJson = """
      {
        "isAuthenticPaymentScreenshot": true,
        "paymentStatus": "SUCCESS",
        "detectedAmountInr": 500.0,
        "detectedUtr": "431289123456",
        "receiverUpiOrName": "merchant@upi",
        "paymentApp": "Google Pay",
        "confidenceScore": 92,
        "reason": "Amount mismatch."
      }
    """.trimIndent()
    val wrongAmountRes = com.example.util.FirebaseAiPaymentVerificationService.evaluateAiReceiptJson(wrongAmountJson, req)
    assertEquals(com.example.util.VerificationStatus.FAKE_OR_MISMATCH, wrongAmountRes.status)

    val fakeJson = """
      {
        "isAuthenticPaymentScreenshot": false,
        "paymentStatus": "SUCCESS",
        "detectedAmountInr": 1000.0,
        "detectedUtr": "431289123456",
        "receiverUpiOrName": "merchant@upi",
        "paymentApp": "Paytm",
        "confidenceScore": 20,
        "reason": "Tampered font detected."
      }
    """.trimIndent()
    val fakeRes = com.example.util.FirebaseAiPaymentVerificationService.evaluateAiReceiptJson(fakeJson, req)
    assertEquals(com.example.util.VerificationStatus.FAKE_OR_MISMATCH, fakeRes.status)

    val lowConfidenceJson = """
      {
        "isAuthenticPaymentScreenshot": true,
        "paymentStatus": "SUCCESS",
        "detectedAmountInr": 1000.0,
        "detectedUtr": "431289123456",
        "receiverUpiOrName": "merchant@upi",
        "paymentApp": "BHIM",
        "confidenceScore": 60,
        "reason": "Slightly blurry screenshot."
      }
    """.trimIndent()
    val lowConfRes = com.example.util.FirebaseAiPaymentVerificationService.evaluateAiReceiptJson(lowConfidenceJson, req)
    assertEquals(com.example.util.VerificationStatus.NEEDS_ADMIN_REVIEW, lowConfRes.status)
  }

  @Test
  fun `verify ai auto-approve deposit credits balance immediately and prevents duplicate utr`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val instanceField = GameRepository::class.java.getDeclaredField("instance")
    instanceField.isAccessible = true
    instanceField.set(null, null)

    val repo = GameRepository.getInstance(context)
    val phone = "9876501122"
    assert(repo.loginWithMobile(phone, "AI Tester").isSuccess)
    val initialDepositBal = repo.currentUser.value?.wallet?.depositBalance ?: 0.0

    val firstResult = repo.depositAndAutoApproveByAi(
      amount = 1000.0,
      utrNumber = "512345678901",
      paymentMethod = "UPI (PhonePe)",
      receiptImageBase64 = "ZmFrZUJhc2U2NFByb29m",
      userRemark = "AI test deposit",
      aiAppName = "PhonePe",
      aiConfidence = 96
    )
    assertEquals(true, firstResult.isSuccess)
    val approvedTxn = firstResult.getOrNull()!!
    assertEquals(com.example.model.TransactionStatus.APPROVED, approvedTxn.status)
    assertEquals(initialDepositBal + 1000.0, repo.currentUser.value?.wallet?.depositBalance ?: 0.0, 0.01)

    val dupResult = repo.depositAndAutoApproveByAi(
      amount = 1000.0,
      utrNumber = "512345678901",
      paymentMethod = "UPI (PhonePe)",
      receiptImageBase64 = "ZmFrZUJhc2U2NFByb29m"
    )
    assertEquals(true, dupResult.isFailure)

    // Promote an existing PENDING deposit via AI verification
    val pendingOk = repo.depositViaGateway(
      amount = 500.0,
      utrNumber = "612345678902",
      paymentMethod = "UPI (BharatPe Gateway)",
      receiptImageBase64 = ""
    )
    assertEquals(true, pendingOk)
    val pendingTxn = repo.transactions.value.first { it.utrNumber == "612345678902" }
    val promoteRes = repo.aiVerifyAndAutoApproveExistingDeposit(
      txnId = pendingTxn.id,
      receiptImageBase64 = "ZmFrZUJhc2U2NFByb29m",
      aiAppName = "Google Pay",
      aiConfidence = 94
    )
    assertEquals(true, promoteRes.isSuccess)
    assertEquals(com.example.model.TransactionStatus.APPROVED, promoteRes.getOrNull()?.status)
    assertEquals(initialDepositBal + 1500.0, repo.currentUser.value?.wallet?.depositBalance ?: 0.0, 0.01)
  }

  @Test
  fun `verify forgot password lookup ownership verification reset and login with new password`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val instanceField = GameRepository::class.java.getDeclaredField("instance")
    instanceField.isAccessible = true
    instanceField.set(null, null)

    val repo = GameRepository.getInstance(context)
    val mobile = "9876507788"
    val regRes = repo.registerUser(
      name = "Rohan Sharma",
      mobile = mobile,
      pin = "OldPin@1",
      email = "rohan.test@gmail.com"
    )
    assertEquals(true, regRes.isSuccess)
    val user = regRes.getOrNull()!!
    val originalGameId = user.id

    // 1. Lookup account for password reset
    var lookupInfo: GameRepository.ForgotPasswordAccountInfo? = null
    repo.lookupAccountForPasswordReset(mobile) { res ->
      assertEquals(true, res.isSuccess)
      lookupInfo = res.getOrNull()
    }
    assertEquals(originalGameId, lookupInfo?.gameId)

    // 2. Ownership verification rejects wrong input, accepts Name / Email / Game ID
    assertEquals(true, repo.verifyAccountOwnershipForReset(mobile, "Wrong Name").isFailure)
    assertEquals(true, repo.verifyAccountOwnershipForReset(mobile, "rohan sharma").isSuccess)
    assertEquals(true, repo.verifyAccountOwnershipForReset(mobile, "rohan.test@gmail.com").isSuccess)
    assertEquals(true, repo.verifyAccountOwnershipForReset(mobile, originalGameId).isSuccess)

    // 3. Reset password -> updates PIN, preserves Game ID, persists across reload
    val resetRes = repo.resetUserPassword(mobile, "NewPass@99")
    assertEquals(true, resetRes.isSuccess)
    assertEquals("NewPass@99", resetRes.getOrNull()?.securityPin)

    repo.logout()
    assertEquals(true, repo.loginWithCredentials(mobile, "OldPin@1").isFailure)
    val loginNewRes = repo.loginWithCredentials(mobile, "NewPass@99")
    assertEquals(true, loginNewRes.isSuccess)
    assertEquals(originalGameId, loginNewRes.getOrNull()?.id)

    // 4. Logged-in user can change password
    assertEquals(true, repo.changeLoggedInUserPassword("WrongOld", "NextPass@2").isFailure)
    assertEquals(true, repo.changeLoggedInUserPassword("NewPass@99", "NextPass@2").isSuccess)

    instanceField.set(null, null)
    val reloaded = GameRepository.getInstance(context)
    assertEquals(true, reloaded.loginWithCredentials(mobile, "NextPass@2").isSuccess)
  }

  @Test
  fun `verify otp config defaults proxy fallback and sms otp login`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val instanceField = GameRepository::class.java.getDeclaredField("instance")
    instanceField.isAccessible = true
    instanceField.set(null, null)

    val repo = GameRepository.getInstance(context)

    // 1. Default OTP switches should be enabled while keeping Password login optional
    assertEquals(true, repo.adminConfig.value.isWhatsAppOtpEnabled)
    assertEquals(true, repo.adminConfig.value.isGmailOtpEnabled)
    assertEquals(false, repo.adminConfig.value.requireWhatsAppOtpOnLogin)
    assertEquals(false, repo.adminConfig.value.requireGmailOtpOnLogin)

    // 2. Proxy URL resolves from gmailWebhookUrl fallback and prefers otpBackendProxyUrl
    repo.updateOtpBackendProxyUrl("")
    repo.updateGmailAlertSettings(
      isEnabled = true,
      adminGmail = "admin.test@gmail.com",
      sendToPlayer = true,
      sendToAdmin = true,
      webhookUrl = "https://script.google.com/macros/s/fallback-proxy/exec"
    )
    assertEquals("https://script.google.com/macros/s/fallback-proxy/exec", repo.resolvedOtpProxyUrl())
    assertEquals(true, repo.isWhatsAppAutoApiConfigured())

    repo.updateOtpBackendProxyUrl("https://script.google.com/macros/s/primary-otp/exec")
    assertEquals("https://script.google.com/macros/s/primary-otp/exec", repo.resolvedOtpProxyUrl())

    // 3. completeSmsOtpLogin logs into existing account preserving Game ID & balance
    val existingMobile = "9876543219"
    val regRes = repo.registerUser(
      name = "Amit Verma",
      mobile = existingMobile,
      pin = "Secret@1"
    )
    assertEquals(true, regRes.isSuccess)
    val registered = regRes.getOrNull()!!
    val originalId = registered.id
    val originalBalance = registered.wallet.totalBalance

    repo.logout()
    val smsExistingRes = repo.completeSmsOtpLogin(existingMobile)
    assertEquals(true, smsExistingRes.isSuccess)
    assertEquals(originalId, smsExistingRes.getOrNull()?.id)
    assertEquals(originalBalance, smsExistingRes.getOrNull()?.wallet?.totalBalance ?: 0.0, 0.01)

    // Persists active session across reload
    instanceField.set(null, null)
    val reloaded = GameRepository.getInstance(context)
    assertEquals(existingMobile, reloaded.currentUser.value?.mobileNumber)
    assertEquals(originalId, reloaded.currentUser.value?.id)

    // 4. Frozen account is rejected during SMS OTP login
    reloaded.freezeUserAccount(originalId, "Suspicious activity")
    reloaded.logout()
    val frozenRes = reloaded.completeSmsOtpLogin(existingMobile)
    assertEquals(true, frozenRes.isFailure)

    // 5. New valid mobile number auto-creates an account on SMS OTP login
    val freshRes = reloaded.completeSmsOtpLogin("+91 9811223344")
    assertEquals(true, freshRes.isSuccess)
    assertEquals("9811223344", freshRes.getOrNull()?.mobileNumber)
  }

  @Test
  fun `verify 51club mining isolation and storage cache optimization`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val instanceField = GameRepository::class.java.getDeclaredField("instance")
    instanceField.isAccessible = true
    instanceField.set(null, null)

    val repo = GameRepository.getInstance(context)
    val mobile = "9876508899"
    assertEquals(true, repo.registerUser(name = "Storage Tester", mobile = mobile, pin = "Pass@123").isSuccess)
    repo.adminAdjustBalance(mobile, 1500.0, true, "DEPOSIT", "Seed")

    // Seed mixed 51CLUB + Mining transactions plus large receipt strings
    val hugeReceipt = "A".repeat(4096)
    repo.addTransaction(
      com.example.model.TransactionRecord(
        id = "MNG-9911",
        userName = "ANGPT VIP Investor",
        userMobile = mobile,
        type = com.example.model.TransactionType.DEPOSIT,
        amount = 5000.0,
        status = com.example.model.TransactionStatus.APPROVED,
        paymentMethod = "ANGPT Mining Plan",
        remarks = "Bitcoin Rig Activation"
      )
    )
    for (i in 1..12) {
      repo.addTransaction(
        com.example.model.TransactionRecord(
          id = "DEP-51C-$i",
          userName = "Storage Tester",
          userMobile = mobile,
          type = com.example.model.TransactionType.DEPOSIT,
          amount = 500.0,
          status = com.example.model.TransactionStatus.APPROVED,
          paymentMethod = "UPI AutoPay",
          receiptImageBase64 = hugeReceipt
        )
      )
    }

    // Switching into 51CLUB mode removes Mining/ANGPT transactions immediately
    repo.setMiningOnlyMode(false)
    assertEquals(false, repo.transactions.value.any { repo.isMiningTransaction(it) })
    assertEquals(true, repo.transactions.value.any { it.id == "DEP-51C-12" })

    // Create dummy cached files inside cacheDir to verify clearAppStorageCache removes them safely
    val stmtDir = java.io.File(context.cacheDir, "statements").apply { mkdirs() }
    val dummyPdf = java.io.File(stmtDir, "old_statement.pdf").apply { writeBytes(ByteArray(8192) { 1 }) }
    assertEquals(true, dummyPdf.exists())

    val balanceBefore = repo.currentUser.value?.wallet?.totalBalance ?: 0.0
    repo.clearAppStorageCache()

    assertEquals(false, dummyPdf.exists())
    assertEquals(mobile, repo.currentUser.value?.mobileNumber)
    assertEquals(balanceBefore, repo.currentUser.value?.wallet?.totalBalance ?: 0.0, 0.01)

    // Verify local receipt Base64 persistence cap and avatar catalog branding
    val prefs = context.getSharedPreferences("ganesh_games_pref", Context.MODE_PRIVATE)
    val savedArr = org.json.JSONArray(prefs.getString("transactions_json", "[]") ?: "[]")
    var storedReceipts = 0
    for (i in 0 until savedArr.length()) {
      if (savedArr.getJSONObject(i).optString("receiptImageBase64").isNotBlank()) {
        storedReceipts++
      }
    }
    assertEquals(true, storedReceipts <= 3)
    assertEquals(
      false,
      com.example.ui.components.ProfileAvatarCatalog.presets.any {
        it.title.contains("ANGPT", ignoreCase = true) || it.id.contains("angpt", ignoreCase = true)
      }
    )
  }

  @Test
  fun aviatorProvidersShowDistinctResultsAndIndependentStates() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GameRepository.getInstance(context)

    val distinctTopMultipliers = mutableSetOf<Double>()
    val distinctHistoryLists = mutableSetOf<List<Double>>()
    val distinctPlayerCounts = mutableSetOf<Int>()

    com.example.model.AviatorProvider.values().forEach { provider ->
      repo.setAviatorProvider(provider)
      assertEquals(provider, repo.adminConfig.value.selectedAviatorProvider)

      val historyForProvider = repo.crashHistory.value
      assertEquals(true, historyForProvider.isNotEmpty())
      distinctTopMultipliers.add(historyForProvider.first().multiplier)
      distinctHistoryLists.add(historyForProvider.map { it.multiplier })
      distinctPlayerCounts.add(repo.aviatorOnlinePlayers.value)
    }

    // All 5 Aviator engines must have completely separate crash histories
    assertEquals(com.example.model.AviatorProvider.values().size, distinctTopMultipliers.size)
    assertEquals(com.example.model.AviatorProvider.values().size, distinctHistoryLists.size)
    assertEquals(true, distinctPlayerCounts.size >= 3)

    // Verify providerCrashHistories exposes independent lists for every engine
    val mapHist = repo.providerCrashHistories.value
    assertEquals(com.example.model.AviatorProvider.values().size, mapHist.size)
    assertEquals(
      true,
      mapHist[com.example.model.AviatorProvider.SPRIBE]?.firstOrNull()?.multiplier !=
        mapHist[com.example.model.AviatorProvider.TURBO_JETX]?.firstOrNull()?.multiplier
    )

    // Verify all 5 companies have dedicated separate AppScreen pages & isolated bet/state engines
    assertEquals(
      com.example.model.AviatorProvider.values().size,
      com.example.model.AviatorProvider.values().map { it.toAppScreen() }.toSet().size
    )
    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.AVIATOR_JETX, "Turbo JetX Bet"))
    assertEquals(false, com.example.ui.components.matchesGameScreen(AppScreen.AVIATOR, "Turbo JetX Bet"))
    assertEquals(false, com.example.ui.components.matchesGameScreen(AppScreen.AVIATOR_SPACEMAN, "SmartSoft Balloon X"))

    repo.setAviatorProvider(com.example.model.AviatorProvider.SPRIBE)
    repo.setAviatorAutoCashout(
      panelIndex = 1,
      targetMultiplier = 3.50,
      targetProvider = com.example.model.AviatorProvider.TURBO_JETX
    )
    assertEquals(
      3.50,
      repo.providerPublicStates.value[com.example.model.AviatorProvider.TURBO_JETX]?.autoCashout1 ?: 0.0,
      0.01
    )
    assertEquals(
      null,
      repo.providerPublicStates.value[com.example.model.AviatorProvider.SPRIBE]?.autoCashout1
    )

    val betMobile = "9876540011"
    assertEquals(true, repo.loginWithMobile(betMobile, "JetX Tester").isSuccess)
    repo.adminAdjustBalance(betMobile, 2000.0, true, "DEPOSIT", "Seed")
    repo.setAdminMonitorMode(false)
    val jetXBefore = repo.providerPublicStates.value[com.example.model.AviatorProvider.TURBO_JETX]!!
    val jetXAccepted = if (jetXBefore.state == com.example.model.AviatorState.WAITING_BETS) {
      repo.placeAviatorBet(
        amount = 100.0,
        panelIndex = 1,
        targetProvider = com.example.model.AviatorProvider.TURBO_JETX
      )
    } else {
      repo.queueNextRoundAviatorBet(
        amount = 100.0,
        panelIndex = 1,
        targetProvider = com.example.model.AviatorProvider.TURBO_JETX
      )
    }
    assertEquals(true, jetXAccepted)
    val jetXPub = repo.providerPublicStates.value[com.example.model.AviatorProvider.TURBO_JETX]!!
    val spribePub = repo.providerPublicStates.value[com.example.model.AviatorProvider.SPRIBE]!!
    assertEquals(true, jetXPub.activeBet1 == 100.0 || jetXPub.queuedBet1 == 100.0)
    assertEquals(null, spribePub.activeBet1)
    assertEquals(null, spribePub.queuedBet1)

    // Verify Eagle Aviator routing, history isolation, and independent Admin Panel control
    assertEquals(AppScreen.AVIATOR_EAGLE, com.example.model.AviatorProvider.EAGLE_CRASH.toAppScreen())
    assertEquals(com.example.model.AviatorProvider.EAGLE_CRASH, AppScreen.AVIATOR_EAGLE.toAviatorProviderOrNull())
    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.AVIATOR_EAGLE, "Eagle Aviator Bet"))
    assertEquals(false, com.example.ui.components.matchesGameScreen(AppScreen.EAGLE_GAME, "Eagle Aviator Bet"))
    assertEquals(false, com.example.ui.components.matchesGameScreen(AppScreen.AVIATOR, "Eagle Aviator Bet"))
    repo.setProviderCrashOverride(com.example.model.AviatorProvider.EAGLE_CRASH.id, 1.05)
    assertEquals(1.05, repo.adminConfig.value.providerCrashOverrides["eagle"] ?: 0.0, 0.001)
    repo.forceCrashNow(com.example.model.AviatorProvider.EAGLE_CRASH)
    assertEquals(
      com.example.model.AviatorState.CRASHED,
      repo.providerPublicStates.value[com.example.model.AviatorProvider.EAGLE_CRASH]?.state
    )
    repo.setProviderCrashOverride(com.example.model.AviatorProvider.EAGLE_CRASH.id, null)
  }

  @Test
  fun utrOcrScannerExtracts12DigitUtrAndSkipsPhoneNumbers() {
    val phonePeReceipt = """
      Transaction Successful
      PhonePe
      Paid to +91 9876543210
      UTR
      6123 4567 8901
    """.trimIndent()
    assertEquals("612345678901", com.example.util.UtrOcrScanner.extractBestUtrFromText(phonePeReceipt))
    assertEquals("PhonePe", com.example.util.UtrOcrScanner.detectPaymentAppFromText(phonePeReceipt))

    val gpayReceipt = """
      Google Pay
      UPI transaction ID
      431289123456
      Paid ₹500 to +919811223344
    """.trimIndent()
    assertEquals("431289123456", com.example.util.UtrOcrScanner.extractBestUtrFromText(gpayReceipt))
    assertEquals("Google Pay", com.example.util.UtrOcrScanner.detectPaymentAppFromText(gpayReceipt))

    val paytmReceipt = """
      Paytm Payments Bank
      UPI Ref No: 509876543210
    """.trimIndent()
    assertEquals("509876543210", com.example.util.UtrOcrScanner.extractBestUtrFromText(paytmReceipt))
    assertEquals("Paytm", com.example.util.UtrOcrScanner.detectPaymentAppFromText(paytmReceipt))
  }

  @Test
  fun paymentVerificationAiServiceHandlesUninitializedFirebaseGracefully() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val service = com.example.util.FirebaseAiPaymentVerificationService()
    val sampleBitmap = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)

    val result = service.verifyPaymentReceipt(
      com.example.util.PaymentVerificationRequest(
        expectedAmount = 500.0,
        expectedUtr = "926430371544",
        expectedUpiId = "51club@ybl",
        ocrText = "Paid 500",
        hasScreenshotBitmap = true,
        receiptBitmap = sampleBitmap,
        context = context
      )
    )

    // Must never crash with uncaught IllegalStateException or surface raw Default FirebaseApp not initialized crash
    assertEquals(
      false,
      result.details.contains("Default FirebaseApp is not initialized", ignoreCase = true)
    )
  }

  @Test
  fun adminUserNamesSanitizeAndSyncErrorNeverStaysSilent() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val instanceField = GameRepository::class.java.getDeclaredField("instance")
    instanceField.isAccessible = true
    instanceField.set(null, null)

    val repo = GameRepository.getInstance(context)
    assertEquals("Rahul Kumar", repo.sanitizeUserName("  Rahul Kumar  "))
    assertEquals("51CLUB VIP Member", repo.sanitizeUserName("null"))
    assertEquals("51CLUB VIP Member", repo.sanitizeUserName("undefined"))
    assertEquals("51CLUB VIP Member", repo.sanitizeUserName("   "))

    val reg = repo.registerUser(name = "Sandeep Yadav", mobile = "9988776655", pin = "1234")
    assertEquals(true, reg.isSuccess)
    assertEquals(true, repo.allUsers.value.any { it.mobileNumber == "9988776655" && it.name == "Sandeep Yadav" })
  }

  @Test
  fun merchantUpiGatewayDefaultsToFamMigratesLegacyAndUpdatesImmediately() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("ganesh_games_pref", Context.MODE_PRIVATE)
    prefs.edit()
      .putString("merchant_upi", "8416823705@fam")
      .putString("merchant_upi_2", "abhi12015@fam")
      .remove("upi_default_migrated_v2")
      .apply()

    val instanceField = GameRepository::class.java.getDeclaredField("instance")
    instanceField.isAccessible = true
    instanceField.set(null, null)

    val repo = GameRepository.getInstance(context)
    assertEquals("abhi12015@fam", repo.adminConfig.value.merchantUpiId)
    assertEquals("", repo.adminConfig.value.merchantUpiId2)
    assertEquals(listOf("abhi12015@fam"), repo.getAvailableUpiIds())
    assertEquals("abhi12015@fam" to 1, repo.getNextRotatingUpiId(advance = false))

    var rejectedBlank = false
    repo.updateThreeMerchantUpiIds(
      upi1 = "invalid-no-at",
      upi2 = "",
      upi3 = "",
      autoRotate = true
    ) { ok, _ ->
      rejectedBlank = !ok
    }
    assertEquals(true, rejectedBlank)

    repo.updateThreeMerchantUpiIds(
      upi1 = "9999888877@ybl",
      upi2 = "backup@okicici",
      upi3 = "",
      autoRotate = true
    )
    assertEquals("9999888877@ybl", repo.adminConfig.value.merchantUpiId)
    assertEquals(listOf("9999888877@ybl", "backup@okicici"), repo.getAvailableUpiIds())
    assertEquals("9999888877@ybl" to 1, repo.getNextRotatingUpiId(advance = false))

    repo.updateMerchantUpiId("abhi12015@fam")
    assertEquals("abhi12015@fam", repo.adminConfig.value.merchantUpiId)
    assertEquals("abhi12015@fam" to 1, repo.getNextRotatingUpiId(advance = false))
  }

  @Test
  fun oldUserAccountNameRecoveryAndUpdatePreservesRealName() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("ganesh_games_pref", Context.MODE_PRIVATE)
    prefs.edit()
      .putString("u_9112233445_id", "SG-4455")
      .putString("u_9112233445_name", "51CLUB VIP Member")
      .putString("u_9112233445_bank_holder", "Ramesh Verma")
      .putString("u_9112233445_pin", "4321")
      .commit()

    val instanceField = GameRepository::class.java.getDeclaredField("instance")
    instanceField.isAccessible = true
    instanceField.set(null, null)

    val repo = GameRepository.getInstance(context)
    val recovered = repo.loadUserFromPrefs("9112233445")
    assertNotNull(recovered)
    assertEquals("Ramesh Verma", recovered!!.name)

    val loginRes = repo.loginWithCredentials("+91 9112233445", "4321")
    assertEquals(true, loginRes.isSuccess)
    assertEquals("SG-4455", loginRes.getOrNull()!!.id)
    assertEquals("Ramesh Verma", loginRes.getOrNull()!!.name)

    val updateRes = repo.updateUserName("  Ramesh Sharma  ")
    assertEquals(true, updateRes.isSuccess)
    assertEquals("Ramesh Sharma", repo.currentUser.value!!.name)
    assertEquals("Ramesh Sharma", repo.findKnownAccountByMobile("9112233445")!!.name)
  }

  @Test
  fun club91OriginalsGamesSupportTogglesOutcomeControlsAndHistoryMatching() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GameRepository.getInstance(context)

    repo.toggleNewGame("limbo91", false)
    repo.toggleNewGame("plinko91", false)
    repo.toggleNewGame("dice91", false)
    assertEquals(false, repo.adminConfig.value.isLimbo91Enabled)
    assertEquals(false, repo.adminConfig.value.isPlinko91Enabled)
    assertEquals(false, repo.adminConfig.value.isDice91Enabled)

    repo.toggleNewGame("limbo91", true)
    repo.toggleNewGame("plinko91", true)
    repo.toggleNewGame("dice91", true)
    assertEquals(true, repo.adminConfig.value.isLimbo91Enabled)
    assertEquals(true, repo.adminConfig.value.isPlinko91Enabled)
    assertEquals(true, repo.adminConfig.value.isDice91Enabled)

    repo.setLimbo91Control("PLAYER_WIN")
    repo.setPlinko91Control("HOUSE_WIN")
    repo.setDice91Control("FAIR")
    val cfg = repo.adminConfig.value
    assertEquals("PLAYER_WIN", cfg.limbo91OutcomeMode)
    assertEquals(true, cfg.limbo91PlayerWins)
    assertEquals("HOUSE_WIN", cfg.plinko91OutcomeMode)
    assertEquals(false, cfg.plinko91PlayerWins)
    assertEquals("FAIR", cfg.dice91OutcomeMode)

    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.LIMBO_91, "Limbo 91 Bet"))
    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.PLINKO_91, "Plinko 91 Pro"))
    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.DICE_91, "Dice 91 Roll"))
    assertEquals(false, com.example.ui.components.matchesGameScreen(AppScreen.LIMBO_91, "Plinko 91 Pro"))
  }

  @Test
  fun referralLinksExtractParseDeepLinkAndApplyDuringSignupAndSettings() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val instanceField = GameRepository::class.java.getDeclaredField("instance")
    instanceField.isAccessible = true
    instanceField.set(null, null)

    val repo = GameRepository.getInstance(context)

    // 1. Real release link generation (no dead fake domains)
    val generated = repo.getReferralLinkForCode("SG91234")
    assertEquals("${GameRepository.PUBLIC_APK_RELEASE_URL}?ref=SG91234", generated)
    assertEquals(false, generated.contains("51club.app"))
    assertEquals(false, generated.contains("angptmining.app"))

    // 2. Extract code from full URLs, deep links, legacy URLs, and WhatsApp share messages
    assertEquals("SG91234", GameRepository.extractReferralCode(generated))
    assertEquals("SG91234", GameRepository.extractReferralCode("51club://refer?ref=SG91234"))
    assertEquals("CLUB54321", GameRepository.extractReferralCode("https://51club.app/register?invitationCode=CLUB54321"))
    assertEquals("SG91234", GameRepository.extractReferralCode(repo.getReferralShareMessageForCode("SG91234")))

    // 3. Intent extraction
    val deepIntent = android.content.Intent(
      android.content.Intent.ACTION_VIEW,
      android.net.Uri.parse("51club://refer?ref=SG55667")
    )
    assertEquals("SG55667", GameRepository.extractReferralFromIntent(deepIntent))

    // 4. Register referrer & verify full URL works during Sign Up
    val referrerRes = repo.registerUser(name = "Referrer One", mobile = "9811100011", pin = "1234")
    assertEquals(true, referrerRes.isSuccess)
    val referrerCode = referrerRes.getOrNull()!!.referralCode
    val referrerUrl = repo.getReferralLinkForCode(referrerCode)

    repo.logout()
    val friend1Res = repo.registerUser(
      name = "Friend Via Link",
      mobile = "9811100012",
      pin = "1234",
      referralCode = referrerUrl
    )
    assertEquals(true, friend1Res.isSuccess)
    assertEquals("9811100011", friend1Res.getOrNull()!!.referredBy)
    assertEquals(100.0, friend1Res.getOrNull()!!.wallet.bonusBalance, 0.01)
    assertEquals(1, repo.allUsers.value.first { it.mobileNumber == "9811100011" }.totalReferrals)

    // 5. Existing user pasting full deep link in Settings/Account applies bonus & increments count
    repo.logout()
    val friend2Res = repo.registerUser(name = "Friend Settings", mobile = "9811100013", pin = "1234")
    assertEquals(true, friend2Res.isSuccess)
    var applyResult: Result<String>? = null
    repo.applyReferralCodeInSettings("51club://refer?ref=$referrerCode") { applyResult = it }
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
      .idleFor(java.time.Duration.ofMillis(4000))
    assertEquals(true, applyResult?.isSuccess)
    assertEquals("9811100011", repo.currentUser.value?.referredBy)

    val updatedReferrer = repo.allUsers.value.first { it.mobileNumber == "9811100011" }
    assertEquals(2, updatedReferrer.totalReferrals)
  }

  @Test
  fun damanGamesSuiteSupportsTogglesOutcomeControlsAndHistoryMatching() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GameRepository.getInstance(context)

    val damanKeys = listOf(
      "damanHiLo", "damanGoal", "damanTower", "damanFishing",
      "damanKeno", "daman7UpDown", "damanJhandiMunda", "damanCoinFlip"
    )
    damanKeys.forEach { repo.toggleNewGame(it, false) }
    val offCfg = repo.adminConfig.value
    assertEquals(false, offCfg.isDamanHiLoEnabled)
    assertEquals(false, offCfg.isDamanGoalEnabled)
    assertEquals(false, offCfg.isDamanTowerEnabled)
    assertEquals(false, offCfg.isDamanFishingEnabled)
    assertEquals(false, offCfg.isDamanKenoEnabled)
    assertEquals(false, offCfg.isDaman7UpDownEnabled)
    assertEquals(false, offCfg.isDamanJhandiMundaEnabled)
    assertEquals(false, offCfg.isDamanCoinFlipEnabled)

    damanKeys.forEach { repo.toggleNewGame(it, true) }
    val onCfg = repo.adminConfig.value
    assertEquals(true, onCfg.isDamanHiLoEnabled)
    assertEquals(true, onCfg.isDamanGoalEnabled)
    assertEquals(true, onCfg.isDamanTowerEnabled)
    assertEquals(true, onCfg.isDamanFishingEnabled)
    assertEquals(true, onCfg.isDamanKenoEnabled)
    assertEquals(true, onCfg.isDaman7UpDownEnabled)
    assertEquals(true, onCfg.isDamanJhandiMundaEnabled)
    assertEquals(true, onCfg.isDamanCoinFlipEnabled)

    repo.setDamanHiLoControl("PLAYER_WIN")
    repo.setDamanGoalControl("FAIR")
    repo.setDamanTowerControl("HOUSE_WIN")
    repo.setDamanFishingControl("PLAYER_WIN")
    repo.setDamanKenoControl("FAIR")
    repo.setDaman7UpDownControl("PLAYER_WIN")
    repo.setDamanJhandiMundaControl("HOUSE_WIN")
    repo.setDamanCoinFlipControl("PLAYER_WIN")

    val ctrlCfg = repo.adminConfig.value
    assertEquals("PLAYER_WIN", ctrlCfg.damanHiLoOutcomeMode)
    assertEquals(true, ctrlCfg.damanHiLoPlayerWins)
    assertEquals("FAIR", ctrlCfg.damanGoalOutcomeMode)
    assertEquals("HOUSE_WIN", ctrlCfg.damanTowerOutcomeMode)
    assertEquals(false, ctrlCfg.damanTowerPlayerWins)
    assertEquals("PLAYER_WIN", ctrlCfg.damanFishingOutcomeMode)
    assertEquals("FAIR", ctrlCfg.damanKenoOutcomeMode)
    assertEquals("PLAYER_WIN", ctrlCfg.daman7UpDownOutcomeMode)
    assertEquals("HOUSE_WIN", ctrlCfg.damanJhandiMundaOutcomeMode)
    assertEquals("PLAYER_WIN", ctrlCfg.damanCoinFlipOutcomeMode)

    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.DAMAN_HILO, "Daman Hi-Lo Entry"))
    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.DAMAN_GOAL, "Daman Goal Cashout"))
    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.DAMAN_TOWER, "Daman Tower Entry"))
    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.DAMAN_MEGA_FISHING, "Mega Fishing Catch"))
    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.DAMAN_KENO, "Daman Keno Win"))
    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.DAMAN_7UP_DOWN, "7 Up Down Bet"))
    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.DAMAN_JHANDI_MUNDA, "Jhandi Munda Bet"))
    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.DAMAN_COIN_FLIP, "Coin Flip Entry"))
  }

  @Test
  fun aviatorProvablyFairSha256IsDeterministicVerifiableAndBetInvariant() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val instanceField = GameRepository::class.java.getDeclaredField("instance")
    instanceField.isAccessible = true
    instanceField.set(null, null)

    val repo = GameRepository.getInstance(context)

    // 1. Deterministic SHA-256 crash multiplier calculation across providers & verification
    val serverSeed = "a1b2c3d4e5f60718293a4b5c6d7e8f90"
    val clientSeed = "CLUB51-FAIR-2026"
    val nonce = 42L
    val serverHash = com.example.util.ProvablyFairEngine.sha256(serverSeed)

    val crash1 = com.example.util.ProvablyFairEngine.computeAviatorCrashMultiplier(
      serverSeed = serverSeed,
      clientSeed = clientSeed,
      nonce = nonce,
      providerId = "spribe"
    )
    val crash2 = com.example.util.ProvablyFairEngine.computeAviatorCrashMultiplier(
      serverSeed = serverSeed,
      clientSeed = clientSeed,
      nonce = nonce,
      providerId = "spribe"
    )
    assertEquals(crash1, crash2, 0.0001)
    assertEquals(true, crash1 in 1.00..1000.0)

    val eagleCrash = com.example.util.ProvablyFairEngine.computeAviatorCrashMultiplier(
      serverSeed = serverSeed,
      clientSeed = clientSeed,
      nonce = nonce,
      providerId = "eagle"
    )
    val verifyValid = com.example.util.ProvablyFairEngine.verifyAviatorCrash(
      serverSeed = serverSeed,
      clientSeed = clientSeed,
      nonce = nonce,
      expectedServerHash = serverHash,
      providerId = "spribe"
    )
    assertEquals(true, verifyValid.isServerHashValid)
    assertEquals(crash1, verifyValid.aviatorCrashMultiplier, 0.0001)

    val verifyTampered = com.example.util.ProvablyFairEngine.verifyAviatorCrash(
      serverSeed = serverSeed + "ff",
      clientSeed = clientSeed,
      nonce = nonce,
      expectedServerHash = serverHash,
      providerId = "spribe"
    )
    assertEquals(false, verifyTampered.isServerHashValid)
    assertEquals(false, eagleCrash < 1.00)

    // 2. Commit-reveal invariance: client/server seed rotation commits hash before bets,
    // and placing a bet never alters the pre-committed serverSeedHash or target crash
    repo.setAviatorProvider(com.example.model.AviatorProvider.SPRIBE)
    repo.updateProvablyFairClientSeed("PLAYER-AUDIT-SEED")
    repo.rotateProvablyFairServerSeed()
    val preBetPub = repo.providerPublicStates.value[com.example.model.AviatorProvider.SPRIBE]!!
    assertEquals(true, preBetPub.serverSeedHash.length == 64)
    assertEquals("PLAYER-AUDIT-SEED", preBetPub.clientSeed)

    assertEquals(true, repo.loginWithMobile("9876509988", "Fair Player").isSuccess)
    repo.adminAdjustBalance("9876509988", 5000.0, true, "DEPOSIT", "Audit seed")
    repo.setAdminMonitorMode(false)

    val preBetTarget = repo.aviatorTargetCrashDisplay.value
    if (preBetPub.state == com.example.model.AviatorState.WAITING_BETS) {
      val placed = repo.placeAviatorBet(500.0, panelIndex = 1, targetProvider = com.example.model.AviatorProvider.SPRIBE)
      assertEquals(true, placed)
      val postBetPub = repo.providerPublicStates.value[com.example.model.AviatorProvider.SPRIBE]!!
      assertEquals(preBetPub.serverSeedHash, postBetPub.serverSeedHash)
      assertEquals(preBetPub.nonce, postBetPub.nonce)
      assertEquals(preBetTarget, repo.aviatorTargetCrashDisplay.value, 0.0001)
      assertEquals(true, repo.liveAviatorBets.value.any { it.isRealPlayer && it.userMobile == "9876509988" && it.amount == 500.0 })
    }

    // 3. Admin Player Management: suspended/frozen user is blocked from placing Aviator bets
    repo.freezeUserAccount("9876509988", "Suspended for audit")
    assertEquals(true, repo.currentUser.value?.isFrozen)
    val frozenBet = repo.placeAviatorBet(100.0, panelIndex = 2, targetProvider = com.example.model.AviatorProvider.SPRIBE)
    assertEquals(false, frozenBet)
    repo.unfreezeUserAccount("9876509988")
    assertEquals(false, repo.currentUser.value?.isFrozen)
  }

  @Test
  fun winfixSuiteGamesSupportTogglesOutcomeControlsAndHistoryMatching() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GameRepository.getInstance(context)

    val winfixKeys = listOf(
      "winfixExchange", "winfixAaa", "winfix32Cards", "winfixTp2020",
      "winfixAndarBahar", "winfixLucky7", "winfixWorliMatka", "winfixBaccarat"
    )
    winfixKeys.forEach { repo.toggleNewGame(it, false) }
    val offCfg = repo.adminConfig.value
    assertEquals(false, offCfg.isWinfixExchangeEnabled)
    assertEquals(false, offCfg.isWinfixAaaEnabled)
    assertEquals(false, offCfg.isWinfix32CardsEnabled)
    assertEquals(false, offCfg.isWinfixTp2020Enabled)
    assertEquals(false, offCfg.isWinfixAndarBaharEnabled)
    assertEquals(false, offCfg.isWinfixLucky7Enabled)
    assertEquals(false, offCfg.isWinfixWorliMatkaEnabled)
    assertEquals(false, offCfg.isWinfixBaccaratEnabled)

    winfixKeys.forEach { repo.toggleNewGame(it, true) }
    val onCfg = repo.adminConfig.value
    assertEquals(true, onCfg.isWinfixExchangeEnabled)
    assertEquals(true, onCfg.isWinfixAaaEnabled)
    assertEquals(true, onCfg.isWinfix32CardsEnabled)
    assertEquals(true, onCfg.isWinfixTp2020Enabled)
    assertEquals(true, onCfg.isWinfixAndarBaharEnabled)
    assertEquals(true, onCfg.isWinfixLucky7Enabled)
    assertEquals(true, onCfg.isWinfixWorliMatkaEnabled)
    assertEquals(true, onCfg.isWinfixBaccaratEnabled)

    repo.setWinfixExchangeControl("PLAYER_WIN")
    repo.setWinfixAaaControl("FAIR")
    repo.setWinfix32CardsControl("HOUSE_WIN")
    repo.setWinfixTp2020Control("PLAYER_WIN")
    repo.setWinfixAndarBaharControl("FAIR")
    repo.setWinfixLucky7Control("PLAYER_WIN")
    repo.setWinfixWorliMatkaControl("HOUSE_WIN")
    repo.setWinfixBaccaratControl("PLAYER_WIN")

    val ctrlCfg = repo.adminConfig.value
    assertEquals("PLAYER_WIN", ctrlCfg.winfixExchangeOutcomeMode)
    assertEquals(true, ctrlCfg.winfixExchangePlayerWins)
    assertEquals("FAIR", ctrlCfg.winfixAaaOutcomeMode)
    assertEquals("HOUSE_WIN", ctrlCfg.winfix32CardsOutcomeMode)
    assertEquals(false, ctrlCfg.winfix32CardsPlayerWins)
    assertEquals("PLAYER_WIN", ctrlCfg.winfixTp2020OutcomeMode)
    assertEquals("FAIR", ctrlCfg.winfixAndarBaharOutcomeMode)
    assertEquals("PLAYER_WIN", ctrlCfg.winfixLucky7OutcomeMode)
    assertEquals("HOUSE_WIN", ctrlCfg.winfixWorliMatkaOutcomeMode)
    assertEquals("PLAYER_WIN", ctrlCfg.winfixBaccaratOutcomeMode)

    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.WINFIX_EXCHANGE_CRICKET, "Winfix Exchange Back"))
    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.WINFIX_AAA, "Amar Akbar Anthony Win"))
    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.WINFIX_32_CARDS, "32 Cards Player 9"))
    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.WINFIX_TP_2020, "Teen Patti 20-20 Won"))
    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.WINFIX_ANDAR_BAHAR, "Winfix Andar Bahar Won"))
    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.WINFIX_LUCKY7, "Winfix Lucky 7 Entry"))
    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.WINFIX_WORLI_MATKA, "Worli Matka Bet"))
    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.WINFIX_BACCARAT, "Winfix Baccarat Banker"))
  }

  @Test
  fun qrPaymentRingtoneConfigPersistsAndEmitsOnDepositApprovalAndAdminReceive() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    com.example.util.PaymentRingtonePlayer.stop()
    com.example.util.PaymentRingtonePlayer.clearCustomRingtone(context)
    com.example.util.PaymentRingtonePlayer.setEnabled(context, true)
    com.example.util.PaymentRingtonePlayer.setMode(context, com.example.util.PaymentRingtoneMode.ROMANTIC_CHIME)

    val chimeCfg = com.example.util.PaymentRingtonePlayer.refreshConfig(context)
    assertEquals(true, chimeCfg.isEnabled)
    assertEquals(com.example.util.PaymentRingtoneMode.ROMANTIC_CHIME, chimeCfg.mode)

    val customSongUri = android.net.Uri.parse("content://media/external/audio/media/9012")
    com.example.util.PaymentRingtonePlayer.setCustomRingtoneUri(
      context,
      customSongUri,
      explicitName = "Pal Pal Dil Ke Paas.mp3"
    )
    val customCfg = com.example.util.PaymentRingtonePlayer.refreshConfig(context)
    assertEquals(com.example.util.PaymentRingtoneMode.MOBILE_RINGTONE, customCfg.mode)
    assertEquals(customSongUri.toString(), customCfg.customUriString)
    assertEquals("Pal Pal Dil Ke Paas.mp3", customCfg.customDisplayName)

    val repo = GameRepository.getInstance(context)
    repo.setAdminMonitorMode(false)
    repo.dismissLatestPaymentAlert()
    repo.dismissApprovedDepositPopup()

    // Ensure active player session
    if (repo.currentUser.value == null) {
      repo.loginWithMobile("9876543210", "Test Player")
    }
    val playerMobile = repo.currentUser.value?.mobileNumber ?: "9876543210"

    // 1. Game APK: AI-verified QR deposit auto-approved -> Congratulations popup emitted, NO ringtone
    val aiRes = repo.depositAndAutoApproveByAi(
      amount = 500.0,
      utrNumber = "UTR554433221100",
      paymentMethod = "BharatPe QR",
      receiptImageBase64 = "data:image/jpeg;base64,AAAA"
    )
    assertEquals(true, aiRes.isSuccess)
    val playerPopup = repo.approvedDepositPopup.value
    assertNotNull(playerPopup)
    assertEquals(500.0, playerPopup?.amount ?: 0.0, 0.01)
    assertEquals(false, playerPopup?.isAdminSide)
    assertEquals(null, repo.latestPaymentAlert.value)

    // 2. Game APK: Pending deposit approved -> Congratulations popup emitted, NO ringtone
    repo.dismissApprovedDepositPopup()
    val pendingOk = repo.depositViaGateway(
      amount = 750.0,
      utrNumber = "UTR887766554433",
      paymentMethod = "UPI QR"
    )
    assertEquals(true, pendingOk)
    assertEquals(null, repo.approvedDepositPopup.value)
    val pendingTxn = repo.transactions.value.firstOrNull {
      it.utrNumber == "UTR887766554433" && it.userMobile == playerMobile
    }
    assertNotNull(pendingTxn)
    repo.approveTransaction(pendingTxn!!.id, agentRemark = "Verified QR")
    val approvedPopup = repo.approvedDepositPopup.value
    assertNotNull(approvedPopup)
    assertEquals(pendingTxn.id, approvedPopup?.txnId)
    assertEquals(750.0, approvedPopup?.amount ?: 0.0, 0.01)
    assertEquals(null, repo.latestPaymentAlert.value)

    // 3. Admin Panel: incoming QR payment triggers ringtone; approving does NOT ring
    repo.dismissApprovedDepositPopup()
    repo.dismissLatestPaymentAlert()
    repo.setAdminMonitorMode(true)
    val adminIncomingOk = repo.depositViaGateway(
      amount = 1200.0,
      utrNumber = "UTR998877665544",
      paymentMethod = "PhonePe QR"
    )
    assertEquals(true, adminIncomingOk)
    val adminAlert = repo.latestPaymentAlert.value
    assertNotNull(adminAlert)
    assertEquals(true, adminAlert?.isAdminSide)
    assertEquals(1200.0, adminAlert?.amount ?: 0.0, 0.01)

    // Admin approves the incoming QR deposit -> alert clears and NO ringtone fires on approval
    val incomingAdminTxn = repo.transactions.value.firstOrNull { it.utrNumber == "UTR998877665544" }
    assertNotNull(incomingAdminTxn)
    repo.approveTransaction(incomingAdminTxn!!.id, agentRemark = "Received & Approved")
    assertEquals(null, repo.latestPaymentAlert.value)

    // Clean up state for subsequent tests
    repo.setAdminMonitorMode(false)
    repo.dismissLatestPaymentAlert()
    repo.dismissApprovedDepositPopup()
    com.example.util.PaymentRingtonePlayer.clearCustomRingtone(context)
    com.example.util.PaymentRingtonePlayer.stop()
  }

  @Test
  fun fiveDBigSmallColorEngine90sAndSettlementWorks() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GameRepository.getInstance(context)
    repo.setAdminMonitorMode(false)

    if (repo.currentUser.value == null) {
      repo.loginWithMobile("9876543210", "Test Player")
    }
    val user = repo.currentUser.value!!
    repo.adminAdjustBalance(
      user.mobileNumber,
      5000.0,
      true,
      "DEPOSIT",
      "5D Test Seed"
    )

    // Default 5D countdown must be 90s (01:30)
    assertEquals(true, repo.fiveDTimerSeconds.value in 1..90)
    assertEquals(true, repo.fiveDHistory.value.isNotEmpty())
    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.FIVE_D_LOTTERY, "5D A BIG Bet (₹100)"))

    // Test PLAYER_WIN across Big/Small, Color Prediction & Exact Digit on positions A..E
    repo.set5DControl("PLAYER_WIN")
    val startBal = repo.currentUser.value!!.wallet.totalBalance
    assertEquals(true, repo.placeFiveDBet(posIndex = 0, betKey = "BIG", amount = 100.0))
    assertEquals(true, repo.placeFiveDBet(posIndex = 1, betKey = "GREEN", amount = 100.0))
    assertEquals(true, repo.placeFiveDBet(posIndex = 2, betKey = "VIOLET", amount = 100.0))
    assertEquals(true, repo.placeFiveDBet(posIndex = 3, betKey = "7", amount = 50.0))
    assertEquals(startBal - 350.0, repo.currentUser.value!!.wallet.totalBalance, 0.01)

    repo.resolveFiveDRound()

    val latest = repo.fiveDHistory.value.first()
    assertEquals(true, latest.digits[0] >= 5)
    assertEquals(true, latest.digits[1] in listOf(1, 3, 5, 7, 9))
    assertEquals(true, latest.digits[2] in listOf(0, 5))
    assertEquals(7, latest.digits[3])

    val settlement = repo.lastFiveDSettlement.value
    assertNotNull(settlement)
    assertEquals("FIVE_D", settlement?.gameType)
    assertEquals(350.0, settlement?.totalBetAmount ?: 0.0, 0.01)
    assertEquals(true, (settlement?.wonAmount ?: 0.0) >= 1250.0)

    // Test HOUSE_WIN avoids player winning
    repo.set5DControl("HOUSE_WIN")
    assertEquals(true, repo.placeFiveDBet(posIndex = 0, betKey = "BIG", amount = 100.0))
    repo.resolveFiveDRound()
    val lossRound = repo.fiveDHistory.value.first()
    assertEquals(true, lossRound.digits[0] <= 4)
    assertEquals(0.0, repo.lastFiveDSettlement.value?.wonAmount ?: -1.0, 0.01)
  }

  @Test
  fun securityHardeningPinHashingLockoutSsrfAndReferralWork() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GameRepository.getInstance(context)
    repo.setAdminMonitorMode(false)

    val testMobile = "9123456780"
    if (repo.findKnownAccountByMobile(testMobile) == null) {
      val reg = repo.registerUser(
        name = "Security Tester",
        mobile = testMobile,
        pin = "4321"
      )
      assertEquals(true, reg.isSuccess)
    } else {
      val loginOk = repo.loginWithCredentials(testMobile, "4321")
      if (loginOk.isFailure) {
        repo.resetAdminPin("5678")
      }
    }

    // Blank PIN, wrong PIN, and master PIN backdoor must all fail
    assertEquals(true, repo.loginWithCredentials(testMobile, "").isFailure)
    assertEquals(true, repo.loginWithCredentials(testMobile, "9999").isFailure)
    assertEquals(true, repo.loginWithCredentials(testMobile, "4321").isSuccess)

    // Verify PIN is salted/hashed in SharedPreferences and not stored as raw plaintext
    val storedHash = repo.getStoredPinHashForTest(testMobile)
    assertNotNull(storedHash)
    assertEquals(true, com.example.util.SecurityCryptoHelper.isHashedPin(storedHash))
    assertEquals(null, repo.getLegacyPlainPinForTest(testMobile))

    // Admin PIN lockout after 5 consecutive failures
    assertEquals(true, repo.resetAdminPin("5678"))
    assertEquals(true, repo.verifyAdminPin("5678"))
    repeat(5) {
      assertEquals(false, repo.verifyAdminPin("0000"))
    }
    assertEquals(true, repo.getAdminLockoutRemainingSeconds() > 0)
    assertEquals(false, repo.verifyAdminPin("5678"))
    assertEquals(true, repo.resetAdminPin("5678"))
    assertEquals(true, repo.verifyAdminPin("5678"))

    // Outbound SSRF / cleartext URL validation
    assertEquals(false, com.example.util.SecurityCryptoHelper.isSafeHttpsUrl("http://example.com/hook"))
    assertEquals(false, com.example.util.SecurityCryptoHelper.isSafeHttpsUrl("https://localhost:8080/api"))
    assertEquals(false, com.example.util.SecurityCryptoHelper.isSafeHttpsUrl("https://169.254.169.254/latest/meta-data"))
    assertEquals(false, com.example.util.SecurityCryptoHelper.isSafeHttpsUrl("https://192.168.1.50/otp"))
    assertEquals(false, com.example.util.SecurityCryptoHelper.isSafeHttpsUrl("javascript:alert(1)"))
    assertEquals(true, com.example.util.SecurityCryptoHelper.isSafeHttpsUrl("https://otp.51club.example.com/send"))

    var proxySaved = true
    var proxyMsg = ""
    repo.updateOtpBackendProxyUrl("http://127.0.0.1:9000") { ok, msg ->
      proxySaved = ok
      proxyMsg = msg
    }
    assertEquals(false, proxySaved)
    assertEquals(true, proxyMsg.contains("https://", ignoreCase = true))

    // Deep-link / referral code injection sanitization
    assertEquals("", GameRepository.extractReferralCode("<script>alert(1)</script>"))
    assertEquals("", GameRepository.extractReferralCode("javascript:alert(1)"))
    assertEquals("SG12345", GameRepository.extractReferralCode("https://example.com/?ref=SG12345"))
  }

  @Test
  fun inAppNotificationsLifecycleAndPersistenceWork() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GameRepository.getInstance(context)
    repo.setAdminMonitorMode(false)
    repo.clearAllNotifications()
    assertEquals(0, repo.inAppNotifications.value.size)
    assertEquals(0, repo.inAppNotifications.value.count { !it.isRead })

    repo.pushInAppNotification(
      title = "VIP Deposit Credited",
      message = "₹500 added to wallet",
      category = com.example.model.InAppNotificationCategory.WALLET,
      badgeText = "APPROVED"
    )
    repo.pushInAppNotification(
      title = "Festival Bonus Unlocked",
      message = "Claim your 51CLUB reward",
      category = com.example.model.InAppNotificationCategory.PROMO,
      badgeText = "PROMO"
    )

    assertEquals(2, repo.inAppNotifications.value.size)
    assertEquals(2, repo.inAppNotifications.value.count { !it.isRead })
    assertNotNull(repo.activeInAppBanner.value)

    val newestId = repo.inAppNotifications.value.first().id
    repo.markNotificationRead(newestId)
    assertEquals(1, repo.inAppNotifications.value.count { !it.isRead })

    repo.markAllNotificationsRead()
    assertEquals(0, repo.inAppNotifications.value.count { !it.isRead })

    repo.updateSystemBroadcast("System Notice", "Scheduled upgrade tonight", isEnabled = true)
    assertEquals(3, repo.inAppNotifications.value.size)
    assertEquals(1, repo.inAppNotifications.value.count { !it.isRead })

    repo.dismissActiveInAppBanner()
    assertEquals(null, repo.activeInAppBanner.value)
    repo.clearAllNotifications()
    assertEquals(0, repo.inAppNotifications.value.size)
  }

  @Test
  fun blackjackAndTexasHoldemAdminControlsAndHistoryMatchWork() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GameRepository.getInstance(context)

    repo.toggleNewGame("blackjack", false)
    assertEquals(false, repo.adminConfig.value.isBlackjackEnabled)
    repo.toggleNewGame("blackjack", true)
    assertEquals(true, repo.adminConfig.value.isBlackjackEnabled)

    repo.toggleNewGame("texasPoker", false)
    assertEquals(false, repo.adminConfig.value.isTexasPokerEnabled)
    repo.toggleNewGame("texasPoker", true)
    assertEquals(true, repo.adminConfig.value.isTexasPokerEnabled)

    repo.setBlackjackControl("PLAYER_WIN")
    assertEquals("PLAYER_WIN", repo.adminConfig.value.blackjackOutcomeMode)
    assertEquals(true, repo.adminConfig.value.blackjackPlayerWins)

    repo.setTexasPokerControl("HOUSE_WIN")
    assertEquals("HOUSE_WIN", repo.adminConfig.value.texasPokerOutcomeMode)
    assertEquals(false, repo.adminConfig.value.texasPokerPlayerWins)

    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.BLACKJACK_21, "Blackjack 21 Win (₹250)"))
    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.TEXAS_HOLDEM_POKER, "Texas Hold'em Poker Win"))
  }

  @Test
  fun `crashDuelX admin controls and history match work`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GameRepository.getInstance(context)

    repo.toggleNewGame("crashDuelX", false)
    assertEquals(false, repo.adminConfig.value.isCrashDuelXEnabled)
    repo.toggleNewGame("crashDuelX", true)
    assertEquals(true, repo.adminConfig.value.isCrashDuelXEnabled)

    repo.setCrashDuelXControl("PLAYER_WIN")
    assertEquals("PLAYER_WIN", repo.adminConfig.value.crashDuelXOutcomeMode)
    assertEquals(true, repo.adminConfig.value.crashDuelXPlayerWins)

    repo.setCrashDuelXControl("HOUSE_WIN")
    assertEquals("HOUSE_WIN", repo.adminConfig.value.crashDuelXOutcomeMode)
    assertEquals(false, repo.adminConfig.value.crashDuelXPlayerWins)

    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.CRASH_DUEL_X, "CrashDuelX Main Pot Bet"))
    assertEquals(true, com.example.ui.components.matchesGameScreen(AppScreen.CRASH_DUEL_X, "CrashDuelX Sheriff Cashout (7.03x)"))
    assertEquals("CrashDuelX", AppScreen.CRASH_DUEL_X.title)
  }

  @Test
  fun aviatorStealthLossAndCashoutTapCrashWorks() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val instanceField = GameRepository::class.java.getDeclaredField("instance")
    instanceField.isAccessible = true
    instanceField.set(null, null)

    val repo = GameRepository.getInstance(context)
    repo.setAdminMonitorMode(false)
    val mobile = "9876508899"
    assertEquals(true, repo.loginWithMobile(mobile, "Stealth Tester").isSuccess)
    repo.adminAdjustBalance(mobile, 5000.0, true, "DEPOSIT", "Stealth test seed")

    // 1. Enable Stealth Loss + Cashout-Tap Crash and verify persistence across reload
    repo.setAviatorStealthLoss(
      enabled = true,
      crashOnCashoutTap = true,
      strategy = "CASHOUT_TRAP",
      maxMult = 1.65
    )
    assertEquals(true, repo.adminConfig.value.aviatorStealthLossEnabled)
    assertEquals(true, repo.adminConfig.value.aviatorCrashOnCashoutTap)
    assertEquals(false, repo.adminConfig.value.autoKillPlayer)
    assertEquals("CASHOUT_TRAP", repo.adminConfig.value.aviatorStealthStrategy)
    assertEquals(1.65, repo.adminConfig.value.aviatorStealthMaxMult, 0.001)

    instanceField.set(null, null)
    val reloaded = GameRepository.getInstance(context)
    reloaded.setAdminMonitorMode(false)
    assertEquals(true, reloaded.adminConfig.value.aviatorStealthLossEnabled)
    assertEquals(true, reloaded.adminConfig.value.aviatorCrashOnCashoutTap)
    assertEquals("CASHOUT_TRAP", reloaded.adminConfig.value.aviatorStealthStrategy)
    assertEquals(1.65, reloaded.adminConfig.value.aviatorStealthMaxMult, 0.001)

    // Re-login user on reloaded instance
    assertEquals(true, reloaded.loginWithMobile(mobile, "Stealth Tester").isSuccess)
    val provider = com.example.model.AviatorProvider.SPRIBE
    reloaded.setAviatorProvider(provider)

    // 2. When player has Auto-Cashout at 1.50x, takeoff sets target crash strictly below 1.50x
    reloaded.resetAviatorToWaitingForTest(provider)
    reloaded.setAviatorAutoCashout(panelIndex = 1, targetMultiplier = 1.50, targetProvider = provider)
    assertEquals(true, reloaded.placeAviatorBet(200.0, panelIndex = 1, targetProvider = provider))
    val balAfterBet1 = reloaded.currentUser.value!!.wallet.totalBalance
    reloaded.triggerAviatorTakeoffForTest(provider, multiplier = 1.24)
    val stealthTarget = reloaded.aviatorTargetCrashDisplay.value
    assertEquals(true, stealthTarget in 1.02..1.48)

    // 3. Tapping manual Cashout while FLYING triggers immediate crash at current multiplier before payout
    val cashoutAttempt = reloaded.cashOutAviator(panelIndex = 1, targetProvider = provider)
    assertEquals(null, cashoutAttempt)
    assertEquals(com.example.model.AviatorState.CRASHED, reloaded.aviatorState.value)
    assertEquals(1.24, reloaded.aviatorMultiplier.value, 0.01)
    assertEquals(balAfterBet1, reloaded.currentUser.value!!.wallet.totalBalance, 0.01)
    assertEquals(null, reloaded.myActiveAviatorBet.value)

    // 4. Disabling Stealth allows normal manual Cashout payout
    reloaded.setAviatorStealthLoss(enabled = false)
    reloaded.setAviatorOutcomeMode("AUTO")
    reloaded.resetAviatorToWaitingForTest(provider)
    reloaded.setAviatorAutoCashout(panelIndex = 1, targetMultiplier = null, targetProvider = provider)
    assertEquals(true, reloaded.placeAviatorBet(100.0, panelIndex = 1, targetProvider = provider))
    val balAfterBet2 = reloaded.currentUser.value!!.wallet.totalBalance
    reloaded.triggerAviatorTakeoffForTest(provider, multiplier = 1.50)
    val fairCashout = reloaded.cashOutAviator(panelIndex = 1, targetProvider = provider)
    assertNotNull(fairCashout)
    assertEquals(150.0, fairCashout!!, 0.01)
    assertEquals(balAfterBet2 + 150.0, reloaded.currentUser.value!!.wallet.totalBalance, 0.01)
  }

  @Test
  fun aviatorLiveMonitoringMrpAndCrashModesWork() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GameRepository.getInstance(context)
    repo.setAdminMonitorMode(false)

    val mobile = "9876507744"
    assertEquals(true, repo.loginWithMobile(mobile, "Live Monitor User").isSuccess)
    repo.adminAdjustBalance(mobile, 2500.0, true, "DEPOSIT", "Live monitor seed")
    val user = repo.currentUser.value!!
    val provider = com.example.model.AviatorProvider.SPRIBE
    repo.setAviatorProvider(provider)
    repo.resetAviatorToWaitingForTest(provider)

    // 1. Place bet and verify Name, Game ID, and remaining MRP Wallet balance appear in Live Monitoring
    val placed = repo.placeAviatorBet(300.0, panelIndex = 1, targetProvider = provider)
    assertEquals(true, placed)
    val expectedMrpAfterBet = repo.currentUser.value!!.wallet.totalBalance
    val liveBet = repo.liveAviatorBets.value.firstOrNull { it.userMobile == mobile && it.status == "ACTIVE" }
    assertNotNull(liveBet)
    assertEquals(user.id, liveBet?.userId)
    assertEquals(true, liveBet?.userName?.contains("Live Monitor User") == true)
    assertEquals(expectedMrpAfterBet, liveBet?.userWalletMrp ?: -1.0, 0.01)
    assertEquals(expectedMrpAfterBet, repo.activeFlightUserMrp.value, 0.01)
    assertEquals(user.id, repo.activeFlightUserId.value)

    // 2. Promotion / Target / Fixed / Fair CrashControlMode transitions clear Stealth and update target cleanly
    repo.setAviatorStealthLoss(enabled = true)
    assertEquals(true, repo.adminConfig.value.aviatorStealthLossEnabled)

    repo.setCrashMode(com.example.model.CrashControlMode.RIGGED_FIXED, 3.75)
    assertEquals(com.example.model.CrashControlMode.RIGGED_FIXED, repo.adminConfig.value.crashMode)
    assertEquals(false, repo.adminConfig.value.aviatorStealthLossEnabled)
    assertEquals(3.75, repo.aviatorTargetCrashDisplay.value, 0.01)

    repo.setCrashMode(com.example.model.CrashControlMode.BONUS_BOOST, 3.75)
    assertEquals(com.example.model.CrashControlMode.BONUS_BOOST, repo.adminConfig.value.crashMode)
    assertEquals("PLAYER_WIN", repo.adminConfig.value.aviatorOutcomeMode)
    assertEquals(true, repo.aviatorTargetCrashDisplay.value in 10.0..50.0)

    repo.setCrashMode(com.example.model.CrashControlMode.STANDARD_FAIR, 2.10)
    assertEquals(com.example.model.CrashControlMode.STANDARD_FAIR, repo.adminConfig.value.crashMode)
    assertEquals("AUTO", repo.adminConfig.value.aviatorOutcomeMode)
    assertEquals(false, repo.adminConfig.value.aviatorStealthLossEnabled)
  }

  @Test
  fun aviatorLiveDavActiveAndQueuedSyncWorks() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val instanceField = GameRepository::class.java.getDeclaredField("instance")
    instanceField.isAccessible = true
    instanceField.set(null, null)

    val repo = GameRepository.getInstance(context)
    repo.setAdminMonitorMode(false)

    val mobile = "9876506655"
    assertEquals(true, repo.loginWithMobile(mobile, "Dav Player").isSuccess)
    repo.adminAdjustBalance(mobile, 4000.0, true, "DEPOSIT", "Live dav seed")
    val provider = com.example.model.AviatorProvider.SPRIBE
    repo.setAviatorProvider(provider)
    repo.resetAviatorToWaitingForTest(provider)

    // 1. Placing Aviator bet records exactly ONE ACTIVE bet (no duplicate from deductBetAmount)
    assertEquals(true, repo.placeAviatorBet(250.0, panelIndex = 1, targetProvider = provider))
    val activeForMobile = repo.liveAviatorBets.value.filter { it.userMobile == mobile && it.status == "ACTIVE" }
    assertEquals(1, activeForMobile.size)
    assertEquals(250.0, activeForMobile.first().amount, 0.01)
    assertEquals(250.0, repo.activeFlightUserBetAmount.value, 0.01)

    // Cancelling refunds & clears active live bet cleanly
    assertEquals(true, repo.cancelAviatorBet(panelIndex = 1, targetProvider = provider))
    assertEquals(0, repo.liveAviatorBets.value.count { it.userMobile == mobile && it.status == "ACTIVE" })
    assertEquals(0.0, repo.activeFlightUserBetAmount.value, 0.01)

    // 2. Queuing a bet while FLYING records a QUEUED live dav entry & activeFlightUserQueuedAmount
    repo.triggerAviatorTakeoffForTest(provider, multiplier = 1.35)
    assertEquals(true, repo.queueNextRoundAviatorBet(400.0, panelIndex = 2, targetProvider = provider))
    val queuedForMobile = repo.liveAviatorBets.value.filter { it.userMobile == mobile && it.status == "QUEUED" }
    assertEquals(1, queuedForMobile.size)
    assertEquals(400.0, queuedForMobile.first().amount, 0.01)
    assertEquals(400.0, repo.activeFlightUserQueuedAmount.value, 0.01)

    // Cancelling queued bet removes it immediately
    repo.cancelQueuedAviatorBet(panelIndex = 2, targetProvider = provider)
    assertEquals(0, repo.liveAviatorBets.value.count { it.userMobile == mobile && it.status == "QUEUED" })
    assertEquals(0.0, repo.activeFlightUserQueuedAmount.value, 0.01)

    // 3. Generic non-Aviator bet via deductBetAmount still records LIVE ACTIVE dav with wallet MRP
    assertEquals(true, repo.deductBetAmount(150.0, "Wingo 30s Bet: Big"))
    val wingoLive = repo.liveAviatorBets.value.firstOrNull { it.userMobile == mobile && it.status == "ACTIVE" }
    assertNotNull(wingoLive)
    assertEquals(150.0, wingoLive?.amount ?: 0.0, 0.01)
    assertEquals(repo.currentUser.value!!.wallet.totalBalance, wingoLive?.userWalletMrp ?: -1.0, 0.01)
  }

  @Test
  fun playerBackgroundAndWaitingTimeTrackingWorks() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val instanceField = GameRepository::class.java.getDeclaredField("instance")
    instanceField.isAccessible = true
    instanceField.set(null, null)

    val repo = GameRepository.getInstance(context)
    repo.setAdminMonitorMode(false)

    val mobile = "9876504411"
    assertEquals(true, repo.loginWithMobile(mobile, "Presence Tester").isSuccess)
    repo.adminAdjustBalance(mobile, 1500.0, true, "DEPOSIT", "Presence seed")

    // 1. Entering Aviator game waiting room stamps waitingStartedAtMs and screen label
    val provider = com.example.model.AviatorProvider.SPRIBE
    repo.setAviatorProvider(provider)
    repo.resetAviatorToWaitingForTest(provider)
    repo.setPlayerOnAviatorScreen(true)

    val waitingUser = repo.currentUser.value!!
    assertEquals(false, waitingUser.isInBackground)
    assertEquals(true, waitingUser.waitingStartedAtMs > 0L)
    assertEquals(true, repo.activeFlightUserWaitingSinceMs.value > 0L)
    assertEquals(provider.brandName, waitingUser.currentScreenLabel)

    // 2. Placing a bet stamps lastBetAtMs cleanly
    assertEquals(true, repo.placeAviatorBet(100.0, panelIndex = 1, targetProvider = provider))
    val betUser = repo.currentUser.value!!
    assertEquals(true, betUser.lastBetAtMs > 0L)
    assertEquals(true, repo.activeFlightUserLastBetAtMs.value > 0L)

    // 3. Moving app to background sets isInBackground = true, stamps backgroundedAtMs, and persists locally
    repo.reportPlayerAppLifecycle(inBackground = true)
    val bgUser = repo.currentUser.value!!
    assertEquals(true, bgUser.isInBackground)
    assertEquals(true, bgUser.backgroundedAtMs > 0L)
    assertEquals(true, repo.activeFlightUserInBackground.value)
    assertEquals(bgUser.backgroundedAtMs, repo.activeFlightUserBackgroundedAtMs.value)

    val persisted = repo.loadUserFromPrefs(mobile)
    assertNotNull(persisted)
    assertEquals(true, persisted?.isInBackground)
    assertEquals(bgUser.backgroundedAtMs, persisted?.backgroundedAtMs ?: 0L)
    assertEquals(betUser.lastBetAtMs, persisted?.lastBetAtMs ?: 0L)
    assertEquals(waitingUser.waitingStartedAtMs, persisted?.waitingStartedAtMs ?: 0L)

    // 4. Returning to foreground clears isInBackground while keeping last backgroundedAtMs
    repo.reportPlayerAppLifecycle(inBackground = false)
    val fgUser = repo.currentUser.value!!
    assertEquals(false, fgUser.isInBackground)
    assertEquals(bgUser.backgroundedAtMs, fgUser.backgroundedAtMs)
    assertEquals(false, repo.activeFlightUserInBackground.value)

    // 5. Elapsed formatting helper checks
    val baseNow = 10_000_000L
    assertEquals("45s pahle", com.example.ui.screens.formatElapsedAgoShort(baseNow - 45_000L, baseNow))
    assertEquals("2m 15s pahle", com.example.ui.screens.formatElapsedAgoShort(baseNow - 135_000L, baseNow))
    assertEquals("1h 5m pahle", com.example.ui.screens.formatElapsedAgoShort(baseNow - 3_900_000L, baseNow))
  }

  @Test
  fun clearStaleLiveBetsAndForceCrashSettleCleanly() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val instanceField = GameRepository::class.java.getDeclaredField("instance")
    instanceField.isAccessible = true
    instanceField.set(null, null)

    val repo = GameRepository.getInstance(context)
    repo.setAdminMonitorMode(false)

    val mobile = "9876507788"
    assertEquals(true, repo.loginWithMobile(mobile, "Real Crash Player").isSuccess)
    repo.adminAdjustBalance(mobile, 2000.0, true, "DEPOSIT", "Crash seed")

    val provider = com.example.model.AviatorProvider.SPRIBE
    repo.setAviatorProvider(provider)
    repo.resetAviatorToWaitingForTest(provider)
    assertEquals(true, repo.placeAviatorBet(200.0, panelIndex = 1, targetProvider = provider))

    // Inject a >90s stale ACTIVE bet and a test-artifact bet via reflection into _liveAviatorBets
    val liveBetsField = GameRepository::class.java.getDeclaredField("_liveAviatorBets")
    liveBetsField.isAccessible = true
    @Suppress("UNCHECKED_CAST")
    val liveBetsFlow = liveBetsField.get(repo) as kotlinx.coroutines.flow.MutableStateFlow<List<com.example.model.AviatorLiveBetRecord>>
    val now = System.currentTimeMillis()
    val staleBet = com.example.model.AviatorLiveBetRecord(
      betId = "STALE_999",
      userId = "SG-STALE",
      userName = "Old Ghost",
      userMobile = "9999911111",
      amount = 500.0,
      status = "ACTIVE",
      timestamp = now - 120_000L,
      isRealPlayer = true
    )
    val fakeTesterBet = com.example.model.AviatorLiveBetRecord(
      betId = "TEST_888",
      userId = "SG-9590",
      userName = "Parity Tester",
      userMobile = "9876502233",
      amount = 300.0,
      status = "ACTIVE",
      timestamp = now - 5_000L,
      isRealPlayer = true
    )
    liveBetsFlow.value = liveBetsFlow.value + listOf(staleBet, fakeTesterBet)

    repo.clearStaleLiveBets()
    val remaining = repo.liveAviatorBets.value
    assertEquals(1, remaining.size)
    assertEquals(mobile, remaining.first().userMobile)
    assertEquals(200.0, remaining.first().amount, 0.01)

    // Takeoff then forceCrashNow must transition FLYING -> CRASHED and record 1.85x in crash history
    repo.triggerAviatorTakeoffForTest(provider, multiplier = 1.85)
    assertEquals(com.example.model.AviatorState.FLYING, repo.aviatorState.value)

    repo.forceCrashNow(provider)
    assertEquals(com.example.model.AviatorState.CRASHED, repo.aviatorState.value)
    assertEquals(1.85, repo.providerCrashHistories.value[provider]?.firstOrNull()?.multiplier ?: 0.0, 0.01)
  }

  @Test
  fun cricketMatchAdminControlBettingSettlementAndRefundWork() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val instanceField = GameRepository::class.java.getDeclaredField("instance")
    instanceField.isAccessible = true
    instanceField.set(null, null)

    val repo = GameRepository.getInstance(context)
    repo.setAdminMonitorMode(false)

    val mobile = "9876508877"
    assertEquals(true, repo.loginWithMobile(mobile, "Cricket Player").isSuccess)
    repo.adminAdjustBalance(mobile, 2000.0, true, "DEPOSIT", "Cricket seed")
    val balBefore = repo.currentUser.value!!.wallet.totalBalance

    // 1. Admin creates a match with two options
    val customMatch = com.example.model.AdminCricketMatch(
      id = "CRIC_TEST_01",
      league = "IPL 2026 Live",
      teamA = "RCB",
      teamB = "KKR",
      scoreA = "155/2 (15.0)",
      scoreB = "Yet to bat",
      status = "OPEN",
      markets = listOf(
        com.example.model.AdminCricketMarket("opt_rcb", "RCB Win", "MATCH_WINNER", 2.00),
        com.example.model.AdminCricketMarket("opt_kkr", "KKR Win", "MATCH_WINNER", 1.90)
      )
    )
    repo.adminUpsertCricketMatch(customMatch)
    assertEquals(true, repo.adminConfig.value.cricketMatches.any { it.id == "CRIC_TEST_01" })

    // 2. Player places winning bet ₹200 on RCB Win (2.00x) and losing bet ₹100 on KKR Win
    val winBetRes = repo.placeCricketMatchBet("CRIC_TEST_01", "opt_rcb", 200.0)
    assertEquals(true, winBetRes.isSuccess)
    val loseBetRes = repo.placeCricketMatchBet("CRIC_TEST_01", "opt_kkr", 100.0)
    assertEquals(true, loseBetRes.isSuccess)
    assertEquals(balBefore - 300.0, repo.currentUser.value!!.wallet.totalBalance, 0.01)

    // Suspended market cannot be bet on
    repo.adminToggleCricketMarketSuspended("CRIC_TEST_01", "opt_kkr", true)
    assertEquals(true, repo.placeCricketMatchBet("CRIC_TEST_01", "opt_kkr", 50.0).isFailure)

    // 3. Admin settles match with winner = opt_rcb -> pays 200 * 2.00 = 400.0 winnings
    val settledCount = repo.adminSettleCricketMatch("CRIC_TEST_01", "opt_rcb")
    assertEquals(2, settledCount)
    assertEquals(balBefore - 300.0 + 400.0, repo.currentUser.value!!.wallet.totalBalance, 0.01)
    val bets = repo.cricketMatchBets.value.filter { it.matchId == "CRIC_TEST_01" }
    assertEquals("WON", bets.first { it.marketId == "opt_rcb" }.status)
    assertEquals("LOST", bets.first { it.marketId == "opt_kkr" }.status)

    // 4. Refund test on a second match
    val refundMatch = customMatch.copy(id = "CRIC_TEST_02")
    repo.adminUpsertCricketMatch(refundMatch)
    val balPreRefundBet = repo.currentUser.value!!.wallet.totalBalance
    assertEquals(true, repo.placeCricketMatchBet("CRIC_TEST_02", "opt_rcb", 150.0).isSuccess)
    assertEquals(balPreRefundBet - 150.0, repo.currentUser.value!!.wallet.totalBalance, 0.01)
    assertEquals(1, repo.adminRefundCricketMatch("CRIC_TEST_02"))
    assertEquals(balPreRefundBet, repo.currentUser.value!!.wallet.totalBalance, 0.01)
    assertEquals("REFUNDED", repo.cricketMatchBets.value.first { it.matchId == "CRIC_TEST_02" }.status)
  }

  @Test
  fun adminPlayerGameAlertAndRingtonePreferenceWork() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GameRepository.getInstance(context)
    repo.setAdminMonitorMode(true)

    com.example.util.PaymentRingtonePlayer.setGameEntryAlertEnabled(context, false)
    assertEquals(false, com.example.util.PaymentRingtonePlayer.refreshConfig(context).gameEntryAlertEnabled)

    com.example.util.PaymentRingtonePlayer.setGameEntryAlertEnabled(context, true)
    assertEquals(true, com.example.util.PaymentRingtonePlayer.refreshConfig(context).gameEntryAlertEnabled)

    repo.triggerTestPlayerGameAlert()
    val activeAlert = repo.latestPlayerGameAlert.value
    assertNotNull(activeAlert)
    assertEquals("ENTERED_GAME", activeAlert?.alertType)
    assertEquals("Test Player", activeAlert?.userName)

    repo.dismissLatestPlayerGameAlert()
    assertEquals(null, repo.latestPlayerGameAlert.value)
    com.example.util.PaymentRingtonePlayer.stop()
  }

  @Test
  fun adminFailUserReferralAndDisabledReferralsFailCleanly() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val instanceField = GameRepository::class.java.getDeclaredField("instance")
    instanceField.isAccessible = true
    instanceField.set(null, null)

    val repo = GameRepository.getInstance(context)

    val inviterRes = repo.registerUser(name = "Inviter Alpha", mobile = "9822200001", pin = "1234")
    assertEquals(true, inviterRes.isSuccess)
    val inviterCode = inviterRes.getOrNull()!!.referralCode

    repo.logout()
    val invitedRes = repo.registerUser(
      name = "Invited Beta",
      mobile = "9822200002",
      pin = "1234",
      referralCode = inviterCode
    )
    assertEquals(true, invitedRes.isSuccess)
    assertEquals("9822200001", invitedRes.getOrNull()!!.referredBy)
    assertEquals(1, repo.allUsers.value.first { it.mobileNumber == "9822200001" }.totalReferrals)
    assertEquals(100.0, repo.allUsers.value.first { it.mobileNumber == "9822200002" }.wallet.bonusBalance, 0.01)

    // 1. Admin marks Invited Beta's referral as FAILED -> reverts referrer count/bonus & blocks re-applying
    val failRes = repo.adminFailUserReferral("9822200002")
    assertEquals(true, failRes.isSuccess)
    val updatedInvited = repo.allUsers.value.first { it.mobileNumber == "9822200002" }
    val updatedInviter = repo.allUsers.value.first { it.mobileNumber == "9822200001" }
    assertEquals("FAILED", updatedInvited.referredBy)
    assertEquals(0.0, updatedInvited.wallet.bonusBalance, 0.01)
    assertEquals(0, updatedInviter.totalReferrals)
    assertEquals(0.0, updatedInviter.referralEarnings, 0.01)

    var reapplyRes: Result<String>? = null
    repo.applyReferralCodeInSettings(inviterCode) { reapplyRes = it }
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
      .idleFor(java.time.Duration.ofMillis(1000))
    assertEquals(true, reapplyRes?.isFailure)

    // 2. Admin disables Refer & Earn globally -> Settings & Signup referral attempts fail
    repo.logout()
    repo.registerUser(name = "Player Gamma", mobile = "9822200003", pin = "1234")
    repo.adminSetReferralEnabled(false)
    assertEquals(false, repo.adminConfig.value.isReferralEnabled)

    var disabledApplyRes: Result<String>? = null
    repo.applyReferralCodeInSettings(inviterCode) { disabledApplyRes = it }
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
      .idleFor(java.time.Duration.ofMillis(1000))
    assertEquals(true, disabledApplyRes?.isFailure)

    repo.logout()
    val signupWhileDisabled = repo.registerUser(
      name = "Player Delta",
      mobile = "9822200004",
      pin = "1234",
      referralCode = inviterCode
    )
    assertEquals(true, signupWhileDisabled.isSuccess)
    assertEquals("FAILED", signupWhileDisabled.getOrNull()!!.referredBy)
    assertEquals(0.0, signupWhileDisabled.getOrNull()!!.wallet.bonusBalance, 0.01)

    // Re-enable for clean state
    repo.adminSetReferralEnabled(true)
    assertEquals(true, repo.adminConfig.value.isReferralEnabled)
  }

  @Test
  fun `verify Car Racing Aviator and 50 unique games catalog with distinct logos names and admin controls`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GameRepository.getInstance(context)

    // 1. Car Racing Aviator title & forced crash admin control
    assertEquals("Car Racing Aviator", AppScreen.CAR_RACING.title)
    repo.setCarRacingForcedCrash(3.75)
    assertEquals(3.75, repo.adminConfig.value.carRacingForcedCrash ?: 0.0, 0.001)
    repo.setCarRacingForcedCrash(null)
    assertEquals(null, repo.adminConfig.value.carRacingForcedCrash)

    // 2. 250 unique luxury casino games catalog invariants (count = 250, unique IDs, unique names, luxury logos & backdrops)
    val games = com.example.model.FiftyGamesCatalog.FIFTY_NEW_GAMES
    assertEquals(250, games.size)
    assertEquals(250, games.map { it.id }.distinct().size)
    assertEquals(250, games.map { it.name }.distinct().size)
    assertEquals(250, games.map { it.number }.distinct().size)
    assertEquals(50, games.map { it.logoResId }.distinct().size)
    assert(games.map { it.luxuryBackdropResId }.distinct().size >= 10)
    games.forEach { def ->
      assert(def.name.isNotBlank())
      assert(def.logoResId != 0)
      assert(def.luxuryBackdropResId != 0)
      assert(def.crestGlyph.isNotBlank())
      assertEquals(def, com.example.model.FiftyGamesCatalog.findById(def.id))
    }

    // 3. Individual & bulk Admin controls for the 250 luxury casino games
    repo.toggleFiftyGame("g250_150", enabled = false)
    assert("g250_150" in repo.adminConfig.value.disabledFiftyGameIds)
    repo.toggleFiftyGame("g250_150", enabled = true)
    assert("g250_150" !in repo.adminConfig.value.disabledFiftyGameIds)

    repo.toggleAllFiftyGames(enabled = false)
    assertEquals(250, repo.adminConfig.value.disabledFiftyGameIds.size)
    repo.toggleAllFiftyGames(enabled = true)
    assertEquals(0, repo.adminConfig.value.disabledFiftyGameIds.size)

    repo.setFiftyGamesOutcomeMode("PLAYER_WIN")
    assertEquals("PLAYER_WIN", repo.adminConfig.value.fiftyGamesOutcomeMode)
    repo.setFiftyGamesOutcomeMode("FAIR")
    assertEquals("FAIR", repo.adminConfig.value.fiftyGamesOutcomeMode)
    repo.setFiftyGamesOutcomeMode("HOUSE_WIN")
    assertEquals("HOUSE_WIN", repo.adminConfig.value.fiftyGamesOutcomeMode)
  }

  @Test
  fun `verify master non aviator YES NO and RANDOM STEALTH control leaves aviator untouched`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val instanceField = GameRepository::class.java.getDeclaredField("instance")
    instanceField.isAccessible = true
    instanceField.set(null, null)

    val repo = GameRepository.getInstance(context)

    // Configure custom Aviator state to verify it is NEVER overwritten
    repo.toggleNewGame("aviator", true)
    repo.setAviatorOutcomeMode("PLAYER_WIN")
    repo.setCrashMode(com.example.model.CrashControlMode.RIGGED_FIXED, 7.25)
    val avSnap = repo.adminConfig.value

    // 1. Option 1: YES (Player Wins across all non-Aviator games)
    repo.setAllNonAviatorGamesControl("YES")
    val yesCfg = repo.adminConfig.value
    assertEquals("YES", yesCfg.nonAviatorMasterMode)
    assertEquals("PLAYER_WIN", yesCfg.colorParityOutcomeMode)
    assertEquals(true, yesCfg.colorParityPlayerWins)
    assertEquals("PLAYER_WIN", yesCfg.bigSmallOutcomeMode)
    assertEquals("PLAYER_WIN", yesCfg.spinOutcomeMode)
    assertEquals(com.example.model.TeenPattiRigMode.PLAYER_WIN, yesCfg.teenPattiMode)
    assertEquals(com.example.model.LudoRigMode.PLAYER_WIN, yesCfg.ludoRigMode)
    assertEquals("PLAYER_WIN", yesCfg.carRacingOutcomeMode)
    assertEquals("PLAYER_WIN", yesCfg.cricketOutcomeMode)
    assertEquals("JACKPOT_777", yesCfg.fruitsOutcomeMode)
    assertEquals("HIGH_FLY", yesCfg.eagleRigMode)
    assertEquals("ALWAYS_WIN", yesCfg.minesRigMode)
    assertEquals("PLAYER_WIN", yesCfg.blackjackOutcomeMode)
    assertEquals("PLAYER_WIN", yesCfg.lotteryClub91Suite.k3OutcomeMode)
    assertEquals("PLAYER_WIN", yesCfg.damanSuite.damanHiLoOutcomeMode)
    assertEquals("PLAYER_WIN", yesCfg.winfixSuite.winfixExchangeOutcomeMode)
    assertEquals("PLAYER_WIN", yesCfg.fiftyGamesOutcomeMode)
    // Aviator untouched!
    assertEquals(avSnap.isAviatorEnabled, yesCfg.isAviatorEnabled)
    assertEquals(avSnap.aviatorOutcomeMode, yesCfg.aviatorOutcomeMode)
    assertEquals(avSnap.aviatorPlayerWins, yesCfg.aviatorPlayerWins)
    assertEquals(avSnap.crashMode, yesCfg.crashMode)
    assertEquals(avSnap.fixedNextCrashValue, yesCfg.fixedNextCrashValue, 0.001)
    assertEquals(avSnap.autoKillPlayer, yesCfg.autoKillPlayer)

    // 2. Option 2: NO (Player Loses across all non-Aviator games)
    repo.setAllNonAviatorGamesControl("NO")
    val noCfg = repo.adminConfig.value
    assertEquals("NO", noCfg.nonAviatorMasterMode)
    assertEquals("HOUSE_WIN", noCfg.colorParityOutcomeMode)
    assertEquals(false, noCfg.colorParityPlayerWins)
    assertEquals(com.example.model.LudoRigMode.BOT_WIN, noCfg.ludoRigMode)
    assertEquals("FORCE_LOSS", noCfg.fruitsOutcomeMode)
    assertEquals("EARLY_CRASH", noCfg.eagleRigMode)
    assertEquals("EARLY_BOMB", noCfg.minesRigMode)
    assertEquals("HOUSE_WIN", noCfg.carRacingOutcomeMode)
    assertEquals("HOUSE_WIN", noCfg.fiftyGamesOutcomeMode)
    assertEquals("HOUSE_WIN", noCfg.winfixSuite.winfixBaccaratOutcomeMode)
    assertEquals(avSnap.crashMode, noCfg.crashMode)
    assertEquals(avSnap.fixedNextCrashValue, noCfg.fixedNextCrashValue, 0.001)

    // 3. Option 3: RANDOM_STEALTH (Customer suspects nothing, player loses overall)
    repo.setAllNonAviatorGamesControl("RANDOM_STEALTH")
    val stealthCfg = repo.adminConfig.value
    assertEquals("RANDOM_STEALTH", stealthCfg.nonAviatorMasterMode)
    assertEquals("RANDOM_STEALTH", stealthCfg.carRacingOutcomeMode)
    assertEquals("RANDOM_STEALTH", stealthCfg.fiftyGamesOutcomeMode)
    assertEquals("HOUSE_WIN", stealthCfg.colorParityOutcomeMode)
    assertEquals("EARLY_BOMB", stealthCfg.minesRigMode)
    assertEquals(avSnap.crashMode, stealthCfg.crashMode)
    assertEquals(avSnap.fixedNextCrashValue, stealthCfg.fixedNextCrashValue, 0.001)

    // High-stake bets (>= 80) never trigger bait win under RANDOM_STEALTH
    val reg = repo.registerUser(name = "Stealth Tester", mobile = "9833300011", pin = "1234")
    assertEquals(true, reg.isSuccess)
    repo.adminAdjustBalance("9833300011", 5000.0, isAdd = true)
    repeat(10) {
      assertEquals(true, repo.deductBetAmount(150.0, "50 New Game High Bet"))
      assertEquals("RANDOM_STEALTH", repo.adminConfig.value.fiftyGamesOutcomeMode)
      assertEquals(false, repo.adminConfig.value.colorParityPlayerWins)
    }

    // Small bets (< 80) stay overwhelmingly house-loss with occasional brief bait that resets
    var smallBaitHits = 0
    repeat(15) {
      assertEquals(true, repo.deductBetAmount(20.0, "50 New Game Small Bet"))
      if (repo.adminConfig.value.fiftyGamesOutcomeMode == "PLAYER_WIN") {
        smallBaitHits++
        repo.recordWin(30.0, "50 New Game Win")
        assertEquals("RANDOM_STEALTH", repo.adminConfig.value.fiftyGamesOutcomeMode)
      }
    }
    assert(smallBaitHits in 1..3) { "Expected rare subtle bait wins on small bets, got $smallBaitHits" }

    // Persistence across repository reload
    repo.setAllNonAviatorGamesControl("RANDOM_STEALTH")
    instanceField.set(null, null)
    val reloaded = GameRepository.getInstance(context)
    assertEquals("RANDOM_STEALTH", reloaded.adminConfig.value.nonAviatorMasterMode)
    assertEquals("RANDOM_STEALTH", reloaded.adminConfig.value.fiftyGamesOutcomeMode)
  }

  @Test
  fun `verify aviator bet limit presets 20 50 80 100 and on off toggle`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val instanceField = GameRepository::class.java.getDeclaredField("instance")
    instanceField.isAccessible = true
    instanceField.set(null, null)

    val repo = GameRepository.getInstance(context)
    repo.setAdminMonitorMode(false)
    val mobile = "9833399123"
    assertEquals(true, repo.loginWithMobile(mobile, "Aviator Limit Tester").isSuccess)
    repo.adminAdjustBalance(mobile, 5000.0, isAdd = true)

    val provider = com.example.model.AviatorProvider.SPRIBE
    repo.setAviatorProvider(provider)

    // 1. Verify 20 / 50 / 80 / 100 presets enable the rule with exact limits
    listOf(20.0, 50.0, 80.0, 100.0).forEach { preset ->
      repo.setAviatorAutoCrashAbove(enabled = true, amount = preset, targetMultiplier = 1.10)
      val cfg = repo.adminConfig.value
      assertEquals(true, cfg.isAviatorAutoCrashAboveEnabled)
      assertEquals(preset, cfg.aviatorAutoCrashAboveAmount, 0.001)
      assertEquals(1.10, cfg.aviatorAutoCrashTargetValue, 0.001)
      assertEquals("AUTO", cfg.aviatorOutcomeMode)
      assertEquals(false, cfg.autoKillPlayer)
    }

    // 2. Verify persistence across repository reload
    repo.setAviatorAutoCrashAbove(enabled = true, amount = 50.0, targetMultiplier = 1.02)
    instanceField.set(null, null)
    val reloaded = GameRepository.getInstance(context)
    reloaded.setAdminMonitorMode(false)
    assertEquals(true, reloaded.adminConfig.value.isAviatorAutoCrashAboveEnabled)
    assertEquals(50.0, reloaded.adminConfig.value.aviatorAutoCrashAboveAmount, 0.001)
    assertEquals(1.02, reloaded.adminConfig.value.aviatorAutoCrashTargetValue, 0.001)

    assertEquals(true, reloaded.loginWithMobile(mobile, "Aviator Limit Tester").isSuccess)
    reloaded.setAviatorProvider(provider)
    reloaded.setAviatorStealthLoss(enabled = false)
    reloaded.setCrashMode(com.example.model.CrashControlMode.HOUSE_PROFIT)
    reloaded.setAviatorAutoCrashAbove(enabled = true, amount = 50.0, targetMultiplier = 1.02)

    // 3. Bet equal to limit (<= 50) does NOT trigger bet-limit crash (falls through to HOUSE_PROFIT >= 1.04)
    reloaded.resetAviatorToWaitingForTest(provider)
    assertEquals(true, reloaded.placeAviatorBet(50.0, panelIndex = 1, targetProvider = provider))
    reloaded.triggerAviatorTakeoffForTest(provider, multiplier = 1.01)
    assertEquals(true, reloaded.aviatorTargetCrashDisplay.value >= 1.04)

    // 4. Single bet strictly above limit (60 > 50) triggers bet-limit crash at configured target (1.02x)
    reloaded.resetAviatorToWaitingForTest(provider)
    assertEquals(true, reloaded.placeAviatorBet(60.0, panelIndex = 1, targetProvider = provider))
    reloaded.triggerAviatorTakeoffForTest(provider, multiplier = 1.01)
    assertEquals(1.02, reloaded.aviatorTargetCrashDisplay.value, 0.001)

    // 5. Combined Panel 1 + Panel 2 bets strictly above limit (30 + 30 = 60 > 50) also trigger crash (1.10x)
    reloaded.setAviatorAutoCrashAbove(enabled = true, amount = 50.0, targetMultiplier = 1.10)
    reloaded.resetAviatorToWaitingForTest(provider)
    assertEquals(true, reloaded.placeAviatorBet(30.0, panelIndex = 1, targetProvider = provider))
    assertEquals(true, reloaded.placeAviatorBet(30.0, panelIndex = 2, targetProvider = provider))
    reloaded.triggerAviatorTakeoffForTest(provider, multiplier = 1.01)
    assertEquals(1.10, reloaded.aviatorTargetCrashDisplay.value, 0.001)

    // 6. Explicit OFF disables bet-limit crash even for large bets (> 100)
    reloaded.setAviatorAutoCrashAbove(enabled = false, amount = 50.0, targetMultiplier = 1.02)
    assertEquals(false, reloaded.adminConfig.value.isAviatorAutoCrashAboveEnabled)
    reloaded.resetAviatorToWaitingForTest(provider)
    assertEquals(true, reloaded.placeAviatorBet(150.0, panelIndex = 1, targetProvider = provider))
    reloaded.triggerAviatorTakeoffForTest(provider, multiplier = 1.01)
    assertEquals(true, reloaded.aviatorTargetCrashDisplay.value >= 1.04)
  }

  @Test
  fun `verify player receives system notification and in app alert when deposit approved`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    org.robolectric.Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
    val shadowNm = org.robolectric.Shadows.shadowOf(nm)
    nm.cancelAll()

    val instanceField = GameRepository::class.java.getDeclaredField("instance")
    instanceField.isAccessible = true
    instanceField.set(null, null)

    val repo = GameRepository.getInstance(app)
    repo.setAdminMonitorMode(false)

    val mobile = "9833355577"
    assertEquals(true, repo.loginWithMobile(mobile, "Deposit Notif Tester").isSuccess)
    repo.dismissApprovedDepositPopup()

    // 1. Player submits Add Money deposit request (status = PENDING)
    val submitted = repo.depositViaGateway(
      amount = 500.0,
      utrNumber = "UTR8877665544",
      paymentMethod = "PhonePe UPI"
    )
    assertEquals(true, submitted)

    val pendingTxn = repo.transactions.value.firstOrNull {
      it.userMobile == mobile &&
        it.type == com.example.model.TransactionType.DEPOSIT &&
        it.status == com.example.model.TransactionStatus.PENDING
    }
    assertNotNull(pendingTxn)
    // Before approval: no approved popup and no approved system notification yet
    assertEquals(null, repo.approvedDepositPopup.value)
    assertEquals(0, shadowNm.allNotifications.size)

    // 2. Deposit gets APPROVED -> Player must receive System Notification + In-App Alert + Popup
    repo.approveTransaction(pendingTxn!!.id, agentRemark = "Success")

    val popup = repo.approvedDepositPopup.value
    assertNotNull(popup)
    assertEquals(pendingTxn.id, popup?.txnId)
    assertEquals(500.0, popup?.amount ?: 0.0, 0.001)

    val approvedInApp = repo.inAppNotifications.value.firstOrNull {
      it.badgeText == "SUCCESS" && it.message.contains(pendingTxn.id)
    }
    assertNotNull(approvedInApp)
    assertEquals(true, approvedInApp?.title?.contains("500.00") == true)
    assertNotNull(repo.activeInAppBanner.value)

    val sysNotifs = shadowNm.allNotifications
    assertEquals(1, sysNotifs.size)
    val sysTitle = sysNotifs.first().extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString() ?: ""
    assertEquals(true, sysTitle.contains("500.00") && sysTitle.contains("Success"))

    // 3. Duplicate approval / re-reconcile does not re-fire system notification
    repo.approveTransaction(pendingTxn.id, agentRemark = "Success")
    assertEquals(1, shadowNm.allNotifications.size)
  }

  @Test
  fun `verify screenshot gmail otp options smtp normalization api providers and hashed otp challenges`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val instanceField = GameRepository::class.java.getDeclaredField("instance")
    instanceField.isAccessible = true
    instanceField.set(null, null)

    val repo = GameRepository.getInstance(context)

    // 1. SMTP host normalization & SSRF guard
    assertEquals("smtp.gmail.com", com.example.util.GmailOtpDispatcher.normalizeSmtpHost("https://gmail.com"))
    assertEquals("smtp.gmail.com", com.example.util.GmailOtpDispatcher.normalizeSmtpHost("gmail.com"))
    assertEquals("smtp.gmail.com", com.example.util.GmailOtpDispatcher.normalizeSmtpHost(""))
    assertEquals("", com.example.util.GmailOtpDispatcher.normalizeSmtpHost("127.0.0.1"))
    assertEquals("", com.example.util.GmailOtpDispatcher.normalizeSmtpHost("localhost"))
    assertEquals("", com.example.util.GmailOtpDispatcher.normalizeSmtpHost("169.254.169.254"))

    // 2. Random 4-digit and 6-digit OTP generation
    val otp4 = com.example.util.GmailOtpDispatcher.generateNumericOtp(4)
    val otp6 = com.example.util.GmailOtpDispatcher.generateNumericOtp(6)
    assertEquals(4, otp4.length)
    assertEquals(true, otp4.all { it.isDigit() })
    assertEquals(6, otp6.length)
    assertEquals(true, otp6.all { it.isDigit() })

    // 3. Invalid 16-digit App Password (<12 chars) is rejected cleanly
    var rejectStatus = true
    repo.updateGmailOtpMethodSettings(
      isGmailOtpEnabled = true,
      requireGmailOtpOnLogin = true,
      providerId = "GMAIL_SMTP",
      otpLength = 6,
      smtpHost = "https://gmail.com",
      smtpPort = 587,
      smtpEmail = "sender.test@gmail.com",
      smtpAppPasswordInput = "shortpwd",
      emailApiService = "BREVO",
      emailApiSenderEmail = "noreply@example.com",
      emailApiDomain = "",
      emailApiKeyInput = ""
    ) { ok, _ -> rejectStatus = ok }
    assertEquals(false, rejectStatus)

    // 4. Valid Direct Gmail SMTP & Email API settings save encrypted secrets & persist non-secret fields across reload
    var saveOk = false
    repo.updateGmailOtpMethodSettings(
      isGmailOtpEnabled = true,
      requireGmailOtpOnLogin = true,
      providerId = "GMAIL_SMTP",
      otpLength = 6,
      smtpHost = "https://gmail.com",
      smtpPort = 587,
      smtpEmail = "sender.test@gmail.com",
      smtpAppPasswordInput = "abcd efgh ijkl mnop",
      emailApiService = "BREVO",
      emailApiSenderEmail = "noreply@example.com",
      emailApiDomain = "",
      emailApiKeyInput = "xkeysib-test-token-value"
    ) { ok, _ -> saveOk = ok }

    assertEquals(true, saveOk)
    assertEquals("GMAIL_SMTP", repo.adminConfig.value.gmailOtpProvider)
    assertEquals(6, repo.adminConfig.value.gmailOtpLength)
    assertEquals("smtp.gmail.com", repo.adminConfig.value.gmailSmtpHost)
    assertEquals(587, repo.adminConfig.value.gmailSmtpPort)
    assertEquals("sender.test@gmail.com", repo.adminConfig.value.gmailSmtpEmail)
    assertEquals(true, repo.adminConfig.value.isGmailSmtpPasswordSaved)
    assertEquals(true, repo.adminConfig.value.isEmailApiKeySaved)

    // Confirm raw secret is NEVER stored in plaintext SharedPreferences
    val prefs = context.getSharedPreferences("ganesh_games_pref", Context.MODE_PRIVATE)
    val storedSmtpEnc = prefs.getString("gmail_smtp_app_password_enc", "") ?: ""
    val storedApiEnc = prefs.getString("email_api_key_enc", "") ?: ""
    assertEquals(false, storedSmtpEnc.contains("abcdefghijklmnop"))
    assertEquals(false, storedApiEnc.contains("xkeysib-test-token-value"))

    // Reload repository & confirm persistence
    instanceField.set(null, null)
    val reloaded = GameRepository.getInstance(context)
    assertEquals("GMAIL_SMTP", reloaded.adminConfig.value.gmailOtpProvider)
    assertEquals(6, reloaded.adminConfig.value.gmailOtpLength)
    assertEquals(587, reloaded.adminConfig.value.gmailSmtpPort)
    assertEquals("BREVO", reloaded.adminConfig.value.emailApiService)
    assertEquals(true, reloaded.hasSavedGmailSmtpPassword())
    assertEquals(true, reloaded.hasSavedEmailApiKey())

    // 5. Hashed OTP Challenge store -> verifies matching 6-digit OTP once, rejects wrong & reuse
    val testOtp = "482910"
    reloaded.storeHashedEmailOtpChallenge("player@gmail.com", "LOGIN", testOtp, 6, 5, "GMAIL_SMTP")

    // Verify plaintext OTP is NOT anywhere in SharedPreferences
    val allPrefValues = prefs.all.values.joinToString(" ") { it?.toString().orEmpty() }
    assertEquals(false, allPrefValues.contains(testOtp))

    val wrongRes = reloaded.verifyGmailOtpChallengeForTest("player@gmail.com", "LOGIN", "000000")
    assertEquals(true, wrongRes.isFailure)

    val okRes = reloaded.verifyGmailOtpChallengeForTest("player@gmail.com", "LOGIN", testOtp)
    assertEquals(true, okRes.isSuccess)

    // Single-use enforcement
    val reuseRes = reloaded.verifyGmailOtpChallengeForTest("player@gmail.com", "LOGIN", testOtp)
    assertEquals(true, reuseRes.isFailure)

    // 6. Email API error extraction (Resend/Brevo/SendGrid formats) & Apps Script redirect safety
    assertEquals(
      "You can only send testing emails to your own email address.",
      com.example.util.GmailOtpDispatcher.extractApiErrorMessage(
        """{"statusCode":403,"name":"validation_error","message":"You can only send testing emails to your own email address."}"""
      )
    )
    assertEquals(
      "The from address does not match a verified Sender Identity",
      com.example.util.GmailOtpDispatcher.extractApiErrorMessage(
        """{"errors":[{"message":"The from address does not match a verified Sender Identity","field":"from"}]}"""
      )
    )
    assertEquals(
      true,
      com.example.util.SecurityCryptoHelper.isSafeHttpsUrl("https://script.google.com/macros/s/AKfycbxTest/exec")
    )
    assertEquals(
      true,
      com.example.util.SecurityCryptoHelper.isSafeHttpsUrl("https://script.googleusercontent.com/macros/echo?user_content_key=abc")
    )
    assertEquals(
      false,
      com.example.util.SecurityCryptoHelper.isSafeHttpsUrl("http://script.google.com/macros/s/AKfycbxTest/exec")
    )
    assertEquals(
      false,
      com.example.util.SecurityCryptoHelper.isSafeHttpsUrl("https://192.168.1.10/otp/send")
    )

    // 7. Apps Script /dev & editor URL rejection + template hardening + SMTP RFC-5322 Base64 headers
    assertEquals(
      true,
      com.example.util.SecureOtpProxyClient.validateAppsScriptExecUrl("https://script.google.com/macros/s/AKfycbxTest/dev") != null
    )
    assertEquals(
      true,
      com.example.util.SecureOtpProxyClient.validateAppsScriptExecUrl("https://script.google.com/home/projects/abc/edit") != null
    )
    assertEquals(
      null,
      com.example.util.SecureOtpProxyClient.validateAppsScriptExecUrl("https://script.google.com/macros/s/AKfycbxTest/exec")
    )
    assertEquals(true, com.example.util.SecureOtpProxyClient.APPS_SCRIPT_SECURE_OTP_PROXY.contains("function doGet"))
    assertEquals(true, com.example.util.SecureOtpProxyClient.APPS_SCRIPT_SECURE_OTP_PROXY.contains("catch (err)"))

    var badDevUrlRejected = true
    reloaded.updateGmailOtpMethodSettings(
      isGmailOtpEnabled = true,
      requireGmailOtpOnLogin = false,
      providerId = "APPS_SCRIPT",
      otpLength = 6,
      smtpHost = "smtp.gmail.com",
      smtpPort = 465,
      smtpEmail = "",
      smtpAppPasswordInput = "",
      emailApiService = "RESEND",
      emailApiSenderEmail = "",
      emailApiDomain = "",
      emailApiKeyInput = "",
      proxyUrl = "https://script.google.com/macros/s/AKfycbxTest/dev"
    ) { ok, _ -> badDevUrlRejected = ok }
    assertEquals(false, badDevUrlRejected)

    var clearProxyOk = false
    reloaded.updateGmailOtpMethodSettings(
      isGmailOtpEnabled = true,
      requireGmailOtpOnLogin = false,
      providerId = "APPS_SCRIPT",
      otpLength = 6,
      smtpHost = "smtp.gmail.com",
      smtpPort = 465,
      smtpEmail = "",
      smtpAppPasswordInput = "",
      emailApiService = "RESEND",
      emailApiSenderEmail = "",
      emailApiDomain = "",
      emailApiKeyInput = "",
      proxyUrl = ""
    ) { ok, _ -> clearProxyOk = ok }
    assertEquals(true, clearProxyOk)
    assertEquals("", reloaded.adminConfig.value.otpBackendProxyUrl)

    val smtpPayload = com.example.util.GmailOtpDispatcher.buildSmtpMessagePayload(
      cleanSender = "sender@gmail.com",
      cleanRecipient = "player@gmail.com",
      cleanSubject = "🔐 Real OTP Code - 51CLUB",
      body = "OTP CODE : 482910"
    )
    assertEquals(true, smtpPayload.contains("Date: "))
    assertEquals(true, smtpPayload.contains("Message-ID: <otp."))
    assertEquals(true, smtpPayload.contains("Content-Transfer-Encoding: base64"))
  }

  @Test
  fun `upiPaymentHelper builds NPCI compliant uri and extracts mobile number`() {
    val uriStr = com.example.util.UpiPaymentHelper.buildUpiPaymentUri(
      upiId = "abhi12015@fam",
      payeeName = "51CLUB",
      amountInr = 200.0,
      txnRef = "51C200123",
      note = "51CLUB Recharge"
    )
    val parsed = android.net.Uri.parse(uriStr)
    assertEquals("upi", parsed.scheme)
    assertEquals("pay", parsed.host)
    assertEquals("abhi12015@fam", parsed.getQueryParameter("pa"))
    assertEquals("51CLUB", parsed.getQueryParameter("pn"))
    assertEquals("51C200123", parsed.getQueryParameter("tr"))
    assertEquals("51CLUB Recharge", parsed.getQueryParameter("tn"))
    assertEquals("200.00", parsed.getQueryParameter("am"))
    assertEquals("INR", parsed.getQueryParameter("cu"))

    assertEquals("9876543210", com.example.util.UpiPaymentHelper.extractUpiMobileIfPresent("9876543210@fam"))
    assertEquals(null, com.example.util.UpiPaymentHelper.extractUpiMobileIfPresent("abhi12015@fam"))
  }

  @Test
  fun `refundManagement credits wallet prevents duplicate refund and records ledger`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GameRepository.getInstance(context)
    repo.setAdminMonitorMode(false)

    val mobile = "9777712345"
    repo.loginWithMobile(mobile, "Refund Tester")
    val startUser = repo.currentUser.value!!
    val initialDeposit = startUser.wallet.depositBalance
    val initialWinnings = startUser.wallet.winningsBalance

    val failedDepTxn = com.example.model.TransactionRecord(
      id = "DEP-REF-TEST-1",
      userName = startUser.name,
      userMobile = mobile,
      type = com.example.model.TransactionType.DEPOSIT,
      amount = 500.0,
      status = com.example.model.TransactionStatus.REJECTED,
      paymentMethod = "PhonePe UPI",
      utrNumber = "555111222333",
      upiId = "abhi12015@fam",
      remarks = "Debited from bank but deposit failed"
    )
    repo.addTransaction(failedDepTxn)

    // 1. Issue refund to Deposit Wallet
    val refRes = repo.processRefundTransaction(
      txnId = failedDepTxn.id,
      reason = "UPI payment failed auto-debit",
      targetWallet = "DEPOSIT",
      creditToWallet = true
    )
    assertEquals(true, refRes.success)
    assertNotNull(refRes.refundTxnId)
    assertEquals(initialDeposit + 500.0, repo.currentUser.value!!.wallet.depositBalance, 0.01)

    val updatedOrig = repo.transactions.value.find { it.id == failedDepTxn.id }!!
    assertEquals(true, repo.isTransactionRefunded(updatedOrig))
    assertEquals(true, updatedOrig.agentRemark.contains("REFUNDED"))

    val ledgerEntry = repo.transactions.value.find { it.id == refRes.refundTxnId }!!
    assertEquals(true, repo.isRefundEntry(ledgerEntry))
    assertEquals(com.example.model.TransactionType.ADMIN_CREDIT, ledgerEntry.type)
    assertEquals(500.0, ledgerEntry.amount, 0.01)

    // 2. Duplicate refund on same transaction must be blocked
    val dupRes = repo.processRefundTransaction(txnId = failedDepTxn.id)
    assertEquals(false, dupRes.success)
    assertEquals(initialDeposit + 500.0, repo.currentUser.value!!.wallet.depositBalance, 0.01)

    // 3. Direct manual refund to Winnings Wallet
    val manualRes = repo.issueManualRefund(
      userIdOrMobile = mobile,
      amount = 250.0,
      reason = "Network crash compensation",
      targetWallet = "WINNINGS",
      utrRef = "MANUTR999",
      creditToWallet = true
    )
    assertEquals(true, manualRes.success)
    assertEquals(initialWinnings + 250.0, repo.currentUser.value!!.wallet.winningsBalance, 0.01)
  }

  @Test
  fun `classicTableAndSlotGamesListHasUniqueLogosNamesAndAdminControls`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GameRepository.getInstance(context)
    repo.setAdminMonitorMode(false)

    val expectedNames = listOf(
      "Dice", "Sic Bo Dice", "Craps", "Chuck-a-Luck", "Keno", "Bingo", "Plinko",
      "Wheel of Fortune", "Hi-Lo", "Lucky Dice", "Crash", "Dream Catcher",
      "Monopoly Live", "Crazy Time", "Lightning Roulette", "Mega Wheel",
      "Book of Ra", "Starburst", "Mega Joker", "Wild West Slots", "Treasure Slots",
      "Diamond Slots", "Teen Patti", "3 Patti Gold", "Poker", "Texas Hold'em",
      "Omaha Poker", "Rummy", "Indian Rummy", "Flush", "High Card", "Red Dog"
    )
    val newList = com.example.model.FiftyGamesCatalog.CLASSIC_TABLE_GAMES
    assertEquals(32, newList.size)
    assertEquals(32, newList.map { it.logoResId }.distinct().size)
    expectedNames.forEach { name ->
      val def = newList.firstOrNull { it.name == name }
      assertNotNull("Missing game: $name", def)
      assert(def!!.logoResId != 0)
      assertEquals(def, com.example.model.FiftyGamesCatalog.findById(def.id))
    }

    // Verify Admin toggle works on new games
    repo.toggleFiftyGame("g_nl_27", enabled = false)
    assert("g_nl_27" in repo.adminConfig.value.disabledFiftyGameIds)
    repo.toggleFiftyGame("g_nl_27", enabled = true)
    assert("g_nl_27" !in repo.adminConfig.value.disabledFiftyGameIds)
  }

  @Test
  fun withdrawalBlockedUntilPreviousSucceedsOrFails() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GameRepository.getInstance(context)
    repo.setAdminMonitorMode(false)

    val mobile = "9900112244"
    assert(repo.loginWithMobile(mobile, "Withdraw Tester").isSuccess)
    repo.adminAdjustBalance(mobile, amount = 2000.0, isAdd = true, walletType = "WINNINGS", remark = "Seed winnings")

    // First withdrawal should succeed
    val first = repo.requestWithdrawal(amount = 300.0, upiId = "tester@upi")
    assertEquals(true, first.isSuccess)
    val pendingTxn = repo.getPendingWithdrawalForUser(mobile)
    assertNotNull(pendingTxn)
    val balanceAfterFirst = repo.currentUser.value!!.wallet.winningsBalance

    // Second withdrawal (even with empty/low amount or valid amount) must fail with "Request Already Created"
    val secondInvalidAmt = repo.requestWithdrawal(amount = 0.0, upiId = "")
    assertEquals(true, secondInvalidAmt.isFailure)
    assertEquals("Request Already Created", secondInvalidAmt.exceptionOrNull()?.message)

    val secondValidAmt = repo.requestWithdrawal(amount = 200.0, upiId = "tester@upi")
    assertEquals(true, secondValidAmt.isFailure)
    assertEquals("Request Already Created", secondValidAmt.exceptionOrNull()?.message)
    assertEquals(balanceAfterFirst, repo.currentUser.value!!.wallet.winningsBalance, 0.01)

    // "Request Already Created" failure must immediately trigger a FAILED Gmail alert to techboy8416@gmail.com
    val lockedAlert = repo.emailAlertLogs.value.firstOrNull {
      it.playerMobile == mobile && it.type == "WITHDRAWAL_FAILED"
    }
    assertNotNull(lockedAlert)
    assert(lockedAlert!!.recipients.contains("techboy8416@gmail.com"))
    assert(lockedAlert.body.contains("Request Already Created", ignoreCase = true))

    // Once approved (Success), a new withdrawal should be allowed
    repo.approveTransaction(pendingTxn!!.id, agentRemark = "Paid")
    assertEquals(null, repo.getPendingWithdrawalForUser(mobile))
    val third = repo.requestWithdrawal(amount = 200.0, upiId = "tester@upi")
    assertEquals(true, third.isSuccess)
    val secondPending = repo.getPendingWithdrawalForUser(mobile)
    assertNotNull(secondPending)

    // Blocked again while second withdrawal is pending
    val fourthBlocked = repo.requestWithdrawal(amount = 200.0, upiId = "tester@upi")
    assertEquals(true, fourthBlocked.isFailure)
    assertEquals("Request Already Created", fourthBlocked.exceptionOrNull()?.message)

    // Once rejected (Fail), a new withdrawal should be allowed again
    repo.rejectTransaction(secondPending!!.id, reason = "Bank error")
    assertEquals(null, repo.getPendingWithdrawalForUser(mobile))
    val fifth = repo.requestWithdrawal(amount = 200.0, upiId = "tester@upi")
    assertEquals(true, fifth.isSuccess)
  }

  @Test
  fun transactionFailureTriggersEmailAlertLogToTechboy8416() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GameRepository.getInstance(context)
    repo.setAdminMonitorMode(false)

    val mobile = "9900778899"
    assert(repo.loginWithMobile(mobile, "Alert Tester").isSuccess)

    // 1. Failed deposit (below min amount) must immediately log a FAILED Gmail alert to techboy8416@gmail.com
    val badDepositOk = repo.depositViaGateway(
      amount = 10.0,
      utrNumber = "123456789012",
      paymentMethod = "UPI"
    )
    assertEquals(false, badDepositOk)

    val depFailAlert = repo.emailAlertLogs.value.firstOrNull {
      it.playerMobile == mobile && it.type == "DEPOSIT_FAILED"
    }
    assertNotNull(depFailAlert)
    assert(depFailAlert!!.recipients.contains("techboy8416@gmail.com"))
    assert(depFailAlert.subject.contains("FAILED"))
    assert(depFailAlert.body.contains("below minimum", ignoreCase = true))

    // 2. Failed withdrawal (insufficient winnings balance) must immediately log a FAILED Gmail alert
    val badWithdraw = repo.requestWithdrawal(amount = 5000.0, upiId = "alert@upi")
    assertEquals(true, badWithdraw.isFailure)

    val withFailAlert = repo.emailAlertLogs.value.firstOrNull {
      it.playerMobile == mobile && it.type == "WITHDRAWAL_FAILED"
    }
    assertNotNull(withFailAlert)
    assert(withFailAlert!!.recipients.contains("techboy8416@gmail.com"))
    assert(withFailAlert.subject.contains("FAILED"))
    assert(withFailAlert.body.contains("Insufficient winnings", ignoreCase = true))

    // 3. Even if admin Gmail config is cleared, failure payload MUST still include techboy8416@gmail.com
    repo.updateGmailAlertSettings(
      isEnabled = true,
      adminGmail = "",
      sendToPlayer = true,
      sendToAdmin = false,
      webhookUrl = ""
    )
    val dummyFailedTxn = com.example.model.TransactionRecord(
      id = "DFAIL-TEST",
      userName = "Alert Tester",
      userMobile = mobile,
      type = com.example.model.TransactionType.DEPOSIT,
      amount = 200.0,
      status = com.example.model.TransactionStatus.REJECTED,
      paymentMethod = "UPI"
    )
    val (recipients, subject, body) = repo.buildGmailPayloadForTransaction(
      txn = dummyFailedTxn,
      user = repo.currentUser.value,
      stageOverride = "FAILED",
      failureReason = "Cloud sync failed: permission denied"
    )
    assert(recipients.contains("techboy8416@gmail.com"))
    assert(subject.contains("FAILED"))
    assert(body.contains("permission denied", ignoreCase = true))
  }

  @Test
  fun directPlayerGmailFromTechboy8416Works() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GameRepository.getInstance(context)
    repo.setAdminMonitorMode(false)

    // Default sender must be techboy8416@gmail.com
    assertEquals("techboy8416@gmail.com", repo.resolveSenderGmail())

    val p1Mobile = "9911223344"
    val p1Email = "playerone.test@gmail.com"
    assert(repo.loginWithMobile(p1Mobile, "Player One").isSuccess)
    assert(repo.updateUserEmailPreferences(p1Email, true).isSuccess)

    // Direct message to single player
    repo.sendDirectGmailToPlayer(
      recipientEmail = p1Email,
      subject = "Welcome Bonus",
      message = "Aapke account me bonus offer active hai!",
      playerName = "Player One",
      playerMobile = p1Mobile
    )

    val directLog = repo.emailAlertLogs.value.firstOrNull {
      it.type == "ADMIN_DIRECT_MSG" && it.recipients == p1Email
    }
    assertNotNull(directLog)
    assert(directLog!!.body.contains("techboy8416@gmail.com"))
    assert(directLog.body.contains("Aapke account me bonus offer active hai!"))
    assertEquals("Welcome Bonus", directLog.subject)

    // Broadcast message to all players with saved Gmail
    repo.sendDirectGmailToAllPlayers(
      subject = "Server Notice",
      message = "New tournament live now!"
    )

    val broadcastLog = repo.emailAlertLogs.value.firstOrNull {
      it.type == "ADMIN_DIRECT_MSG_ALL"
    }
    assertNotNull(broadcastLog)
    assert(broadcastLog!!.recipients.contains(p1Email))
    assert(broadcastLog.body.contains("techboy8416@gmail.com"))
    assert(broadcastLog.body.contains("New tournament live now!"))
  }

  @Test
  fun adminOperationsHubEngineAndConfigWork() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GameRepository.getInstance(context)
    repo.setAdminMonitorMode(false)

    // 1. RTP & Crash config sanitization and persistence
    val nextCfg = com.example.model.RtpAndRiskConfig(
      globalRtpPercent = 95.5,
      aviatorRtpPercent = 96.5,
      colorParityRtpPercent = 94.0,
      slotsRtpPercent = 95.0,
      liveCasinoRtpPercent = 97.0,
      crashMaxMultiplier = 250.0,
      crashAlgorithmMode = "CONTROLLED_RTP",
      highWithdrawalAlertAmount = 4000.0,
      highDepositAlertAmount = 20000.0,
      abnormalWinRatioThreshold = 1.30,
      maxPendingWithdrawalsAlertCount = 3
    )
    repo.updateRtpAndRiskConfig(nextCfg)
    assertEquals(95.5, repo.adminConfig.value.globalRtpPercent, 0.01)
    assertEquals(96.5, repo.adminConfig.value.aviatorRtpPercent, 0.01)
    assertEquals("CONTROLLED_RTP", repo.adminConfig.value.crashAlgorithmMode)
    assertEquals(250.0, repo.adminConfig.value.crashMaxMultiplier, 0.01)

    // 2. Crash simulator determinism & cap
    val simA = com.example.util.ProvablyFairEngine.simulateCrashBatch("seedA", "clientA", 1L, 10, 96.5, 250.0)
    val simB = com.example.util.ProvablyFairEngine.simulateCrashBatch("seedA", "clientA", 1L, 10, 96.5, 250.0)
    assertEquals(10, simA.size)
    assertEquals(simA.map { it.multiplier }, simB.map { it.multiplier })
    assert(simA.all { it.multiplier in 1.00..250.0 })

    // 3. Risk, Fraud & Reports engine on real data
    val u1 = com.example.model.User(
      id = "U1", name = "Alpha", mobileNumber = "9000000001",
      wallet = com.example.model.Wallet(depositBalance = 1000.0, winningsBalance = 500.0),
      savedBank = com.example.model.SavedBankAccount(upiId = "shared@upi")
    )
    val u2 = com.example.model.User(
      id = "U2", name = "Beta", mobileNumber = "9000000002",
      wallet = com.example.model.Wallet(depositBalance = 2000.0, winningsBalance = 0.0),
      savedBank = com.example.model.SavedBankAccount(upiId = "shared@upi")
    )
    val txns = listOf(
      com.example.model.TransactionRecord("D1", "Alpha", "9000000001", com.example.model.TransactionType.DEPOSIT, 5000.0, com.example.model.TransactionStatus.APPROVED, "UPI", utrNumber = "DUPUTR999999"),
      com.example.model.TransactionRecord("D2", "Beta", "9000000002", com.example.model.TransactionType.DEPOSIT, 5000.0, com.example.model.TransactionStatus.PENDING, "UPI", utrNumber = "DUPUTR999999"),
      com.example.model.TransactionRecord("W1", "Alpha", "9000000001", com.example.model.TransactionType.WITHDRAWAL, 4500.0, com.example.model.TransactionStatus.PENDING, "UPI"),
      com.example.model.TransactionRecord("W2", "Alpha", "9000000001", com.example.model.TransactionType.WITHDRAWAL, 1000.0, com.example.model.TransactionStatus.APPROVED, "UPI", gstCharge = 30.0),
      com.example.model.TransactionRecord("B1", "Alpha", "9000000001", com.example.model.TransactionType.GAME_BET, 2000.0, com.example.model.TransactionStatus.APPROVED, "Aviator"),
      com.example.model.TransactionRecord("GW1", "Alpha", "9000000001", com.example.model.TransactionType.GAME_WIN, 3000.0, com.example.model.TransactionStatus.APPROVED, "Aviator")
    )

    val risk = com.example.util.AdminOperationsEngine.computeRiskSnapshot(listOf(u1, u2), txns, nextCfg)
    assertEquals(3500.0, risk.totalWalletLiability, 0.01)
    assertEquals(4500.0, risk.pendingWithdrawalExposure, 0.01)
    assertEquals(4000.0, risk.netHouseCashflow, 0.01)

    val fraud = com.example.util.AdminOperationsEngine.detectFraudAlerts(listOf(u1, u2), txns, nextCfg)
    assert(fraud.any { it.category == "DUPLICATE_UTR" })
    assert(fraud.any { it.category == "MULTI_ACCOUNT_UPI" })
    assert(fraud.any { it.category == "ABNORMAL_WIN_RATIO" })
    assert(fraud.any { it.category == "HIGH_VALUE_WITHDRAWAL" })

    val report = com.example.util.AdminOperationsEngine.computeFinancialReport(txns, com.example.util.ReportTimeframe.ALL, 95.5)
    assertEquals(5000.0, report.approvedDeposits, 0.01)
    assertEquals(1000.0, report.approvedWithdrawals, 0.01)
    assertEquals(30.0, report.totalGstCollected, 0.01)
    assertEquals(-1000.0, report.grossGamingRevenue, 0.01)
    assertEquals(150.0, report.realizedRtpPct, 0.01)
    assert(report.gameBreakdown.any { it.gameName == "Aviator" })
  }

  @Test
  fun aviatorRandomStealthModeActivatesAndPersists() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GameRepository.getInstance(context)

    repo.setAviatorStealthLoss(
      enabled = true,
      crashOnCashoutTap = true,
      strategy = "RANDOM_STEALTH",
      maxMult = 1.60
    )

    val cfg = repo.adminConfig.value
    assertEquals(true, cfg.aviatorStealthLossEnabled)
    assertEquals(true, cfg.aviatorCrashOnCashoutTap)
    assertEquals("RANDOM_STEALTH", cfg.aviatorStealthStrategy)
    assertEquals(1.60, cfg.aviatorStealthMaxMult, 0.001)
    assertEquals(false, cfg.autoKillPlayer)
    assertEquals(false, cfg.aviatorPlayerWins)
    assertEquals("AUTO", cfg.aviatorOutcomeMode)
    assertEquals(com.example.model.CrashControlMode.STANDARD_FAIR, cfg.crashMode)

    // Unknown strategy falls back to RANDOM_STEALTH safely
    repo.setAviatorStealthLoss(enabled = true, strategy = "UNKNOWN_STRATEGY")
    assertEquals("RANDOM_STEALTH", repo.adminConfig.value.aviatorStealthStrategy)
  }

  @Test
  fun allCatalogGamesHaveValidLuxuryLogoResources() {
    val classic = com.example.model.FiftyGamesCatalog.CLASSIC_TABLE_GAMES
    val luxury = com.example.model.FiftyGamesCatalog.FIFTY_NEW_GAMES
    assert(classic.size == 32)
    assert(luxury.size >= 50)

    val all = com.example.model.FiftyGamesCatalog.ALL_CATALOG_GAMES
    all.forEach { def ->
      assert(def.logoResId != 0)
      assert(def.luxuryBackdropResId != 0)
      // CLASSIC_TABLE_GAMES should use distinct luxury backdrops instead of duplicating flat XMLs
      if (def.id.startsWith("g_nl_")) {
        assert(def.luxuryBackdropResId != def.logoResId)
      }
    }

    // Verify newly added bespoke luxury logos resolve to valid non-zero drawable IDs
    assert(com.example.R.drawable.img_dragongems_clash_logo != 0)
    assert(com.example.R.drawable.img_vortex_logo != 0)
    assert(com.example.R.drawable.img_k3_lottery_logo != 0)
    assert(com.example.R.drawable.img_5d_lottery_logo != 0)
    assert(com.example.R.drawable.img_trx_win_logo != 0)
    assert(com.example.R.drawable.img_moto_racing_logo != 0)
  }

  @Test
  fun singleTransactionDepositProofPdfExportsSuccessfully() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val txn = com.example.model.TransactionRecord(
      id = "DEP-PROOF-1001",
      userName = "Rohan Sharma",
      userMobile = "9876543210",
      type = com.example.model.TransactionType.DEPOSIT,
      amount = 500.0,
      status = com.example.model.TransactionStatus.APPROVED,
      paymentMethod = "UPI (PhonePe)",
      utrNumber = "432198765432",
      upiId = "abhi12015@fam",
      agentRemark = "Credited to wallet",
      timestamp = 1734768000000L
    )

    val hash1 = com.example.util.StatementExporter.buildTransactionProofHash(txn)
    val hash2 = com.example.util.StatementExporter.buildTransactionProofHash(txn)
    assertEquals(16, hash1.length)
    assertEquals(hash1, hash2)
    assert(hash1.all { it in '0'..'9' || it in 'A'..'F' })

    val proofText = com.example.util.StatementExporter.buildTransactionProofText(
      txn = txn,
      playerName = "Rohan Sharma",
      playerId = "USR-901",
      merchantUpiId = "abhi12015@fam",
      currentWalletBalance = 1250.0
    )
    assert(proofText.contains("SUCCESS (CREDITED)"))
    assert(proofText.contains("500.00"))
    assert(proofText.contains("432198765432"))
    assert(proofText.contains("DEP-PROOF-1001"))
    assert(proofText.contains("9876543210"))
    assert(proofText.contains(hash1))
    assert(proofText.contains("1,250.00") || proofText.contains("1250.00"))

    val exportResult = com.example.util.StatementExporter.generateAndSaveTransactionReceiptPdf(
      context = context,
      txn = txn,
      playerName = "Rohan Sharma",
      playerId = "USR-901",
      merchantUpiId = "abhi12015@fam",
      currentDepositBalance = 750.0,
      currentTotalWalletBalance = 1250.0
    )
    assertEquals(true, exportResult.success)
    assertEquals("application/pdf", exportResult.mimeType)
    assert(exportResult.fileName.contains("RECEIPT"))
    assert(exportResult.cacheFile != null && exportResult.cacheFile!!.exists() && exportResult.cacheFile!!.length() > 0L)
    val pdfContent = exportResult.cacheFile!!.readText(Charsets.US_ASCII)
    assert(pdfContent.startsWith("%PDF-"))
    assert(pdfContent.contains("%%EOF"))
    assert(pdfContent.contains("DEP-PROOF-1001"))
    assert(pdfContent.contains("432198765432"))
    assert(pdfContent.contains(hash1))
  }

  @Test
  fun aviatorMultiplierColorThresholdIsWhiteAt150AndGreenAt151() {
    assertEquals(false, com.example.ui.screens.aviatorIsGreenMultiplier(1.00))
    assertEquals(false, com.example.ui.screens.aviatorIsGreenMultiplier(1.49))
    assertEquals(false, com.example.ui.screens.aviatorIsGreenMultiplier(1.50))
    assertEquals(false, com.example.ui.screens.aviatorIsGreenMultiplier(1.504))
    assertEquals(true, com.example.ui.screens.aviatorIsGreenMultiplier(1.505))
    assertEquals(true, com.example.ui.screens.aviatorIsGreenMultiplier(1.51))
    assertEquals(true, com.example.ui.screens.aviatorIsGreenMultiplier(2.00))
    assertEquals(androidx.compose.ui.graphics.Color.White, com.example.ui.screens.aviatorMultiplierColor(1.50))
    assertEquals(com.example.ui.theme.NeonGreen, com.example.ui.screens.aviatorMultiplierColor(1.51))
    assertEquals(com.example.ui.theme.NeonGreen, com.example.ui.screens.aviatorMultiplierColor(10.00))
    assertEquals(com.example.ui.theme.NeonGreen, com.example.ui.screens.aviatorMultiplierColor(100.00))
  }

  @Test
  fun depositRequiresScreenshotAndBlocksDuplicateUtr() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GameRepository.getInstance(context)
    val uniqueUtr = "998877665544"

    // 1. Direct UTR submit without screenshot must be blocked
    val noPhotoOk = repo.depositViaGateway(
      amount = 500.0,
      utrNumber = uniqueUtr,
      paymentMethod = "UPI (BharatPe Gateway)",
      receiptImageBase64 = "",
      requireScreenshot = true
    )
    assertEquals(false, noPhotoOk)
    assert(repo.lastDepositError.contains("photo", ignoreCase = true))

    // 2. Submit with screenshot + unique UTR succeeds
    val firstOk = repo.depositViaGateway(
      amount = 500.0,
      utrNumber = uniqueUtr,
      paymentMethod = "UPI (BharatPe Gateway)",
      receiptImageBase64 = "data:image/jpeg;base64,VALIDPROOFIMAGE",
      requireScreenshot = true
    )
    assertEquals(true, firstOk)
    assertEquals(true, repo.isUtrAlreadySubmitted(uniqueUtr))
    assertEquals(true, repo.isUtrAlreadySubmitted(" 9988-7766-5544 "))

    // 3. Same UTR submitted again must be blocked with exact "UTR already submit" error
    val dupOk = repo.depositViaGateway(
      amount = 500.0,
      utrNumber = " $uniqueUtr ",
      paymentMethod = "UPI (BharatPe Gateway)",
      receiptImageBase64 = "data:image/jpeg;base64,ANOTHERPROOF",
      requireScreenshot = true
    )
    assertEquals(false, dupOk)
    assertEquals("UTR already submit", repo.lastDepositError)
  }

  @Test
  fun depositNotificationsStayEnabledWhileGamePlayAlertsAreDisabled() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val cfg = com.example.util.PaymentRingtonePlayer.refreshConfig(context)
    assertEquals(true, cfg.isEnabled)
    assertEquals(false, cfg.gameEntryAlertEnabled)

    val repo = GameRepository.getInstance(context)
    val genuineDeposit = com.example.model.TransactionRecord(
      id = "DEP-9901", userName = "Player", userMobile = "9876543210",
      type = com.example.model.TransactionType.DEPOSIT, amount = 500.0,
      status = com.example.model.TransactionStatus.APPROVED, paymentMethod = "UPI (BharatPe Gateway)"
    )
    val gameBet = com.example.model.TransactionRecord(
      id = "BET-9901", userName = "Player", userMobile = "9876543210",
      type = com.example.model.TransactionType.GAME_BET, amount = 100.0,
      status = com.example.model.TransactionStatus.APPROVED, paymentMethod = "Aviator"
    )
    val gameWin = com.example.model.TransactionRecord(
      id = "WIN-9901", userName = "Player", userMobile = "9876543210",
      type = com.example.model.TransactionType.GAME_WIN, amount = 250.0,
      status = com.example.model.TransactionStatus.APPROVED, paymentMethod = "Aviator"
    )
    val spoofedGameAsDeposit = genuineDeposit.copy(id = "WIN-9902", paymentMethod = "Aviator Game")
    val refundAsDeposit = genuineDeposit.copy(id = "REF-9903", paymentMethod = "Refund")

    assertEquals(true, repo.shouldEmitDepositNotificationForTxn(genuineDeposit))
    assertEquals(false, repo.shouldEmitDepositNotificationForTxn(gameBet))
    assertEquals(false, repo.shouldEmitDepositNotificationForTxn(gameWin))
    assertEquals(false, repo.shouldEmitDepositNotificationForTxn(spoofedGameAsDeposit))
    assertEquals(false, repo.shouldEmitDepositNotificationForTxn(refundAsDeposit))
  }

  @Test
  fun freshInstallHasNoAutoLoggedInNumberAndClearsZeroBalanceDummySession() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("ganesh_games_pref", Context.MODE_PRIVATE)
    val instanceField = GameRepository::class.java.getDeclaredField("instance").apply { isAccessible = true }

    // 1. Fresh install: completely empty preferences
    prefs.edit().clear().commit()
    instanceField.set(null, null)
    val freshRepo = GameRepository.getInstance(context)
    assertEquals(null, freshRepo.currentUser.value)
    assertEquals(true, freshRepo.allUsers.value.isEmpty())
    assertEquals(null, prefs.getString("active_session_mobile", null))
    assertEquals(true, freshRepo.refreshUserBalance().isFailure)
    assertEquals(null, freshRepo.currentUser.value)

    // 2. Old install migration: previously auto-logged-in dummy 9876543210 with 0 balance & 0 games
    prefs.edit()
      .clear()
      .putString("active_session_mobile", "9876543210")
      .putString("u_9876543210_id", "51C-7821")
      .putString("u_9876543210_name", "51CLUB VIP Member")
      .putFloat("u_9876543210_dep", 0f)
      .putFloat("u_9876543210_win", 0f)
      .putFloat("u_9876543210_bon", 0f)
      .putInt("u_9876543210_games", 0)
      .commit()
    instanceField.set(null, null)
    val migratedRepo = GameRepository.getInstance(context)
    assertEquals(null, migratedRepo.currentUser.value)
    assertEquals(null, prefs.getString("active_session_mobile", null))

    // 3. Explicit login with a new number persists across reload, and logout stays logged out
    val loginRes = migratedRepo.loginWithMobile("9911223344", "New Player")
    assertEquals(true, loginRes.isSuccess)
    assertEquals("9911223344", migratedRepo.currentUser.value?.mobileNumber)

    instanceField.set(null, null)
    val reloadedLoggedInRepo = GameRepository.getInstance(context)
    assertEquals("9911223344", reloadedLoggedInRepo.currentUser.value?.mobileNumber)

    reloadedLoggedInRepo.logout()
    assertEquals(null, reloadedLoggedInRepo.currentUser.value)
    assertEquals(null, prefs.getString("active_session_mobile", null))

    instanceField.set(null, null)
    val afterLogoutRepo = GameRepository.getInstance(context)
    assertEquals(null, afterLogoutRepo.currentUser.value)
    assertEquals(null, prefs.getString("active_session_mobile", null))
  }

  @Test
  fun mobileRechargeFlowHandlesValidationCashbackAndRefund() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("ganesh_games_pref", Context.MODE_PRIVATE)
    val instanceField = GameRepository::class.java.getDeclaredField("instance").apply { isAccessible = true }

    prefs.edit().clear().commit()
    instanceField.set(null, null)

    val repo = GameRepository.getInstance(context)
    assertEquals(listOf("Jio", "Airtel", "Vi", "BSNL"), com.example.model.MobileRechargeCatalog.operators)
    assertEquals(1.5, com.example.model.MobileRechargeCatalog.CASHBACK_RATE_PCT, 0.001)
    assertEquals(24, com.example.model.MobileRechargeCatalog.SLA_HOURS)
    assertEquals(3.0, com.example.model.MobileRechargeCatalog.computeCashback(200.0), 0.001)

    // Login & seed exact wallet split (₹300 deposit + ₹200 winning = ₹500 total)
    assertEquals(true, repo.loginWithMobile("9988776655", "Recharge Tester").isSuccess)
    prefs.edit()
      .putFloat("u_9988776655_dep", 300f)
      .putString("u_9988776655_dep_str", "300.0")
      .putFloat("u_9988776655_win", 200f)
      .putString("u_9988776655_win_str", "200.0")
      .putFloat("u_9988776655_bon", 0f)
      .putString("u_9988776655_bon_str", "0.0")
      .commit()
    instanceField.set(null, null)
    val fundedRepo = GameRepository.getInstance(context)
    assertEquals(500.0, fundedRepo.currentUser.value?.wallet?.totalBalance ?: 0.0, 0.001)

    // Validation failures
    assertEquals(true, fundedRepo.submitMobileRechargeRequest("12345", "Jio", "Delhi", 200.0).isFailure)
    assertEquals(true, fundedRepo.submitMobileRechargeRequest("9876501234", "OtherOp", "Delhi", 200.0).isFailure)
    assertEquals(true, fundedRepo.submitMobileRechargeRequest("9876501234", "Jio", "Delhi", 600.0).isFailure)
    assertEquals(true, fundedRepo.submitMobileRechargeRequest("9876501234", "Jio", "Delhi", 5.0).isFailure)

    // 1. Submit Jio ₹200 recharge -> deducts from deposit first, holds 1.5% cashback preview (₹3.00)
    val firstReq = fundedRepo.submitMobileRechargeRequest(
      rechargeNumber = "9876501234",
      operator = "Jio",
      circle = "Delhi NCR",
      amount = 200.0,
      planLabel = "1.5GB/Day • 28 Days"
    )
    assertEquals(true, firstReq.isSuccess)
    val rec1 = firstReq.getOrThrow()
    assertEquals(com.example.model.RechargeStatus.PENDING, rec1.status)
    assertEquals(3.0, rec1.cashbackAmount, 0.001)
    assertEquals(false, rec1.cashbackCredited)
    assertEquals(200.0, rec1.deductedFromDeposit, 0.001)
    assertEquals(0.0, rec1.deductedFromWinnings, 0.001)
    assertEquals(100.0, fundedRepo.currentUser.value?.wallet?.depositBalance ?: 0.0, 0.001)
    assertEquals(200.0, fundedRepo.currentUser.value?.wallet?.winningsBalance ?: 0.0, 0.001)

    // 2. Admin approves -> credits exact 1.5% cashback (₹3.00) once, blocks double-approve
    val approved = fundedRepo.adminApproveMobileRecharge(rec1.id, "JIO-TXN-7788", "Done")
    assertEquals(true, approved.isSuccess)
    assertEquals(com.example.model.RechargeStatus.SUCCESS, approved.getOrThrow().status)
    assertEquals(true, approved.getOrThrow().cashbackCredited)
    assertEquals(103.0, fundedRepo.currentUser.value?.wallet?.depositBalance ?: 0.0, 0.001)
    assertEquals(303.0, fundedRepo.currentUser.value?.wallet?.totalBalance ?: 0.0, 0.001)
    assertEquals(true, fundedRepo.adminApproveMobileRecharge(rec1.id, "DUP").isFailure)
    assertEquals(303.0, fundedRepo.currentUser.value?.wallet?.totalBalance ?: 0.0, 0.001)

    // 3. Submit BSNL ₹250 recharge (spans deposit ₹103 + winnings ₹147)
    val secondReq = fundedRepo.submitMobileRechargeRequest(
      rechargeNumber = "9412345678",
      operator = "BSNL",
      circle = "UP East",
      amount = 250.0,
      planLabel = "Bharat 4G Plan"
    )
    assertEquals(true, secondReq.isSuccess)
    val rec2 = secondReq.getOrThrow()
    assertEquals(103.0, rec2.deductedFromDeposit, 0.001)
    assertEquals(147.0, rec2.deductedFromWinnings, 0.001)
    assertEquals(53.0, fundedRepo.currentUser.value?.wallet?.totalBalance ?: 0.0, 0.001)

    // 4. Admin rejects & refunds -> restores exact deposit + winnings split, blocks double-refund
    val rejected = fundedRepo.adminRejectAndRefundMobileRecharge(rec2.id, "Operator server down")
    assertEquals(true, rejected.isSuccess)
    assertEquals(com.example.model.RechargeStatus.REJECTED, rejected.getOrThrow().status)
    assertEquals(103.0, fundedRepo.currentUser.value?.wallet?.depositBalance ?: 0.0, 0.001)
    assertEquals(200.0, fundedRepo.currentUser.value?.wallet?.winningsBalance ?: 0.0, 0.001)
    assertEquals(303.0, fundedRepo.currentUser.value?.wallet?.totalBalance ?: 0.0, 0.001)
    assertEquals(true, fundedRepo.adminRejectAndRefundMobileRecharge(rec2.id, "Dup reject").isFailure)
    assertEquals(303.0, fundedRepo.currentUser.value?.wallet?.totalBalance ?: 0.0, 0.001)
  }

  @Test
  fun adminRefundAndAddMoneyKeepLocalGuardsAndGameHistoryVisible() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("ganesh_games_pref", Context.MODE_PRIVATE)
    val instanceField = GameRepository::class.java.getDeclaredField("instance").apply { isAccessible = true }
    prefs.edit().clear().commit()
    instanceField.set(null, null)

    val repo = GameRepository.getInstance(context)
    repo.setAdminMonitorMode(true)
    assertEquals(true, repo.loginWithMobile("9811223344", "History Player").isSuccess)

    // 1. Add money -> optimistic admin user write guard recorded immediately
    val adjustRes = repo.adminAdjustBalance("9811223344", 500.0, isAdd = true, walletType = "DEPOSIT", remark = "Add check")
    assertEquals(true, adjustRes.isSuccess)
    assertEquals(500.0, adjustRes.getOrThrow().wallet.depositBalance, 0.001)

    val userGuardField = GameRepository::class.java.getDeclaredField("pendingLocalAdminUserWrites").apply { isAccessible = true }
    @Suppress("UNCHECKED_CAST")
    val userGuards = userGuardField.get(repo) as java.util.concurrent.ConcurrentHashMap<String, Pair<com.example.model.User, Long>>
    assertEquals(true, userGuards.containsKey("9811223344"))
    assertEquals(500.0, userGuards["9811223344"]?.first?.wallet?.depositBalance ?: 0.0, 0.001)

    // 2. Seed a pending deposit & refund it -> optimistic transaction override guard prevents revert
    val depTxn = com.example.model.TransactionRecord(
      id = "DEP-GUARD-1",
      userName = "History Player",
      userMobile = "9811223344",
      type = com.example.model.TransactionType.DEPOSIT,
      amount = 200.0,
      status = com.example.model.TransactionStatus.PENDING,
      paymentMethod = "UPI"
    )
    repo.addTransaction(depTxn)
    val refRes = repo.processRefundTransaction(depTxn.id, reason = "UPI failed", targetWallet = "DEPOSIT", creditToWallet = true)
    assertEquals(true, refRes.success)
    assertEquals(700.0, repo.allUsers.value.find { it.mobileNumber == "9811223344" }?.wallet?.depositBalance ?: 0.0, 0.001)

    val txnGuardField = GameRepository::class.java.getDeclaredField("pendingLocalTxnOverrides").apply { isAccessible = true }
    @Suppress("UNCHECKED_CAST")
    val txnGuards = txnGuardField.get(repo) as java.util.concurrent.ConcurrentHashMap<String, Pair<com.example.model.TransactionRecord, Long>>
    assertEquals(true, txnGuards.containsKey("DEP-GUARD-1"))
    assertEquals(true, txnGuards["DEP-GUARD-1"]?.first?.remarks?.contains("[REFUNDED]") == true)

    // 3. Record multiple game bets/wins and verify Admin game history sees all of them
    repo.addTransaction(
      com.example.model.TransactionRecord(
        id = "BET-AV-1", userName = "History Player", userMobile = "9811223344",
        type = com.example.model.TransactionType.GAME_BET, amount = 50.0,
        status = com.example.model.TransactionStatus.APPROVED, paymentMethod = "Aviator Crash"
      )
    )
    repo.addTransaction(
      com.example.model.TransactionRecord(
        id = "WIN-AV-1", userName = "History Player", userMobile = "9811223344",
        type = com.example.model.TransactionType.GAME_WIN, amount = 125.0,
        status = com.example.model.TransactionStatus.APPROVED, paymentMethod = "Aviator Crash"
      )
    )
    repo.addTransaction(
      com.example.model.TransactionRecord(
        id = "BET-DT-1", userName = "History Player", userMobile = "9811223344",
        type = com.example.model.TransactionType.GAME_BET, amount = 100.0,
        status = com.example.model.TransactionStatus.APPROVED, paymentMethod = "Dragon Tiger"
      )
    )
    val gameTxns = repo.transactions.value.filter {
      it.userMobile == "9811223344" && (it.type == com.example.model.TransactionType.GAME_BET || it.type == com.example.model.TransactionType.GAME_WIN)
    }
    assertEquals(3, gameTxns.size)
    assertEquals(true, gameTxns.any { it.paymentMethod.contains("Aviator") })
    assertEquals(true, gameTxns.any { it.paymentMethod.contains("Dragon Tiger") })
  }

  @Test
  fun upiIdMaskingShowsOnlyLast4Digits() {
    assertEquals("••••3210", com.example.util.UpiPaymentHelper.maskUpiIdLast4("9876543210@ybl"))
    assertEquals("••••2015", com.example.util.UpiPaymentHelper.maskUpiIdLast4("abhi12015@fam"))
    assertEquals("••••name", com.example.util.UpiPaymentHelper.maskUpiIdLast4("rohitname@okaxis"))
    assertEquals("", com.example.util.UpiPaymentHelper.maskUpiIdLast4(""))
    assertEquals("••••12", com.example.util.UpiPaymentHelper.maskUpiIdLast4("12"))
    assertEquals(
      "Withdrawal Request to UPI: ••••3210",
      com.example.util.UpiPaymentHelper.maskUpiIdsInText("Withdrawal Request to UPI: 9876543210@ybl")
    )
    assertEquals(
      "Contact help@gmail.com or pay ••••2015",
      com.example.util.UpiPaymentHelper.maskUpiIdsInText("Contact help@gmail.com or pay abhi12015@fam")
    )
    // Player-facing proof text must mask UPI ID while admin default keeps full UPI ID
    val txn = com.example.model.TransactionRecord(
      id = "WD-MASK-1",
      userName = "Mask Player",
      userMobile = "9876543210",
      type = com.example.model.TransactionType.WITHDRAWAL,
      amount = 500.0,
      status = com.example.model.TransactionStatus.APPROVED,
      upiId = "9876543210@ybl",
      paymentMethod = "UPI"
    )
    val playerProof = com.example.util.StatementExporter.buildTransactionProofText(txn, maskUpiForPlayer = true)
    assertEquals(true, playerProof.contains("••••3210"))
    assertEquals(false, playerProof.contains("9876543210@ybl"))
    val adminProof = com.example.util.StatementExporter.buildTransactionProofText(txn, maskUpiForPlayer = false)
    assertEquals(true, adminProof.contains("9876543210@ybl"))
  }

  @Test
  fun supportChatRotatesTenAgentsAndStoresCategoriesAndAttachments() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    context.getSharedPreferences("support_chat_prefs", Context.MODE_PRIVATE).edit().clear().apply()

    val expectedAgents = listOf(
      "Ravi", "Manoj", "Rahim", "Amit", "Shakshi",
      "Kuldeep", "Abhay", "Vandhana", "Puja", "Yogita"
    )
    assertEquals(expectedAgents, com.example.model.SupportChatCatalog.agentNames)

    val assigned = (1..11).map { com.example.model.SupportChatCatalog.assignNextAgent(context) }
    assertEquals(expectedAgents + listOf("Ravi"), assigned)
    assertEquals(10, assigned.take(10).toSet().size)

    assertEquals(
      com.example.model.SupportChatCategory.DEPOSIT,
      com.example.model.SupportChatCatalog.categoryFromKey("deposit")
    )
    assertEquals(
      com.example.model.SupportChatCategory.WITHDRAWAL,
      com.example.model.SupportChatCatalog.categoryFromKey("WITHDRAWAL")
    )
    assertEquals(
      com.example.model.SupportChatCategory.OTHER,
      com.example.model.SupportChatCatalog.categoryFromKey("unknown")
    )

    val msg = com.example.model.SupportChatMessage(
      id = "TEST-CHAT-1",
      userId = "9876543210",
      userName = "Test Player",
      userMobile = "9876543210",
      sender = "user",
      text = "Withdrawal receipt attached",
      category = com.example.model.SupportChatCategory.WITHDRAWAL.key,
      agentName = "Shakshi",
      attachmentType = com.example.model.ChatAttachmentType.DOCUMENT,
      attachmentUri = "data:text/plain;base64,SGVsbG8=",
      attachmentFileName = "notes.txt",
      attachmentMimeType = "text/plain"
    )
    assertEquals("WITHDRAWAL", msg.category)
    assertEquals("Shakshi", msg.agentName)
    assertEquals(com.example.model.ChatAttachmentType.DOCUMENT, msg.attachmentType)
    assertEquals("notes.txt", msg.attachmentFileName)
    assertEquals("text/plain", msg.attachmentMimeType)
  }

  @Test
  fun supportCallDndAndScreenshotGreetingWork() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("Ravi.l", com.example.model.SupportChatCatalog.formatAgentHandle("Ravi"))
    assertEquals("Ravi.l", com.example.model.SupportChatCatalog.formatAgentHandle("Ravi.l"))
    val greeting = com.example.model.SupportChatCatalog.buildWelcomeGreeting("Ravi", "51 Club")
    assertEquals(true, greeting.contains("Welcome to 51 Club"))
    assertEquals(true, greeting.contains("I am Ravi.l to assist you today."))

    val instanceField = GameRepository::class.java.getDeclaredField("instance")
    instanceField.isAccessible = true
    instanceField.set(null, null)
    val repo = GameRepository.getInstance(context)

    // Turn DND ON -> Player calls must be blocked immediately as BUSY_DND
    repo.setSupportCallsDoNotDisturb(true)
    assertEquals(true, repo.supportCallSettings.value.doNotDisturb)
    val blockedCall = repo.startSupportCall("9876543210", "Abhay9125", "Ravi", "WITHDRAWAL", "player")
    assertEquals(com.example.model.SupportCallStatus.BUSY_DND, blockedCall.status)

    // Turn DND OFF -> Player calls ring Admin Panel and can be accepted/ended
    repo.setSupportCallsDoNotDisturb(false)
    assertEquals(false, repo.supportCallSettings.value.doNotDisturb)
    val liveCall = repo.startSupportCall("9876543210", "Abhay9125", "Ravi", "WITHDRAWAL", "player")
    assertEquals(com.example.model.SupportCallStatus.RINGING, liveCall.status)

    repo.acceptSupportCall(liveCall.id, "Ravi")
    assertEquals(
      com.example.model.SupportCallStatus.ACCEPTED,
      repo.supportCalls.value.first { it.id == liveCall.id }.status
    )

    repo.endSupportCall(liveCall.id)
    assertEquals(
      com.example.model.SupportCallStatus.ENDED,
      repo.supportCalls.value.first { it.id == liveCall.id }.status
    )

    // Verify Game New ID category & 1-second chat notification chime constant
    assertEquals(
      com.example.model.SupportChatCategory.NEW_ID,
      com.example.model.SupportChatCatalog.categoryFromKey("NEW_ID")
    )
    assertEquals(
      com.example.model.SupportChatCategory.NEW_ID,
      com.example.model.SupportChatCatalog.categoryFromKey("Game New ID")
    )
    assertEquals(1000L, com.example.util.SupportMessageAlert.CHIME_DURATION_MS)
  }
}




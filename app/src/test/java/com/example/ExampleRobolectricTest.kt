package com.example

import android.content.Context
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.EqubMember
import com.example.data.repository.CsvJsonBackupHelper
import com.example.data.repository.FileExportImportHelper
import com.example.data.repository.MemberMiniAppGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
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
    assertEquals("ዕቁብ ምሕደራ", appName)
  }

  @Test
  fun `export xlsx csv json mini app and list backups safely`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val sample = EqubMember.seedSampleMember()

    val xlsxBytes = com.example.data.repository.XlsxExportHelper.exportMembersToXlsx(
      listOf(sample),
      com.example.data.model.MemberFilter.NEGATIVE
    )
    val xlsxResult = FileExportImportHelper.saveExportBytes(
      context = context,
      fileName = "test_negative.xlsx",
      mimeType = com.example.data.repository.XlsxExportHelper.XLSX_MIME_TYPE,
      bytes = xlsxBytes
    )
    assertNotNull(xlsxResult)
    assertTrue(xlsxResult!!.cacheFile.exists())
    assertTrue(xlsxResult.cacheFile.length() > 100L)

    val csv = CsvJsonBackupHelper.exportCsv(listOf(sample))
    val csvResult = FileExportImportHelper.saveExportFile(
      context = context,
      fileName = "test_report.csv",
      mimeType = "text/csv",
      content = csv
    )
    assertNotNull(csvResult)
    assertTrue(csvResult!!.cacheFile.exists())
    val csvUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", csvResult.cacheFile)
    assertNotNull(csvUri)

    val json = CsvJsonBackupHelper.exportJson(listOf(sample), "dev-1")
    val jsonResult = FileExportImportHelper.saveExportFile(
      context = context,
      fileName = "test_backup.json",
      mimeType = "application/json",
      content = json,
      alsoSaveInternalBackup = true
    )
    assertNotNull(jsonResult)
    val backups = FileExportImportHelper.listLocalBackups(context)
    assertTrue(backups.any { it.fileName == "test_backup.json" })
    val restoredText = backups.first { it.fileName == "test_backup.json" }.readContent()
    assertEquals(json, restoredText)

    val logoUri = MemberMiniAppGenerator.loadLogoDataUri(context)
    assertTrue(logoUri.startsWith("data:image/png;base64,"))
    val html = MemberMiniAppGenerator.generateHtml("https://script.google.com/macros/s/demo/exec", logoUri)
    val htmlResult = FileExportImportHelper.saveExportFile(
      context = context,
      fileName = "equb_mihdera_member_mini.html",
      mimeType = "text/html",
      content = html
    )
    assertNotNull(htmlResult)
    assertTrue(htmlResult!!.cacheFile.exists())

    val apkBytes = MemberMiniAppGenerator.loadMemberMiniApkBytes(context)
    assertTrue(apkBytes.size > 50_000)
    assertEquals('P'.code.toByte(), apkBytes[0])
    assertEquals('K'.code.toByte(), apkBytes[1])
    val apkResult = FileExportImportHelper.saveExportBytes(
      context = context,
      fileName = "equb_mihdera_member_mini.apk",
      mimeType = MemberMiniAppGenerator.MINI_APP_APK_MIME_TYPE,
      bytes = apkBytes
    )
    assertNotNull(apkResult)
    assertTrue(apkResult!!.cacheFile.exists())
    val apkUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkResult.cacheFile)
    assertNotNull(apkUri)
  }

  @Test
  fun `room persists day timestamps and computes today income sum accurately`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.local.EqubDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = com.example.data.repository.EqubRepository(
        db.memberDao(),
        com.example.data.local.AppPreferences(context),
        com.example.data.remote.GoogleSheetSyncService()
      )
      val id1 = repo.saveNewMember(1, "ኪብሮም", "RQ-01", "0914556677", 10_000L, 0L, 0L).getOrThrow()
      val today = System.currentTimeMillis()
      val yesterday = today - 24 * 60 * 60 * 1000L

      repo.recordDayPayment(id1, 1, 10_000L, yesterday).getOrThrow()
      repo.recordDayPayment(id1, 2, 10_000L, today).getOrThrow()
      repo.recordDayPayment(id1, 3, 15_000L, today).getOrThrow()

      val members = db.memberDao().getAllMembersOnce()
      val summary = com.example.ui.viewmodel.EqubViewModel.computeSummary(members, today)
      assertEquals(35_000L, summary.totalCollected)
      assertEquals(25_000L, summary.todayIncome)
    } finally {
      db.close()
    }
  }

  @Test
  fun `suggested default member id uses 3-digit 001 format sequentially`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.local.EqubDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = com.example.data.repository.EqubRepository(
        db.memberDao(),
        com.example.data.local.AppPreferences(context),
        com.example.data.remote.GoogleSheetSyncService()
      )
      assertEquals(1 to "001", repo.getNextSerialAndMemberId())
      repo.saveNewMember(1, "ኣባል 1", "001", "0911111111", 1_000L, 0L, 0L).getOrThrow()
      assertEquals(2 to "002", repo.getNextSerialAndMemberId())

      repo.saveNewMember(7, "ኣባል 7", "007", "0977777777", 1_000L, 0L, 0L).getOrThrow()
      assertEquals(8 to "008", repo.getNextSerialAndMemberId())
    } finally {
      db.close()
    }
  }

  @Test
  fun `cashier login and payment-only restrictions are strictly enforced`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.local.EqubDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = com.example.data.repository.EqubRepository(
        memberDao = db.memberDao(),
        preferences = com.example.data.local.AppPreferences(context),
        syncService = com.example.data.remote.GoogleSheetSyncService(),
        cashierDao = db.cashierDao(),
        paymentLogDao = db.paymentLogDao()
      )
      val memberDbId = repo.saveNewMember(1, "ኣለም", "001", "0985005583", 10_000L, 0L, 0L).getOrThrow()

      val suggestedCode = repo.getNextCashierUsername()
      assertEquals("C001", suggestedCode)
      repo.addCashier("ሳራ ተስፋይ", suggestedCode, "0911223344", "2580").getOrThrow()

      // Login by username or normalized phone
      val cashier = repo.loginCashier("c001", "2580").getOrThrow()
      assertEquals("ሳራ ተስፋይ", cashier.name)
      assertEquals("0911223344", repo.loginCashier("+251911223344", "2580").getOrThrow().phone)
      assertTrue(repo.loginCashier("C001", "9999").isFailure)

      // Cashier CAN record positive payment on unpaid day
      val afterPay = repo.recordDayPayment(
        memberId = memberDbId,
        day = 1,
        amount = 10_000L,
        collectorName = cashier.name,
        collectorUsername = cashier.username,
        collectorRole = "CASHIER",
        isCashierRestricted = true
      ).getOrThrow()
      assertEquals(10_000L, afterPay.collected)

      // Cashier CANNOT overwrite or zero out already-paid day 1
      assertTrue(
        repo.recordDayPayment(
          memberId = memberDbId,
          day = 1,
          amount = 0L,
          collectorName = cashier.name,
          collectorUsername = cashier.username,
          collectorRole = "CASHIER",
          isCashierRestricted = true
        ).isFailure
      )
      assertTrue(
        repo.recordDayPayment(
          memberId = memberDbId,
          day = 1,
          amount = 20_000L,
          collectorName = cashier.name,
          collectorUsername = cashier.username,
          collectorRole = "CASHIER",
          isCashierRestricted = true
        ).isFailure
      )

      // Cashier CANNOT record 0 amount on unpaid day 2
      assertTrue(
        repo.recordDayPayment(
          memberId = memberDbId,
          day = 2,
          amount = 0L,
          collectorName = cashier.name,
          collectorUsername = cashier.username,
          collectorRole = "CASHIER",
          isCashierRestricted = true
        ).isFailure
      )

      // Deactivating cashier blocks login
      repo.toggleCashierActive(cashier, false)
      assertTrue(repo.loginCashier("C001", "2580").isFailure)
    } finally {
      db.close()
    }
  }

  @Test
  fun `mergeRemoteMembers preserves newer offline cashier payment alongside remote updates`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.local.EqubDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = com.example.data.repository.EqubRepository(
        memberDao = db.memberDao(),
        preferences = com.example.data.local.AppPreferences(context),
        syncService = com.example.data.remote.GoogleSheetSyncService(),
        cashierDao = db.cashierDao(),
        paymentLogDao = db.paymentLogDao()
      )
      val id1 = repo.saveNewMember(1, "ኣለም", "001", "0985005583", 10_000L, 0L, 0L).getOrThrow()
      val t1 = 1_700_000_000_000L
      val t2RemoteEdit = 1_700_000_100_000L
      val t3OfflineCashierPay = 1_700_000_200_000L

      // Cashier records day 1 locally while offline at t3 (after remote t2)
      repo.recordDayPayment(
        memberId = id1,
        day = 1,
        amount = 10_000L,
        paymentTimestamp = t3OfflineCashierPay,
        collectorName = "ሳራ",
        collectorUsername = "C001",
        collectorRole = "CASHIER",
        isCashierRestricted = true
      ).getOrThrow()

      // Remote has day 2 recorded at t1 and member metadata updated at t2 (older than t3)
      val remoteDto = com.example.data.remote.RemoteMemberDto(
        serial = 1,
        name = "ኣለም",
        memberId = "001",
        phone = "0985005583",
        dailyRate = 10_000L,
        days = mapOf("2" to 10_000L),
        dayTimestamps = mapOf("2" to t3OfflineCashierPay + 50_000L),
        taken = 0L,
        serviceFee = 0L,
        updatedAt = t2RemoteEdit
      )
      repo.mergeRemoteMembers(listOf(remoteDto))

      val merged = db.memberDao().getMemberById(id1)!!
      assertEquals(10_000L, merged.days[1])
      assertEquals(10_000L, merged.days[2])
      assertEquals(20_000L, merged.collected)
    } finally {
      db.close()
    }
  }

  @Test
  fun `mergeRemoteMembers keeps paid today status when remote omits dayTimestamps or has clock skew`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.local.EqubDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = com.example.data.repository.EqubRepository(
        memberDao = db.memberDao(),
        preferences = com.example.data.local.AppPreferences(context),
        syncService = com.example.data.remote.GoogleSheetSyncService(),
        cashierDao = db.cashierDao(),
        paymentLogDao = db.paymentLogDao()
      )
      val id1 = repo.saveNewMember(1, "ኣለም", "001", "0985005583", 10_000L, 0L, 0L).getOrThrow()
      val now = System.currentTimeMillis()
      val yesterday = now - 24 * 60 * 60 * 1000L

      // Yesterday day 1 payment, Today day 2 payment
      repo.recordDayPayment(id1, 1, 10_000L, paymentTimestamp = yesterday).getOrThrow()
      repo.recordDayPayment(
        memberId = id1,
        day = 2,
        amount = 10_000L,
        paymentTimestamp = now,
        collectorName = "ሳራ",
        collectorUsername = "C001",
        collectorRole = "CASHIER",
        isCashierRestricted = true
      ).getOrThrow()

      // Simulate sync response where remote returns partial dayTimestamps (only day 1) and slightly ahead clock
      val remoteDtoPartialTs = com.example.data.remote.RemoteMemberDto(
        serial = 1,
        name = "ኣለም",
        memberId = "001",
        phone = "0985005583",
        dailyRate = 10_000L,
        days = mapOf("1" to 10_000L, "2" to 10_000L),
        dayTimestamps = mapOf("1" to yesterday),
        taken = 0L,
        serviceFee = 0L,
        updatedAt = now + 60_000L
      )
      repo.mergeRemoteMembers(listOf(remoteDtoPartialTs))

      val afterSync = db.memberDao().getMemberById(id1)!!
      val todayLogs = db.paymentLogDao().getAllLogsOnce()
      assertTrue(afterSync.hasPaidToday(now, todayLogs))
      assertEquals(10_000L, afterSync.collectedOnDay(now))

      // Also simulate older Apps Script stripping all dayTimestamps and not yet having day 2
      val remoteDtoNoDay2ClockSkew = com.example.data.remote.RemoteMemberDto(
        serial = 1,
        name = "ኣለም",
        memberId = "001",
        phone = "0985005583",
        dailyRate = 10_000L,
        days = mapOf("1" to 10_000L),
        dayTimestamps = emptyMap(),
        taken = 0L,
        serviceFee = 0L,
        updatedAt = now + 120_000L
      )
      repo.mergeRemoteMembers(listOf(remoteDtoNoDay2ClockSkew))

      val afterSkewSync = db.memberDao().getMemberById(id1)!!
      assertEquals(10_000L, afterSkewSync.days[2])
      assertTrue(afterSkewSync.hasPaidToday(now, todayLogs))
    } finally {
      db.close()
    }
  }

  @Test
  fun `bundled member mini app apk loads and generates share message safely`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val apkBytes = MemberMiniAppGenerator.loadMemberMiniApkBytes(context)
    assertTrue(apkBytes.size > 50_000)
    assertEquals('P'.code.toByte(), apkBytes[0])
    assertEquals('K'.code.toByte(), apkBytes[1])
    val msg = MemberMiniAppGenerator.buildMemberShareMessage("https://script.google.com/macros/s/demo/exec")
    assertTrue(msg.contains("https://script.google.com/macros/s/demo/exec"))
    assertTrue(msg.contains("APK"))
  }

  @Test
  fun `deleteMember prevents mergeRemoteMembers from resurrecting deleted member`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.local.EqubDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val prefs = com.example.data.local.AppPreferences(context)
      val repo = com.example.data.repository.EqubRepository(
        memberDao = db.memberDao(),
        preferences = prefs,
        syncService = com.example.data.remote.GoogleSheetSyncService(),
        cashierDao = db.cashierDao(),
        paymentLogDao = db.paymentLogDao()
      )
      val id1 = repo.saveNewMember(1, "ኣለም", "001", "0985005583", 10_000L, 0L, 0L).getOrThrow()
      val member = db.memberDao().getMemberById(id1)!!
      repo.deleteMember(member)

      val remoteDto = com.example.data.remote.RemoteMemberDto(
        serial = 1,
        name = "ኣለም",
        memberId = "001",
        phone = "0985005583",
        dailyRate = 10_000L,
        updatedAt = System.currentTimeMillis() + 10_000L
      )
      repo.mergeRemoteMembers(listOf(remoteDto))

      assertEquals(0, db.memberDao().countMembers())
    } finally {
      db.close()
    }
  }
}

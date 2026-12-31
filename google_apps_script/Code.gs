/**
 * እምነት ዕቁብ — Google Apps Script Web App (EkubDB.xlsx Schema + Permanent Member Mini App Link)
 *
 * Sheet Name : "ዕቁብ ምሕደራ"
 * Layout     :
 *   Row 1    : Merged A1:F1 Title Banner
 *   Row 2    : D2:J2 Summary Labels
 *   Row 3    : D3:J3 Live Summary Formulas (COUNTA / SUM)
 *   Row 4    : Blank spacer row
 *   Row 5    : Headers A5:NK5 (375 columns: 10 summary + 365 daily columns)
 *   Row 6+   : Member Data Rows
 *
 * Hidden metadata sheet: "_sync_meta"
 *   Stores UpdatedAt, CycleStartMillis, and DayTimestampsJSON per MemberID
 *   so "ዕቁብ ምሕደራ" stays 100% identical to EkubDB.xlsx.
 *
 * Permanent Web Link:
 *   - Opening the Web App URL directly in a browser serves the Member Mini App ("MiniApp.html").
 *   - Calling the Web App URL with ?action=getAll returns JSON for the Android app sync.
 */

var MAIN_SHEET_NAME = "ዕቁብ ምሕደራ";
var META_SHEET_NAME = "_sync_meta";
var CYCLE_DAYS = 365;
var BASE_COL_COUNT = 10; // A..J
var TOTAL_COL_COUNT = BASE_COL_COUNT + CYCLE_DAYS; // 375 (A..NK)
var HEADER_ROW = 5;
var DATA_START_ROW = 6;

var BASE_HEADERS = [
  "ተራ ቁፅሪ",          // A (0)  serial
  "መፍለይ ቁፅሪ",        // B (1)  memberId
  "ሙሉእ ሽም",           // C (2)  name
  "ስልኪ",              // D (3)  phone
  "ማዓልታዊ ክፍሊት",      // E (4)  dailyRate
  "ዝተኣከበ ብር",         // F (5)  collected
  "መጠን ብር ዝወሰዶ",     // G (6)  taken (raw total taken)
  "ግልጋሎት ክፍሊት",      // H (7)  serviceFee (auto 30-day cycle)
  "Balance ብር",       // I (8)  balance = collected - taken
  "ዝተኸፈሉ መዓልታት"      // J (9)  paidDaysCount
];

var SUMMARY_LABELS = [
  "በዝሒ ኣባላት",
  "ጠቅላላ ማዓልታዊ ክፍሊት",
  "ጠቅላላ ዝተኣከበ ብር",
  "ጠቅላላ መጠን ብር ዝወሰዶ",
  "ጠቅላላ ግልጋሎት ክፍሊት",
  "ጠቅላላ Balance ብር",
  "ዝተኸፈሉ መዓልታት"
];

function getMainSheet_() {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var sheet = ss.getSheetByName(MAIN_SHEET_NAME);
  if (!sheet) {
    var sheets = ss.getSheets();
    for (var i = 0; i < sheets.length; i++) {
      if (sheets[i].getName() !== META_SHEET_NAME && !sheets[i].isSheetHidden()) {
        sheet = sheets[i];
        sheet.setName(MAIN_SHEET_NAME);
        break;
      }
    }
  }
  if (!sheet) {
    sheet = ss.insertSheet(MAIN_SHEET_NAME);
  }
  return sheet;
}

function getMetaSheet_() {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var meta = ss.getSheetByName(META_SHEET_NAME);
  if (!meta) {
    meta = ss.insertSheet(META_SHEET_NAME);
    meta.getRange(1, 1, 1, 4).setValues([[
      "MemberID",
      "UpdatedAt",
      "CycleStartMillis",
      "DayTimestampsJSON"
    ]]);
    meta.hideSheet();
  }
  return meta;
}

function buildHeaders_() {
  var headers = BASE_HEADERS.slice();
  for (var d = 1; d <= CYCLE_DAYS; d++) {
    headers.push("መዓልቲ " + d);
  }
  return headers;
}

function ensureLayout_(sheet, maxDataRow) {
  var lastFormulaRow = Math.max(1001, maxDataRow || 1001);

  var titleCell = sheet.getRange(1, 1);
  if (!titleCell.getValue()) {
    sheet.getRange(1, 1, 1, 6).merge();
    titleCell.setValue("ዕቁብ ምሕደራ — ኩሎም ኣባላት (1 ዓመት / 365 መዓልቲ)");
  }

  if (!sheet.getRange(2, 4).getValue()) {
    sheet.getRange(2, 4, 1, SUMMARY_LABELS.length).setValues([SUMMARY_LABELS]);
  }

  if (!sheet.getRange(3, 4).getFormula() || lastFormulaRow > 1001) {
    sheet.getRange(3, 4, 1, 7).setFormulas([[
      "=COUNTA(B" + DATA_START_ROW + ":B" + lastFormulaRow + ")",
      "=SUM(E" + DATA_START_ROW + ":E" + lastFormulaRow + ")",
      "=SUM(F" + DATA_START_ROW + ":F" + lastFormulaRow + ")",
      "=SUM(G" + DATA_START_ROW + ":G" + lastFormulaRow + ")",
      "=SUM(H" + DATA_START_ROW + ":H" + lastFormulaRow + ")",
      "=SUM(I" + DATA_START_ROW + ":I" + lastFormulaRow + ")",
      "=SUM(J" + DATA_START_ROW + ":J" + lastFormulaRow + ")"
    ]]);
  }

  if (!sheet.getRange(HEADER_ROW, 1).getValue() || !sheet.getRange(HEADER_ROW, TOTAL_COL_COUNT).getValue()) {
    sheet.getRange(HEADER_ROW, 1, 1, TOTAL_COL_COUNT).setValues([buildHeaders_()]);
  }
}

function computeStats_(dailyRate, collected, taken, fallbackFee) {
  var safeDaily = Math.max(0, Number(dailyRate) || 0);
  var safeCollected = Math.max(0, Number(collected) || 0);
  var safeTaken = Math.max(0, Number(taken) || 0);
  var feeCycles = (safeCollected > 0 && safeDaily > 0)
    ? Math.ceil(safeCollected / (safeDaily * 30))
    : 0;
  var serviceFee = safeDaily > 0
    ? feeCycles * safeDaily
    : Math.max(0, Number(fallbackFee) || 0);
  return {
    dailyRate: safeDaily,
    collected: safeCollected,
    taken: safeTaken,
    serviceFee: serviceFee,
    balance: safeCollected - safeTaken
  };
}

function normalizePhone_(raw) {
  var digits = String(raw || "").replace(/[^0-9]/g, "");
  if (digits.indexOf("251") === 0 && digits.length >= 12) {
    digits = "0" + digits.substring(3);
  }
  return digits.length > 9 ? digits.slice(-9) : digits;
}

function readMetaMap_() {
  var metaSheet = getMetaSheet_();
  var lastRow = metaSheet.getLastRow();
  var map = {};
  if (lastRow < 2) return map;

  var values = metaSheet.getRange(2, 1, lastRow - 1, 4).getValues();
  for (var i = 0; i < values.length; i++) {
    var key = String(values[i][0] || "").trim().toUpperCase();
    if (!key) continue;
    var dayTs = {};
    if (values[i][3]) {
      try {
        dayTs = JSON.parse(String(values[i][3]));
      } catch (_err) {
        dayTs = {};
      }
    }
    map[key] = {
      updatedAt: Number(values[i][1]) || 0,
      cycleStartMillis: Number(values[i][2]) || 0,
      dayTimestamps: dayTs
    };
  }
  return map;
}

function writeMetaRows_(members) {
  var metaSheet = getMetaSheet_();
  var prevLastRow = metaSheet.getLastRow();
  if (prevLastRow >= 2) {
    metaSheet.getRange(2, 1, prevLastRow - 1, 4).clearContent();
  }
  if (!members || members.length === 0) return;

  var metaRows = members.map(function (m) {
    return [
      String(m.memberId || "").trim(),
      Number(m.updatedAt) || 0,
      Number(m.cycleStartMillis) || 0,
      JSON.stringify(m.dayTimestamps || {})
    ];
  });
  metaSheet.getRange(2, 1, metaRows.length, 4).setValues(metaRows);
}

function readMembersList_() {
  var sheet = getMainSheet_();
  var lastRow = sheet.getLastRow();
  if (lastRow < DATA_START_ROW) return [];

  var rowCount = lastRow - DATA_START_ROW + 1;
  var values = sheet.getRange(DATA_START_ROW, 1, rowCount, TOTAL_COL_COUNT).getValues();
  var metaMap = readMetaMap_();
  var members = [];

  for (var i = 0; i < values.length; i++) {
    var r = values[i];
    var memberId = String(r[1] || "").trim();
    var name = String(r[2] || "").trim();
    if (!memberId && !name) continue;

    var days = {};
    var daySum = 0;
    for (var d = 1; d <= CYCLE_DAYS; d++) {
      var amt = Number(r[BASE_COL_COUNT + d - 1]) || 0;
      if (amt > 0) {
        days[String(d)] = amt;
        daySum += amt;
      }
    }

    var effectiveCollected = daySum > 0 ? daySum : (Number(r[5]) || 0);
    var stats = computeStats_(r[4], effectiveCollected, r[6], r[7]);
    var meta = metaMap[memberId.toUpperCase()] || {};

    members.push({
      serial: Number(r[0]) || (i + 1),
      memberId: memberId,
      name: name,
      phone: String(r[3] || "").trim(),
      dailyRate: stats.dailyRate,
      days: days,
      dayTimestamps: meta.dayTimestamps || {},
      collected: stats.collected,
      taken: stats.taken,
      serviceFee: stats.serviceFee,
      balance: stats.balance,
      cycleStartMillis: meta.cycleStartMillis || 0,
      updatedAt: meta.updatedAt || 0
    });
  }
  return members;
}

function jsonResponse_(payload) {
  return ContentService
    .createTextOutput(JSON.stringify(payload))
    .setMimeType(ContentService.MimeType.JSON);
}

/**
 * Called server-side by MiniApp.html (via google.script.run).
 * Returns ONLY the single matching member so other members' data stays private.
 */
function lookupMember(memberIdRaw, phoneRaw) {
  var targetId = String(memberIdRaw || "").trim().toUpperCase();
  var targetPhone = normalizePhone_(phoneRaw);
  if (!targetId || !targetPhone) return null;

  var members = readMembersList_();
  for (var i = 0; i < members.length; i++) {
    var m = members[i];
    if (String(m.memberId || "").trim().toUpperCase() === targetId &&
        normalizePhone_(m.phone) === targetPhone) {
      return m;
    }
  }
  return null;
}

function setupEkubSheet() {
  ensureLayout_(getMainSheet_(), 1001);
  getMetaSheet_();
}

/**
 * Handles GET requests:
 *   - ?action=getAll (or ?format=json) -> JSON { status: "ok", members: [...] } for Android app sync
 *   - Browser visit (no action param)  -> Serves permanent Member Mini App HTML ("MiniApp.html")
 */
function doGet(e) {
  try {
    var params = (e && e.parameter) ? e.parameter : {};
    var action = String(params.action || "").trim().toLowerCase();
    var format = String(params.format || "").trim().toLowerCase();

    if (action === "getall" || format === "json") {
      return jsonResponse_({ status: "ok", members: readMembersList_() });
    }

    return HtmlService
      .createHtmlOutputFromFile("MiniApp")
      .setTitle("እምነት ማዓልታዊ ዕቁብ — ተሳታፊ")
      .addMetaTag("viewport", "width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no")
      .setXFrameOptionsMode(HtmlService.XFrameOptionsMode.ALLOWALL);
  } catch (err) {
    return jsonResponse_({ status: "error", message: String(err) });
  }
}

/**
 * Handles POST requests from the Android app:
 *   Expects JSON: { action: "sync", deviceId: "...", syncedAt: ..., members: [...] }
 */
function doPost(e) {
  var lock = LockService.getScriptLock();
  if (!lock.tryLock(25000)) {
    return jsonResponse_({ status: "error", message: "Sheet is busy, please try again." });
  }

  try {
    var data = JSON.parse((e && e.postData && e.postData.contents) ? e.postData.contents : "{}");
    var incoming = Array.isArray(data.members) ? data.members : [];

    incoming.sort(function (a, b) {
      return (Number(a.serial) || 0) - (Number(b.serial) || 0);
    });

    var sheet = getMainSheet_();
    ensureLayout_(sheet, Math.max(1001, DATA_START_ROW + Math.max(incoming.length, 1) - 1));

    var prevLastRow = sheet.getLastRow();
    var rows = [];

    for (var i = 0; i < incoming.length; i++) {
      var m = incoming[i] || {};
      var daysObj = m.days || {};
      var dayCells = new Array(CYCLE_DAYS);
      var daySum = 0;
      var paidDaysCount = 0;

      for (var d = 1; d <= CYCLE_DAYS; d++) {
        var val = Number(daysObj[String(d)] !== undefined ? daysObj[String(d)] : daysObj[d]) || 0;
        if (val > 0) {
          dayCells[d - 1] = val;
          daySum += val;
          paidDaysCount++;
        } else {
          dayCells[d - 1] = "";
        }
      }

      var stats = computeStats_(m.dailyRate, daySum > 0 ? daySum : (Number(m.collected) || 0), m.taken, m.serviceFee);
      rows.push([
        Number(m.serial) || (i + 1),
        String(m.memberId || "").trim(),
        String(m.name || "").trim(),
        String(m.phone || "").trim(),
        stats.dailyRate,
        stats.collected,
        stats.taken,
        stats.serviceFee,
        stats.balance,
        paidDaysCount
      ].concat(dayCells));
    }

    if (rows.length > 0) {
      sheet.getRange(DATA_START_ROW, 2, rows.length, 1).setNumberFormat("@");
      sheet.getRange(DATA_START_ROW, 4, rows.length, 1).setNumberFormat("@");
      sheet.getRange(DATA_START_ROW, 1, rows.length, TOTAL_COL_COUNT).setValues(rows);
    }

    var newLastRow = DATA_START_ROW + rows.length - 1;
    if (prevLastRow >= DATA_START_ROW && prevLastRow > newLastRow) {
      var clearStart = Math.max(DATA_START_ROW, newLastRow + 1);
      sheet.getRange(clearStart, 1, prevLastRow - clearStart + 1, TOTAL_COL_COUNT).clearContent();
    }

    writeMetaRows_(incoming);

    return jsonResponse_({
      status: "ok",
      count: rows.length,
      updatedAt: Date.now()
    });
  } catch (err) {
    return jsonResponse_({ status: "error", message: String(err) });
  } finally {
    lock.releaseLock();
  }
}

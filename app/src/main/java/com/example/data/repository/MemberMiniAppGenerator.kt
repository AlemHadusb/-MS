package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.core.graphics.scale
import com.example.R
import java.io.ByteArrayOutputStream

object MemberMiniAppGenerator {

    const val MINI_APP_ASSET_NAME = "equb_member_mini.apk"
    const val MINI_APP_APK_MIME_TYPE = "application/vnd.android.package-archive"

    fun loadMemberMiniApkBytes(context: Context): ByteArray {
        return context.assets.open(MINI_APP_ASSET_NAME).use { it.readBytes() }
    }

    fun buildMemberShareMessage(webAppUrl: String): String {
        val cleanUrl = webAppUrl.trim()
        return buildString {
            append("እምነት ማዓልታዊ ዕቁብ — ናይ ተሳታፊ ሚኒ ኣፕ\n")
            if (cleanUrl.isNotBlank()) {
                append("ቀጥታዊ ሊንክ (ብዘይ Install ኣብ ብራውዘር ክፈቱ)፡\n")
                append(cleanUrl)
                append("\n\nወይ ነዚ APK ፋይል ኣብ ስልክኹም Install ግበርዎ።")
            } else {
                append("ነዚ APK ፋይል ኣብ ስልክኹም Install ግበርዎ።")
            }
        }
    }

    fun loadLogoDataUri(context: Context): String {
        return try {
            val raw = BitmapFactory.decodeResource(context.resources, R.drawable.raay_equb_logo)
                ?: return ""
            val scaled = raw.scale(192, 192)
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.PNG, 90, baos)
            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            "data:image/png;base64,$b64"
        } catch (_: Exception) {
            ""
        }
    }

    fun generateHtml(webAppUrl: String, logoDataUri: String): String {
        val safeUrlJson = escapeJsString(webAppUrl.trim())
        val safeLogoJson = escapeJsString(logoDataUri)

        return """
<!DOCTYPE html>
<html lang="ti">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
  <meta name="theme-color" content="#1B5E20" />
  <meta name="apple-mobile-web-app-capable" content="yes" />
  <meta name="apple-mobile-web-app-title" content="እምነት ዕቁብ" />
  <title>እምነት ዕቁብ — ተሳታፊ</title>
  <style>
    :root {
      --bg: #FAF8F2;
      --surface: #FFFFFF;
      --soft: #F0F4EE;
      --green: #1B5E20;
      --green-deep: #0D3B12;
      --green-soft: #E8F5E9;
      --pos: #2E7D32;
      --red: #D32F2F;
      --red-soft: #FFEBEE;
      --gold: #D4A017;
      --gold-soft: #FFF8E1;
      --border: #D6E0D5;
      --text: #152019;
      --muted: #4F5D54;
    }
    * { box-sizing: border-box; font-family: system-ui, -apple-system, "Noto Sans Ethiopic", sans-serif; }
    body { margin: 0; background: var(--bg); color: var(--text); min-height: 100vh; }
    .wrap { max-width: 560px; margin: 0 auto; padding: 16px; }
    .topbar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 14px; gap: 8px; }
    .brand { display: flex; align-items: center; gap: 10px; }
    .logo { width: 52px; height: 52px; border-radius: 50%; border: 2px solid var(--gold); object-fit: cover; background: var(--green-deep); }
    .logo-lg { width: 96px; height: 96px; border-radius: 50%; border: 3px solid var(--gold); object-fit: cover; background: var(--green-deep); display: block; margin: 0 auto 10px; }
    .pill { font-size: 12px; font-weight: 700; padding: 5px 10px; border-radius: 999px; border: 1px solid var(--border); background: var(--surface); }
    .pill.online { background: var(--green-soft); color: var(--green); border-color: rgba(27,94,32,0.25); }
    .pill.offline { background: #FFF3E0; color: #E65100; border-color: rgba(230,81,0,0.25); }
    .card { background: var(--surface); border: 1px solid var(--border); border-radius: 18px; padding: 16px; margin-bottom: 12px; box-shadow: 0 2px 8px rgba(0,0,0,0.04); }
    h1 { font-size: 22px; margin: 0; color: var(--green); }
    h2 { font-size: 17px; margin: 0 0 8px; }
    .sub { font-size: 13px; color: var(--muted); margin: 4px 0 0; }
    label { display: block; font-size: 13px; font-weight: 700; margin: 12px 0 6px; }
    input { width: 100%; padding: 13px 12px; border: 1.5px solid var(--border); border-radius: 12px; font-size: 16px; background: #fff; color: var(--text); }
    input:focus { outline: none; border-color: var(--green); }
    .btn { width: 100%; padding: 14px; border: none; border-radius: 14px; background: var(--green); color: #fff; font-size: 16px; font-weight: 700; cursor: pointer; margin-top: 14px; }
    .btn:disabled { opacity: 0.6; }
    .btn-sm { padding: 8px 12px; border-radius: 10px; border: 1px solid var(--border); background: #fff; color: var(--green); font-weight: 700; cursor: pointer; font-size: 13px; }
    .err { background: var(--red-soft); color: var(--red); border: 1px solid rgba(211,47,47,0.35); border-radius: 12px; padding: 10px 12px; font-size: 13px; font-weight: 600; margin-top: 10px; display: none; }
    .readonly-banner { background: var(--gold-soft); color: var(--green-deep); border: 1px solid rgba(212,160,23,0.45); border-radius: 12px; padding: 10px 12px; font-size: 12px; font-weight: 700; margin-bottom: 12px; }
    .balance-box { border-radius: 14px; padding: 14px; display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
    .balance-box.neg { background: var(--red-soft); color: var(--red); }
    .balance-box.pos { background: var(--green-soft); color: var(--pos); }
    .balance-box.zero { background: var(--soft); color: var(--text); }
    .balance-val { font-size: 21px; font-weight: 800; }
    .stats { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; }
    .stat { background: var(--soft); border: 1px solid var(--border); border-radius: 12px; padding: 10px 12px; }
    .stat-lbl { font-size: 12px; color: var(--muted); }
    .stat-val { font-size: 15px; font-weight: 800; margin-top: 3px; }
    .days-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(72px, 1fr)); gap: 7px; margin-top: 10px; }
    .day-cell { border: 1px solid var(--border); border-radius: 10px; padding: 8px 4px; text-align: center; background: #fff; cursor: pointer; }
    .day-cell.paid { background: var(--green-soft); border-color: var(--green); }
    .day-cell.selected { border: 2px solid #FF5A5F; }
    .day-num { font-size: 11px; font-weight: 700; color: var(--muted); }
    .day-cell.paid .day-num { color: var(--green); }
    .day-amt { font-size: 12px; font-weight: 800; margin-top: 2px; color: var(--green-deep); }
    .view-toggle { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; margin-bottom: 12px; }
    .toggle-btn { padding: 10px 8px; border-radius: 12px; border: 1.5px solid var(--border); background: var(--surface); color: var(--muted); font-size: 13px; font-weight: 700; cursor: pointer; min-height: 44px; }
    .toggle-btn.active { background: var(--green); color: #fff; border-color: var(--green); }
    .cal-card { background: #151718; border: 1px solid #2B302E; border-radius: 20px; padding: 12px 10px; color: #fff; margin-bottom: 10px; box-shadow: 0 3px 10px rgba(0,0,0,0.16); }
    .cal-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px; }
    .cal-nav { width: 44px; height: 44px; border: none; background: transparent; color: #FF5A5F; font-size: 24px; font-weight: 700; cursor: pointer; border-radius: 10px; display: flex; align-items: center; justify-content: center; }
    .cal-month-select { background: transparent; color: #fff; border: 1px solid rgba(255,255,255,0.14); border-radius: 10px; padding: 6px 10px; font-size: 17px; font-weight: 700; cursor: pointer; text-align: center; }
    .cal-month-select option { background: #151718; color: #fff; }
    .cal-weekdays { display: grid; grid-template-columns: repeat(7, 1fr); text-align: center; font-size: 12px; font-weight: 700; padding: 4px 0 6px; border-bottom: 1px solid rgba(43,48,46,0.8); margin-bottom: 6px; }
    .cal-weekdays span { color: #E5E7EB; }
    .cal-weekdays span.sun { color: #FF5A5F; }
    .cal-grid { display: grid; grid-template-columns: repeat(7, 1fr); gap: 3px; }
    .cal-cell { min-height: 54px; border-radius: 10px; display: flex; flex-direction: column; align-items: center; justify-content: center; padding: 3px 2px; cursor: pointer; border: 1.5px solid transparent; user-select: none; }
    .cal-cell.paid { background: #1A2D22; }
    .cal-cell.paid.out { background: rgba(26,45,34,0.55); }
    .cal-cell.today { border-color: rgba(244,180,0,0.7); }
    .cal-cell.selected { border: 2px solid #FF5A5F; }
    .cal-eq { font-size: 9px; line-height: 11px; font-weight: 600; color: #9CA3AF; min-height: 11px; }
    .cal-cell.paid .cal-eq { color: #4ADE80; }
    .cal-cell.out .cal-eq { color: rgba(107,114,128,0.7); }
    .cal-day { font-size: 15px; font-weight: 600; color: #fff; line-height: 18px; }
    .cal-cell.out .cal-day { color: #6B7280; }
    .cal-cell.selected .cal-day, .cal-cell.today .cal-day { font-weight: 800; }
    .cal-dots { height: 9px; display: flex; align-items: center; justify-content: center; gap: 3px; }
    .dot { width: 6px; height: 6px; border-radius: 50%; display: inline-block; }
    .dot.gold { background: #F4B400; }
    .dot.emerald { background: #4ADE80; }
    .dot.blue { width: 5px; height: 5px; background: #38BDF8; }
    .cal-legend { display: flex; justify-content: space-between; align-items: center; border-top: 1px solid rgba(43,48,46,0.8); margin-top: 8px; padding-top: 8px; font-size: 11px; color: #D1D5DB; }
    .cal-legend-left { display: flex; align-items: center; gap: 12px; }
    .legend-item { display: inline-flex; align-items: center; gap: 4px; }
    .legend-box { width: 10px; height: 10px; border: 1.5px solid #FF5A5F; border-radius: 3px; display: inline-block; }
    .cal-detail { border-radius: 16px; padding: 12px 14px; border: 1px solid var(--border); background: var(--surface); }
    .cal-detail.paid { background: var(--green-soft); border-color: rgba(27,94,32,0.45); }
    .cal-detail-title { font-size: 14px; font-weight: 800; color: var(--text); }
    .cal-detail.paid .cal-detail-title { color: var(--green-deep); }
    .cal-detail-sub { font-size: 12px; font-weight: 600; color: var(--muted); margin-top: 4px; }
    .cal-detail.paid .cal-detail-sub { color: var(--green); }
    .dev-card { background: var(--soft); border: 1px solid rgba(212,160,23,0.45); border-radius: 16px; padding: 14px; margin-top: 12px; }
    .dev-lbl { font-size: 12px; font-weight: 700; color: var(--green-deep); }
    .dev-name { font-size: 15px; font-weight: 800; color: var(--green); margin-top: 2px; }
    .dev-links { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 10px; }
    .dev-chip { display: inline-flex; align-items: center; gap: 6px; padding: 10px 12px; border-radius: 12px; border: 1px solid var(--border); background: #fff; color: var(--text); font-size: 13px; font-weight: 700; text-decoration: none; min-height: 44px; }
    .dev-chip.tg { background: var(--green-soft); border-color: rgba(27,94,32,0.3); color: var(--green); }
    .hidden { display: none; }
  </style>
</head>
<body>
  <div class="wrap">
    <div id="loginView">
      <div class="topbar" style="justify-content:flex-end;">
        <span id="netPillLogin" class="pill">...</span>
      </div>
      <div class="card" style="text-align:center;padding:14px;">
        <img id="loginLogo" class="logo-lg" style="width:72px;height:72px;" alt="ኣርማ እምነት ዕቁብ" />
        <h1 style="font-size:21px;margin:6px 0 4px;">እምነት ማዓልታዊ ዕቁብ</h1>
        <p class="sub">ናይ ተሳታፊ / ዓሚል ሚኒ ኣፕ (ንባብ ጥራይ)</p>
      </div>
      <div class="card">
        <h2>መዝገበይ ክፈት</h2>
        <p class="sub">መፍለይ ቁፅርኹምን ስልክኹምን ብምእታው ዝተኣከበ ብር፣ ዝወሰድኩምዎን Balanceን ክትርእዩ ትኽእሉ።</p>
        <label for="memberIdInput">መፍለይ ቁፅሪ (Member ID)</label>
        <input id="memberIdInput" type="text" placeholder="ንኣብነት፡ 001" autocomplete="off" />
        <label for="phoneInput">ስልኪ (Phone)</label>
        <input id="phoneInput" type="tel" placeholder="09..." autocomplete="tel" />
        <div id="loginError" class="err"></div>
        <button id="loginBtn" class="btn">መዝገበይ ክፈት</button>
      </div>
    </div>

    <div id="profileView" class="hidden">
      <div class="topbar">
        <div class="brand">
          <img id="headerLogo" class="logo" alt="ኣርማ እምነት ዕቁብ" />
          <div>
            <div id="memberTitle" style="font-weight:800;font-size:17px;"></div>
            <div id="memberSub" class="sub"></div>
          </div>
        </div>
        <div style="display:flex;gap:6px;align-items:center;">
          <span id="netPillProfile" class="pill">...</span>
          <button id="refreshBtn" class="btn-sm">ኣሐድስ</button>
          <button id="logoutBtn" class="btn-sm" style="color:var(--red);">ውፃእ</button>
        </div>
      </div>

      <div class="readonly-banner">
        <div>ናይ ተሳታፊ ገፅ (ንባብ ጥራይ) — ክፍሊት ንምምሕያሽ ምስ ኣመሓዳሪ ተራኸቡ።</div>
        <div id="ethDateProfile" style="margin-top:4px;font-weight:700;color:var(--green);">...</div>
      </div>

      <div class="card">
        <div id="balanceBox" class="balance-box zero">
          <span style="font-weight:800;">Balance ብር</span>
          <span id="balanceVal" class="balance-val">0 ብር</span>
        </div>
        <div class="stats">
          <div class="stat">
            <div class="stat-lbl">ዝተኣከበ ብር</div>
            <div id="collectedVal" class="stat-val" style="color:var(--green);">0 ብር</div>
          </div>
          <div class="stat">
            <div class="stat-lbl">ማዓልታዊ ክፍሊት</div>
            <div id="rateVal" class="stat-val">0 ብር</div>
          </div>
          <div class="stat">
            <div class="stat-lbl">መጠን ብር ዝወሰዶ</div>
            <div id="takenVal" class="stat-val">0 ብር</div>
          </div>
          <div class="stat">
            <div class="stat-lbl">ግልጋሎት ክፍሊት</div>
            <div id="feeVal" class="stat-val">0 ብር</div>
          </div>
        </div>
      </div>

      <div class="card">
        <h2 id="daysHeader">መዝገብ 1 ዓመት (0/365)</h2>
        <div class="view-toggle">
          <button id="tabCalendarBtn" type="button" class="toggle-btn active">ዓውደ ኣዋርሕ</button>
          <button id="tabGridBtn" type="button" class="toggle-btn">ሰንጠረዥ 1–365</button>
        </div>
        <div id="calendarSection">
          <div class="cal-card">
            <div class="cal-header">
              <button id="calPrevBtn" type="button" class="cal-nav" aria-label="ዝሓለፈ ወርሒ">‹</button>
              <select id="calMonthSelect" class="cal-month-select" aria-label="ወርሒ ምረፅ"></select>
              <button id="calNextBtn" type="button" class="cal-nav" aria-label="ዝቕፅል ወርሒ">›</button>
            </div>
            <div class="cal-weekdays">
              <span>ሰኑ</span><span>ሰሉ</span><span>ሮብ</span><span>ሓሙ</span><span>ዓር</span><span>ቀዳ</span><span class="sun">ሰን</span>
            </div>
            <div id="calGrid" class="cal-grid"></div>
            <div class="cal-legend">
              <div class="cal-legend-left">
                <span class="legend-item"><span class="dot gold"></span>ዝተኸፈለ</span>
                <span class="legend-item"><span class="legend-box"></span>ዝተመረፀ</span>
              </div>
              <span id="calCycleSummary" style="color:#4ADE80;font-weight:700;">ዑደት: 0/365</span>
            </div>
          </div>
          <div id="calDayDetail" class="cal-detail"></div>
        </div>
        <div id="daysGrid" class="days-grid hidden"></div>
      </div>
    </div>

    <div class="dev-card">
      <div class="dev-lbl">ደቨሎፐር ናይዚ ኣፕሊከሽን (ኣበልፃጊ)</div>
      <div class="dev-name">ሽም፡ ኣለም ሓዱሽ</div>
      <div class="dev-links">
        <a class="dev-chip" href="tel:0985005583">☎️ 0985 00 5583</a>
        <a class="dev-chip" href="tel:0707665583">☎️ 0707 66 5583</a>
        <a class="dev-chip tg" href="https://t.me/AlemHadush" target="_blank" rel="noopener noreferrer">Telegram: t.me/AlemHadush</a>
      </div>
    </div>
  </div>

  <script>
    const SHEET_URL = $safeUrlJson;
    const LOGO_URI = $safeLogoJson;
    const STORAGE_PREFIX = "raay_mini_member_";

    const loginLogo = document.getElementById("loginLogo");
    const headerLogo = document.getElementById("headerLogo");
    if (LOGO_URI) {
      loginLogo.src = LOGO_URI;
      headerLogo.src = LOGO_URI;
    } else {
      loginLogo.style.display = "none";
      headerLogo.style.display = "none";
    }

    const ETH_MONTHS = ["መስከረም","ጥቅምቲ","ሕዳር","ታሕሳስ","ጥሪ","ለካቲት","መጋቢት","ሚያዝያ","ግንቦት","ሰነ","ሓምለ","ነሓሰ","ጳጉሜን"];
    function gregorianToJdn(gY, gM, gD) {
      const a = Math.floor((14 - gM) / 12);
      const y = gY + 4800 - a;
      const m = gM + 12 * a - 3;
      return gD + Math.floor((153 * m + 2) / 5) + 365 * y + Math.floor(y / 4) - Math.floor(y / 100) + Math.floor(y / 400) - 32045;
    }
    function jdnToEthiopian(jdn) {
      const offset = jdn - 1723856;
      const r = offset % 1461;
      const n = (r % 365) + 365 * Math.floor(r / 1460);
      const year = 4 * Math.floor(offset / 1461) + Math.floor(r / 365) - Math.floor(r / 1460);
      const month = Math.floor(n / 30) + 1;
      const day = (n % 30) + 1;
      return { year, month, day };
    }
    function ethiopianToJdn(ethYear, ethMonth, ethDay) {
      return (1723856 + 365) + 365 * (ethYear - 1) + Math.floor(ethYear / 4) + 30 * ethMonth + ethDay - 31;
    }
    function ethiopianDaysInMonth(ethYear, ethMonth) {
      return (ethMonth >= 1 && ethMonth <= 12) ? 30 : ((ethYear % 4 === 3) ? 6 : 5);
    }
    function dayOfWeekIndexFromJdn(jdn) {
      return ((jdn % 7) + 7) % 7;
    }
    function jdnFromDate(dt) {
      return gregorianToJdn(dt.getFullYear(), dt.getMonth() + 1, dt.getDate());
    }
    function formatEthTime(tsMillis) {
      const dt = new Date(Number(tsMillis));
      const h24 = dt.getHours();
      const min = String(dt.getMinutes()).padStart(2, "0");
      const hRaw = (h24 + 6) % 12;
      const hEth = hRaw === 0 ? 12 : hRaw;
      const period = (h24 >= 6 && h24 <= 11) ? "ንግሆ" : (h24 >= 12 && h24 <= 17) ? "ቀትሪ" : (h24 >= 18) ? "ምሸት" : "ለይቲ";
      return hEth + ":" + min + " " + period;
    }
    function formatEthiopianNow() {
      const now = new Date();
      const eth = jdnToEthiopian(jdnFromDate(now));
      return ETH_MONTHS[eth.month - 1] + " " + eth.day + ", " + eth.year + " ዓ.ም • " + formatEthTime(now.getTime());
    }
    function updateEthiopianClock() {
      const text = formatEthiopianNow();
      const el2 = document.getElementById("ethDateProfile");
      if (el2) el2.textContent = text;
    }
    updateEthiopianClock();
    setInterval(updateEthiopianClock, 30000);

    function updateOnlinePills() {
      const online = navigator.onLine;
      ["netPillLogin", "netPillProfile"].forEach(id => {
        const el = document.getElementById(id);
        el.textContent = online ? "ኦንላይን" : "ኦፍላይን";
        el.className = "pill " + (online ? "online" : "offline");
      });
    }
    window.addEventListener("online", updateOnlinePills);
    window.addEventListener("offline", updateOnlinePills);
    updateOnlinePills();

    function normalizePhone(p) {
      const d = String(p || "").trim().replace(/[\s().\-\u00A0]/g, "");
      if (d.startsWith("+251")) return "0" + d.slice(4);
      if (d.startsWith("251") && d.length >= 12) return "0" + d.slice(3);
      if (d.startsWith("+291")) return "0" + d.slice(4);
      if (d.startsWith("291") && d.length >= 10) return "0" + d.slice(3);
      if (/^[79]\d{8}$/.test(d)) return "0" + d;
      return d;
    }

    function formatNum(n) {
      return Math.abs(Number(n) || 0).toLocaleString("en-US");
    }

    function formatBirr(n, showPlus) {
      const num = Number(n) || 0;
      if (num < 0) return "-" + formatNum(num) + " ብር";
      if (num > 0 && showPlus) return "+" + formatNum(num) + " ብር";
      return formatNum(num) + " ብር";
    }

    function computeStats(m) {
      const days = m.days || {};
      const dayTimestamps = m.dayTimestamps || {};
      let collected = 0;
      let paidCount = 0;
      let firstEmpty = 365;
      let foundEmpty = false;
      for (let d = 1; d <= 365; d++) {
        const amt = Number(days[String(d)] || days[d] || 0);
        if (amt > 0) {
          collected += amt;
          paidCount++;
        } else if (!foundEmpty) {
          firstEmpty = d;
          foundEmpty = true;
        }
      }
      const taken = Number(m.taken || 0);
      const dailyRate = Number(m.dailyRate || 0);
      const feeCycles = (collected > 0 && dailyRate > 0) ? Math.ceil(collected / (dailyRate * 30)) : 0;
      const fee = dailyRate > 0 ? feeCycles * dailyRate : Number(m.serviceFee || 0);
      const balance = collected - taken;
      return { collected, taken, fee, balance, paidCount, days, dayTimestamps, firstEmpty };
    }

    function effectiveStartJdn(member, stats) {
      const cs = Number(member.cycleStartMillis || 0);
      if (cs > 0) return jdnFromDate(new Date(cs));
      for (let d = 1; d <= 365; d++) {
        const ts = Number(stats.dayTimestamps[String(d)] || stats.dayTimestamps[d] || 0);
        if (ts > 0) return jdnFromDate(new Date(ts)) - (d - 1);
      }
      const todayJdn = jdnFromDate(new Date());
      return todayJdn - Math.max(0, stats.firstEmpty - 1);
    }

    async function fetchAllFromSheet() {
      const sep = SHEET_URL.includes("?") ? "&" : "?";
      const res = await fetch(SHEET_URL + sep + "action=getAll&t=" + Date.now());
      if (!res.ok) throw new Error("HTTP " + res.status);
      const data = await res.json();
      return Array.isArray(data) ? data : (data.members || []);
    }

    function lookupMemberViaGas(mId, phoneNorm) {
      return new Promise((resolve, reject) => {
        if (typeof google === "undefined" || !google.script || !google.script.run) {
          reject(new Error("NO_GAS"));
          return;
        }
        google.script.run
          .withSuccessHandler(res => resolve(res || null))
          .withFailureHandler(err => reject(err))
          .lookupMember(mId, phoneNorm);
      });
    }

    async function fetchMemberByCredentials(mId, phoneNorm) {
      if (typeof google !== "undefined" && google.script && google.script.run) {
        return await lookupMemberViaGas(mId, phoneNorm);
      }
      const members = await fetchAllFromSheet();
      return members.find(m =>
        String(m.memberId || "").trim().toUpperCase() === mId &&
        normalizePhone(m.phone) === phoneNorm
      ) || null;
    }

    let activeCreds = null;
    let currentMember = null;
    let currentStats = null;
    let currentStartJdn = 0;
    let selectedEqubDay = 1;
    let calYear = 2019;
    let calMonth = 1;
    let viewMode = "calendar";

    function showError(msg) {
      const el = document.getElementById("loginError");
      el.textContent = msg;
      el.style.display = "block";
    }

    function clearError() {
      const el = document.getElementById("loginError");
      el.style.display = "none";
    }

    function setViewMode(mode) {
      viewMode = mode;
      const calSec = document.getElementById("calendarSection");
      const gridSec = document.getElementById("daysGrid");
      const tabCal = document.getElementById("tabCalendarBtn");
      const tabGrid = document.getElementById("tabGridBtn");
      if (mode === "calendar") {
        calSec.classList.remove("hidden");
        gridSec.classList.add("hidden");
        tabCal.classList.add("active");
        tabGrid.classList.remove("active");
      } else {
        calSec.classList.add("hidden");
        gridSec.classList.remove("hidden");
        tabCal.classList.remove("active");
        tabGrid.classList.add("active");
      }
    }

    function renderSelectedDayDetail() {
      if (!currentMember || !currentStats) return;
      const detailEl = document.getElementById("calDayDetail");
      const amt = Number(currentStats.days[String(selectedEqubDay)] || currentStats.days[selectedEqubDay] || 0);
      const ts = Number(currentStats.dayTimestamps[String(selectedEqubDay)] || currentStats.dayTimestamps[selectedEqubDay] || 0);
      const eth = jdnToEthiopian(currentStartJdn + (selectedEqubDay - 1));
      const dateStr = ETH_MONTHS[eth.month - 1] + " " + eth.day + ", " + eth.year + " ዓ.ም";
      detailEl.className = "cal-detail" + (amt > 0 ? " paid" : "");
      detailEl.innerHTML = "";
      const titleDiv = document.createElement("div");
      titleDiv.className = "cal-detail-title";
      titleDiv.textContent = "መዓልቲ " + selectedEqubDay + " / 365 • " + dateStr;
      const subDiv = document.createElement("div");
      subDiv.className = "cal-detail-sub";
      if (amt > 0) {
        const timePart = ts > 0 ? " (" + formatEthTime(ts) + ")" : "";
        subDiv.textContent = "✓ ዝተኸፈለ፡ " + formatBirr(amt, false) + timePart;
      } else {
        subDiv.textContent = "ክፍሊት ገና ኣይተመዝገበን (ማዓልታዊ፡ " + formatBirr(currentMember.dailyRate || 0, false) + ")";
      }
      detailEl.appendChild(titleDiv);
      detailEl.appendChild(subDiv);
    }

    function renderCalendar() {
      if (!currentMember || !currentStats) return;
      const selEl = document.getElementById("calMonthSelect");
      const monthMap = new Map();
      for (let d = 1; d <= 365; d++) {
        const eth = jdnToEthiopian(currentStartJdn + (d - 1));
        const key = eth.year + "-" + eth.month;
        if (!monthMap.has(key)) monthMap.set(key, { year: eth.year, month: eth.month, paid: 0, total: 0 });
        const item = monthMap.get(key);
        item.total++;
        if (Number(currentStats.days[String(d)] || currentStats.days[d] || 0) > 0) item.paid++;
      }
      const curKey = calYear + "-" + calMonth;
      if (!monthMap.has(curKey)) {
        monthMap.set(curKey, { year: calYear, month: calMonth, paid: 0, total: 0 });
      }
      selEl.innerHTML = "";
      monthMap.forEach((opt, key) => {
        const o = document.createElement("option");
        o.value = key;
        const mLabel = ETH_MONTHS[opt.month - 1] + " " + opt.year;
        o.textContent = opt.total > 0 ? (mLabel + " (" + opt.paid + "/" + opt.total + ")") : mLabel;
        if (key === curKey) o.selected = true;
        selEl.appendChild(o);
      });

      const todayJdn = jdnFromDate(new Date());
      const firstDayJdn = ethiopianToJdn(calYear, calMonth, 1);
      const leading = dayOfWeekIndexFromJdn(firstDayJdn);
      const dim = ethiopianDaysInMonth(calYear, calMonth);
      const totalCells = (leading + dim > 35) ? 42 : 35;
      const gridStartJdn = firstDayJdn - leading;
      const rate = Number(currentMember.dailyRate || 0);

      const calGrid = document.getElementById("calGrid");
      calGrid.innerHTML = "";
      for (let i = 0; i < totalCells; i++) {
        const jdn = gridStartJdn + i;
        const eth = jdnToEthiopian(jdn);
        const inMonth = (eth.year === calYear && eth.month === calMonth);
        const diff = jdn - currentStartJdn + 1;
        const eqDay = (diff >= 1 && diff <= 365) ? diff : null;
        const paidAmt = eqDay ? Number(currentStats.days[String(eqDay)] || currentStats.days[eqDay] || 0) : 0;
        const isPaid = paidAmt > 0;
        const isToday = (jdn === todayJdn);
        const isSelected = (eqDay !== null && eqDay === selectedEqubDay);

        const cell = document.createElement("div");
        cell.className = "cal-cell" +
          (inMonth ? "" : " out") +
          (isPaid ? " paid" : "") +
          (isToday ? " today" : "") +
          (isSelected ? " selected" : "");

        const eqEl = document.createElement("div");
        eqEl.className = "cal-eq";
        eqEl.textContent = eqDay ? ("መ-" + eqDay) : "";

        const dayEl = document.createElement("div");
        dayEl.className = "cal-day";
        dayEl.textContent = String(eth.day);

        const dotsEl = document.createElement("div");
        dotsEl.className = "cal-dots";
        if (isPaid) {
          const d1 = document.createElement("span");
          d1.className = "dot gold";
          dotsEl.appendChild(d1);
          if (rate > 0 && paidAmt > rate) {
            const d2 = document.createElement("span");
            d2.className = "dot emerald";
            dotsEl.appendChild(d2);
          }
        } else if (isToday) {
          const d3 = document.createElement("span");
          d3.className = "dot blue";
          dotsEl.appendChild(d3);
        }

        cell.appendChild(eqEl);
        cell.appendChild(dayEl);
        cell.appendChild(dotsEl);
        cell.addEventListener("click", () => {
          if (!inMonth) {
            calYear = eth.year;
            calMonth = eth.month;
          }
          if (eqDay !== null) {
            selectedEqubDay = eqDay;
          }
          renderCalendar();
          renderDaysGrid();
          renderSelectedDayDetail();
        });
        calGrid.appendChild(cell);
      }

      document.getElementById("calCycleSummary").textContent = "ዑደት: " + currentStats.paidCount + "/365";
      renderSelectedDayDetail();
    }

    function renderDaysGrid() {
      if (!currentStats) return;
      const grid = document.getElementById("daysGrid");
      grid.innerHTML = "";
      for (let d = 1; d <= 365; d++) {
        const amt = Number(currentStats.days[String(d)] || currentStats.days[d] || 0);
        const cell = document.createElement("div");
        cell.className = "day-cell" + (amt > 0 ? " paid" : "") + (d === selectedEqubDay ? " selected" : "");
        const numDiv = document.createElement("div");
        numDiv.className = "day-num";
        numDiv.textContent = "መ-" + d;
        const amtDiv = document.createElement("div");
        amtDiv.className = "day-amt";
        amtDiv.textContent = amt > 0 ? formatNum(amt) : "—";
        cell.appendChild(numDiv);
        cell.appendChild(amtDiv);
        cell.addEventListener("click", () => {
          selectedEqubDay = d;
          const eth = jdnToEthiopian(currentStartJdn + (d - 1));
          calYear = eth.year;
          calMonth = eth.month;
          renderDaysGrid();
          renderCalendar();
        });
        grid.appendChild(cell);
      }
    }

    function renderProfile(member) {
      const stats = computeStats(member);
      currentMember = member;
      currentStats = stats;
      currentStartJdn = effectiveStartJdn(member, stats);
      selectedEqubDay = stats.firstEmpty;
      const selEth = jdnToEthiopian(currentStartJdn + (selectedEqubDay - 1));
      calYear = selEth.year;
      calMonth = selEth.month;

      document.getElementById("memberTitle").textContent = member.name || "";
      document.getElementById("memberSub").textContent = "ተራ #" + (member.serial || "") + " • " + (member.memberId || "") + " • " + (member.phone || "");

      const balBox = document.getElementById("balanceBox");
      balBox.className = "balance-box " + (stats.balance < 0 ? "neg" : (stats.balance > 0 ? "pos" : "zero"));
      document.getElementById("balanceVal").textContent = formatBirr(stats.balance, true);
      document.getElementById("collectedVal").textContent = formatBirr(stats.collected, false);
      document.getElementById("rateVal").textContent = formatBirr(member.dailyRate || 0, false);
      document.getElementById("takenVal").textContent = formatBirr(Math.max(0, stats.taken - stats.fee), false);
      document.getElementById("feeVal").textContent = formatBirr(stats.fee, false);
      document.getElementById("daysHeader").textContent = "መዝገብ 1 ዓመት (" + stats.paidCount + "/365)";

      renderCalendar();
      renderDaysGrid();
      setViewMode(viewMode);

      document.getElementById("loginView").classList.add("hidden");
      document.getElementById("profileView").classList.remove("hidden");
    }

    document.getElementById("tabCalendarBtn").addEventListener("click", () => setViewMode("calendar"));
    document.getElementById("tabGridBtn").addEventListener("click", () => setViewMode("grid"));
    document.getElementById("calPrevBtn").addEventListener("click", () => {
      if (calMonth === 1) { calYear -= 1; calMonth = 13; } else { calMonth -= 1; }
      renderCalendar();
    });
    document.getElementById("calNextBtn").addEventListener("click", () => {
      if (calMonth === 13) { calYear += 1; calMonth = 1; } else { calMonth += 1; }
      renderCalendar();
    });
    document.getElementById("calMonthSelect").addEventListener("change", (e) => {
      const parts = String(e.target.value || "").split("-");
      if (parts.length === 2) {
        calYear = Number(parts[0]);
        calMonth = Number(parts[1]);
        renderCalendar();
      }
    });

    async function doLogin(memberIdRaw, phoneRaw) {
      clearError();
      const mId = memberIdRaw.trim().toUpperCase();
      const phoneNorm = normalizePhone(phoneRaw);
      if (!mId || !phoneNorm) {
        showError("በጃኹም መፍለይ ቁፅርን ስልክን የእትዉ።");
        return;
      }
      const btn = document.getElementById("loginBtn");
      btn.disabled = true;
      const cacheKey = STORAGE_PREFIX + mId;

      let matched = null;
      const hasGas = (typeof google !== "undefined" && google.script && google.script.run);
      if (navigator.onLine && (hasGas || SHEET_URL)) {
        try {
          matched = await fetchMemberByCredentials(mId, phoneNorm);
          if (matched) {
            localStorage.setItem(cacheKey, JSON.stringify(matched));
          }
        } catch (e) {
          // Fall back to offline cache
        }
      }

      if (!matched) {
        try {
          const cached = localStorage.getItem(cacheKey);
          if (cached) {
            const parsed = JSON.parse(cached);
            if (normalizePhone(parsed.phone) === phoneNorm) {
              matched = parsed;
            }
          }
        } catch (e) {}
      }

      btn.disabled = false;
      if (matched) {
        activeCreds = { mId, phoneNorm };
        renderProfile(matched);
      } else {
        showError("ዝተኣተወ መፍለይ ቁፅሪ ወይ ስልኪ ኣይተረኸበን።");
      }
    }

    document.getElementById("loginBtn").addEventListener("click", () => {
      doLogin(document.getElementById("memberIdInput").value, document.getElementById("phoneInput").value);
    });

    document.getElementById("refreshBtn").addEventListener("click", async () => {
      if (!activeCreds || !navigator.onLine) return;
      try {
        const matched = await fetchMemberByCredentials(activeCreds.mId, activeCreds.phoneNorm);
        if (matched) {
          localStorage.setItem(STORAGE_PREFIX + activeCreds.mId, JSON.stringify(matched));
          renderProfile(matched);
        }
      } catch (e) {}
    });

    document.getElementById("logoutBtn").addEventListener("click", () => {
      activeCreds = null;
      document.getElementById("profileView").classList.add("hidden");
      document.getElementById("loginView").classList.remove("hidden");
    });
  </script>
</body>
</html>
        """.trimIndent()
    }

    private fun escapeJsString(value: String): String {
        val sb = StringBuilder("\"")
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '<' -> sb.append("\\u003C")
                '>' -> sb.append("\\u003E")
                else -> sb.append(ch)
            }
        }
        sb.append("\"")
        return sb.toString()
    }
}

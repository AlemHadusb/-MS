package com.example.data.remote

import com.example.data.model.EqubMember
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class RemoteMemberDto(
    val serial: Int = 0,
    val name: String = "",
    val memberId: String = "",
    val phone: String = "",
    val dailyRate: Long = 0L,
    val days: Map<String, Long> = emptyMap(),
    val dayTimestamps: Map<String, Long> = emptyMap(),
    val collected: Long = 0L,
    val taken: Long = 0L,
    val serviceFee: Long = 0L,
    val balance: Long = 0L,
    val cycleStartMillis: Long = 0L,
    val updatedAt: Long = 0L
) {
    fun toEntity(
        existingId: Long = 0L,
        existingDays: Map<Int, Long> = emptyMap(),
        existingDayTimestamps: Map<Int, Long> = emptyMap(),
        existingCycleStartMillis: Long = 0L,
        fallbackUpdatedAt: Long = 0L
    ): EqubMember {
        val parsedDays = days.mapNotNull { (key, value) ->
            val day = key.toIntOrNull()
            if (day != null && day in 1..EqubMember.CYCLE_DAYS && value > 0L) day to value else null
        }.toMap()

        val parsedRemoteTimestamps = dayTimestamps.mapNotNull { (key, value) ->
            val day = key.toIntOrNull()
            if (day != null && day in 1..EqubMember.CYCLE_DAYS && value > 0L && parsedDays.containsKey(day)) day to value else null
        }.toMap()

        val mergedTimestamps = parsedDays.mapNotNull { (day, amt) ->
            val remoteTs = parsedRemoteTimestamps[day] ?: 0L
            val prevAmt = existingDays[day]
            val localTs = if (prevAmt == amt) (existingDayTimestamps[day] ?: 0L) else 0L
            val bestTs = maxOf(remoteTs, localTs)
            if (bestTs > 0L) day to bestTs else null
        }.toMap()

        return EqubMember(
            id = existingId,
            serial = serial,
            name = name.trim(),
            memberId = memberId.trim(),
            phone = phone.trim(),
            dailyRate = dailyRate.coerceAtLeast(0L),
            days = parsedDays,
            dayTimestamps = mergedTimestamps,
            taken = taken.coerceAtLeast(0L),
            serviceFee = serviceFee.coerceAtLeast(0L),
            cycleStartMillis = if (cycleStartMillis > 0L) cycleStartMillis else existingCycleStartMillis,
            updatedAt = if (updatedAt > 0L) updatedAt else fallbackUpdatedAt
        )
    }

    companion object {
        fun fromEntity(member: EqubMember): RemoteMemberDto {
            val dayMap = member.days
                .filter { it.key in 1..EqubMember.CYCLE_DAYS && it.value > 0L }
                .mapKeys { it.key.toString() }
            val tsMap = member.dayTimestamps
                .filter { it.key in 1..EqubMember.CYCLE_DAYS && it.value > 0L && member.days[it.key] != null }
                .mapKeys { it.key.toString() }
            return RemoteMemberDto(
                serial = member.serial,
                name = member.name,
                memberId = member.memberId,
                phone = member.phone,
                dailyRate = member.dailyRate,
                days = dayMap,
                dayTimestamps = tsMap,
                collected = member.collected,
                taken = member.taken,
                serviceFee = member.effectiveServiceFee,
                balance = member.balance,
                cycleStartMillis = member.cycleStartMillis,
                updatedAt = member.updatedAt
            )
        }
    }
}

@JsonClass(generateAdapter = true)
data class SyncPayload(
    val action: String = "sync",
    val deviceId: String = "",
    val syncedAt: Long = System.currentTimeMillis(),
    val members: List<RemoteMemberDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SyncEnvelope(
    val status: String? = null,
    val message: String? = null,
    val members: List<RemoteMemberDto>? = null
)

sealed class SyncResult {
    data class Success(val members: List<RemoteMemberDto>, val timestamp: Long) : SyncResult()
    data class Error(val message: String) : SyncResult()
}

class GoogleSheetSyncService {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val moshi: Moshi = Moshi.Builder().build()

    private val payloadAdapter = moshi.adapter(SyncPayload::class.java)
    private val envelopeAdapter = moshi.adapter(SyncEnvelope::class.java)
    private val listType = Types.newParameterizedType(List::class.java, RemoteMemberDto::class.java)
    private val listAdapter = moshi.adapter<List<RemoteMemberDto>>(listType)

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun syncBidirectional(
        webAppUrl: String,
        deviceId: String,
        localMembers: List<EqubMember>,
        fetchAfterPost: Boolean = true
    ): SyncResult = withContext(Dispatchers.IO) {
        val cleanUrl = webAppUrl.trim()
        if (!cleanUrl.startsWith("https://") && !cleanUrl.startsWith("http://")) {
            return@withContext SyncResult.Error("ቅኑዕ ዝኾነ ናይ Google Apps Script URL የእትዉ።")
        }

        try {
            // Step 1: POST local members to Google Apps Script Web App
            val payload = SyncPayload(
                action = "sync",
                deviceId = deviceId,
                members = localMembers.map { RemoteMemberDto.fromEntity(it) }
            )
            val bodyJson = payloadAdapter.toJson(payload)
            val postRequest = Request.Builder()
                .url(cleanUrl)
                .post(bodyJson.toRequestBody(jsonMediaType))
                .build()

            client.newCall(postRequest).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext SyncResult.Error("ናይ መርበብ ጌጋ (${response.code})፡ ምስ Google Sheet ምልኣኽ ኣይተኻእለን።")
                }
                val postBody = response.body?.string()?.trim().orEmpty()
                if (postBody.startsWith("{")) {
                    val envelope = try {
                        envelopeAdapter.fromJson(postBody)
                    } catch (_: Exception) {
                        null
                    }
                    if (envelope?.status.equals("error", ignoreCase = true)) {
                        val msg = envelope?.message?.takeIf { it.isNotBlank() }
                            ?: "ምስ Google Sheet ምልኣኽ ኣይተኻእለን።"
                        return@withContext SyncResult.Error(msg)
                    }
                } else if (postBody.startsWith("<")) {
                    return@withContext SyncResult.Error("ካብ Google Sheet ቅኑዕ መልሲ ኣይተረኽበን።")
                }
            }

            // Step 2: Optionally GET latest members from Google Apps Script Web App
            if (fetchAfterPost) {
                fetchLatestMembers(cleanUrl)
            } else {
                SyncResult.Success(emptyList(), System.currentTimeMillis())
            }
        } catch (e: Exception) {
            SyncResult.Error("ምምስሳል ኣይተሳኽዐን፡ ${e.localizedMessage ?: "መርበብ የለን"}")
        }
    }

    suspend fun fetchLatestMembers(webAppUrl: String): SyncResult = withContext(Dispatchers.IO) {
        val cleanUrl = webAppUrl.trim()
        if (!cleanUrl.startsWith("https://") && !cleanUrl.startsWith("http://")) {
            return@withContext SyncResult.Error("ቅኑዕ ዝኾነ ናይ Google Apps Script URL የእትዉ።")
        }

        try {
            val separator = if (cleanUrl.contains("?")) "&" else "?"
            val getRequest = Request.Builder()
                .url("${cleanUrl}${separator}action=getAll&t=${System.currentTimeMillis()}")
                .get()
                .build()

            client.newCall(getRequest).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext SyncResult.Error("ካብ Google Sheet ምምፃእ ኣይተኻእለን (${response.code})።")
                }
                val rawBody = response.body?.string()?.trim().orEmpty()
                if (rawBody.isEmpty()) {
                    return@withContext SyncResult.Success(emptyList(), System.currentTimeMillis())
                }
                val parsed = parseMembersResponse(rawBody)
                    ?: return@withContext SyncResult.Error("ካብ Google Sheet ዝመፀ ሓበሬታ ቅርፁ ቅኑዕ ኣይኮነን።")

                SyncResult.Success(parsed, System.currentTimeMillis())
            }
        } catch (e: Exception) {
            SyncResult.Error("ሓበሬታ ምምፃእ ኣይተኻእለን፡ ${e.localizedMessage ?: "መርበብ የለን"}")
        }
    }

    private fun parseMembersResponse(rawBody: String): List<RemoteMemberDto>? {
        return try {
            if (rawBody.startsWith("[")) {
                listAdapter.fromJson(rawBody)
            } else {
                envelopeAdapter.fromJson(rawBody)?.members
            }
        } catch (_: Exception) {
            null
        }
    }
}

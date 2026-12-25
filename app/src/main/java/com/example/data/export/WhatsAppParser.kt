package com.example.data.export

import com.example.data.local.TeamMemberEntity

data class ParsedDaySchedule(
    val day: Int,
    val month: Int,
    val isEmptyDay: Boolean,
    val countsByMemberId: Map<Int, Int>, // 1 or 2
    val eventCount: Int,
    val rawSnippet: String,
    val hasEveryoneKeyword: Boolean = false
)

data class ParsedScheduleResult(
    val days: List<ParsedDaySchedule>,
    val detectedMonth: Int?,
    val warningMessage: String? = null
)

object WhatsAppParser {

    private val monthNameToNumber: Map<String, Int> = mapOf(
        "ocak" to 1,
        "subat" to 2,
        "mart" to 3,
        "nisan" to 4,
        "mayis" to 5,
        "haziran" to 6,
        "temmuz" to 7,
        "agustos" to 8,
        "eylul" to 9,
        "ekim" to 10,
        "kasim" to 11,
        "aralik" to 12,
    )

    private val extraAliasesByFoldedName: Map<String, List<String>> = mapOf(
        "aynura" to listOf("ainura", "aynura", "aynur"),
        "vugar" to listOf("vugar", "vuqar"),
        "idil" to listOf("idil"),
        "ulas" to listOf("ulas"),
        "asli" to listOf("asli"),
    )

    private val dateHeaderRegex = Regex(
        pattern = """(?<!\d)([0-2]?\d|3[01])\s*(ocak|şubat|subat|mart|nisan|mayıs|mayis|haziran|temmuz|ağustos|agustos|eylül|eylul|ekim|kasım|kasim|aralık|aralik)(?:\s+(?:pazartesi|sali|salı|carsamba|çarşamba|persembe|perşembe|cuma|cumartesi|pazar|pzt|sal|çar|car|per|cum|cmt|paz))?""",
        option = RegexOption.IGNORE_CASE
    )

    private val timeMarkerRegex = Regex(
        pattern = """(?:saat\s*)?\d{1,2}[:.]\d{2}(?:['’`]?[dt][ea])?""",
        option = RegexOption.IGNORE_CASE
    )

    private val emptyDayRegex = Regex(
        pattern = """\b(bos|boş|yok|tatil|izin|konser\s*yok)\b""",
        option = RegexOption.IGNORE_CASE
    )

    fun parse(
        rawText: String,
        members: List<TeamMemberEntity>,
        defaultMonth: Int,
        year: Int
    ): ParsedScheduleResult {
        val cleaned = rawText.trim()
        if (cleaned.isEmpty()) {
            return ParsedScheduleResult(
                days = emptyList(),
                detectedMonth = null,
                warningMessage = "Lütfen WhatsApp mesajını yapıştırın."
            )
        }

        val normalizedForDates = foldTurkishPreserveLength(cleaned)
        val headerMatches = dateHeaderRegex.findAll(normalizedForDates).toList()

        if (headerMatches.isEmpty()) {
            return ParsedScheduleResult(
                days = emptyList(),
                detectedMonth = null,
                warningMessage = "Metinde tarih bulunamadı (örnek: \"22 Aralık\", \"23 Aralık Çarşamba\")."
            )
        }

        val aliasEntries = buildAliasList(members)
        val daySchedules = mutableListOf<ParsedDaySchedule>()
        var firstDetectedMonth: Int? = null

        for (i in headerMatches.indices) {
            val match = headerMatches[i]
            val day = match.groupValues[1].toIntOrNull() ?: continue
            val monthFolded = foldTurkish(match.groupValues[2])
            val month = monthNameToNumber[monthFolded] ?: defaultMonth
            if (firstDetectedMonth == null) firstDetectedMonth = month

            val maxDays = DateUtils.daysInMonth(year, month)
            if (day !in 1..maxDays) continue

            val sectionStart = match.range.last + 1
            val sectionEnd = if (i + 1 < headerMatches.size) {
                headerMatches[i + 1].range.first
            } else {
                cleaned.length
            }
            val sectionText = cleaned.substring(sectionStart, sectionEnd)
                .trim(' ', ';', ',', ':', '-', '–', '—', '\n', '\r', '\t')

            val sessionMatches = timeMarkerRegex.findAll(sectionText).toList()
            val memberCounts = linkedMapOf<Int, Int>()
            val eventCount: Int
            val isExplicitEmpty: Boolean
            var hasEveryone = false

            if (sessionMatches.isNotEmpty()) {
                val preambleText = sectionText.substring(0, sessionMatches[0].range.first)
                val preambleMatch = matchBlock(preambleText, aliasEntries)
                var preambleConsumed = false

                var countedEvents = 0
                for (s in sessionMatches.indices) {
                    val sStart = sessionMatches[s].range.last + 1
                    val sEnd = if (s + 1 < sessionMatches.size) {
                        sessionMatches[s + 1].range.first
                    } else {
                        sectionText.length
                    }
                    val blockText = sectionText.substring(sStart, sEnd)
                    val blockResult = matchBlock(blockText, aliasEntries)

                    val effectiveResult = if (
                        s == 0 &&
                        blockResult.memberIds.isEmpty() &&
                        preambleMatch.memberIds.isNotEmpty()
                    ) {
                        preambleConsumed = true
                        preambleMatch
                    } else {
                        blockResult
                    }

                    if (effectiveResult.matchedEveryone) hasEveryone = true
                    if (effectiveResult.memberIds.isNotEmpty()) {
                        countedEvents++
                        for (id in effectiveResult.memberIds) {
                            val next = ((memberCounts[id] ?: 0) + 1).coerceAtMost(2)
                            memberCounts[id] = next
                        }
                    }
                }

                // If preamble had "herkes" or names AND first session also had its own names, count preamble as its own event
                if (!preambleConsumed && preambleMatch.memberIds.isNotEmpty()) {
                    if (preambleMatch.matchedEveryone) hasEveryone = true
                    countedEvents++
                    for (id in preambleMatch.memberIds) {
                        val next = ((memberCounts[id] ?: 0) + 1).coerceAtMost(2)
                        memberCounts[id] = next
                    }
                }

                eventCount = countedEvents.coerceAtLeast(sessionMatches.size)
                isExplicitEmpty = memberCounts.isEmpty() && emptyDayRegex.containsMatchIn(foldTurkish(sectionText))
            } else {
                val blockResult = matchBlock(sectionText, aliasEntries)
                if (blockResult.memberIds.isNotEmpty()) {
                    eventCount = 1
                    isExplicitEmpty = false
                    hasEveryone = blockResult.matchedEveryone
                    for (id in blockResult.memberIds) {
                        memberCounts[id] = 1
                    }
                } else {
                    eventCount = 0
                    isExplicitEmpty = emptyDayRegex.containsMatchIn(foldTurkish(sectionText)) || sectionText.isEmpty()
                }
            }

            // Sort counts cleanly by roster order
            val orderedCounts = linkedMapOf<Int, Int>()
            members.sortedBy { it.displayOrder }.forEach { member ->
                val c = memberCounts[member.id]
                if (c != null && c > 0) {
                    orderedCounts[member.id] = c.coerceIn(1, 2)
                }
            }

            daySchedules.add(
                ParsedDaySchedule(
                    day = day,
                    month = month,
                    isEmptyDay = isExplicitEmpty && orderedCounts.isEmpty(),
                    countsByMemberId = orderedCounts,
                    eventCount = eventCount,
                    rawSnippet = sectionText.take(120),
                    hasEveryoneKeyword = hasEveryone
                )
            )
        }

        // Merge duplicate day entries if a message mentions the same day twice
        val mergedByDay = linkedMapOf<Pair<Int, Int>, ParsedDaySchedule>()
        for (schedule in daySchedules) {
            val key = schedule.month to schedule.day
            val existing = mergedByDay[key]
            if (existing == null) {
                mergedByDay[key] = schedule
            } else {
                val mergedCounts = linkedMapOf<Int, Int>()
                val allIds = (existing.countsByMemberId.keys + schedule.countsByMemberId.keys)
                members.sortedBy { it.displayOrder }.forEach { m ->
                    if (m.id in allIds) {
                        val sum = ((existing.countsByMemberId[m.id] ?: 0) +
                            (schedule.countsByMemberId[m.id] ?: 0)).coerceIn(1, 2)
                        mergedCounts[m.id] = sum
                    }
                }
                mergedByDay[key] = existing.copy(
                    isEmptyDay = mergedCounts.isEmpty() && (existing.isEmptyDay || schedule.isEmptyDay),
                    countsByMemberId = mergedCounts,
                    eventCount = existing.eventCount + schedule.eventCount,
                    rawSnippet = (existing.rawSnippet + " | " + schedule.rawSnippet).take(160),
                    hasEveryoneKeyword = existing.hasEveryoneKeyword || schedule.hasEveryoneKeyword
                )
            }
        }

        val finalDays = mergedByDay.values.sortedWith(compareBy({ it.month }, { it.day }))
        return ParsedScheduleResult(
            days = finalDays,
            detectedMonth = firstDetectedMonth,
            warningMessage = if (finalDays.isEmpty()) "Tarih bulundu ancak gün verisi çıkarılamadı." else null
        )
    }

    private data class AliasEntry(val memberId: Int, val foldedAlias: String)

    private fun buildAliasList(members: List<TeamMemberEntity>): List<AliasEntry> {
        val entries = mutableListOf<AliasEntry>()
        for (member in members) {
            val folded = foldTurkish(member.name.trim())
            if (folded.isEmpty()) continue
            entries.add(AliasEntry(member.id, folded))
            extraAliasesByFoldedName[folded]?.forEach { alt ->
                if (alt != folded) {
                    entries.add(AliasEntry(member.id, alt))
                }
            }
            // Also support Turkish name parts if user edited a full name like "Aslı Yılmaz"
            val firstWord = folded.split(' ', '-', '_').firstOrNull()?.takeIf { it.length >= 3 }
            if (firstWord != null && firstWord != folded) {
                entries.add(AliasEntry(member.id, firstWord))
                extraAliasesByFoldedName[firstWord]?.forEach { alt ->
                    entries.add(AliasEntry(member.id, alt))
                }
            }
        }
        return entries
            .distinctBy { it.memberId to it.foldedAlias }
            .sortedByDescending { it.foldedAlias.length }
    }

    private data class BlockMatchResult(
        val memberIds: Set<Int>,
        val matchedEveryone: Boolean
    )

    private val everyoneRegex = Regex(
        pattern = """(?:herkes(?:e|i|in|le)?|tum\s*ekip|tum\s*kadro|butun\s*ekip|hepimiz)""",
        option = RegexOption.IGNORE_CASE
    )

    /**
     * Matches roster names even when WhatsApp strips newlines/spaces between names
     * (e.g. "YarenVugar", "ainuraAlihan", "konseriAslı", "FaustAinura", "idilCansu").
     * Also detects "herkes" (including glued forms like "konseriHerkes") to include all members.
     * Uses case-transition and non-letter boundaries first, then propagates boundaries
     * around matched names to safely catch consecutive lowercase glued names too.
     */
    private fun matchBlock(blockText: String, aliases: List<AliasEntry>): BlockMatchResult {
        if (blockText.isEmpty() || aliases.isEmpty()) return BlockMatchResult(emptySet(), false)

        val folded = foldTurkishPreserveLength(blockText)
        val n = folded.length
        val consumed = BooleanArray(n)
        val boundary = BooleanArray(n + 1)

        boundary[0] = true
        boundary[n] = true

        for (i in 0 until n) {
            val c = blockText[i]
            if (!c.isLetter()) {
                boundary[i] = true
                boundary[i + 1] = true
            } else if (i > 0 && blockText[i - 1].isLetter()) {
                val prevLower = blockText[i - 1].isLowerCase()
                val currUpper = c.isUpperCase()
                if (prevLower && currUpper) {
                    boundary[i] = true
                }
            }
        }

        // If "herkes" / "tüm ekip" / "hepimiz" appears on a valid boundary in this session block, add everyone (+1)
        val allMemberIds = aliases.map { it.memberId }.toSet()
        for (match in everyoneRegex.findAll(folded)) {
            val start = match.range.first
            val end = match.range.last + 1
            if (boundary[start] || boundary[end]) {
                return BlockMatchResult(allMemberIds, matchedEveryone = true)
            }
        }

        val foundIds = linkedSetOf<Int>()
        var changed = true
        var passes = 0

        while (changed && passes < 6) {
            changed = false
            passes++
            for (alias in aliases) {
                val pat = alias.foldedAlias
                val len = pat.length
                if (len == 0 || len > n) continue

                var searchIdx = 0
                while (searchIdx <= n - len) {
                    val idx = folded.indexOf(pat, startIndex = searchIdx)
                    if (idx < 0) break
                    val end = idx + len

                    var overlap = false
                    for (k in idx until end) {
                        if (consumed[k]) {
                            overlap = true
                            break
                        }
                    }

                    val startsOk = boundary[idx]
                    val endsOk = boundary[end]

                    if (!overlap && (startsOk || endsOk)) {
                        for (k in idx until end) consumed[k] = true
                        boundary[idx] = true
                        boundary[end] = true
                        foundIds.add(alias.memberId)
                        changed = true
                        searchIdx = end
                    } else {
                        searchIdx = idx + 1
                    }
                }
            }
        }

        return BlockMatchResult(foundIds, matchedEveryone = false)
    }

    /**
     * Folds Turkish/diacritic characters into lowercase ASCII while keeping exact 1:1 string length
     * so character indices align with the original text for boundary checks.
     */
    private fun foldTurkishPreserveLength(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val mapped = when (ch) {
                'İ', 'I', 'ı', 'i', 'î', 'Î' -> 'i'
                'Ş', 'ş' -> 's'
                'Ğ', 'ğ' -> 'g'
                'Ü', 'ü', 'û', 'Û' -> 'u'
                'Ö', 'ö' -> 'o'
                'Ç', 'ç' -> 'c'
                'Â', 'â' -> 'a'
                else -> ch.lowercaseChar()
            }
            sb.append(mapped)
        }
        return sb.toString()
    }

    private fun foldTurkish(input: String): String = foldTurkishPreserveLength(input)
}

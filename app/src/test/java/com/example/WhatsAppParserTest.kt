package com.example

import com.example.data.export.WhatsAppParser
import com.example.data.local.DefaultRoster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsAppParserTest {

    @Test
    fun parsesRealUserScheduleMessageAccurately() {
        val sample = "İyi akşamlar;21 Aralık pazartesi;Boş22 Aralık Salı ;saat 20:00 ;tehlikeli deli Süreyya;Bora YarenVugar Deniz23 Aralık çarşamba;Saat 11:00; yeni yıl konseriAslı EzgiBora ainuraAlihan  idilCansu UlaşSaat 20:00’deFaust;Aslı Vugarİdil denizCansu Aylin24 Aralık PerşembeSaat 11:00’deYeni yıl konseriAslı  EzgiBora AinuraAlihan İdilCansu UlaşSaat 20:00’deFaust;Aslı ainura İdil CansuAylin  ulaş25 aralık Cuma;Saat 11:00Yeni yıl konseriAslı EzgiBora ainura Alihan İdilCansu Ulaş26 Aralık cumartesiSaat 15:00FaustAinura idilAlihan CansuAylin ulaş"

        val result = WhatsAppParser.parse(
            rawText = sample,
            members = DefaultRoster.members,
            defaultMonth = 12,
            year = 2026
        )

        assertEquals(12, result.detectedMonth)
        assertEquals(6, result.days.size)

        val byDay = result.days.associateBy { it.day }

        // 21 Aralık: Boş
        assertTrue(byDay[21]!!.isEmptyDay)
        assertTrue(byDay[21]!!.countsByMemberId.isEmpty())

        // 22 Aralık: Bora(3), Yaren(9), Vugar(4), Deniz(6) = 1
        assertEquals(
            mapOf(3 to 1, 4 to 1, 6 to 1, 9 to 1),
            byDay[22]!!.countsByMemberId
        )

        // 23 Aralık:
        // 11:00: Aslı(1), Ezgi(2), Bora(3), Aynura(10), Alihan(12), İdil(7), Cansu(8), Ulaş(5)
        // 20:00: Aslı(1), Vugar(4), İdil(7), Deniz(6), Cansu(8), Aylin(11)
        assertEquals(
            mapOf(
                1 to 2, 2 to 1, 3 to 1, 4 to 1, 5 to 1, 6 to 1,
                7 to 2, 8 to 2, 10 to 1, 11 to 1, 12 to 1
            ),
            byDay[23]!!.countsByMemberId
        )

        // 24 Aralık:
        // 11:00: Aslı(1), Ezgi(2), Bora(3), Aynura(10), Alihan(12), İdil(7), Cansu(8), Ulaş(5)
        // 20:00: Aslı(1), Aynura(10), İdil(7), Cansu(8), Aylin(11), Ulaş(5)
        assertEquals(
            mapOf(
                1 to 2, 2 to 1, 3 to 1, 5 to 2,
                7 to 2, 8 to 2, 10 to 2, 11 to 1, 12 to 1
            ),
            byDay[24]!!.countsByMemberId
        )

        // 25 Aralık:
        // 11:00: Aslı(1), Ezgi(2), Bora(3), Aynura(10), Alihan(12), İdil(7), Cansu(8), Ulaş(5)
        assertEquals(
            mapOf(
                1 to 1, 2 to 1, 3 to 1, 5 to 1,
                7 to 1, 8 to 1, 10 to 1, 12 to 1
            ),
            byDay[25]!!.countsByMemberId
        )

        // 26 Aralık:
        // 15:00: Aynura(10), İdil(7), Alihan(12), Cansu(8), Aylin(11), Ulaş(5)
        assertEquals(
            mapOf(
                5 to 1, 7 to 1, 8 to 1, 10 to 1, 11 to 1, 12 to 1
            ),
            byDay[26]!!.countsByMemberId
        )
    }

    @Test
    fun herkeseAddsOneToAllTwelveMembersPerEvent() {
        val sample = """
            27 Aralık Pazar
            Saat 11:00 Yeni yıl konseriHerkes
            28 Aralık Pazartesi
            Saat 11:00 Prova herkes
            Saat 20:00 Faust Aslı Vugar
            29 Aralık Salı
            Saat 14:00 Konser Herkes
            Saat 20:00 Gala Herkes
        """.trimIndent()

        val result = WhatsAppParser.parse(
            rawText = sample,
            members = DefaultRoster.members,
            defaultMonth = 12,
            year = 2026
        )

        val byDay = result.days.associateBy { it.day }

        // 27 Aralık: herkes (glued: konseriHerkes) -> all 12 = 1
        assertEquals(12, byDay[27]!!.countsByMemberId.size)
        assertTrue(byDay[27]!!.countsByMemberId.values.all { it == 1 })

        // 28 Aralık: 11:00 herkes + 20:00 Aslı(1), Vugar(4) -> Aslı & Vugar = 2, others = 1
        assertEquals(12, byDay[28]!!.countsByMemberId.size)
        assertEquals(2, byDay[28]!!.countsByMemberId[1])
        assertEquals(2, byDay[28]!!.countsByMemberId[4])
        assertEquals(1, byDay[28]!!.countsByMemberId[2])
        assertEquals(1, byDay[28]!!.countsByMemberId[12])

        // 29 Aralık: 2x Herkes -> all 12 = 2
        assertEquals(12, byDay[29]!!.countsByMemberId.size)
        assertTrue(byDay[29]!!.countsByMemberId.values.all { it == 2 })
        assertTrue(byDay[27]!!.hasEveryoneKeyword)
        assertTrue(byDay[28]!!.hasEveryoneKeyword)
        assertTrue(byDay[29]!!.hasEveryoneKeyword)
    }

    @Test
    fun herkeseBeforeTimeMarkerAndWithoutTimeWorks() {
        val sample = """
            24 Aralık Perşembe
            Herkes
            Saat 20:00 Yeni yıl konseri
            25 Aralık Cuma Herkes
        """.trimIndent()

        val result = WhatsAppParser.parse(
            rawText = sample,
            members = DefaultRoster.members,
            defaultMonth = 12,
            year = 2026
        )

        val byDay = result.days.associateBy { it.day }
        assertEquals(12, byDay[24]!!.countsByMemberId.size)
        assertTrue(byDay[24]!!.countsByMemberId.values.all { it == 1 })
        assertTrue(byDay[24]!!.hasEveryoneKeyword)

        assertEquals(12, byDay[25]!!.countsByMemberId.size)
        assertTrue(byDay[25]!!.countsByMemberId.values.all { it == 1 })
        assertTrue(byDay[25]!!.hasEveryoneKeyword)
    }
}

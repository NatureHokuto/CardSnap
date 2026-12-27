package jp.meishireader.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MeishiReaderParserTest {

    @Test
    fun testParseInventedJapaneseCard() {
        val lines = listOf(
            "株式会社テクノロジーソリューションズ",
            "代表取締役 髙橋 﨑子",
            "〒100-0001",
            "東京都千代田区丸の内1-1-1",
            "TEL 03-1234-5678",
            "takahashi@tech.co.jp",
            "https://tech.co.jp"
        )
        val parsed = MeishiReaderParserEngine.parseLines(lines)
        assertEquals("株式会社テクノロジーソリューションズ", parsed.company)
        assertEquals("髙橋 﨑子", parsed.fullName)
        assertEquals("〒100-0001, 東京都千代田区丸の内1-1-1", parsed.address)
        assertEquals("takahashi@tech.co.jp", parsed.email)
        assertEquals("https://tech.co.jp", parsed.website)
    }

    @Test
    fun testParseInventedEnglishCard() {
        val lines = listOf(
            "Acme Corp.",
            "Jane Cooper",
            "Software Engineer",
            "123 Main Street",
            "555-0199",
            "jane@acme.com",
            "www.acme.com"
        )
        val parsed = MeishiReaderParserEngine.parseLines(lines)
        assertEquals("Acme Corp.", parsed.company)
        assertEquals("Jane Cooper", parsed.fullName)
        assertEquals("Software Engineer", parsed.jobTitle)
        assertEquals("123 Main Street", parsed.address)
        assertEquals("jane@acme.com", parsed.email)
        assertEquals("www.acme.com", parsed.website)
    }

    @Test
    fun testParseInventedJapaneseCard_SeparateTitleAndName_MobileAndFax() {
        val lines = listOf(
            "株式会社テクノロジーソリューションズ",
            "営業部",
            "代表取締役",
            "髙橋 﨑子",
            "〒100-0001 東京都千代田区丸の内1-1-1",
            "TEL: 03-1234-5678 FAX: 03-1234-5679 携帯: 090-9876-5432",
            "takahashi@tech.co.jp",
            "https://tech.co.jp"
        )
        val parsed = MeishiReaderParserEngine.parseLines(lines)
        assertEquals("株式会社テクノロジーソリューションズ", parsed.company)
        assertEquals("営業部", parsed.department)
        assertEquals("代表取締役", parsed.jobTitle)
        assertEquals("髙橋 﨑子", parsed.fullName)
        assertEquals("〒100-0001 東京都千代田区丸の内1-1-1", parsed.address)
        assertEquals("03-1234-5678", parsed.workPhone)
        assertEquals("03-1234-5679", parsed.fax)
        assertEquals("090-9876-5432", parsed.mobilePhone)
        assertEquals("takahashi@tech.co.jp", parsed.email)
        assertEquals("https://tech.co.jp", parsed.website)
    }

    @Test
    fun testParseInventedJapaneseCard_VariantKanjiNoSpace_FullWidth() {
        val lines = listOf(
            "有限会社ヤマダ",
            "専務取締役 渡邊次郎",
            "〒５３０-０００１ 大阪府大阪市北区梅田２-２-２",
            "ＴＥＬ：０６-６７８９-０１２３",
            "ＦＡＸ：０６-６７８９-０１２４",
            "ｗａｔａｎａｂｅ＠ｙａｍａｄａ．ｃｏ．ｊｐ"
        )
        val parsed = MeishiReaderParserEngine.parseLines(lines)
        assertEquals("有限会社ヤマダ", parsed.company)
        assertEquals("専務取締役", parsed.jobTitle)
        assertEquals("渡邊次郎", parsed.fullName)
        assertEquals("〒530-0001 大阪府大阪市北区梅田2-2-2", parsed.address)
        assertEquals("06-6789-0123", parsed.workPhone)
        assertEquals("06-6789-0124", parsed.fax)
        assertEquals("watanabe@yamada.co.jp", parsed.email)
    }

    @Test
    fun testParseInventedEnglishCard_TelLine_Mobile_Fax() {
        val lines = listOf(
            "Acme Corporation",
            "Software Engineering Dept.",
            "Chief Technology Officer",
            "Jane Cooper",
            "123 Main Street, Suite 400",
            "Tel: +1-555-0199 Fax: +1-555-0198 Cell: +1-555-0197",
            "jane.cooper@acme.com",
            "www.acme.com"
        )
        val parsed = MeishiReaderParserEngine.parseLines(lines)
        assertEquals("Acme Corporation", parsed.company)
        assertEquals("Software Engineering Dept.", parsed.department)
        assertEquals("Chief Technology Officer", parsed.jobTitle)
        assertEquals("Jane Cooper", parsed.fullName)
        assertEquals("123 Main Street, Suite 400", parsed.address)
        assertEquals("+1-555-0199", parsed.workPhone)
        assertEquals("+1-555-0198", parsed.fax)
        assertEquals("+1-555-0197", parsed.mobilePhone)
        assertEquals("jane.cooper@acme.com", parsed.email)
        assertEquals("www.acme.com", parsed.website)
    }

    @Test
    fun testParseInventedJapaneseCard_Furigana() {
        val lines = listOf(
            "合同会社フューチャー",
            "ヤマダ タロウ",
            "山田 太郎",
            "代表",
            "東京都港区六本木6-10-1",
            "TEL 03-9999-8888"
        )
        val parsed = MeishiReaderParserEngine.parseLines(lines)
        assertEquals("合同会社フューチャー", parsed.company)
        assertEquals("山田 太郎", parsed.fullName)
        assertEquals("代表", parsed.jobTitle)
        assertEquals("東京都港区六本木6-10-1", parsed.address)
        assertEquals("03-9999-8888", parsed.workPhone)
    }

    @Test
    fun testEnglishAddressKeywordsWholeWord_VictorStone() {
        val lines = listOf(
            "Acme Corp.",
            "Victor Stone",
            "Software Engineer",
            "123 Main Street",
            "555-0199",
            "victor@acme.com"
        )
        val parsed = MeishiReaderParserEngine.parseLines(lines)
        assertEquals("Acme Corp.", parsed.company)
        assertEquals("Victor Stone", parsed.fullName)
        assertEquals("Software Engineer", parsed.jobTitle)
        assertEquals("123 Main Street", parsed.address)
    }

    @Test
    fun testJapaneseNamesNotAddressOrCompany_Ichimura_Machida_Arita() {
        val lines = listOf(
            "（株）ネクサス",
            "市村 健",
            "町田 花子",
            "有田 誠",
            "開発部",
            "東京都千代田区丸の内1-1-1",
            "TEL 03-1111-2222"
        )
        val parsed = MeishiReaderParserEngine.parseLines(lines)
        assertEquals("（株）ネクサス", parsed.company)
        assertEquals("市村 健", parsed.fullName)
        assertEquals("東京都千代田区丸の内1-1-1", parsed.address)
    }

    @Test
    fun testCompanyWithNoLegalForm_Nexora() {
        val lines = listOf(
            "Nexora",
            "Jane Cooper",
            "Software Engineer",
            "jane@nexora.com"
        )
        val parsed = MeishiReaderParserEngine.parseLines(lines)
        assertEquals("Nexora", parsed.company)
        assertEquals("Jane Cooper", parsed.fullName)
    }

    @Test
    fun testExtraEmailsKeptInNotes() {
        val lines = listOf(
            "Acme Corp.",
            "Jane Cooper",
            "jane@acme.com",
            "support@acme.com"
        )
        val parsed = MeishiReaderParserEngine.parseLines(lines)
        assertEquals("jane@acme.com", parsed.email)
        assertTrue(parsed.notes.contains("Other Emails: support@acme.com"))
    }

    @Test
    fun testUnrecognizedLinesKeptInNotes() {
        val lines = listOf(
            "Acme Corp.",
            "Jane Cooper",
            "ISO 9001 Certified Company",
            "jane@acme.com"
        )
        val parsed = MeishiReaderParserEngine.parseLines(lines)
        assertEquals("Acme Corp.", parsed.company)
        assertEquals("Jane Cooper", parsed.fullName)
        assertTrue(parsed.notes.contains("ISO 9001 Certified Company"))
    }

    @Test
    fun testAddressStandalone_123MainStreet() {
        val lines = listOf(
            "Acme Corp.",
            "Jane Cooper",
            "123 Main Street",
            "555-0199"
        )
        val parsed = MeishiReaderParserEngine.parseLines(lines)
        assertEquals("123 Main Street", parsed.address)
    }

    @Test
    fun testExtractedPhoneLineNotInNotes_KeepOtherText() {
        val lines = listOf(
            "Acme Corp.",
            "Jane Cooper",
            "TEL 03-1234-5678",
            "TEL 03-1234-5679 (Ext. 101)"
        )
        val parsed = MeishiReaderParserEngine.parseLines(lines)
        assertEquals("03-1234-5678", parsed.workPhone)
        assertFalse(parsed.notes.contains("TEL 03-1234-5678"))
        assertTrue(parsed.notes.contains("(Ext. 101)"))
    }

    @Test
    fun testShortPhoneLabels_F_and_M() {
        val lines = listOf(
            "Acme Corp.",
            "Jane Cooper",
            "F: 03-1234-5679",
            "M: 090-1234-5678",
            "T: 03-1234-5677"
        )
        val parsed = MeishiReaderParserEngine.parseLines(lines)
        assertEquals("03-1234-5679", parsed.fax)
        assertEquals("090-1234-5678", parsed.mobilePhone)
        assertEquals("03-1234-5677", parsed.workPhone)
    }

    @Test
    fun testJapaneseAddressWithKu_NamesStillNames() {
        val lines = listOf(
            "株式会社ネクサス",
            "市村 健",
            "町田 花子",
            "港区芝公園1-2-3",
            "北区赤羽1-2-3",
            "TEL 03-1111-2222"
        )
        val parsed = MeishiReaderParserEngine.parseLines(lines)
        assertEquals("市村 健", parsed.fullName)
        assertTrue(parsed.address.contains("港区芝公園1-2-3"))
        assertTrue(parsed.address.contains("北区赤羽1-2-3"))
    }

    @Test
    fun testFuriganaLineAboveNameWithNoLegalCompanyFormNotCompany() {
        val lines = listOf(
            "ヤマダ タロウ",
            "山田 太郎",
            "代表",
            "123 Main Street"
        )
        val parsed = MeishiReaderParserEngine.parseLines(lines)
        assertEquals("", parsed.company)
        assertEquals("山田 太郎", parsed.fullName)
    }

    @Test
    fun testLayoutA_JapaneseMinistry() {
        val lines = listOf(
            "山本 健一",
            "架空省地球環境局",
            "国際資源対策推進課 資源循環国際協力室",
            "〒100-0000",
            "東京都千代田区霞が関1-2-3中央合同庁舎5号館3階",
            "Tel：03-0000-1111（内線 22222） 03-0000-2222（直通）",
            "E-mail：KENICHI_YAMAMOTO@example.go.jp"
        )
        val parsed = MeishiReaderParserEngine.parseLines(lines)
        assertEquals("山本 健一", parsed.fullName)
        assertEquals("架空省", parsed.company)
        assertTrue(parsed.department.contains("地球環境局"))
        assertTrue(parsed.department.contains("国際資源対策推進課"))
        assertTrue(parsed.department.contains("資源循環国際協力室"))
        assertEquals("", parsed.jobTitle)
        assertEquals("〒100-0000, 東京都千代田区霞が関1-2-3中央合同庁舎5号館3階", parsed.address)
        assertEquals("03-0000-1111", parsed.workPhone)
        assertEquals("kenichi_yamamoto@example.go.jp", parsed.email)
        assertTrue(parsed.notes.contains("03-0000-2222"))
        assertTrue(parsed.notes.contains("内線 22222") || parsed.notes.contains("22222"))
    }

    @Test
    fun testLayoutB_EnglishInternational() {
        val lines = listOf(
            "Engagement Lead / Analyst",
            "Hanako YAMADA, Ph.D.",
            "Example Action Japan",
            "Sample Hills Business Tower 15F",
            "1-2-3 Sample Minato-ku Tokyo 100-0000 Japan",
            "M +81(0)70 0000 1111 | T +81(0)3 0000 2222",
            "Hanako.Yamada@example.org | https://example.org/en/"
        )
        val parsed = MeishiReaderParserEngine.parseLines(lines)
        assertEquals("Hanako YAMADA", parsed.fullName)
        assertEquals("Example Action Japan", parsed.company)
        assertEquals("Engagement Lead / Analyst", parsed.jobTitle)
        assertTrue(parsed.address.contains("Sample Hills Business Tower 15F"))
        assertTrue(parsed.address.contains("1-2-3 Sample Minato-ku Tokyo 100-0000 Japan"))
        assertEquals("+81(0)70 0000 1111", parsed.mobilePhone)
        assertEquals("+81(0)3 0000 2222", parsed.workPhone)
        assertEquals("hanako.yamada@example.org", parsed.email)
        assertEquals("https://example.org/en/", parsed.website)
    }

    @Test
    fun testLowConfidenceNameFieldConfidence() {
        val lines = listOf("Acme Corp.", "Low Conf Name")
        val confidences = listOf(0.95f, 0.42f)

        val parsed = MeishiReaderParserEngine.parseLines(
            rawLines = lines,
            lineConfidencesList = confidences
        )

        assertEquals("Low Conf Name", parsed.fullName)
        assertEquals(0.42f, parsed.fieldConfidence["fullName"])
    }

    @Test
    fun testFieldFromTwoLinesTakesLowestConfidence() {
        val lines = listOf("123 Main Street", "Suite 400, Tokyo 100-0001 Japan")
        val confidences = listOf(0.85f, 0.55f)

        val parsed = MeishiReaderParserEngine.parseLines(
            rawLines = lines,
            lineConfidencesList = confidences
        )

        assertTrue(parsed.address.contains("123 Main Street"))
        assertEquals(0.55f, parsed.fieldConfidence["address"])
    }

    @Test
    fun testUnknownConfidenceStaysNull() {
        val lines = listOf("Acme Corp.", "Jane Cooper")
        val parsed = MeishiReaderParserEngine.parseLines(lines)

        assertEquals("Jane Cooper", parsed.fullName)
        assertEquals(null, parsed.fieldConfidence["fullName"])
    }

    @Test
    fun testBlankLinesBeforeNamePreservesConfidenceAlignment() {
        val rawLines = listOf("", "   ", "Acme Corp.", "", "Jane Cooper")
        val confidences = listOf(null, null, 0.98f, null, 0.45f)

        val parsed = MeishiReaderParserEngine.parseLines(
            rawLines = rawLines,
            lineConfidencesList = confidences
        )

        assertEquals("Jane Cooper", parsed.fullName)
        assertEquals(0.45f, parsed.fieldConfidence["fullName"])
        assertEquals("Acme Corp.", parsed.company)
        assertEquals(0.98f, parsed.fieldConfidence["company"])
    }

    @Test
    fun testTwoIdenticalLinesWithDifferentConfidences() {
        val rawLines = listOf("Acme Corp.", "Acme Corp.")
        val confidences = listOf(0.90f, 0.30f)

        val parsed = MeishiReaderParserEngine.parseLines(
            rawLines = rawLines,
            lineConfidencesList = confidences
        )

        assertEquals("Acme Corp.", parsed.company)
        assertEquals(0.90f, parsed.fieldConfidence["company"])
    }

    @Test
    fun testCompanyAndDepartmentDifferentConfidences() {
        val rawLines = listOf("株式会社テクノロジー", "営業部", "山田 太郎")
        val confidences = listOf(0.95f, 0.52f, 0.88f)

        val parsed = MeishiReaderParserEngine.parseLines(
            rawLines = rawLines,
            lineConfidencesList = confidences
        )

        assertEquals("株式会社テクノロジー", parsed.company)
        assertEquals(0.95f, parsed.fieldConfidence["company"])
        assertEquals("営業部", parsed.department)
        assertEquals(0.52f, parsed.fieldConfidence["department"])
        assertEquals("山田 太郎", parsed.fullName)
        assertEquals(0.88f, parsed.fieldConfidence["fullName"])
    }

    @Test
    fun testOldSavedCardJsonWithoutFieldConfidenceLoadsDefaultEmptyMap() {
        val oldJson = """
            {
              "id": "old-card-123",
              "fullName": "Legacy Contact",
              "company": "Legacy Corp"
            }
        """.trimIndent()
        val gson = com.google.gson.Gson()
        val card = gson.fromJson(oldJson, ScannedCard::class.java)

        assertEquals("old-card-123", card.id)
        assertEquals("Legacy Contact", card.fullName)
        assertEquals("Legacy Corp", card.company)
        assertTrue(card.fieldConfidence.isEmpty())
    }
}

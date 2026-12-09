package com.example.ternakku.domain.validation

import com.example.ternakku.domain.model.StatusHewan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HewanValidatorTest {

    @Test
    fun validate_allFieldsValidWithTersedia_returnsValidatedData() {
        val result = HewanValidator.validate(
            nama = "  Domba Garut Unggul  ",
            jenis = "  Domba  ",
            hargaInput = " 3500000 ",
            tanggalLahirInput = "2024-01-15",
            statusInput = "tersedia"
        )

        assertTrue(result.isValid)
        assertNotNull(result.validatedData)
        assertEquals("Domba Garut Unggul", result.validatedData?.nama)
        assertEquals("Domba", result.validatedData?.jenis)
        assertEquals(3500000, result.validatedData?.harga)
        assertEquals("2024-01-15", result.validatedData?.tanggalLahir)
        assertEquals(StatusHewan.TERSEDIA, result.validatedData?.status)
    }

    @Test
    fun validate_statusTerjualAndNullDate_isValid() {
        val result = HewanValidator.validate(
            nama = "Sapi Limousin",
            jenis = "Sapi",
            hargaInput = "25000000",
            tanggalLahirInput = null,
            statusInput = "terjual"
        )

        assertTrue(result.isValid)
        assertNull(result.tanggalLahirError)
        assertNull(result.validatedData?.tanggalLahir)
        assertEquals(StatusHewan.TERJUAL, result.validatedData?.status)
    }

    @Test
    fun validate_emptyOrWhitespaceDate_normalizesToNullAndIsValid() {
        val emptyDate = HewanValidator.validate(
            nama = "Kambing Etawa",
            jenis = "Kambing",
            hargaInput = "4000000",
            tanggalLahirInput = "   ",
            statusInput = "tersedia"
        )

        assertTrue(emptyDate.isValid)
        assertNull(emptyDate.tanggalLahirError)
        assertNull(emptyDate.validatedData?.tanggalLahir)
    }

    @Test
    fun validate_emptyOrWhitespaceNama_returnsNamaError() {
        val empty = HewanValidator.validate(
            nama = "",
            jenis = "Domba",
            hargaInput = "3000000",
            tanggalLahirInput = "2024-01-15",
            statusInput = "tersedia"
        )
        assertFalse(empty.isValid)
        assertNotNull(empty.namaError)
        assertNull(empty.validatedData)

        val whitespace = HewanValidator.validate(
            nama = "   ",
            jenis = "Domba",
            hargaInput = "3000000",
            tanggalLahirInput = "2024-01-15",
            statusInput = "tersedia"
        )
        assertFalse(whitespace.isValid)
        assertNotNull(whitespace.namaError)
    }

    @Test
    fun validate_emptyOrWhitespaceJenis_returnsJenisError() {
        val empty = HewanValidator.validate(
            nama = "Domba Garut",
            jenis = "",
            hargaInput = "3000000",
            tanggalLahirInput = "2024-01-15",
            statusInput = "tersedia"
        )
        assertFalse(empty.isValid)
        assertNotNull(empty.jenisError)

        val whitespace = HewanValidator.validate(
            nama = "Domba Garut",
            jenis = "   ",
            hargaInput = "3000000",
            tanggalLahirInput = "2024-01-15",
            statusInput = "tersedia"
        )
        assertFalse(whitespace.isValid)
        assertNotNull(whitespace.jenisError)
    }

    @Test
    fun validate_hargaEmptyNonNumericZeroOrNegative_returnsHargaError() {
        val emptyHarga = HewanValidator.validate(
            nama = "Sapi",
            jenis = "Sapi",
            hargaInput = ""
        )
        assertFalse(emptyHarga.isValid)
        assertNotNull(emptyHarga.hargaError)

        val nonNumericHarga = HewanValidator.validate(
            nama = "Sapi",
            jenis = "Sapi",
            hargaInput = "3500.50"
        )
        assertFalse(nonNumericHarga.isValid)
        assertNotNull(nonNumericHarga.hargaError)

        val textHarga = HewanValidator.validate(
            nama = "Sapi",
            jenis = "Sapi",
            hargaInput = "tiga juta"
        )
        assertFalse(textHarga.isValid)
        assertNotNull(textHarga.hargaError)

        val zeroHarga = HewanValidator.validate(
            nama = "Sapi",
            jenis = "Sapi",
            hargaInput = "0"
        )
        assertFalse(zeroHarga.isValid)
        assertNotNull(zeroHarga.hargaError)

        val negativeHarga = HewanValidator.validate(
            nama = "Sapi",
            jenis = "Sapi",
            hargaInput = "-500000"
        )
        assertFalse(negativeHarga.isValid)
        assertNotNull(negativeHarga.hargaError)

        val nullIntHarga = HewanValidator.validate(
            nama = "Sapi",
            jenis = "Sapi",
            harga = null
        )
        assertFalse(nullIntHarga.isValid)
        assertNotNull(nullIntHarga.hargaError)
    }

    @Test
    fun validate_invalidDate_returnsTanggalLahirError() {
        val wrongFormat = HewanValidator.validate(
            nama = "Domba",
            jenis = "Domba",
            hargaInput = "3500000",
            tanggalLahirInput = "15-01-2024",
            statusInput = "tersedia"
        )
        assertFalse(wrongFormat.isValid)
        assertNotNull(wrongFormat.tanggalLahirError)

        val invalidCalendar = HewanValidator.validate(
            nama = "Domba",
            jenis = "Domba",
            hargaInput = "3500000",
            tanggalLahirInput = "2023-02-29",
            statusInput = "tersedia"
        )
        assertFalse(invalidCalendar.isValid)
        assertNotNull(invalidCalendar.tanggalLahirError)
    }

    @Test
    fun validate_yesterdayTodayAndTomorrowBirthDates_enforcesNoFutureDateRule() {
        val referenceToday = LocalDate.of(2026, 5, 10)

        val yesterday = HewanValidator.validate(
            nama = "Sapi Limousin",
            jenis = "Sapi",
            hargaInput = "20000000",
            tanggalLahirInput = "2026-05-09",
            statusInput = "tersedia",
            today = referenceToday
        )
        assertTrue(yesterday.isValid)
        assertNull(yesterday.tanggalLahirError)
        assertEquals("2026-05-09", yesterday.validatedData?.tanggalLahir)

        val today = HewanValidator.validate(
            nama = "Sapi Limousin",
            jenis = "Sapi",
            hargaInput = "20000000",
            tanggalLahirInput = "2026-05-10",
            statusInput = "tersedia",
            today = referenceToday
        )
        assertTrue(today.isValid)
        assertNull(today.tanggalLahirError)
        assertEquals("2026-05-10", today.validatedData?.tanggalLahir)

        val tomorrow = HewanValidator.validate(
            nama = "Sapi Limousin",
            jenis = "Sapi",
            hargaInput = "20000000",
            tanggalLahirInput = "2026-05-11",
            statusInput = "tersedia",
            today = referenceToday
        )
        assertFalse(tomorrow.isValid)
        assertNotNull(tomorrow.tanggalLahirError)
        assertEquals("Tanggal lahir tidak boleh melebihi hari ini", tomorrow.tanggalLahirError)
        assertNull(tomorrow.validatedData)
    }

    @Test
    fun validate_invalidStatus_returnsStatusError() {
        for (badStatus in listOf(null, "", "   ", "pending", "habis", "TERSEDIA")) {
            val result = HewanValidator.validate(
                nama = "Domba",
                jenis = "Domba",
                hargaInput = "3500000",
                tanggalLahirInput = "2024-01-15",
                statusInput = badStatus
            )
            assertFalse("Expected invalid for status=$badStatus", result.isValid)
            assertNotNull("Expected statusError for status=$badStatus", result.statusError)
        }
    }
}

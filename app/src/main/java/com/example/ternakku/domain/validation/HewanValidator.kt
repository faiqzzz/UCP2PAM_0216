package com.example.ternakku.domain.validation

import com.example.ternakku.domain.model.StatusHewan
import com.example.ternakku.domain.util.DateUtils
import java.time.LocalDate

/**
 * Payload input data hewan yang sudah tervalidasi, di-trim, dan siap dikirim ke lapisan Repository.
 */
data class ValidatedHewanData(
    val nama: String,
    val jenis: String,
    val harga: Int,
    val tanggalLahir: String?,
    val status: StatusHewan
)

/**
 * Hasil validasi terstruktur per field untuk form Create & Update Hewan.
 */
data class HewanValidationResult(
    val namaError: String? = null,
    val jenisError: String? = null,
    val hargaError: String? = null,
    val tanggalLahirError: String? = null,
    val statusError: String? = null,
    val validatedData: ValidatedHewanData? = null
) {
    val isValid: Boolean
        get() = namaError == null &&
            jenisError == null &&
            hargaError == null &&
            tanggalLahirError == null &&
            statusError == null &&
            validatedData != null
}

/**
 * Validator input data Hewan sesuai model database & kontrak API `/api/v1/hewan`.
 */
object HewanValidator {

    /**
     * Memvalidasi input form Hewan berbasis teks dari UI:
     * - [nama]: wajib, tidak boleh kosong setelah trimming.
     * - [jenis]: wajib, tidak boleh kosong setelah trimming.
     * - [hargaInput]: wajib bilangan bulat (`Int`) dan `> 0`.
     * - [tanggalLahirInput]: opsional (`null`/kosong menjadi `null`); jika diisi wajib valid `yyyy-MM-dd`.
     * - [statusInput]: hanya menerima `"tersedia"` atau `"terjual"`.
     */
    fun validate(
        nama: String,
        jenis: String,
        hargaInput: String,
        tanggalLahirInput: String? = null,
        statusInput: String? = StatusHewan.TERSEDIA.apiValue,
        today: LocalDate = LocalDate.now()
    ): HewanValidationResult {
        val trimmedHarga = hargaInput.trim()
        val parsedHarga = trimmedHarga.toIntOrNull()

        val hargaError = when {
            trimmedHarga.isEmpty() -> "Harga wajib diisi"
            parsedHarga == null -> "Harga harus berupa bilangan bulat"
            parsedHarga <= 0 -> "Harga harus lebih besar dari 0"
            else -> null
        }

        return buildValidationResult(
            nama = nama,
            jenis = jenis,
            validHarga = parsedHarga?.takeIf { hargaError == null },
            hargaError = hargaError,
            tanggalLahirInput = tanggalLahirInput,
            statusInput = statusInput,
            today = today
        )
    }

    /**
     * Overload validasi ketika nilai [harga] sudah bertipe `Int?`.
     */
    fun validate(
        nama: String,
        jenis: String,
        harga: Int?,
        tanggalLahirInput: String? = null,
        statusInput: String? = StatusHewan.TERSEDIA.apiValue,
        today: LocalDate = LocalDate.now()
    ): HewanValidationResult {
        val hargaError = when {
            harga == null -> "Harga wajib diisi"
            harga <= 0 -> "Harga harus lebih besar dari 0"
            else -> null
        }

        return buildValidationResult(
            nama = nama,
            jenis = jenis,
            validHarga = harga?.takeIf { hargaError == null },
            hargaError = hargaError,
            tanggalLahirInput = tanggalLahirInput,
            statusInput = statusInput,
            today = today
        )
    }

    private fun buildValidationResult(
        nama: String,
        jenis: String,
        validHarga: Int?,
        hargaError: String?,
        tanggalLahirInput: String?,
        statusInput: String?,
        today: LocalDate
    ): HewanValidationResult {
        val trimmedNama = nama.trim()
        val trimmedJenis = jenis.trim()

        val namaError = if (trimmedNama.isEmpty()) {
            "Nama hewan wajib diisi"
        } else {
            null
        }

        val jenisError = if (trimmedJenis.isEmpty()) {
            "Jenis hewan wajib diisi"
        } else {
            null
        }

        val trimmedTanggal = tanggalLahirInput?.trim()
        val (normalizedTanggal, tanggalLahirError) = when {
            trimmedTanggal.isNullOrEmpty() -> null to null
            else -> {
                val parsedDate = DateUtils.parseIsoDate(trimmedTanggal)
                when {
                    parsedDate == null -> {
                        null to "Format tanggal salah (gunakan yyyy-MM-dd yang valid)"
                    }
                    parsedDate.isAfter(today) -> {
                        null to "Tanggal lahir tidak boleh melebihi hari ini"
                    }
                    else -> {
                        DateUtils.formatIsoDate(parsedDate) to null
                    }
                }
            }
        }

        val parsedStatus = StatusHewan.fromApiValue(statusInput)
        val statusError = if (parsedStatus == null) {
            "Status hanya boleh tersedia atau terjual"
        } else {
            null
        }

        val allFieldsValid = namaError == null &&
            jenisError == null &&
            hargaError == null &&
            validHarga != null &&
            tanggalLahirError == null &&
            statusError == null &&
            parsedStatus != null

        val validatedData = if (allFieldsValid) {
            ValidatedHewanData(
                nama = trimmedNama,
                jenis = trimmedJenis,
                harga = validHarga,
                tanggalLahir = normalizedTanggal,
                status = parsedStatus
            )
        } else {
            null
        }

        return HewanValidationResult(
            namaError = namaError,
            jenisError = jenisError,
            hargaError = hargaError,
            tanggalLahirError = tanggalLahirError,
            statusError = statusError,
            validatedData = validatedData
        )
    }
}

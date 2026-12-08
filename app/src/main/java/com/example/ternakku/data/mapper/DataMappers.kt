package com.example.ternakku.data.mapper

import com.example.ternakku.data.remote.dto.request.HewanRequestDto
import com.example.ternakku.data.remote.dto.response.AccountDto
import com.example.ternakku.data.remote.dto.response.HewanDto
import com.example.ternakku.domain.model.Account
import com.example.ternakku.domain.model.Hewan
import com.example.ternakku.domain.model.StatusHewan
import com.example.ternakku.domain.util.DateUtils
import com.example.ternakku.domain.validation.ValidatedHewanData

/**
 * Pemetaan eksplisit antara DTO jaringan dan model domain.
 *
 * Prinsip pemetaan:
 * - Tidak pernah mengarang nilai field yang tidak dikembalikan backend.
 * - Tidak pernah menyertakan password atau JWT token pada domain model [Account].
 * - Memverifikasi dan memformat `tanggal_lahir` melalui [DateUtils] agar selalu sesuai `yyyy-MM-dd` atau `null`.
 */
object DataMappers {

    fun toDomain(dto: AccountDto): Account = Account(
        id = dto.id.trim(),
        username = dto.username.trim(),
        email = dto.email?.trim()?.takeIf { it.isNotEmpty() },
        createdAt = dto.createdAt?.trim()?.takeIf { it.isNotEmpty() },
        updatedAt = dto.updatedAt?.trim()?.takeIf { it.isNotEmpty() }
    )

    fun toDomain(dto: HewanDto): Hewan {
        val verifiedTanggalLahir = dto.tanggalLahir
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { rawDate -> DateUtils.parseIsoDate(rawDate)?.let(DateUtils::formatIsoDate) }

        val resolvedStatus = StatusHewan.fromApiValue(dto.status) ?: StatusHewan.TERSEDIA

        return Hewan(
            id = dto.id,
            nama = dto.nama,
            jenis = dto.jenis,
            tanggalLahir = verifiedTanggalLahir,
            harga = dto.harga,
            status = resolvedStatus,
            createdAt = dto.createdAt?.trim()?.takeIf { it.isNotEmpty() },
            updatedAt = dto.updatedAt?.trim()?.takeIf { it.isNotEmpty() }
        )
    }

    fun toRequestDto(input: ValidatedHewanData): HewanRequestDto {
        val normalizedTanggalLahir = input.tanggalLahir
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { rawDate -> DateUtils.parseIsoDate(rawDate)?.let(DateUtils::formatIsoDate) }

        return HewanRequestDto(
            nama = input.nama.trim(),
            jenis = input.jenis.trim(),
            tanggalLahir = normalizedTanggalLahir,
            harga = input.harga,
            status = input.status.apiValue
        )
    }
}

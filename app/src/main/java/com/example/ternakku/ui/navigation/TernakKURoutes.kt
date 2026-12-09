package com.example.ternakku.ui.navigation

/**
 * Definisi terpusat seluruh route navigasi, argumen, dan key SavedStateHandle
 * pada aplikasi TernakKU.
 *
 * Catatan keamanan:
 * - Tidak pernah menyertakan password atau access token sebagai argumen navigasi.
 */
object TernakKURoutes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val HEWAN_LIST = "hewan_list"
    const val HEWAN_CREATE = "hewan_create"

    const val ARG_HEWAN_ID = "hewanId"
    const val HEWAN_DETAIL_PATTERN = "hewan_detail/{$ARG_HEWAN_ID}"
    const val HEWAN_EDIT_PATTERN = "hewan_edit/{$ARG_HEWAN_ID}"

    // Key SavedStateHandle untuk komunikasi ringan antar-destination
    const val KEY_PREFILLED_EMAIL = "prefilled_email"
    const val KEY_HEWAN_LIST_NEEDS_REFRESH = "hewan_list_needs_refresh"

    const val INVALID_HEWAN_ID = -1

    fun hewanDetail(hewanId: Int): String {
        require(hewanId > 0) { "ID hewan harus lebih besar dari 0" }
        return "hewan_detail/$hewanId"
    }

    fun hewanEdit(hewanId: Int): String {
        require(hewanId > 0) { "ID hewan harus lebih besar dari 0" }
        return "hewan_edit/$hewanId"
    }
}

package com.example.tubespabaplikasiskormahjongyuks.data.model

/**
 * Kelompok kombinasi sesuai dua halaman cheatsheet resmi Mahjongyuks.
 */
enum class HandCategory(val label: String) {
    REGULAR("Mahjong Hands"),
    SPECIAL("Special Winning Hands"),
}

/**
 * Daftar kombinasi kemenangan (winning hands) beserta nilai Fan dari cheatsheet Mahjongyuks.
 * [code] adalah nilai yang disimpan ke kolom match_scores.winning_hands di MySQL.
 */
enum class WinningHand(
    val code: String,
    val label: String,
    val fan: Int,
    val category: HandCategory,
) {
    // Halaman 1: Mahjong Hands
    CHICKEN("chicken", "Chicken Hand", 0, HandCategory.REGULAR),
    ALL_SEQUENCES("all_sequences", "All Sequences (4 Chows)", 1, HandCategory.REGULAR),
    DRAGON_RED("dragon_red", "Pong Naga 中", 1, HandCategory.REGULAR),
    DRAGON_GREEN("dragon_green", "Pong Naga 發", 1, HandCategory.REGULAR),
    DRAGON_WHITE("dragon_white", "Pong Naga Putih", 1, HandCategory.REGULAR),
    ROUND_WIND("round_wind", "Pong Angin Ronde", 1, HandCategory.REGULAR),
    SEAT_WIND("seat_wind", "Pong Angin Kursi", 1, HandCategory.REGULAR),
    ALL_TRIPLETS("all_triplets", "All Triplets (4 Pongs)", 3, HandCategory.REGULAR),
    SEMI_FLUSH("semi_flush", "Mixed / Semi Flush", 3, HandCategory.REGULAR),
    MIXED_TERMINALS("mixed_terminals", "Mixed Terminals", 4, HandCategory.REGULAR),
    SMALL_THREE_DRAGONS("small_three_dragons", "Small Three Dragons", 5, HandCategory.REGULAR),
    SMALL_FOUR_WINDS("small_four_winds", "Small Four Winds", 10, HandCategory.REGULAR),

    // Halaman 2: Special Winning Hands
    FULL_FLUSH("full_flush", "Full Colour / Full Flush", 7, HandCategory.SPECIAL),
    BIG_THREE_DRAGONS("big_three_dragons", "3 Scholars / Big 3 Dragons", 8, HandCategory.SPECIAL),
    ALL_CONCEALED_TRIPLETS("all_concealed_triplets", "All Concealed Triplets", 10, HandCategory.SPECIAL),
    ALL_HONOURS("all_honours", "All Honours", 10, HandCategory.SPECIAL),
    ALL_TERMINALS("all_terminals", "All Terminals (1 & 9)", 10, HandCategory.SPECIAL),
    BIG_FOUR_WINDS("big_four_winds", "4 Blessings / Big 4 Winds", 10, HandCategory.SPECIAL),
    THIRTEEN_ORPHANS("thirteen_orphans", "13 Orphans", 10, HandCategory.SPECIAL),
    FOUR_KONGS("four_kongs", "All Quadruplets (4 Kongs)", 10, HandCategory.SPECIAL),
    NINE_GATES("nine_gates", "Nine Gates", 10, HandCategory.SPECIAL);

    companion object {
        fun fromCode(code: String): WinningHand? =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) }

        fun parseCodes(raw: String?): List<WinningHand> =
            raw.orEmpty()
                .split(',')
                .mapNotNull { fromCode(it) }
                .distinct()
    }
}

/**
 * Menghitung total Fan dari kombinasi yang dipilih admin dan mencegah kombinasi yang saling bertentangan.
 */
object WinningHandCalculator {

    /** Kombinasi yang berdiri sendiri: memilihnya akan menghapus pilihan lain. */
    private val standaloneHands = setOf(
        WinningHand.CHICKEN,
        WinningHand.THIRTEEN_ORPHANS,
        WinningHand.NINE_GATES,
    )

    private val dragonPongs = setOf(
        WinningHand.DRAGON_RED,
        WinningHand.DRAGON_GREEN,
        WinningHand.DRAGON_WHITE,
    )

    private val windPongs = setOf(
        WinningHand.ROUND_WIND,
        WinningHand.SEAT_WIND,
    )

    private val conflicts: Map<WinningHand, Set<WinningHand>> = buildConflictMap()

    private fun buildConflictMap(): Map<WinningHand, Set<WinningHand>> {
        val map = mutableMapOf<WinningHand, MutableSet<WinningHand>>()

        fun link(a: WinningHand, b: WinningHand) {
            map.getOrPut(a) { mutableSetOf() }.add(b)
            map.getOrPut(b) { mutableSetOf() }.add(a)
        }

        fun mutuallyExclusive(group: Set<WinningHand>) {
            for (a in group) for (b in group) if (a != b) link(a, b)
        }

        // All Sequences (semua chow) tidak bisa digabung dengan kombinasi berbasis pong/kong
        val tripletBased = setOf(
            WinningHand.ALL_TRIPLETS,
            WinningHand.MIXED_TERMINALS,
            WinningHand.ALL_CONCEALED_TRIPLETS,
            WinningHand.ALL_HONOURS,
            WinningHand.ALL_TERMINALS,
            WinningHand.FOUR_KONGS,
            WinningHand.SMALL_THREE_DRAGONS,
            WinningHand.BIG_THREE_DRAGONS,
            WinningHand.SMALL_FOUR_WINDS,
            WinningHand.BIG_FOUR_WINDS,
        ) + dragonPongs + windPongs
        tripletBased.forEach { link(WinningHand.ALL_SEQUENCES, it) }

        // Nilai yang sudah termasuk 3 Fan All Triplets tidak boleh dihitung dua kali
        mutuallyExclusive(
            setOf(
                WinningHand.ALL_TRIPLETS,
                WinningHand.MIXED_TERMINALS,
                WinningHand.ALL_HONOURS,
                WinningHand.ALL_TERMINALS,
            )
        )

        // Jenis warna kartu hanya boleh satu
        mutuallyExclusive(
            setOf(
                WinningHand.SEMI_FLUSH,
                WinningHand.FULL_FLUSH,
                WinningHand.ALL_HONOURS,
                WinningHand.ALL_TERMINALS,
                WinningHand.MIXED_TERMINALS,
            )
        )

        // Small/Big Three Dragons sudah mencakup pong naga
        mutuallyExclusive(setOf(WinningHand.SMALL_THREE_DRAGONS, WinningHand.BIG_THREE_DRAGONS))
        dragonPongs.forEach {
            link(WinningHand.SMALL_THREE_DRAGONS, it)
            link(WinningHand.BIG_THREE_DRAGONS, it)
        }

        // Small/Big Four Winds sudah mencakup pong angin
        mutuallyExclusive(setOf(WinningHand.SMALL_FOUR_WINDS, WinningHand.BIG_FOUR_WINDS))
        windPongs.forEach {
            link(WinningHand.SMALL_FOUR_WINDS, it)
            link(WinningHand.BIG_FOUR_WINDS, it)
        }

        return map
    }

    /**
     * Menambah atau menghapus satu kombinasi. Kombinasi yang bertentangan otomatis dilepas.
     */
    fun toggle(selected: Set<WinningHand>, hand: WinningHand): Set<WinningHand> {
        if (hand in selected) return selected - hand
        if (hand in standaloneHands) return setOf(hand)

        val blocked = conflicts[hand].orEmpty() + standaloneHands
        return (selected - blocked) + hand
    }

    fun rawFan(selected: Set<WinningHand>): Int = selected.sumOf { it.fan }

    /** Total Fan dibatasi limit maksimal event (misal 10 Fan). */
    fun effectiveFan(selected: Set<WinningHand>, maxFan: Int): Int =
        rawFan(selected).coerceAtMost(maxFan)

    fun isLimit(selected: Set<WinningHand>, maxFan: Int): Boolean =
        selected.isNotEmpty() && rawFan(selected) >= maxFan

    /** Contoh hasil: "Full Colour / Full Flush (7) + Pong Naga 中 (1)". */
    fun breakdown(selected: Collection<WinningHand>): String =
        selected.sortedBy { it.ordinal }.joinToString(" + ") { "${it.label} (${it.fan})" }

    fun toCodes(selected: Collection<WinningHand>): String =
        selected.sortedBy { it.ordinal }.joinToString(",") { it.code }
}

package jp.co.zaico.codingtest

/**
 * アプリ内で扱う在庫データ。
 *
 * API レスポンスの DTO とは分離し、画面表示に必要な項目だけを持つ。
 * API 側で null になり得る項目は nullable にして、表示側で安全に扱う。
 */
data class Inventory(
    val id: Int,
    val title: String,
    val quantity: String,
    val unit: String? = null,
    val place: String? = null,
    val category: String? = null,
    val state: String? = null,
    val etc: String? = null,
) {
    /** 数量と単位をまとめた表示用文字列（例: "10 個"）。 */
    val quantityLabel: String
        get() = listOf(quantity, unit.orEmpty())
            .filter { it.isNotBlank() }
            .joinToString(separator = " ")
}
